package com.snapsi.booth.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.event.IdleMode
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.capture.AsyncThumb
import com.snapsi.booth.ui.components.GuestFooter
import com.snapsi.booth.ui.components.GuestScaffold
import com.snapsi.booth.ui.components.GuestSubtitle
import com.snapsi.booth.ui.components.GuestTitle
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.LiveCameraBackground
import com.snapsi.booth.ui.components.LoopingVideo
import com.snapsi.booth.ui.components.PillButton
import com.snapsi.booth.ui.components.PillKind
import com.snapsi.booth.ui.components.SnapsiLogo
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.flow.GuestFlow
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.slideshow.SlideshowView
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme

/**
 * V1 idle screen (guest home of the running event). Per event: looping video (default; the snapsi logo screen
 * when there is no video), live camera background, or a slideshow of recent strips. A tap anywhere, a volume key
 * or the motion trigger starts the guest flow. Staff open their quick menu from the hidden corner (AppNav).
 */
@Composable
fun WelcomeScreen(nav: NavHostController) {
    val container = appContainer()
    val device by container.settings.state.collectAsState(initial = null)
    val activeId = device?.activeEventId
    val event by remember(activeId) { activeId?.let { container.events.observe(it) } ?: kotlinx.coroutines.flow.flowOf(null) }
        .collectAsState(initial = null)

    // Phone polish: guest screens are always immersive (staff can still swipe the bars in briefly).
    KioskWindow(keepOn = true, hideBars = true)
    val triggers = event?.config?.triggers
    // Volume keys start a session only when the event allows it; otherwise they change the volume as usual.
    DisposableEffect(triggers?.volumeKeys) {
        container.volumeTriggerActive = triggers?.volumeKeys ?: false
        onDispose { container.volumeTriggerActive = false }
    }
    // Motion trigger (F07): gyroscope while the idle screen is showing.
    MotionTrigger(enabled = triggers?.motion == true, sensitivity = triggers?.motionSensitivity ?: 0.5f, cooldownSec = triggers?.cooldownSec ?: 5) {
        if (event == null) return@MotionTrigger
        com.snapsi.booth.data.files.AppLog.i("Welcome", "Motion trigger → layout choice")
        GuestFlow.start(nav)
    }

    LaunchedEffect(device, activeId) {
        val d = device ?: return@LaunchedEffect
        if (d.activeEventId == null) nav.resetTo(Routes.DASHBOARD)
    }
    LaunchedEffect(event?.id) { event?.let { container.onEventLaunched(it) } }
    // Phone polish: render the layout chooser's previews while the idle screen shows, so step 2 opens instantly.
    val tablet = com.snapsi.booth.ui.theme.BoothTheme.dims.isTablet
    LaunchedEffect(event?.id, event?.config?.layouts?.layoutIds, event?.config?.texts) {
        val e = event ?: return@LaunchedEffect
        runCatching {
            container.layoutPreviews.prewarm(container.layoutsForEvent(e), e, com.snapsi.booth.compose.LayoutPreviews.maxPxFor(tablet))
        }
    }
    // Volume-key trigger (F06) → step 2 of the guest flow.
    LaunchedEffect(event?.id) {
        container.hardwareTriggers.collect {
            val e = event ?: return@collect
            if (!e.config.triggers.volumeKeys) return@collect
            GuestFlow.start(nav)
        }
    }

    val e = event
    if (e == null) {
        Box(Modifier.fillMaxSize().background(BoothTheme.colors.guest))
        return
    }
    val videoPath = e.config.idle.videoFile?.let { java.io.File(container.files.eventFiles(e.id), it) }?.takeIf { it.isFile }?.path
    var videoFailed by remember(videoPath) { mutableStateOf(false) }
    val imagePath = e.config.idle.imageFile?.let { java.io.File(container.files.eventFiles(e.id), it) }?.takeIf { it.isFile }?.path
    val slides by produceState(emptyList<com.snapsi.booth.data.db.MediaEntity>(), e.id, e.config.idle.mode) {
        if (e.config.idle.mode == IdleMode.SLIDESHOW) value = container.slideshowItems(e)
    }
    val w = e.config.welcome
    val background: (@Composable BoxScope.() -> Unit)? = when (e.config.idle.mode) {
        IdleMode.VIDEO -> if (videoPath != null && !videoFailed) {
            { LoopingVideo(videoPath, Modifier.fillMaxSize(), onError = { videoFailed = true }) }
        } else null
        IdleMode.LIVE_CAMERA -> { { LiveCameraBackground(device?.cameraId, fill = true, modifier = Modifier.fillMaxSize()) } }
        IdleMode.SLIDESHOW -> if (slides.isNotEmpty()) {
            { SlideshowView(slides, w.idleSlideshowSec.coerceAtLeast(3) * 1000L, Modifier.fillMaxSize()) }
        } else null
        // 1.1.0: a staff image from the event's files, full screen (fill = crop, fit = whole image).
        IdleMode.IMAGE -> imagePath?.let { p ->
            { com.snapsi.booth.ui.capture.AsyncThumb(p, Modifier.fillMaxSize(), if (e.config.idle.imageFill) ContentScale.Crop else ContentScale.Fit, maxPx = 2400) }
        }
        IdleMode.LOGO -> null
    }
    Box(Modifier.fillMaxSize()) {
        IdleContent(
            title = w.title,
            subtitle = w.subtitle,
            attract = w.attract,
            // Round A backdrop image: used when the chosen mode has nothing to show (1.1.0: "Logo" always shows the logo).
            background = background ?: if (e.config.idle.mode != IdleMode.LOGO && w.backdropEnabled && w.backdropAssetId != null) ({ WelcomeBackdrop(e) }) else null,
            onStart = { GuestFlow.start(nav) },
            extras = { WelcomeExtras(nav, e) },
        )
        IdleMusic(e)
        StaffBanner(Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * Stateless idle screen. Without a [background] it is the snapsi logo screen (mockup 01); with one (video,
 * live camera, slideshow) the media fills the screen with the logo and the hint over a soft scrim.
 */
@Composable
fun IdleContent(
    title: String,
    subtitle: String,
    attract: Boolean,
    background: (@Composable BoxScope.() -> Unit)?,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
    extras: @Composable () -> Unit = {},
) {
    val c = BoothTheme.colors
    val tap = Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClick = onStart)
    if (background == null) {
        Box(modifier.fillMaxSize().then(tap)) {
            GuestScaffold {
                SnapsiLogo(Modifier.widthIn(max = if (BoothTheme.dims.isTablet) 520.dp else 300.dp).fillMaxWidth())
                if (title.isNotBlank()) GuestTitle(title)
                if (subtitle.isNotBlank()) GuestSubtitle(subtitle)
                if (attract) PillButton(stringResource(R.string.v1_idle_touch), onStart, kind = PillKind.OutlineOnRed, arrow = true)
                extras()
            }
        }
        return
    }
    Box(modifier.fillMaxSize().background(c.camera).then(tap)) {
        background()
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, c.guest.copy(alpha = 0.92f)))),
        ) {
            Column(
                Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s).padding(top = BoothSpace.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
            ) {
                SnapsiLogo(Modifier.widthIn(max = 200.dp))
                if (title.isNotBlank()) GuestTitle(title)
                if (subtitle.isNotBlank()) GuestSubtitle(subtitle)
                if (attract) PillButton(stringResource(R.string.v1_idle_touch), onStart, kind = PillKind.OutlineOnRed, arrow = true)
                extras()
                GuestFooter()
            }
        }
    }
}

