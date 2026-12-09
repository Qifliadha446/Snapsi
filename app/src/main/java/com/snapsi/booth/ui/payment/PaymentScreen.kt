package com.snapsi.booth.ui.payment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.event.PricePackage
import com.snapsi.booth.core.flow.GuestFlowRules
import com.snapsi.booth.core.payment.PaymentDisplay
import com.snapsi.booth.core.payment.PaymentProvider
import com.snapsi.booth.core.payment.PaymentRequest
import com.snapsi.booth.core.payment.ProviderStatus
import com.snapsi.booth.ui.flow.GuestFlow
import com.snapsi.booth.core.voucher.VoucherThrottle
import com.snapsi.booth.core.voucher.Vouchers
import com.snapsi.booth.data.db.PaymentRecordEntity
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.data.repo.PaymentRepository
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.QrImage
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.theme.LocalBoothDims
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PayData(
    val event: Event,
    val display: PaymentDisplay,
    val pending: PaymentRecordEntity,
    val provider: PaymentProvider,
    val pkg: PricePackage?,
)

/**
 * Guest payment step (F42 Mode A): branded QRIS, price, countdown, Cancel, voucher, staff "Paid" behind the PIN
 * (or within the quick-confirm window). [item] is "session" or "extraPrint" (then [sessionId] is the session).
 */
