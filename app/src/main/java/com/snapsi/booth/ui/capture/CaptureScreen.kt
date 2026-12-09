package com.snapsi.booth.ui.capture

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.snapsi.booth.core.capture.SlotFrame
import com.snapsi.booth.core.capture.SlotInfo
import com.snapsi.booth.ui.theme.BoothTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.findActivity
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.theme.LocalBoothDims
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Photo capture screen (F10). */
@Composable
fun CaptureScreen(nav: NavHostController, vm: CaptureViewModel = viewModel()) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val state by vm.state.collectAsState()
    val shots by vm.shots.collectAsState()
    val camera by vm.camera.collectAsState()
    var confirmCancel by remember { mutableStateOf(false) }
    val dims = LocalBoothDims.current

    KioskWindow(keepOn = true, hideBars = true)

    // Permission check (F10 step 3).
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val activity = context.findActivity()
        val permanent = !granted && activity != null && !activity.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        vm.onPermission(granted, permanent)
    }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.onPermission(true, false)
        else if (!asked) { asked = true; launcher.launch(Manifest.permission.CAMERA) }
    }
    // Interruption (F10 step 9).
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, ev -> if (ev == Lifecycle.Event.ON_STOP) vm.onStopped() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val slots by vm.slots.collectAsState()
    val options by vm.options.collectAsState()
    val colors = BoothTheme.colors
    val flash = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        vm.flashes.collect {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(350))
        }
    }
    val container = com.snapsi.booth.ui.components.appContainer()
    LaunchedEffect(state) {
        when (val s = state) {
            // Round C: review only when staff turned it on; otherwise printing starts straight away (D105).
            is CaptureState.Done -> {
                val e = container.settings.current().activeEventId?.let { container.events.get(it) }
                val route = when {
                    e == null -> Routes.WELCOME
                    e.config.flow.review -> Routes.review(s.sessionId)
                    container.confirmSession(e, s.sessionId) -> Routes.printing(s.sessionId)
                    else -> Routes.sharing(s.sessionId)
                }
                nav.navigate(route) { popUpTo(Routes.WELCOME) }
            }
            CaptureState.Cancelled -> nav.resetTo(Routes.WELCOME)
            else -> Unit
        }
    }
    // Volume keys count as a tap while the preview waits for one (Round C).
    val waiting = state is CaptureState.WaitingForTap
    DisposableEffect(waiting) {
        container.volumeTriggerActive = waiting
        onDispose { container.volumeTriggerActive = false }
    }
    LaunchedEffect(Unit) { container.hardwareTriggers.collect { if (vm.state.value is CaptureState.WaitingForTap) vm.onTap() } }

    // The shot the countdown/capture is for; its slot is framed on the preview (Round A).
    val currentShot = when (val s = state) {
        is CaptureState.WaitingForTap -> s.shot
        is CaptureState.Countdown -> s.shot
        is CaptureState.Capturing -> s.shot
        else -> 0
    }
    val slot = slots[currentShot]
    val framed = options.slotOverlay && slots.isNotEmpty()

    Box(Modifier.fillMaxSize().background(colors.camera)) {
        if (camera != null) {
            val previewView = remember {
                PreviewView(context).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
            }
            // With the frame overlay the whole camera frame is shown (fit), so the frame matches the print exactly.
            previewView.scaleType = if (framed) PreviewView.ScaleType.FIT_CENTER else PreviewView.ScaleType.FILL_CENTER
            AndroidView({ previewView }, Modifier.fillMaxSize())
            LaunchedEffect(camera) { vm.bind(owner, previewView.surfaceProvider) }
            if (framed && slot != null) SlotOverlay(slot)
        }

        when (val s = state) {
            // V1: tap hint, countdown and shot label are part of CameraChrome below.
            is CaptureState.WaitingForTap, is CaptureState.Countdown, is CaptureState.Capturing -> Unit
            is CaptureState.Review -> ReviewOverlay(s.path)
            is CaptureState.Recording -> CenterBox {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.capture_recording), color = colors.onCamera, style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.background(colors.cameraScrim, BoothTheme.shapes.badge).padding(horizontal = 16.dp, vertical = 6.dp))
                    CircularProgressIndicator(progress = { s.progress }, modifier = Modifier.size(dims.countdownRing), color = colors.onCamera,
                        strokeWidth = 10.dp, trackColor = colors.countdownTrack)
                }
            }
            is CaptureState.Gate -> com.snapsi.booth.ui.components.GuestTheme { GateFlow(s.event, onDone = vm::submitGate, onDecline = vm::declineGate) }
            CaptureState.Checking, CaptureState.Preparing -> CenterBox { CircularProgressIndicator(color = colors.onCamera) }
            CaptureState.Processing, is CaptureState.Done -> Box(Modifier.fillMaxSize().background(colors.guest), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircularProgressIndicator(color = colors.onCamera)
                    Text(stringResource(R.string.capture_processing), color = colors.onCamera, style = MaterialTheme.typography.headlineSmall)
                }
            }
            else -> Unit
        }

        // Shot counter + thumbnails captured so far.
        val total = when (val s = state) {
            is CaptureState.WaitingForTap -> s.total
            is CaptureState.Countdown -> s.total
            is CaptureState.Capturing -> s.total
            is CaptureState.Review -> s.total
            is CaptureState.Interrupted -> s.total
            else -> 0
        }
        val chromePhase = when (state) {
            is CaptureState.WaitingForTap -> CameraPhase.TAP
            is CaptureState.Countdown -> CameraPhase.COUNTDOWN
            is CaptureState.Capturing -> CameraPhase.CAPTURING
            else -> CameraPhase.OTHER
        }
        val showChrome = total > 0 && state !is CaptureState.Gate && state != CaptureState.Processing && state !is CaptureState.Done
        if (showChrome) {
            CameraChrome(
                phase = chromePhase,
                shot = currentShot,
                total = total,
                secondsLeft = (state as? CaptureState.Countdown)?.secondsLeft ?: 0,
                thumbs = List(total) { i -> shots.getOrNull(i)?.thumbPath },
                showCancel = true,
                onCancel = { confirmCancel = true },
                onTap = { vm.onTap() },
            )
        } else if (state !is CaptureState.Gate && state != CaptureState.Processing && state !is CaptureState.Done) {
            IconButton(onClick = { confirmCancel = true }, modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp)) {
                Icon(Icons.Default.Close, stringResource(R.string.capture_cancel), tint = colors.onCamera)
            }
        }
        // Screen flash on each shot (Round A).
        if (flash.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = flash.value }.background(colors.flash))
    }

    when (val s = state) {
        is CaptureState.NeedPermission -> MessageDialog(
            title = stringResource(R.string.capture_perm_title),
            body = stringResource(if (s.permanentlyDenied) R.string.capture_perm_denied else R.string.capture_perm_body),
            confirm = stringResource(if (s.permanentlyDenied) R.string.open_app_settings else R.string.capture_perm_grant),
            onConfirm = {
                if (s.permanentlyDenied) {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                } else launcher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = { vm.cancel() },
        )
        is CaptureState.StorageLow -> MessageDialog(
            title = stringResource(R.string.capture_storage_title),
            body = stringResource(R.string.capture_storage_body, Formatter.formatShortFileSize(context, s.freeBytes)),
            confirm = stringResource(R.string.retry), onConfirm = { vm.prepare() }, onDismiss = { vm.cancel() },
        )
        is CaptureState.LayoutError -> MessageDialog(
            title = stringResource(R.string.capture_layout_error), body = s.message,
            confirm = stringResource(R.string.retry), onConfirm = { vm.prepare() }, onDismiss = { vm.cancel() },
        )
        is CaptureState.CameraError -> MessageDialog(
            title = stringResource(R.string.capture_camera_error), body = stringResource(R.string.capture_camera_error_body),
            confirm = stringResource(R.string.retry), onConfirm = { vm.retryCamera() }, onDismiss = { vm.cancel() },
        )
        is CaptureState.CaptureError -> MessageDialog(
            title = stringResource(R.string.capture_shot_error), body = stringResource(R.string.capture_shot_error_body, s.retries),
            confirm = stringResource(R.string.retry), onConfirm = { vm.retryCapture() }, onDismiss = { vm.cancel() },
        )
        is CaptureState.ProcessingError -> MessageDialog(
            title = stringResource(R.string.capture_processing_error), body = s.message,
            confirm = stringResource(R.string.retry), onConfirm = { vm.process() }, onDismiss = { vm.cancel() },
        )
        is CaptureState.Interrupted -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.capture_interrupted_title)) },
            text = { Text(stringResource(R.string.capture_interrupted_body, s.captured, s.total)) },
            confirmButton = { Button(onClick = { vm.resume() }) { Text(stringResource(R.string.capture_resume)) } },
            dismissButton = {
                Row {
                    TextButton(onClick = { vm.cancel() }) { Text(stringResource(R.string.cancel)) }
                    OutlinedButton(onClick = { vm.restart() }) { Text(stringResource(R.string.capture_restart)) }
                }
            },
        )
        else -> Unit
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text(stringResource(R.string.capture_cancel_title)) },
            text = { Text(stringResource(R.string.capture_cancel_body)) },
            confirmButton = { TextButton(onClick = { confirmCancel = false; vm.cancel() }) { Text(stringResource(R.string.capture_cancel)) } },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text(stringResource(R.string.capture_continue)) } },
        )
    }
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

