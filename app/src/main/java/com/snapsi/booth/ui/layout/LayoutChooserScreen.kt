package com.snapsi.booth.ui.layout

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.compose.LayoutPreviews
import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.data.db.LayoutEntity
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.components.BrandBadge
import com.snapsi.booth.ui.components.CheckBadge
import com.snapsi.booth.ui.components.GuestScaffold
import com.snapsi.booth.ui.components.GuestSubtitle
import com.snapsi.booth.ui.components.GuestTitle
import com.snapsi.booth.ui.components.GuestTopBar
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.PillButton
import com.snapsi.booth.ui.components.StepLabel
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.components.rememberGuestCountdown
import com.snapsi.booth.ui.components.resetsOnTouch
import com.snapsi.booth.ui.components.springPress
import com.snapsi.booth.ui.flow.GuestFlow
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme
import com.snapsi.booth.ui.welcome.modeIcon
import com.snapsi.booth.ui.welcome.modeLabel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil

/** One card of the chooser: a print layout (photo mode) or, when staff enabled them, GIF / boomerang. */
private sealed interface ChoiceItem {
    data class Layout(val entity: LayoutEntity) : ChoiceItem
    data class Mode(val mode: CaptureMode) : ChoiceItem
}

/**
 * What one chooser card shows (stateless, so screenshot tests can feed sample data). [preview] is the rendered
 * layout (frame + grey camera slots); while it is still rendering the card shows [shots] placeholder slots.
 */
data class ChoiceCard(
    val title: String,
    val subtitle: String,
    val preview: ImageBitmap? = null,
    val aspect: Float = 0.34f,
    val icon: ImageVector? = null,
    val favourite: Boolean = false,
    val shots: Int = 3,
)

/** Seconds without a touch before the chooser screens go back to idle (Round C). */
const val CHOOSER_IDLE_MS = 60_000L

/**
 * Layout chooser (F09, guest step 2 — "langkah 1 dari 3"). Phone polish redesign: every card shows the rendered
 * layout; tablets get a grid (2–3 per row), phones a swipe carousel; one layout is shown large on its own.
 * Back → idle, Next → package choice.
 */
@Composable
fun LayoutChooserScreen(nav: NavHostController) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    KioskWindow(keepOn = true, hideBars = true)
    val data by produceState<Triple<Event, List<ChoiceItem>, String?>?>(null) {
        val id = container.settings.current().activeEventId
        val e = id?.let { container.events.get(it) }
        if (e == null) { nav.resetTo(Routes.WELCOME); return@produceState }
        val modes = e.config.enabledModes
        val items = buildList {
            if (CaptureMode.PHOTO in modes) container.layoutsForEvent(e).forEach { add(ChoiceItem.Layout(it)) }
            modes.filter { it == CaptureMode.GIF || it == CaptureMode.BOOMERANG }.forEach { add(ChoiceItem.Mode(it)) }
        }
        // "paling favorit": the layout guests of this event chose most (real data; none before the first session).
        val favourite = container.db.sessions().forEvent(e.id).mapNotNull { it.layoutId?.takeIf { l -> l.isNotBlank() } }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        value = Triple(e, items, favourite)
    }
    val toIdle = rememberGuestCountdown(CHOOSER_IDLE_MS) { nav.resetTo(Routes.WELCOME) }
    BackHandler { nav.resetTo(Routes.WELCOME) }
    val d = data
    if (d == null) {
        GuestScaffold { CircularProgressIndicator(color = BoothTheme.colors.onGuest) }
        return
    }
    val (event, items, favourite) = d
    // Rendered previews: whatever is cached shows on the first frame (pre-rendered on the idle screen); the rest
    // render off the main thread and fill in.
    val maxPx = LayoutPreviews.maxPxFor(BoothTheme.dims.isTablet)
    val previews = remember(items) {
        mutableStateMapOf<String, ImageBitmap>().apply {
            items.filterIsInstance<ChoiceItem.Layout>().forEach { l -> container.layoutPreviews.cached(l.entity, maxPx)?.let { put(l.entity.id, it) } }
        }
    }
    LaunchedEffect(items) {
        coroutineScope {
            items.filterIsInstance<ChoiceItem.Layout>().map { l ->
                async { container.layoutPreviews.get(l.entity, event, maxPx)?.let { previews[l.entity.id] = it } }
            }.awaitAll()
        }
    }
    val layoutCount = items.count { it is ChoiceItem.Layout }
    var selected by remember {
        mutableIntStateOf(if (layoutCount > 0) event.config.layouts.selectedIndex.coerceIn(0, layoutCount - 1) else 0)
    }
    val cards = items.map { item ->
        when (item) {
            is ChoiceItem.Layout -> ChoiceCard(
                item.entity.name, stringResource(R.string.layouts_shots, item.entity.shotCount), previews[item.entity.id],
                item.entity.width.toFloat() / item.entity.height.coerceAtLeast(1), favourite = item.entity.id == favourite,
                shots = item.entity.shotCount,
            )
            is ChoiceItem.Mode -> ChoiceCard(stringResource(modeLabel(item.mode)), "", icon = modeIcon(item.mode), aspect = 0.75f)
        }
    }
    LayoutChoiceContent(
        cards = cards,
        selected = selected,
        onSelect = { selected = it },
        onBack = { nav.resetTo(Routes.WELCOME) },
        onNext = {
            when (val chosen = items[selected]) {
                is ChoiceItem.Layout -> scope.launch {
                    container.events.updateConfig(event.id) { it.copy(layouts = it.layouts.copy(selectedIndex = selected)) }
                    GuestFlow.afterLayout(nav, event, chosen.entity.id, CaptureMode.PHOTO)
                }
                is ChoiceItem.Mode -> GuestFlow.afterLayout(nav, event, "", chosen.mode)
            }
        },
        modifier = Modifier.resetsOnTouch(toIdle),
    )
}