@Composable
fun PaymentScreen(nav: NavHostController, item: String, sessionId: String, mode: String = "photo", layoutId: String = "", packageId: String = "") {
    val container = appContainer()
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val dims = LocalBoothDims.current
    KioskWindow(keepOn = true, hideBars = true)
    val isExtra = item == PaymentRepository.Item.EXTRA_PRINT

    val data by produceState<PayData?>(null) {
        val e = container.settings.current().activeEventId?.let { container.events.get(it) }
        if (e == null || e.config.payment.mode != PaymentMode.STATIC_QRIS) { leave(nav, isExtra); return@produceState }
        // Round C: a session costs the chosen package's price (GIF/boomerang: the event's animation price).
        val captureMode = GuestFlow.modeOf(mode)
        val pkg = if (!isExtra && captureMode == CaptureMode.PHOTO) e.config.flow.packageOrDefault(packageId.ifBlank { null }) else null
        val price = if (isExtra) e.config.payment.pricePerExtraCopy else GuestFlowRules.price(e.config, pkg, captureMode)
        val provider = container.paymentProvider(e)
        val pending = container.payments.startPending(e.id, sessionId.ifBlank { null }, item, 1, price, pkg, provider.id)
        val display = provider.start(PaymentRequest(pending.id, price, pkg?.name ?: item))
        value = PayData(e, display, pending, provider, pkg)
    }
    val d = data ?: run { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return }
    val pay = d.event.config.payment
    val timeoutMs = pay.timeoutSec * 1000L
    var elapsed by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }
    var askNote by remember { mutableStateOf(false) }
    var voucherOpen by remember { mutableStateOf(false) }

    fun proceedPaid(paymentId: String, extraCopies: Int) {
        finished = true
        scope.launch {
            if (isExtra) {
                if (extraCopies == 1) container.enqueuePaidExtra(d.event, sessionId, paymentId)
                nav.popBackStack()
            } else {
                // Round C: layout and package were chosen before paying; the camera comes next.
                nav.navigate(Routes.capture(layoutId, paymentId, mode = mode, packageId = d.pkg?.id.orEmpty())) { popUpTo(Routes.WELCOME) }
            }
        }
    }

    // Countdown: at zero the payment expires and the guest returns (D74).
    LaunchedEffect(finished, voucherOpen, askNote) {
        if (finished || voucherOpen || askNote) return@LaunchedEffect
        while (elapsed < timeoutMs) { delay(250); elapsed += 250 }
        finished = true
        container.payments.expire(d.pending.id)
        leave(nav, isExtra)
    }

    // A gateway reports payment itself (Round C provider interface); Mode A waits for staff.
    LaunchedEffect(finished) {
        val every = d.provider.pollIntervalMs
        if (finished || d.provider.needsStaffConfirm || every <= 0) return@LaunchedEffect
        while (!finished) {
            delay(every)
            when (runCatching { d.provider.status(d.pending.id) }.getOrNull()) {
                ProviderStatus.PAID -> container.payments.markPaidByGateway(d.pending.id, null)?.let { proceedPaid(it.id, 1) }
                ProviderStatus.FAILED, ProviderStatus.EXPIRED -> { finished = true; container.payments.expire(d.pending.id); leave(nav, isExtra) }
                else -> Unit
            }
        }
    }

    // V1: staff can also confirm from the staff quick menu; follow the record's status.
    LaunchedEffect(finished) {
        while (!finished) {
            delay(1000)
            val r = container.payments.get(d.pending.id) ?: continue
            if (!finished && r.status == com.snapsi.booth.data.db.PaymentStatus.PAID) proceedPaid(r.id, 1)
        }
    }

    // System back = cancel (the record must not stay pending); the guest goes back one step (package/layout).
    BackHandler(enabled = !finished) {
        finished = true
        scope.launch { container.payments.cancel(d.pending.id, "guest left"); d.provider.cancel(d.pending.id); back(nav) }
    }

    val qr = d.display as? PaymentDisplay.Qr
    val qrText = qr?.payload

    PaymentContent(
        title = stringResource(if (isExtra) R.string.pay_title_extra else R.string.pay_title),
        amount = Idr.format(d.pending.amount),
        packageLine = d.pkg?.let { p -> stringResource(R.string.package_summary, p.name, p.prints) },
        qrText = qrText,
        merchant = qr?.merchantName,
        secondsLeft = { ((timeoutMs - elapsed) / 1000).toInt().coerceAtLeast(0) },
        vouchers = pay.vouchersEnabled,
        staffConfirm = d.provider.needsStaffConfirm,
        onCancel = {
            finished = true
            scope.launch { container.payments.cancel(d.pending.id, "guest cancelled"); d.provider.cancel(d.pending.id); back(nav) }
        },
        onVoucher = { voucherOpen = true },
        // Staff confirmation (Mode A step 3): behind the PIN unless in the quick-confirm window.
        onStaffPaid = {
            val quick = System.currentTimeMillis() < container.lock.quickConfirmUntil
            if (quick) askNote = true else gate.request(force = true) { askNote = true }
        },
    )

    if (askNote) {
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askNote = false },
            title = { Text(stringResource(R.string.pay_confirm_title, Idr.format(d.pending.amount))) },
            text = {
                Column {
                    Text(stringResource(R.string.pay_confirm_body))
                    OutlinedTextField(
                        note, { note = it.take(8) }, singleLine = true, label = { Text(stringResource(R.string.pay_ref_note)) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    askNote = false
                    scope.launch {
                        val r = container.payments.markPaid(d.pending.id, note)
                        if (pay.quickConfirmSec > 0) container.lock.quickConfirmUntil = System.currentTimeMillis() + pay.quickConfirmSec * 1000L
                        if (r != null) proceedPaid(r.id, 1)
                    }
                }) { Text(stringResource(R.string.pay_confirm)) }
            },
            dismissButton = { TextButton(onClick = { askNote = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (voucherOpen) {
        VoucherDialog(
            event = d.event, sessionId = sessionId, wanted = if (isExtra) Vouchers.Kind.PRINTS else Vouchers.Kind.SESSION, pkg = d.pkg,
            onDismiss = { voucherOpen = false },
            onRedeemed = { payment, prints ->
                voucherOpen = false
                scope.launch {
                    container.payments.cancel(d.pending.id, "replaced by voucher")
                    proceedPaid(payment.id, if (isExtra) prints else 1)
                }
            },
        )
    }
}

private val throttle = VoucherThrottle()

@Composable
private fun VoucherDialog(event: Event, sessionId: String, wanted: Vouchers.Kind, pkg: PricePackage?, onDismiss: () -> Unit, onRedeemed: (PaymentRecordEntity, Int) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var blockedMs by remember { mutableLongStateOf(throttle.remainingMs(System.currentTimeMillis())) }
    val invalid = stringResource(R.string.voucher_invalid)
    val usedUp = stringResource(R.string.voucher_used_up)
    val expired = stringResource(R.string.voucher_expired)
    val wrongKind = stringResource(R.string.voucher_wrong_kind)
    LaunchedEffect(blockedMs > 0) {
        while (blockedMs > 0) { delay(1000); blockedMs = throttle.remainingMs(System.currentTimeMillis()) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.voucher_title)) },
        text = {
            Column {
                OutlinedTextField(
                    code, { code = it.uppercase().take(9); error = null }, singleLine = true, enabled = blockedMs == 0L,
                    label = { Text("XXXX-XXXX") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                )
                if (blockedMs > 0) Text(stringResource(R.string.voucher_blocked, (blockedMs + 999) / 1000), color = MaterialTheme.colorScheme.error)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = blockedMs == 0L && code.isNotBlank(), onClick = {
                scope.launch {
                    when (val r = container.payments.redeem(code, event.id, sessionId.ifBlank { null }, wanted, pkg)) {
                        is PaymentRepository.RedeemResult.Ok -> onRedeemed(r.payment, r.prints)
                        is PaymentRepository.RedeemResult.Rejected -> {
                            val now = System.currentTimeMillis()
                            throttle.onFailure(now)
                            blockedMs = throttle.remainingMs(now)
                            error = when (r.verdict) {
                                Vouchers.Verdict.USED_UP -> usedUp
                                Vouchers.Verdict.EXPIRED -> expired
                                Vouchers.Verdict.WRONG_KIND -> wrongKind
                                else -> invalid
                            }
                        }
                    }
                }
            }) { Text(stringResource(R.string.voucher_redeem)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun leave(nav: NavHostController, isExtra: Boolean) {
    if (isExtra) nav.popBackStack() else nav.resetTo(Routes.WELCOME)
}

/** Cancel: one step back (package or layout choice), or idle when there is nothing to go back to. */
private fun back(nav: NavHostController) {
    if (!nav.popBackStack()) nav.resetTo(Routes.WELCOME)
}

/** Stateless payment step (V1 look): QRIS in a white card, amount, time left, voucher / staff confirm / cancel. */
@Composable
fun PaymentContent(
    title: String,
    amount: String,
    packageLine: String?,
    qrText: String?,
    merchant: String?,
    secondsLeft: () -> Int,
    vouchers: Boolean,
    staffConfirm: Boolean,
    onCancel: () -> Unit,
    onVoucher: () -> Unit,
    onStaffPaid: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dims = LocalBoothDims.current
    com.snapsi.booth.ui.components.GuestScaffold(
        modifier, top = { com.snapsi.booth.ui.components.GuestTopBar(onCancel) },
        contentAlignment = Arrangement.spacedBy(com.snapsi.booth.ui.theme.BoothSpace.s, Alignment.CenterVertically),
    ) {
        // Phone polish: no scrolling on guest screens; GuestScaffold scales the content down when it doesn't fit.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(com.snapsi.booth.ui.theme.BoothSpace.s),
        ) {
            com.snapsi.booth.ui.components.GuestTitle(title)
            com.snapsi.booth.ui.components.StepLabel(3, extra = packageLine)
            com.snapsi.booth.ui.components.GuestCard(Modifier.widthIn(max = 520.dp)) {
                if (qrText != null) {
                    Text("QRIS", style = com.snapsi.booth.ui.theme.BoothTheme.type.guestLabel, color = com.snapsi.booth.ui.theme.BoothTheme.colors.onGuestCard)
                    Box(Modifier.background(com.snapsi.booth.ui.theme.BoothTheme.colors.qrBackground).padding(8.dp)) { QrImage(qrText, payQrSize(dims.isTablet)) }
                    merchant?.let { Text(it, style = com.snapsi.booth.ui.theme.BoothTheme.type.guestBody) }
                } else {
                    Text(stringResource(R.string.pay_not_set_up), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                Text(amount, style = com.snapsi.booth.ui.theme.BoothTheme.type.guestTitle, color = com.snapsi.booth.ui.theme.BoothTheme.colors.onGuestCard)
            }
            if (qrText != null) com.snapsi.booth.ui.components.GuestSubtitle(stringResource(R.string.pay_instructions), Modifier.widthIn(max = 560.dp))
            PayTimeLeft(secondsLeft)
        }
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(com.snapsi.booth.ui.theme.BoothSpace.xs)) {
            if (staffConfirm) com.snapsi.booth.ui.components.PillButton(stringResource(R.string.pay_staff_paid), onStaffPaid, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(com.snapsi.booth.ui.theme.BoothSpace.xs)) {
                // Phones: the back arrow in the top bar is the cancel button, so the voucher button gets the full width.
                if (dims.isTablet || !vouchers) com.snapsi.booth.ui.components.PillButton(stringResource(R.string.cancel), onCancel, Modifier.weight(1f), kind = com.snapsi.booth.ui.components.PillKind.OutlineOnRed)
                if (vouchers) com.snapsi.booth.ui.components.PillButton(stringResource(R.string.pay_have_voucher), onVoucher, Modifier.weight(1f), kind = com.snapsi.booth.ui.components.PillKind.OutlineOnRed)
            }
            if (staffConfirm) com.snapsi.booth.ui.components.GuestSubtitle(stringResource(R.string.pay_staff_hint), Modifier.fillMaxWidth())
        }
    }
}

/** Payment QR size from the screen: up to 360 dp on tablets, about 55 % of the width on phones, ≤ 30 % of the height. */
@Composable
private fun payQrSize(tablet: Boolean): androidx.compose.ui.unit.Dp {
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val byHeight = (cfg.screenHeightDp * (if (tablet) 0.26f else 0.30f)).dp
    return if (tablet) minOf(360.dp, byHeight).coerceAtLeast(200.dp)
    else minOf((cfg.screenWidthDp * 0.55f).dp, byHeight).coerceIn(160.dp, 280.dp)
}

/** "sisa waktu" badge; reads the seconds in its own scope so the timer doesn't recompose the payment screen. */
@Composable
private fun PayTimeLeft(secondsLeft: () -> Int) {
    com.snapsi.booth.ui.components.BrandBadge(stringResource(R.string.pay_time_left, secondsLeft()), inverted = true)
}
