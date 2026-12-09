package com.snapsi.booth.ui.review

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.filter.PhotoFilter
import com.snapsi.booth.core.print.PrintPhaseRules
import com.snapsi.booth.data.db.MediaEntity
import com.snapsi.booth.data.db.MediaKind
import com.snapsi.booth.data.db.SessionEntity
import com.snapsi.booth.data.db.ShareStatus
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.capture.rememberBitmap
import com.snapsi.booth.ui.components.AnimatedMedia
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.components.rememberGuestCountdown
import com.snapsi.booth.ui.components.resetsOnTouch
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.sharing.PrintButton
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.launch

internal data class SessionData(val event: Event, val session: SessionEntity, val media: List<MediaEntity>) {
    val composite: MediaEntity? get() = media.firstOrNull { it.kind == MediaKind.COMPOSITE }
    /** GIF/boomerang preview: the animated GIF if there is one. */
    val animation: MediaEntity? get() = media.firstOrNull { it.kind == MediaKind.GIF || it.kind == MediaKind.BOOMERANG_GIF }
        ?: media.firstOrNull { it.kind == MediaKind.ANIMATION || it.kind == MediaKind.BOOMERANG }
    val isPhoto: Boolean get() = session.mode.equals(CaptureMode.PHOTO.name, true) || session.mode == "photo"
}

@Composable
internal fun rememberSessionData(sessionId: String, version: Int, onMissing: () -> Unit): SessionData? {
    val container = appContainer()
    val d by produceState<SessionData?>(null, sessionId, version) {
        val s = container.sessions.get(sessionId)
        val e = s?.let { container.events.get(it.eventId) }
        if (s == null || e == null) { onMissing(); return@produceState }
        value = SessionData(e, s, container.sessions.media(sessionId))
    }
    return d
}

/**
 * Review screen (Round A): the finished strip (or animation), optional guest filter choice, Print, Retake
 * (limited per paid session) and Continue. Leaving publishes to the gallery and runs automatic printing.
 */