/**
 * Stateless layout choice ("pilih layout kamu", "langkah 1 dari 3", cards, "lanjut →" always visible at the
 * bottom). One card → large and centred; tablet → grid; phone → carousel with peeking neighbours and page dots.
 */
@Composable
fun LayoutChoiceContent(
    cards: List<ChoiceCard>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    tablet: Boolean = BoothTheme.dims.isTablet,
) {
    GuestScaffold(modifier, top = { GuestTopBar(onBack) }, contentAlignment = Arrangement.spacedBy(BoothSpace.s, Alignment.CenterVertically)) {
        GuestTitle(stringResource(R.string.v1_layout_title))
        StepLabel(1)
        if (cards.isEmpty()) {
            GuestSubtitle(stringResource(R.string.welcome_no_modes))
            return@GuestScaffold
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                cards.size == 1 -> LayoutCardView(
                    cards[0], selected = true, onClick = { onSelect(0) },
                    modifier = Modifier.fillMaxHeight().widthIn(max = 560.dp).padding(vertical = BoothSpace.xs),
                    scaleSelected = false,
                )
                tablet -> TabletGrid(cards, selected, onSelect)
                else -> PhoneCarousel(cards, selected, onSelect)
            }
        }
        PillButton(stringResource(R.string.v1_next), onNext, Modifier.fillMaxWidth().widthIn(max = 480.dp), arrow = true)
    }
}

/** Tablet: 2–3 large cards per row (2 rows per page at most), page dots when there are more. */
@Composable
private fun TabletGrid(cards: List<ChoiceCard>, selected: Int, onSelect: (Int) -> Unit) {
    val cols = when (cards.size) { 2, 4 -> 2; else -> 3 }
    val perPage = cols * 2
    val pages = ceil(cards.size / perPage.toFloat()).toInt()
    val pager = rememberPagerState(initialPage = (selected / perPage).coerceIn(0, pages - 1)) { pages }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), pageSpacing = BoothSpace.m, beyondViewportPageCount = 1) { page ->
            val onPage = cards.indices.drop(page * perPage).take(perPage)
            val rows = onPage.chunked(cols)
            Column(
                Modifier.fillMaxSize().padding(vertical = BoothSpace.xs),
                verticalArrangement = Arrangement.spacedBy(BoothSpace.m, Alignment.CenterVertically),
            ) {
                rows.forEach { row ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BoothSpace.m, Alignment.CenterHorizontally)) {
                        row.forEach { i ->
                            LayoutCardView(cards[i], i == selected, { onSelect(i) }, Modifier.weight(1f).fillMaxHeight())
                        }
                        repeat(cols - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (pages > 1) PageDots(pager, Modifier.padding(top = BoothSpace.xs))
    }
}

/** Phone: one large centred card, neighbours peeking at the edges; swipe or tap selects. */
@Composable
private fun PhoneCarousel(cards: List<ChoiceCard>, selected: Int, onSelect: (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = selected.coerceIn(0, cards.size - 1)) { cards.size }
    val select by rememberUpdatedState(onSelect)
    // Swiping selects the card that settles in the middle.
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { select(it) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Page width = the narrowest card's real width (tall strips are narrow), so every card fills its page and
        // the neighbours really peek in at both edges (wider cards fit that width).
        val minAspect = cards.minOf { it.aspect.coerceIn(0.2f, 3f) }
        val pageWidth = ((maxHeight - 110.dp) * minAspect + 28.dp).coerceIn(maxWidth * 0.42f, maxWidth * 0.62f)
        val side = (maxWidth - pageWidth) / 2
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalPager(
                pager, Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = side), pageSpacing = BoothSpace.s, beyondViewportPageCount = 1,
            ) { page ->
                LayoutCardView(
                    cards[page], selected = page == selected,
                    onClick = { select(page); scope.launch { pager.animateScrollToPage(page) } },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        // Neighbours shrink with their distance from the centre (read in the layer: no recomposition while
                        // swiping). No alpha: a translucent layer would need an offscreen buffer for every page.
                        val off = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                        val s = lerp(1f, 0.86f, off)
                        scaleX = s; scaleY = s
                    },
                    scaleSelected = false,
                )
            }
            if (cards.size > 1) PageDots(pager, Modifier.padding(top = BoothSpace.xs))
        }
    }
}

