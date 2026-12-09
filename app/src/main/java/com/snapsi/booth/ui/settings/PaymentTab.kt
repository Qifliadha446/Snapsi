package com.snapsi.booth.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.csv.Csv
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.PaymentConfig
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.qris.Qris
import com.snapsi.booth.core.qris.QrisResult
import com.snapsi.booth.core.voucher.Vouchers
import com.snapsi.booth.ui.components.Exporter
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.NumberField
import com.snapsi.booth.ui.components.QrDecoder
import com.snapsi.booth.ui.components.QrImage
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.pin.LocalStaffGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Settings → Payment (F42 Mode A): per-event prices and options, the merchant QRIS (per device), vouchers. */
@Composable
fun PaymentTab(activeId: String?, packagesOnly: Boolean = false) {
    if (activeId == null) { ComingLater(stringResource(R.string.no_active_event)); return }
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val event by remember(activeId) { container.events.observe(activeId) }.collectAsState(initial = null)
    val e = event ?: return
    val c = e.config.payment
    val update: (PaymentConfig) -> Unit = { p -> scope.launch { container.events.updateConfig(activeId) { it.copy(payment = p) } } }
    val rp = stringResource(R.string.unit_rupiah)

    // V1: "Paket & Harga" and "Pembayaran" are separate dashboard tiles.
    if (packagesOnly) {
        FormColumn { PackagesSection(e) }
        return
    }
    FormColumn {
        SectionCard(stringResource(R.string.pay_section_event)) {
            Text(stringResource(R.string.pay_mode))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(c.mode == PaymentMode.OFF, { update(c.copy(mode = PaymentMode.OFF)) }, label = { Text(stringResource(R.string.pay_mode_off)) })
                FilterChip(c.mode == PaymentMode.STATIC_QRIS, { update(c.copy(mode = PaymentMode.STATIC_QRIS)) }, label = { Text(stringResource(R.string.pay_mode_static)) })
                FilterChip(false, {}, enabled = false, label = { Text(stringResource(R.string.pay_mode_dynamic)) })
            }
            if (c.mode == PaymentMode.STATIC_QRIS) {
                Text(stringResource(R.string.pay_no_auto_verify), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)
            }
            // Round C: photo sessions are priced by package (below); this price is for GIF/boomerang only.
            if (e.config.flow.animationModes) {
                NumberField(stringResource(R.string.pay_price_animation), c.pricePerSession, PaymentConfig.MIN_PRICE..100_000_000L, { update(c.copy(pricePerSession = it)) }, suffix = rp)
                Text(Idr.format(c.pricePerSession), style = MaterialTheme.typography.bodySmall)
            }
            NumberField(stringResource(R.string.pay_price_extra), c.pricePerExtraCopy, 0L..100_000_000L, { update(c.copy(pricePerExtraCopy = it)) }, suffix = rp)
            Text(stringResource(R.string.pay_price_extra_help), style = MaterialTheme.typography.bodySmall)
            NumberField(stringResource(R.string.pay_timeout), c.timeoutSec.toLong(), 60L..900L, { update(c.copy(timeoutSec = it.toInt())) }, suffix = stringResource(R.string.unit_seconds))
            NumberField(stringResource(R.string.pay_quick_confirm), c.quickConfirmSec.toLong(), 0L..120L, { update(c.copy(quickConfirmSec = it.toInt())) }, suffix = stringResource(R.string.unit_seconds))
            Text(stringResource(R.string.pay_quick_confirm_help), style = MaterialTheme.typography.bodySmall)
            SwitchRow(stringResource(R.string.pay_show_price), c.showPriceOnButtons, { update(c.copy(showPriceOnButtons = it)) })
            SwitchRow(stringResource(R.string.pay_vouchers_enabled), c.vouchersEnabled, { update(c.copy(vouchersEnabled = it)) })
            SwitchRow(stringResource(R.string.pay_embed_amount), c.embedAmount, { update(c.copy(embedAmount = it)) }, help = stringResource(R.string.pay_embed_amount_help))
        }
        QrisSection()
        VoucherSection(e.id, e.name, e.config)
    }
}