@Composable
fun ReviewScreen(nav: NavHostController, sessionId: String) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val dims = BoothTheme.dims
    KioskWindow(keepOn = true, hideBars = true)
    var version by remember { mutableIntStateOf(0) }
    val d = rememberSessionData(sessionId, version) { nav.resetTo(Routes.WELCOME) }
    val openedAt = remember { System.currentTimeMillis() }
    var leaving by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var confirmRetake by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<PhotoFilter?>(null) }
    val records by remember(sessionId) { container.records.observeSessionPrints(sessionId) }.collectAsState(initial = emptyList())

    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val cfg = d.event.config
    val currentFilter = filter ?: cfg.capture.filter

    fun leave(route: String?) {
        if (leaving) return
        leaving = true
        scope.launch {
            val queued = container.confirmSession(d.event, sessionId)
            when {
                queued -> nav.navigate(Routes.printing(sessionId)) { popUpTo(Routes.WELCOME) }
                route == null -> nav.resetTo(Routes.WELCOME)
                else -> nav.navigate(route) { popUpTo(Routes.WELCOME) }
            }
        }
    }

    // A print queued from here (Print button, or a paid extra copy after the payment screen) → printing screen.
    val newest = records.firstOrNull()
    LaunchedEffect(newest?.id, newest?.status) {
        val r = newest ?: return@LaunchedEffect
        if (r.createdAt >= openedAt && (r.status == ShareStatus.PENDING || r.status == ShareStatus.IN_PROGRESS)) leave(Routes.printing(sessionId))
    }

    val countdown = rememberGuestCountdown(cfg.sharing.timeoutSec * 2000L, paused = busy || confirmRetake || leaving) { leave(null) }
    val retakesLeft = PrintPhaseRules.retakesLeft(cfg.sharing.retakeEnabled, d.session.retakeCount, cfg.sharing.retakesPerSession)
    val canPrint = d.isPhoto && cfg.print.enabled && d.composite != null

    val packagePrints = d.session.packagePrints
    val goOn = { leave(Routes.sharing(sessionId)) }
    ReviewContent(
        progress = { 1f - countdown.progress },
        busy = busy,
        preview = { if (d.isPhoto) MediaPreview(d.composite, version) else AnimatedMedia(d.animation?.path, d.animation?.thumbPath, Modifier.fillMaxSize()) },
        filters = if (d.isPhoto && cfg.capture.guestFilterChoice && d.composite != null) PhotoFilter.entries else emptyList(),
        currentFilter = currentFilter,
        onFilter = { f ->
            if (f != currentFilter) {
                filter = f
                busy = true
                scope.launch {
                    runCatching { container.applyFilter(d.event, sessionId, f) }
                    busy = false
                    version++
                }
            }
        },
        printLabel = when {
            canPrint && packagePrints > 0 -> androidx.compose.ui.res.pluralStringResource(R.plurals.review_print_package, packagePrints, packagePrints)
            canPrint && cfg.print.automatic -> stringResource(R.string.review_print_continue)
            else -> null
        },
        onPrint = goOn,
        manualPrint = if (canPrint && packagePrints <= 0 && !cfg.print.automatic) ({
            PrintButton(
                event = d.event, sessionId = sessionId, compositeId = d.composite?.id,
                onBusy = {}, onInteract = countdown::reset,
                onBuyExtra = { nav.navigate(Routes.payment("extraPrint", sessionId)) },
            )
        }) else null,
        retakeLabel = if (retakesLeft > 0) cfg.sharing.retakeLabel.ifBlank { stringResource(R.string.share_retake) } else null,
        onRetake = { confirmRetake = true },
        continueLabel = if (!(canPrint && packagePrints > 0)) stringResource(if (canPrint && !cfg.print.automatic) R.string.review_skip_print else R.string.review_continue) else null,
        onContinue = goOn,
        modifier = Modifier.resetsOnTouch(countdown),
    )

    if (confirmRetake) {
        AlertDialog(
            onDismissRequest = { confirmRetake = false },
            title = { Text(stringResource(R.string.share_retake_title)) },
            text = { Text(stringResource(R.string.review_retake_body, retakesLeft)) },
            confirmButton = {
                Button(onClick = {
                    confirmRetake = false
                    leaving = true
                    scope.launch {
                        container.sessions.discard(sessionId)
                        val s = d.session
                        val target = if (d.isPhoto) Routes.capture(s.layoutId.orEmpty(), s.paymentId.orEmpty(), mode = "photo", retake = s.retakeCount + 1, packageId = s.packageId.orEmpty())
                        else Routes.capture("", s.paymentId.orEmpty(), mode = s.mode, retake = s.retakeCount + 1)
                        nav.navigate(target) { popUpTo(Routes.WELCOME) }
                    }
                }) { Text(stringResource(R.string.share_retake)) }
            },
            dismissButton = { TextButton(onClick = { confirmRetake = false; countdown.reset() }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

fun filterLabel(f: PhotoFilter): Int = when (f) {
    PhotoFilter.NONE -> R.string.filter_none
    PhotoFilter.BW -> R.string.filter_bw
    PhotoFilter.SEPIA -> R.string.filter_sepia
    PhotoFilter.HIGH_CONTRAST -> R.string.filter_high_contrast
    PhotoFilter.FADED -> R.string.filter_faded
}

/** Still preview of a media file; [version] forces a reload after a re-render. */
@Composable
internal fun MediaPreview(media: MediaEntity?, version: Int = 0, modifier: Modifier = Modifier.fillMaxSize()) {
    val bmp = rememberBitmap(media?.path, 1800, version)
    Box(modifier, contentAlignment = Alignment.Center) {
        if (bmp != null) {
            Image(bmp, null, Modifier.fillMaxSize().clip(BoothTheme.shapes.preview), contentScale = ContentScale.Fit)
        } else if (media == null || !java.io.File(media.path).isFile) {
            Icon(Icons.Default.BrokenImage, stringResource(R.string.share_image_missing), Modifier.fillMaxSize(0.3f))
        } else {
            CircularProgressIndicator()
        }
    }
}

/** Stateless review / filter / retake step (V1 look via GuestTheme: red, white pill buttons). */
@Composable
fun ReviewContent(
    progress: () -> Float,
    busy: Boolean,
    preview: @Composable () -> Unit,
    filters: List<PhotoFilter>,
    currentFilter: PhotoFilter?,
    onFilter: (PhotoFilter) -> Unit,
    printLabel: String?,
    onPrint: () -> Unit,
    manualPrint: (@Composable () -> Unit)?,
    retakeLabel: String?,
    onRetake: () -> Unit,
    continueLabel: String?,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dims = BoothTheme.dims
    com.snapsi.booth.ui.components.GuestScaffold(modifier, contentAlignment = Arrangement.spacedBy(com.snapsi.booth.ui.theme.BoothSpace.s)) {
        LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth(), color = BoothTheme.colors.onGuest, trackColor = BoothTheme.colors.guestGlass)
        com.snapsi.booth.ui.components.GuestTitle(stringResource(R.string.v1_review_title))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            preview()
            if (busy) CircularProgressIndicator(color = BoothTheme.colors.onGuest)
        }
        if (filters.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                filters.forEach { f ->
                    FilterChip(selected = f == currentFilter, enabled = !busy, onClick = { onFilter(f) }, label = { Text(stringResource(filterLabel(f))) })
                }
            }
        }
        Column(Modifier.widthIn(max = dims.contentMaxWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (printLabel != null) com.snapsi.booth.ui.components.PillButton(printLabel, onPrint, Modifier.fillMaxWidth(), icon = Icons.Default.Print, enabled = !busy)
            manualPrint?.invoke()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (retakeLabel != null) com.snapsi.booth.ui.components.PillButton(
                    retakeLabel, onRetake, Modifier.weight(1f), kind = com.snapsi.booth.ui.components.PillKind.OutlineOnRed, icon = Icons.Default.Refresh, enabled = !busy,
                )
                if (continueLabel != null) com.snapsi.booth.ui.components.PillButton(continueLabel, onContinue, Modifier.weight(1f), arrow = true, enabled = !busy)
            }
        }
    }
}