/** Page dots under a pager (white = current). Only this row recomposes when the page changes. */
@Composable
private fun PageDots(pager: PagerState, modifier: Modifier = Modifier) {
    val c = BoothTheme.colors
    val current = pager.currentPage
    val label = stringResource(R.string.p_layout_n_of, current + 1, pager.pageCount)
    Row(modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
        repeat(pager.pageCount) { i ->
            Box(Modifier.size(if (i == current) 12.dp else 8.dp).align(Alignment.CenterVertically).clip(BoothTheme.shapes.round)
                .background(if (i == current) c.onGuest else c.onGuestMuted.copy(alpha = 0.45f)))
        }
    }
}

/**
 * One layout card: the rendered preview in a white card (true aspect ratio), white outline + check badge when
 * selected (+ spring scale-up), "paling favorit" badge, name and "3 foto" underneath on the red background.
 */
@Composable
private fun LayoutCardView(
    card: ChoiceCard,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    scaleSelected: Boolean = true,
) {
    val c = BoothTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val scale = animateFloatAsState(
        if (selected && scaleSelected) 1.04f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow), label = "select",
    )
    val previewLabel = stringResource(R.string.p_layout_preview, card.title)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 16.dp, start = 12.dp, end = 12.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
            val ring: Dp = 4.dp
            val gap: Dp = 4.dp
            // Card + ring keep the layout's aspect ratio (fit inside the available box, height first); the badges are
            // anchored to the card itself, so they stay on its corner whatever its shape.
            Box(
                Modifier.aspectRatio(card.aspect.coerceIn(0.2f, 3f), matchHeightConstraintsFirst = true)
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .springPress(interaction, 0.97f)
                        .border(ring, if (selected) c.onGuest else c.onGuest.copy(alpha = 0f), BoothTheme.shapes.card)
                        .padding(ring + gap)
                        .clip(BoothTheme.shapes.cardSmall)
                        .background(c.guestCard)
                        .clickable(interaction, LocalIndication.current, role = Role.RadioButton, onClick = onClick)
                        .semantics { contentDescription = previewLabel }
                        .padding(BoothSpace.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        card.icon != null -> Icon(card.icon, null, Modifier.fillMaxSize(0.45f), tint = c.onGuestCard)
                        card.preview != null -> Image(card.preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        else -> StripPlaceholder(Modifier.fillMaxSize(), card.shots)
                    }
                }
                if (card.favourite) {
                    BrandBadge(
                        stringResource(R.string.v1_favourite),
                        Modifier.align(Alignment.TopCenter).graphicsLayer { translationY = -14.dp.toPx() }, inverted = true,
                    )
                }
                if (selected) CheckBadge(Modifier.align(Alignment.TopEnd).graphicsLayer { translationX = 10.dp.toPx(); translationY = -10.dp.toPx() }, inverted = true)
            }
        }
        Text(card.title, style = BoothTheme.type.guestLabel, color = c.onGuest, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (card.subtitle.isNotBlank()) Text(card.subtitle, style = BoothTheme.type.footer, color = c.onGuestMuted, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** Stand-in while a preview renders: [shots] light grey photo slots with a camera icon (never an empty card). */
@Composable
fun StripPlaceholder(modifier: Modifier = Modifier, shots: Int = 3) {
    val c = BoothTheme.colors
    Column(modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(shots.coerceIn(1, 6)) {
            Box(Modifier.weight(1f).fillMaxWidth().background(c.slotPlaceholder, BoothTheme.shapes.thumb), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CameraAlt, null, Modifier.fillMaxSize(0.3f).widthIn(max = 48.dp), tint = c.slotPlaceholderIcon)
            }
        }
        Box(Modifier.height(BoothSpace.s))
    }
}
