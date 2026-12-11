package com.snapsi.booth.ui.media

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.data.db.MediaEntity
import com.snapsi.booth.data.db.MediaKind
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.printing.PrintQueue
import com.snapsi.booth.ui.capture.AsyncThumb
import com.snapsi.booth.ui.components.AnimatedMedia
import com.snapsi.booth.ui.components.Exporter
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.io.File

/** Staff type filter for the event media list (F25 open question "filters by type": answered here). */
enum class MediaFilter(val label: Int, val kinds: Set<String>?) {
    ALL(R.string.media_filter_all, null),
    PRINTS(R.string.media_filter_prints, setOf(MediaKind.COMPOSITE)),
    PHOTOS(R.string.media_filter_photos, setOf(MediaKind.ORIGINAL, MediaKind.SINGLE)),
    ANIMATIONS(R.string.media_filter_animations, setOf(MediaKind.GIF, MediaKind.BOOMERANG_GIF, MediaKind.ANIMATION, MediaKind.BOOMERANG)),
}

fun isAnimated(m: MediaEntity) = m.path.endsWith(".mp4", true) || m.path.endsWith(".gif", true)

fun kindLabel(kind: String): Int = when (kind) {
    MediaKind.COMPOSITE -> R.string.media_kind_print
    MediaKind.ORIGINAL -> R.string.media_kind_original
    MediaKind.SINGLE -> R.string.media_kind_single
    MediaKind.GIF -> R.string.media_kind_gif
    MediaKind.BOOMERANG_GIF -> R.string.media_kind_boomerang_gif
    MediaKind.ANIMATION, MediaKind.BOOMERANG -> R.string.media_kind_mp4
    else -> R.string.media_kind_video
}

@Composable
private fun activeEvent(): Event? {
    val container = appContainer()
    val device by container.settings.state.collectAsState(initial = null)
    val id = device?.activeEventId
    val e by remember(id) { id?.let { container.events.observe(it) } ?: flowOf(null) }.collectAsState(initial = null)
    return e
}