/** Optional idle background music (Round D3). */
@Composable
private fun IdleMusic(e: Event) {
    val container = appContainer()
    val s = e.config.sound
    val file = if (s.enabled && s.idleMusic) container.eventFiles.file(e.id, s.musicFile) else null
    com.snapsi.booth.sound.LoopingMusic(file, s.musicVolume)
}

fun modeIcon(m: CaptureMode): androidx.compose.ui.graphics.vector.ImageVector = when (m) {
    CaptureMode.PHOTO -> Icons.Default.PhotoCamera
    CaptureMode.GIF -> Icons.Default.GifBox
    CaptureMode.BOOMERANG -> Icons.Default.AllInclusive
    CaptureMode.VIDEO -> Icons.Default.Videocam
}

fun modeLabel(m: CaptureMode): Int = when (m) {
    CaptureMode.PHOTO -> R.string.mode_photo_start
    CaptureMode.GIF -> R.string.mode_gif
    CaptureMode.BOOMERANG -> R.string.mode_boomerang
    CaptureMode.VIDEO -> R.string.mode_video
}

/** Optional idle-screen button: gallery shortcut (F06 option, F26). */
@Composable
private fun WelcomeExtras(nav: NavHostController, e: Event) {
    if (!e.config.welcome.showGalleryButton) return
    PillButton(
        stringResource(R.string.welcome_gallery), { nav.navigate(Routes.GALLERY) }, kind = PillKind.OnRed,
        icon = Icons.Rounded.PhotoLibrary, modifier = Modifier.heightIn(min = BoothTheme.dims.touchTarget),
    )
}

