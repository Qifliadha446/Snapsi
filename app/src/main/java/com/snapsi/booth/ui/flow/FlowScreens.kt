package com.snapsi.booth.ui.flow

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.data.db.SessionEntity
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.components.CountdownRing
import com.snapsi.booth.ui.components.GuestCard
import com.snapsi.booth.ui.components.GuestScaffold
import com.snapsi.booth.ui.components.GuestSubtitle
import com.snapsi.booth.ui.components.GuestTitle
import com.snapsi.booth.ui.components.GuestTopBar
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.PillButton
import com.snapsi.booth.ui.components.PillKind
import com.snapsi.booth.ui.components.SelectCard
import com.snapsi.booth.ui.components.StepLabel
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.components.rememberGuestCountdown
import com.snapsi.booth.ui.components.resetsOnTouch
import com.snapsi.booth.ui.layout.CHOOSER_IDLE_MS
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme

@Composable
private fun activeEvent(nav: NavHostController): Event? {
    val container = appContainer()
    val e by produceState<Event?>(null) {
        val ev = container.settings.current().activeEventId?.let { container.events.get(it) }
        if (ev == null) nav.resetTo(Routes.WELCOME) else value = ev
    }
    return e
}

/** One package card (stateless data for [PackageChoiceContent]). */
data class PackageCard(val id: String, val name: String, val prints: Int, val price: Long, val bestSeller: Boolean = false)

/**
 * Round C step 3 ("langkah 2 dari 3"): choose a price package (1–3 per event). V1 look: white cards, the
 * selected one red with a white outline and a check, "paling laris" on the event's most bought package.
 */
@Composable
fun PackageScreen(nav: NavHostController, layoutId: String) {
    val container = appContainer()
    KioskWindow(keepOn = true, hideBars = true)
    val toIdle = rememberGuestCountdown(CHOOSER_IDLE_MS) { nav.resetTo(Routes.WELCOME) }
    val e = activeEvent(nav) ?: run { GuestScaffold { CircularProgressIndicator(color = BoothTheme.colors.onGuest) }; return }
    val best by produceState<String?>(null, e.id) {
        value = container.db.sessions().forEvent(e.id).mapNotNull { it.packageId?.takeIf { p -> p.isNotBlank() } }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }
    val packages = e.config.flow.packages
    var selected by remember { mutableStateOf(packages.firstOrNull()?.id) }
    PackageChoiceContent(
        cards = packages.map { PackageCard(it.id, it.name, it.prints, it.price, bestSeller = packages.size > 1 && it.id == best) },
        showPrice = e.config.payment.mode != PaymentMode.OFF,
        selectedId = selected,
        onSelect = { selected = it },
        onBack = { if (!nav.popBackStack()) nav.resetTo(Routes.WELCOME) },
        onNext = { selected?.let { GuestFlow.afterPackage(nav, e, layoutId, it, CaptureMode.PHOTO) } },
        modifier = Modifier.resetsOnTouch(toIdle),
    )
}

@Composable
fun PackageChoiceContent(
    cards: List<PackageCard>,
    showPrice: Boolean,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GuestScaffold(modifier, top = { GuestTopBar(onBack) }, contentAlignment = Arrangement.spacedBy(BoothSpace.s, Alignment.CenterVertically)) {
        GuestTitle(stringResource(R.string.v1_package_title))
        StepLabel(2, extra = stringResource(R.string.v1_package_hint))
        Column(
            // Stacked vertically; no scroll (GuestScaffold scales the screen down if three cards don't fit).
            Modifier.widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
        ) {
            cards.forEach { p ->
                val sel = p.id == selectedId
                SelectCard(
                    selected = sel, onClick = { onSelect(p.id) }, filledWhenSelected = true,
                    badge = if (p.bestSeller) stringResource(R.string.v1_best_seller) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.s)) {
                        Icon(Icons.Rounded.Print, null, Modifier.size(40.dp), tint = if (sel) BoothTheme.colors.onGuest else BoothTheme.colors.onGuestCard)
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = BoothTheme.type.guestLabel, color = if (sel) BoothTheme.colors.onGuest else BoothTheme.colors.onGuestCard)
                            Text(pluralStringResource(R.plurals.v1_package_prints, p.prints, p.prints), style = BoothTheme.type.guestBody, color = LocalContentColor.current)
                        }
                        if (showPrice) {
                            Text(
                                if (p.price > 0) Idr.format(p.price) else stringResource(R.string.package_free),
                                style = BoothTheme.type.guestPrice, color = if (sel) BoothTheme.colors.onGuest else BoothTheme.colors.onGuestCard,
                            )
                        }
                    }
                }
            }
        }
        PillButton(stringResource(R.string.v1_next), onNext, Modifier.fillMaxWidth().widthIn(max = 480.dp), arrow = true, enabled = selectedId != null)
    }
}