/**
 * Staff media browser. [sessionId] blank → event media list (F25): every item, newest first, type filter.
 * Otherwise session review (F23): the session's items, select all / some, share, delete the session.
 * Long-press starts selection; tap opens the preview (F24).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffMediaScreen(nav: NavHostController, sessionId: String) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val e = activeEvent()
    val session = sessionId.ifBlank { null }
    val flow = remember(e?.id, session) {
        when {
            session != null -> container.db.media().observeSession(session)
            e != null -> container.db.media().observeEvent(e.id)
            else -> flowOf(null)
        }
    }
    val all by flow.collectAsState(initial = null)
    var filter by remember { mutableStateOf(MediaFilter.ALL) }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val items = all?.filter { filter.kinds == null || it.kind in filter.kinds!! }
    val shareTitle = stringResource(R.string.media_share)

    Scaffold(topBar = {
        TopAppBar(
            title = {
                Text(
                    when {
                        selected.isNotEmpty() -> stringResource(R.string.media_selected, selected.size)
                        session != null -> stringResource(R.string.media_session_title)
                        else -> stringResource(R.string.media_event_title, e?.name.orEmpty())
                    },
                )
            },
            navigationIcon = { IconButton(onClick = { if (selected.isNotEmpty()) selected = emptySet() else nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            actions = {
                IconButton(onClick = { selected = if (selected.size == items.orEmpty().size) emptySet() else items.orEmpty().map { it.id }.toSet() }, enabled = !items.isNullOrEmpty()) {
                    Icon(Icons.Default.SelectAll, stringResource(R.string.media_select_all))
                }
                if (selected.isNotEmpty()) IconButton(onClick = {
                    val files = items.orEmpty().filter { it.id in selected }.map { File(it.path) }.filter { it.isFile }
                    runCatching { Exporter.shareMany(context, files, shareTitle) }
                }) { Icon(Icons.Default.Share, stringResource(R.string.media_share)) }
                if (session != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, stringResource(R.string.media_delete_session)) }
            },
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (session == null) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaFilter.entries.forEach { f -> FilterChip(filter == f, { filter = f; selected = emptySet() }, label = { Text(stringResource(f.label)) }) }
                }
            }
            when {
                items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(if (all.isNullOrEmpty()) R.string.media_empty else R.string.media_empty_filter),
                        textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp),
                    )
                }
                else -> MediaGrid(
                    items, selected,
                    onOpen = { m ->
                        if (selected.isNotEmpty()) selected = selected.toggle(m.id)
                        else nav.navigate(Routes.mediaPreview(m.id, session.orEmpty(), filter.name))
                    },
                    onLongPress = { m -> selected = selected.toggle(m.id) },
                    onSession = if (session == null) { m -> nav.navigate(Routes.media(m.sessionId)) } else null,
                )
            }
        }
    }
    if (confirmDelete && session != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.media_delete_session)) },
            text = { Text(stringResource(R.string.media_delete_session_body)) },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    scope.launch { container.sessions.discard(session); nav.popBackStack() }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun Set<Long>.toggle(id: Long) = if (id in this) this - id else this + id

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGrid(
    items: List<MediaEntity>,
    selected: Set<Long>,
    onOpen: (MediaEntity) -> Unit,
    onLongPress: ((MediaEntity) -> Unit)?,
    onSession: ((MediaEntity) -> Unit)? = null,
) {
    val dims = BoothTheme.dims
    LazyVerticalGrid(GridCells.Adaptive(dims.thumb + 40.dp), Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.id }) { m ->
            val sel = m.id in selected
            Column {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(0.75f).clip(BoothTheme.shapes.thumb).background(BoothTheme.colors.thumbPlaceholder)
                        .then(if (sel) Modifier.border(4.dp, MaterialTheme.colorScheme.primary, BoothTheme.shapes.thumb) else Modifier)
                        .combinedClickable(onClick = { onOpen(m) }, onLongClick = onLongPress?.let { { it(m) } }),
                ) {
                    AsyncThumb(m.thumbPath ?: m.path, Modifier.fillMaxSize(), ContentScale.Crop)
                    if (isAnimated(m)) Icon(Icons.Default.PlayCircle, null, Modifier.align(Alignment.Center), tint = BoothTheme.colors.onCamera)
                    if (sel) Icon(Icons.Default.CheckCircle, null, Modifier.align(Alignment.TopEnd).padding(4.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Text(stringResource(kindLabel(m.kind)), style = MaterialTheme.typography.labelMedium)
                if (onSession != null) Text(
                    stringResource(R.string.media_open_session), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onSession(m) }.padding(vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * Full-screen staff preview (F24): swipe through the session's (or the filtered event's) items, play animations,
 * share the current item, print a composite (staff print, guest limits bypassed but event limits kept).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPreviewScreen(nav: NavHostController, mediaId: Long, sessionId: String, filterName: String) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val e = activeEvent()
    val session = sessionId.ifBlank { null }
    val filter = MediaFilter.entries.firstOrNull { it.name == filterName } ?: MediaFilter.ALL
    val flow = remember(e?.id, session) {
        when {
            session != null -> container.db.media().observeSession(session)
            e != null -> container.db.media().observeEvent(e.id)
            else -> flowOf(null)
        }
    }
    val all by flow.collectAsState(initial = null)
    val items = all?.filter { filter.kinds == null || it.kind in filter.kinds }
    var message by remember { mutableStateOf<Int?>(null) }
    val shareTitle = stringResource(R.string.media_share)
    if (items == null || e == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.media_not_found)) }
        return
    }
    val start = items.indexOfFirst { it.id == mediaId }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { items.size }
    val current = items.getOrNull(pager.currentPage)
    Scaffold(
        containerColor = BoothTheme.colors.camera,
        topBar = {
            TopAppBar(
                title = { Text(current?.let { stringResource(kindLabel(it.kind)) + " · " + (pager.currentPage + 1) + "/" + items.size }.orEmpty()) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    if (current?.kind == MediaKind.COMPOSITE) IconButton(onClick = {
                        scope.launch {
                            val r = container.printQueue.enqueue(e, current.sessionId, current.id, 1, null, "staff", bypassGuestLimit = true)
                            message = when (r) {
                                is PrintQueue.EnqueueResult.Queued -> R.string.media_print_queued
                                is PrintQueue.EnqueueResult.Limit ->
                                    if (r.verdict == com.snapsi.booth.core.print.PrintLimits.Verdict.STAFF_LIMIT) R.string.p11_staff_limit_plain else R.string.media_print_limit
                                PrintQueue.EnqueueResult.NotSetUp -> R.string.media_print_not_set_up
                            }
                        }
                    }) { Icon(Icons.Default.Print, stringResource(R.string.media_print)) }
                    IconButton(onClick = {
                        current?.let { m -> runCatching { Exporter.share(context, File(m.path), Exporter.mimeOf(File(m.path)), shareTitle) } }
                    }) { Icon(Icons.Default.Share, stringResource(R.string.media_share)) }
                },
            )
        },
    ) { pad ->
        HorizontalPager(pager, Modifier.padding(pad).fillMaxSize().safeDrawingPadding(), key = { items[it].id }) { page ->
            MediaPage(items[page], page == pager.currentPage)
        }
    }
    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(stringResource(m)) }, confirmButton = { TextButton(onClick = { message = null }) { Text(stringResource(R.string.ok)) } })
    }
}

/** One full-size item: animations play only while on screen; missing files show a placeholder (F24). */
@Composable
fun MediaPage(m: MediaEntity, visible: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier.padding(8.dp), contentAlignment = Alignment.Center) {
        when {
            !File(m.path).isFile -> Text(stringResource(R.string.media_not_found), color = BoothTheme.colors.onCamera)
            isAnimated(m) && visible -> AnimatedMedia(m.path, m.thumbPath, Modifier.fillMaxSize())
            isAnimated(m) -> AsyncThumb(m.thumbPath, Modifier.fillMaxSize(), ContentScale.Fit, maxPx = 1200)
            else -> AsyncThumb(m.path, Modifier.fillMaxSize(), ContentScale.Fit, maxPx = 1800)
        }
    }
}

/** Small header button used by guest screens. */
@Composable
fun GuestBackButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = BoothTheme.dims.touchTarget)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, null); Text(stringResource(R.string.back))
    }
}