/** Dims everything outside the current slot and draws a frame around it (Round A). */
@Composable
private fun SlotOverlay(slot: SlotInfo) {
    val colors = BoothTheme.colors
    Canvas(Modifier.fillMaxSize()) {
        // Stills are upright 4:3 sensor frames: 3:4 on a portrait screen, 4:3 on a landscape one.
        val (iw, ih) = if (size.height >= size.width) 3 to 4 else 4 to 3
        val r = SlotFrame.slotRect(size.width, size.height, iw, ih, slot)
        val outside = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addRect(Rect(r.left, r.top, r.right, r.bottom))
        }
        drawPath(outside, colors.slotOutside)
        drawRect(colors.slotFrame, Offset(r.left, r.top), Size(r.width, r.height), style = Stroke(width = 4.dp.toPx()))
    }
}

@Composable
private fun ReviewOverlay(path: String) {
    val colors = BoothTheme.colors
    Box(Modifier.fillMaxSize().background(colors.camera), contentAlignment = Alignment.Center) {
        val bmp = rememberBitmap(path, 1600)
        if (bmp != null) Image(bmp, null, Modifier.fillMaxWidth().padding(16.dp).clip(BoothTheme.shapes.preview), contentScale = ContentScale.Fit)
    }
}

@Composable
fun AsyncThumb(path: String?, modifier: Modifier = Modifier.fillMaxSize(), contentScale: ContentScale = ContentScale.Crop, maxPx: Int = 400) {
    val bmp = rememberBitmap(path, maxPx)
    if (bmp != null) Image(bmp, null, modifier, contentScale = contentScale)
}

/** Decodes an image file off the main thread, downsampled to about [maxPx] on the long edge. */
@Composable
fun rememberBitmap(path: String?, maxPx: Int, key: Any? = null): ImageBitmap? {
    val v by produceState<ImageBitmap?>(null, path, maxPx, key) {
        value = if (path == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, b)
                var sample = 1
                while (maxOf(b.outWidth, b.outHeight) / (sample * 2) >= maxPx) sample *= 2
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    return v
}

@Composable
fun MessageDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, dismiss: String? = null) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { Button(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss ?: stringResource(R.string.cancel)) } },
    )
}