/** Gyroscope listener for the motion trigger (F07). No gyroscope → silently off, logged once. */
@Composable
private fun MotionTrigger(enabled: Boolean, sensitivity: Float, cooldownSec: Int, onTrigger: () -> Unit) {
    val context = LocalContext.current
    val latest = androidx.compose.runtime.rememberUpdatedState(onTrigger)
    DisposableEffect(enabled, sensitivity, cooldownSec) {
        if (!enabled) return@DisposableEffect onDispose { }
        val sm = context.getSystemService(android.content.Context.SENSOR_SERVICE) as? android.hardware.SensorManager
        val gyro = sm?.getDefaultSensor(android.hardware.Sensor.TYPE_GYROSCOPE)
        if (sm == null || gyro == null) {
            com.snapsi.booth.data.files.AppLog.i("Welcome", "No gyroscope: motion trigger disabled")
            return@DisposableEffect onDispose { }
        }
        val detector = com.snapsi.booth.core.trigger.MotionDetector(sensitivity, cooldownMs = cooldownSec * 1000L)
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(ev: android.hardware.SensorEvent) {
                if (detector.onSample(ev.values[0], ev.values[1], ev.values[2], android.os.SystemClock.elapsedRealtime())) {
                    main.post { latest.value() }
                }
            }
            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, gyro, android.hardware.SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }
}

/** Staff-only banner for printer problems and an incomplete event. */
@Composable
fun StaffBanner(modifier: Modifier = Modifier) {
    val container = appContainer()
    val msg by container.staffBanner.collectAsState()
    val text = msg ?: return
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = modifier.fillMaxWidth().safeDrawingPadding()) {
        Text(text.text, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer, textAlign = TextAlign.Center)
    }
}

/** Backdrop image: fill = cover (crop), fit = contain (F06 phase 3b). */
@Composable
fun WelcomeBackdrop(e: Event) {
    val container = appContainer()
    val w = e.config.welcome
    if (!w.backdropEnabled || w.backdropAssetId == null) return
    val path by produceState<String?>(null, w.backdropAssetId) {
        value = container.assets.get(w.backdropAssetId)?.let { container.assets.fileOf(it) }?.takeIf { it.isFile }?.path
    }
    path?.let { AsyncThumb(it, Modifier.fillMaxSize(), if (w.fillScreen) ContentScale.Crop else ContentScale.Fit, maxPx = 2400) }
}