/**
 * Round C step 8: "mau foto lagi?" for [GuestFlowConfig.playAgainSec] (60 s ring): same layout + package
 * straight to payment, change layout & price, or done. No tap → idle.
 */
@Composable
fun PlayAgainScreen(nav: NavHostController, sessionId: String) {
    val container = appContainer()
    KioskWindow(keepOn = true, hideBars = true)
    val data by produceState<Pair<Event, SessionEntity?>?>(null, sessionId) {
        val e = container.settings.current().activeEventId?.let { container.events.get(it) }
        if (e == null) { nav.resetTo(Routes.WELCOME); return@produceState }
        value = e to container.sessions.get(sessionId)
    }
    val d = data
    val total = d?.first?.config?.flow?.playAgainSec ?: 60
    val countdown = rememberGuestCountdown(total * 1000L, paused = d == null) { nav.resetTo(Routes.WELCOME) }
    if (d == null) { GuestScaffold { CircularProgressIndicator(color = BoothTheme.colors.onGuest) }; return }
    val (e, s) = d
    val mode = GuestFlow.modeOf(s?.mode)
    // "Same again" needs the same layout (photo) or mode (animation) to still be offered.
    val sameAvailable = s != null && mode in e.config.enabledModes &&
        (mode != CaptureMode.PHOTO || s.layoutId == null || s.layoutId in e.config.layouts.layoutIds)
    val pkg = if (s != null && mode == CaptureMode.PHOTO) e.config.flow.packages.firstOrNull { it.id == s.packageId } ?: e.config.flow.packages.firstOrNull() else null
    val sameDetail = pkg?.let { p -> p.name + if (e.config.payment.mode != PaymentMode.OFF && p.price > 0) " · " + Idr.format(p.price) else "" }
    PlayAgainContent(
        secondsLeft = { countdown.secondsLeft },
        total = total,
        sameDetail = if (sameAvailable) sameDetail.orEmpty() else null,
        onSame = { if (s != null) GuestFlow.afterPackage(nav, e, s.layoutId.orEmpty(), pkg?.id.orEmpty(), mode, fromPlayAgain = true) },
        onChange = { nav.navigate(Routes.LAYOUTS) { popUpTo(Routes.WELCOME) } },
        onDone = { nav.resetTo(Routes.WELCOME) },
        modifier = Modifier.resetsOnTouch(countdown),
    )
}

/** Stateless "mau foto lagi?"; [sameDetail] null hides "sama lagi". */
@Composable
fun PlayAgainContent(
    secondsLeft: () -> Int,
    total: Int,
    sameDetail: String?,
    onSame: () -> Unit,
    onChange: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GuestScaffold(modifier) {
        GuestTitle(stringResource(R.string.v1_play_again_title), hero = true)
        GuestSubtitle(stringResource(R.string.v1_play_again_sub))
        GuestCard(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Image(painterResource(R.drawable.motif_camera), null, Modifier.size(72.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BoothSpace.s)) {
                if (sameDetail != null) {
                    PillButton(stringResource(R.string.v1_play_again_same), onSame, Modifier.fillMaxWidth(), kind = PillKind.Red)
                    if (sameDetail.isNotBlank()) Text(sameDetail, style = BoothTheme.type.footer, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                PillButton(stringResource(R.string.v1_play_again_change), onChange, Modifier.fillMaxWidth(), kind = PillKind.OutlineRed)
                PillButton(stringResource(R.string.v1_play_again_done), onDone, Modifier.fillMaxWidth(), kind = PillKind.Neutral)
            }
        }
        TickingRing(secondsLeft, total)
    }
}

/** Reads the seconds in its own scope: only the ring recomposes each second, not the whole screen. */
@Composable
private fun TickingRing(secondsLeft: () -> Int, total: Int) {
    // The 60 s ring scales with the screen width (phone polish).
    val w = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    CountdownRing(secondsLeft(), total, size = (w * 0.28f).dp.coerceIn(96.dp, 160.dp))
}