/** Merchant QRIS import (F42 Mode A setup): decode, validate, confirm merchant, store payload (encrypted), log changes. */
@Composable
internal fun QrisSection() {
    val container = appContainer()
    val context = LocalContext.current
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    val current by produceState<String?>(null, refresh) { value = container.qrisPayload() }
    var candidate by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var paste by remember { mutableStateOf(false) }
    val unreadable = stringResource(R.string.qris_unreadable)

    fun consider(text: String?) {
        if (text == null) { error = unreadable; return }
        when (val r = Qris.validate(text)) {
            is QrisResult.Valid -> { candidate = text.trim(); error = null }
            is QrisResult.Invalid -> error = r.reasons.joinToString("\n")
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { consider(withContext(Dispatchers.Default) { QrDecoder.decode(context, uri) }) }
    }

    SectionCard(stringResource(R.string.qris_section)) {
        val info = current?.let { (Qris.validate(it) as? QrisResult.Valid)?.info }
        if (info != null) {
            Text(stringResource(R.string.qris_current, info.merchantName, info.merchantCity))
            QrImage(current!!, 160.dp)
        } else Text(stringResource(R.string.qris_none))
        Text(stringResource(R.string.qris_help), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(stringResource(R.string.qris_import_image)) }
            OutlinedButton(onClick = { paste = true }) { Text(stringResource(R.string.qris_paste)) }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    candidate?.let { text ->
        val info = (Qris.validate(text) as QrisResult.Valid).info
        AlertDialog(
            onDismissRequest = { candidate = null },
            title = { Text(stringResource(R.string.qris_confirm_title)) },
            text = { Text(stringResource(R.string.qris_confirm_body, info.merchantName, info.merchantCity)) },
            confirmButton = {
                Button(onClick = {
                    candidate = null
                    // Changing the payment QR always needs the PIN and is logged (F42 Security).
                    gate.request(force = true) { scope.launch { container.setQris(text); refresh++ } }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { candidate = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (paste) {
        var t by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { paste = false },
            title = { Text(stringResource(R.string.qris_paste)) },
            text = { OutlinedTextField(t, { t = it }, label = { Text("000201…") }) },
            confirmButton = { Button(onClick = { paste = false; consider(t) }) { Text(stringResource(R.string.next)) } },
            dismissButton = { TextButton(onClick = { paste = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun VoucherSection(eventId: String, eventName: String, cfg: EventConfig) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vouchers by remember(eventId) { container.payments.observeVouchers(eventId) }.collectAsState(initial = emptyList())
    var count by remember { mutableStateOf(10L) }
    var uses by remember { mutableStateOf(1L) }
    var prints by remember { mutableStateOf(0L) }
    var days by remember { mutableStateOf(0L) }
    val shareTitle = stringResource(R.string.export)

    SectionCard(stringResource(R.string.voucher_section)) {
        if (!cfg.payment.vouchersEnabled) Text(stringResource(R.string.voucher_disabled_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        NumberField(stringResource(R.string.voucher_count), count, 1L..500L, { count = it })
        NumberField(stringResource(R.string.voucher_uses), uses, 1L..1000L, { uses = it })
        NumberField(stringResource(R.string.voucher_prints), prints, 0L..10L, { prints = it })
        Text(stringResource(R.string.voucher_prints_help), style = MaterialTheme.typography.bodySmall)
        NumberField(stringResource(R.string.voucher_days), days, 0L..365L, { days = it })
        Button(onClick = {
            scope.launch {
                val exp = if (days > 0) System.currentTimeMillis() + days * 86_400_000L else null
                container.payments.generateVouchers(eventId, count.toInt(), uses.toInt(), prints.toInt(), exp)
            }
        }) { Text(stringResource(R.string.voucher_generate)) }
        if (vouchers.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    scope.launch {
                        val f = withContext(Dispatchers.IO) {
                            val csv = Csv.write(
                                listOf("code", "event", "kind", "prints", "uses_total", "uses_left", "expires_at", "created_at"),
                                vouchers.map { v -> listOf(Vouchers.display(v.code), eventName, if (v.prints > 0) "prints" else "session", v.prints.toString(), v.usesTotal.toString(), v.usesLeft.toString(), Csv.time(v.expiresAt), Csv.time(v.createdAt)) },
                            )
                            File(container.files.exports, "vouchers.csv").apply { writeText(csv, Charsets.UTF_8) }
                        }
                        Exporter.share(context, f, "text/csv", shareTitle)
                    }
                }) { Text(stringResource(R.string.voucher_export_csv)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        val f = withContext(Dispatchers.IO) {
                            File(container.files.exports, "vouchers.pdf").also { VoucherSheet.write(vouchers.filter { it.usesLeft > 0 }, eventName, it) }
                        }
                        Exporter.share(context, f, "application/pdf", shareTitle)
                    }
                }) { Text(stringResource(R.string.voucher_export_sheet)) }
            }
        }
        vouchers.take(200).forEach { v ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Vouchers.display(v.code), style = MaterialTheme.typography.titleSmall)
                    val kind = if (v.prints > 0) stringResource(R.string.voucher_kind_prints, v.prints) else stringResource(R.string.voucher_kind_session)
                    val exp = v.expiresAt?.let { " · " + stringResource(R.string.voucher_expires, DateFormat.getDateInstance().format(Date(it))) } ?: ""
                    Text("$kind · ${stringResource(R.string.voucher_left, v.usesLeft, v.usesTotal)}$exp", style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = { scope.launch { container.payments.deleteVoucher(v.code) } }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
            }
        }
    }
}

/** Round C: 1–3 price packages per event (name, price in IDR, strips printed). */
@Composable
private fun PackagesSection(e: com.snapsi.booth.data.repo.Event) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val packages = e.config.flow.packages
    val rp = stringResource(R.string.unit_rupiah)
    // Edits are applied to the stored list (not the one on screen), so quick typing never loses a change.
    fun edit(change: (List<com.snapsi.booth.core.event.PricePackage>) -> List<com.snapsi.booth.core.event.PricePackage>) {
        scope.launch { container.events.updateConfig(e.id) { it.copy(flow = it.flow.copy(packages = change(it.flow.packages))) } }
    }
    SectionCard(stringResource(R.string.package_section)) {
        Text(stringResource(R.string.package_help), style = MaterialTheme.typography.bodySmall)
        packages.forEachIndexed { i, p ->
            androidx.compose.material3.HorizontalDivider()
            var name by remember(p.id) { mutableStateOf(p.name) }
            androidx.compose.material3.OutlinedTextField(
                name, { v -> name = v.take(40); edit { l -> l.map { if (it.id == p.id) it.copy(name = name) else it } } },
                label = { Text(stringResource(R.string.package_name, i + 1)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            NumberField(stringResource(R.string.package_price), p.price, 0L..100_000_000L, { v -> edit { l -> l.map { if (it.id == p.id) it.copy(price = v) else it } } }, suffix = rp)
            Text(if (p.price > 0) Idr.format(p.price) else stringResource(R.string.package_free), style = MaterialTheme.typography.bodySmall)
            NumberField(stringResource(R.string.package_prints_label), p.prints.toLong(), 0L..com.snapsi.booth.core.event.PricePackage.MAX_PRINTS.toLong(),
                { v -> edit { l -> l.map { if (it.id == p.id) it.copy(prints = v.toInt()) else it } } })
            if (packages.size > 1) {
                TextButton(onClick = { edit { l -> if (l.size > 1) l.filter { it.id != p.id } else l } }) { Text(stringResource(R.string.package_remove)) }
            }
        }
        if (packages.size < com.snapsi.booth.core.event.GuestFlowConfig.MAX_PACKAGES) {
            OutlinedButton(onClick = {
                val n = packages.size + 1
                val id = generateSequence(n) { it + 1 }.map { "p$it" }.first { cand -> packages.none { it.id == cand } }
                edit { l -> if (l.size < com.snapsi.booth.core.event.GuestFlowConfig.MAX_PACKAGES) l + com.snapsi.booth.core.event.PricePackage(id, "$n strips", 15_000L * n, n) else l }
            }) { Text(stringResource(R.string.package_add)) }
        }
        OutlinedButton(onClick = { edit { com.snapsi.booth.core.event.PricePackage.DEFAULTS } }) { Text(stringResource(R.string.package_reset)) }
    }
}
