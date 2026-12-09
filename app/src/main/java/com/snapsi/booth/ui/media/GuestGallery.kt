package com.snapsi.booth.ui.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.display.DisplayRules
import com.snapsi.booth.data.db.MediaEntity
import com.snapsi.booth.toDisplayItem
import com.snapsi.booth.ui.capture.AsyncThumb
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.components.rememberGuestCountdown
import com.snapsi.booth.ui.components.resetsOnTouch
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.slideshow.SlideshowView
import com.snapsi.booth.ui.sharing.OfflineQrPanel
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf

private const val GALLERY_IDLE_MS = 90_000L

/** Event media visible to guests: F30 display filter and existing files, newest first. Re-reads every 30 s. */
@Composable
private fun guestMedia(): Pair<com.snapsi.booth.data.repo.Event?, List<MediaEntity>?> {
    val container = appContainer()
    val device by container.settings.state.collectAsState(initial = null)
    val id = device?.activeEventId
    val e by remember(id) { id?.let { container.events.observe(it) } ?: flowOf(null) }.collectAsState(initial = null)
    val raw by remember(id) { id?.let { container.db.media().observeEvent(it) } ?: flowOf(null) }.collectAsState(initial = null)
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val ev = e
    val list = raw
    val visible = if (ev == null || list == null) null else remember(ev.config.display, list, now) { container.displayFilter(ev, list, now) }
    return ev to visible
}

/** Guest gallery (F26, local source): sessions newest first, each shown by its first visible item. */
@Composable
fun GalleryScreen(nav: NavHostController) {
    KioskWindow(keepOn = true, hideBars = true)
    val (e, items) = guestMedia()
    val idle = rememberGuestCountdown(GALLERY_IDLE_MS, paused = false) { nav.resetTo(Routes.WELCOME) }
    val dims = BoothTheme.dims
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().resetsOnTouch(idle)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = dims.gutter, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GuestBackButton { nav.popBackStack() }
            Text(
                stringResource(R.string.gallery_title, e?.name.orEmpty()), style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
        }
        val sessions = items?.let { list -> DisplayRules.sessions(list, e!!.config.display, Long.MAX_VALUE / 2) { it.toDisplayItem() } }
        when {
            sessions == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            sessions.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.gallery_empty), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(24.dp))
            }
            else -> LazyVerticalGrid(
                GridCells.Adaptive(dims.thumb + 60.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(dims.gutter),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(sessions, key = { it.first }) { (sid, list) ->
                    val cover = list.first()
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(0.75f).clip(BoothTheme.shapes.thumb).background(BoothTheme.colors.thumbPlaceholder)
                            .clickable { nav.navigate(Routes.gallerySession(sid)) },
                    ) {
                        AsyncThumb(cover.thumbPath ?: cover.path, Modifier.fillMaxSize(), ContentScale.Crop)
                        if (isAnimated(cover)) Icon(Icons.Default.PlayCircle, null, Modifier.align(Alignment.Center).size(48.dp), tint = BoothTheme.colors.onCamera)
                    }
                }
            }
        }
    }
}

/** One session for a guest (F23 from the gallery): swipe the visible items; QR to download if offline QR is on. */
@Composable
fun GallerySessionScreen(nav: NavHostController, sessionId: String) {
    KioskWindow(keepOn = true, hideBars = true)
    val (e, all) = guestMedia()
    val idle = rememberGuestCountdown(GALLERY_IDLE_MS, paused = false) { nav.resetTo(Routes.WELCOME) }
    val dims = BoothTheme.dims
    val items = all?.filter { it.sessionId == sessionId }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().resetsOnTouch(idle)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = dims.gutter, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GuestBackButton { nav.popBackStack() }
        }
        when {
            items == null || e == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.media_not_found)) }
            else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth > maxHeight
                val pager = rememberPagerState { items.size }
                val showQr = e.config.sharing.offlineQr
                val content: @Composable (Modifier) -> Unit = { m ->
                    Column(m) {
                        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), key = { items[it].id }) { p ->
                            MediaPage(items[p], p == pager.currentPage)
                        }
                        if (items.size > 1) LinearProgressIndicator(progress = { (pager.currentPage + 1f) / items.size }, modifier = Modifier.fillMaxWidth().padding(horizontal = dims.gutter))
                    }
                }
                if (!showQr) content(Modifier.fillMaxSize())
                else if (wide) Row(Modifier.fillMaxSize()) {
                    content(Modifier.weight(1f).fillMaxSize())
                    OfflineQrPanel(e, sessionId, items, Modifier.weight(1f).fillMaxSize().padding(dims.gutter))
                } else Column(Modifier.fillMaxSize()) {
                    content(Modifier.weight(1f).fillMaxWidth())
                    OfflineQrPanel(e, sessionId, items, Modifier.weight(1f).fillMaxWidth().padding(dims.gutter))
                }
            }
        }
    }
}

/**
 * Slideshow mode (F34 local part): full-screen loop of the display-filtered media, refreshed as new sessions
 * finish. Staff start it from the staff menu; exiting needs a long press in the top-right corner and the PIN.
 */
@Composable
fun SlideshowScreen(nav: NavHostController) {
    KioskWindow(keepOn = true, hideBars = true)
    val gate = LocalStaffGate.current
    val (e, items) = guestMedia()
    val list = items?.take(60).orEmpty()
    Box(Modifier.fillMaxSize().background(BoothTheme.colors.camera)) {
        if (list.isEmpty()) {
            Text(
                stringResource(if (items == null) R.string.loading else R.string.slideshow_empty), color = BoothTheme.colors.onCamera,
                style = MaterialTheme.typography.titleLarge, modifier = Modifier.align(Alignment.Center).padding(24.dp), textAlign = TextAlign.Center,
            )
        } else {
            SlideshowView(list, (e?.config?.display?.slideSec ?: 5) * 1000L, Modifier.fillMaxSize())
        }
        Box(
            Modifier.align(Alignment.TopEnd).size(96.dp).pointerInput(Unit) {
                detectTapGestures(onLongPress = { gate.request { nav.popBackStack() } })
            },
        )
    }
}
