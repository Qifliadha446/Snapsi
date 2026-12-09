package com.snapsi.booth.ui.capture

import android.app.Application
import android.graphics.Bitmap
import androidx.camera.core.Preview
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.snapsi.booth.SnapsiApp
import com.snapsi.booth.camera.CameraCatalog
import com.snapsi.booth.camera.CameraOption
import com.snapsi.booth.camera.CaptureEngine
import com.snapsi.booth.camera.ShotFile
import com.snapsi.booth.core.anim.AnimationPlan
import com.snapsi.booth.core.capture.Countdown
import com.snapsi.booth.core.capture.ShotPlan
import com.snapsi.booth.core.capture.SlotFrame
import com.snapsi.booth.core.capture.SlotInfo
import com.snapsi.booth.core.event.CaptureConfig
import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.survey.SurveyRules
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.repo.Event
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed interface CaptureState {
    data object Checking : CaptureState
    data class NeedPermission(val permanentlyDenied: Boolean) : CaptureState
    data object Preparing : CaptureState
    data class LayoutError(val message: String) : CaptureState
    data class StorageLow(val freeBytes: Long) : CaptureState
    data class CameraError(val message: String) : CaptureState
    /** Round C "tap for each shot": the preview waits until the guest taps (or presses a volume key). */
    data class WaitingForTap(val shot: Int, val total: Int) : CaptureState
    data class Countdown(val shot: Int, val total: Int, val secondsLeft: Int, val progress: Float) : CaptureState
    data class Capturing(val shot: Int, val total: Int) : CaptureState
    /** Boomerang recording in progress (Round A). */
    data class Recording(val progress: Float) : CaptureState
    data class Review(val shot: Int, val total: Int, val path: String) : CaptureState
    data class CaptureError(val shot: Int, val total: Int, val retries: Int) : CaptureState
    data class Interrupted(val captured: Int, val total: Int) : CaptureState
    /** Consent / survey gate after the last shot, before processing (F10 step 10, F12). */
    data class Gate(val event: Event) : CaptureState
    data object Processing : CaptureState
    data class ProcessingError(val message: String) : CaptureState
    data class Done(val sessionId: String) : CaptureState
    data object Cancelled : CaptureState
}

/**
 * Drives the capture flow of F10: photo mode (layout shots), GIF mode (a few stills a second apart) and
 * boomerang (a short burst of frames). GIF/boomerang skip the layout and use ImageAnalysis frames.
 */
class CaptureViewModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val container = (app as SnapsiApp).container
    private val engine = CaptureEngine(app)

    private val _state = MutableStateFlow<CaptureState>(CaptureState.Checking)
    val state: StateFlow<CaptureState> = _state
    private val _shots = MutableStateFlow<List<ShotFile>>(emptyList())
    val shots: StateFlow<List<ShotFile>> = _shots
    private val _slots = MutableStateFlow<Map<Int, SlotInfo>>(emptyMap())
    /** Photo slot per shot number, for the frame overlay (Round A). */
    val slots: StateFlow<Map<Int, SlotInfo>> = _slots
    private val _flashes = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    /** One event per shot taken: the screen flashes (Round A). */
    val flashes: SharedFlow<Unit> = _flashes
    private val _options = MutableStateFlow(CaptureConfig())
    val options: StateFlow<CaptureConfig> = _options
    private val _camera = MutableStateFlow<CameraOption?>(null)
    /** Non-null once the camera may be bound; the screen binds it with its lifecycle and preview. */
    val camera: StateFlow<CameraOption?> = _camera

    private var event: Event? = null
    private var plan = ShotPlan(5000, 5000, 2000)
    private var total = 1
    private var loop: Job? = null
    private var restoredFromSavedState = false

    private val layoutArg: String? get() = saved.get<String>("layoutId")?.ifBlank { null }
    private val paymentArg: String? get() = saved.get<String>("paymentId")?.ifBlank { null }
    private val retakeArg: Int get() = saved.get<String>("retake")?.toIntOrNull() ?: 0
    private val packageArg: String? get() = saved.get<String>("packageId")?.ifBlank { null }
    private var tapSignal: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    val mode: CaptureMode get() = saved.get<String>("mode")?.let { m -> CaptureMode.entries.firstOrNull { it.name.equals(m, true) } } ?: CaptureMode.PHOTO
    private val framesMode: Boolean get() = mode == CaptureMode.GIF || mode == CaptureMode.BOOMERANG
    var sessionId: String?
        get() = saved.get<String>("session")?.ifBlank { null }
        private set(v) { saved["session"] = v }

    fun onPermission(granted: Boolean, permanentlyDenied: Boolean) {
        if (!granted) {
            _state.value = CaptureState.NeedPermission(permanentlyDenied)
            return
        }
        if (_state.value is CaptureState.Checking || _state.value is CaptureState.NeedPermission) prepare()
    }

    fun prepare() {
        _state.value = CaptureState.Preparing
        viewModelScope.launch {
            val device = container.settings.current()
            val e = device.activeEventId?.let { container.events.get(it) }
            if (e == null) { _state.value = CaptureState.Cancelled; return@launch }
            event = e
            plan = ShotPlan.from(e.config.capture)
            _options.value = e.config.capture
            var layoutId: String? = null
            when (mode) {
                CaptureMode.PHOTO, CaptureMode.VIDEO -> {
                    // Load the layout (F09); fall back to the built-in default.
                    val layout = runCatching { container.resolveLayout(e, layoutArg) }.getOrElse {
                        AppLog.w("Capture", "Layout load failed", it)
                        _state.value = CaptureState.LayoutError(it.message ?: "")
                        return@launch
                    }
                    layoutId = layout.id
                    total = layout.shotCount.coerceAtLeast(1)
                    _slots.value = SlotFrame.slots(layout.doc)
                }
                CaptureMode.GIF -> { total = AnimationPlan.GIF_FRAMES; _slots.value = emptyMap() }
                CaptureMode.BOOMERANG -> { total = 1; _slots.value = emptyMap() }
            }
            // Storage check right after the layout loads (F10 step 5).
            val free = container.files.freeBytes()
            if (free < AppFiles.CAPTURE_MIN_FREE) {
                _state.value = CaptureState.StorageLow(free)
                return@launch
            }
            // Session: restore after process death, else create.
            val existing = sessionId?.let { container.sessions.get(it) }
            if (existing != null) {
                _shots.value = container.sessions.shotsOf(existing)
                restoredFromSavedState = _shots.value.isNotEmpty()
            } else {
                container.files.sessionTemp().listFiles()?.forEach { it.deleteRecursively() }
                // Round C: the package decides the number of prints; animations have none.
                val pkg = if (mode == CaptureMode.PHOTO) e.config.flow.packageOrDefault(packageArg) else null
                val paymentId = paymentArg ?: container.recordFreeIfNeeded(e, pkg, mode)
                val s = container.sessions.start(e.id, layoutId, total, mode.name.lowercase(), paymentId, retakeArg, pkg)
                sessionId = s.id
                paymentId?.let { container.onPaymentUsed(it, s.id) }
                _shots.value = emptyList()
            }
            val options = runCatching { CameraCatalog.list(getApplication()) }.getOrDefault(emptyList())
            val opt = CameraCatalog.resolve(options, device.cameraId)
            if (opt == null) {
                _state.value = CaptureState.CameraError("No camera")
                return@launch
            }
            _camera.value = opt
        }
    }

    /** Called by the screen once it has a lifecycle owner and preview surface. */
    fun bind(owner: LifecycleOwner, surface: Preview.SurfaceProvider) {
        val opt = _camera.value ?: return
        viewModelScope.launch {
            try {
                engine.bind(owner, surface, opt, frames = framesMode)
            } catch (e: Exception) {
                AppLog.e("Capture", "Camera bind failed", e)
                _state.value = CaptureState.CameraError(e.message ?: "")
                return@launch
            }
            if (loop?.isActive == true) return@launch
            val captured = _shots.value.size
            when {
                restoredFromSavedState && captured < total && mode != CaptureMode.BOOMERANG -> _state.value = CaptureState.Interrupted(captured, total)
                captured >= total && captured > 0 && mode != CaptureMode.BOOMERANG -> afterLastShot()
                _state.value is CaptureState.Interrupted -> Unit
                else -> startLoop(if (mode == CaptureMode.BOOMERANG) 0 else captured)
            }
            restoredFromSavedState = false
        }
    }

    fun retryCamera() {
        _camera.value = null
        prepare()
    }

    private fun startLoop(from: Int) {
        loop?.cancel()
        loop = viewModelScope.launch {
            if (mode == CaptureMode.BOOMERANG) {
                recordBoomerang()
                return@launch
            }
            for (i in from until total) {
                waitForTap(i)
                runCountdown(i)
                val shot = captureWithRetry(i) ?: return@launch
                _shots.value = _shots.value + shot
                sessionId?.let { container.sessions.addShot(it, shot) }
                _state.value = CaptureState.Review(i + 1, total, shot.path)
                delay(if (mode == CaptureMode.GIF) GIF_REVIEW_MS else plan.displayMs)
            }
            afterLastShot()
        }
    }

    /** The guest tapped the preview (or pressed a volume key) while it waits for a shot. */
    fun onTap() { tapSignal?.complete(Unit) }

    /**
     * Round C shot trigger "tap for each shot": wait for a tap before this shot's countdown. GIF frames after the
     * first follow automatically. Nobody tapping for [TAP_WAIT_MS] starts the countdown anyway (a paid session
     * must not get stuck).
     */
    private suspend fun waitForTap(i: Int) {
        if (_options.value.shotTrigger != com.snapsi.booth.core.event.ShotTrigger.TAP) return
        if (mode == CaptureMode.GIF && i > 0) return
        val signal = kotlinx.coroutines.CompletableDeferred<Unit>()
        tapSignal = signal
        _state.value = CaptureState.WaitingForTap(i + 1, total)
        kotlinx.coroutines.withTimeoutOrNull(TAP_WAIT_MS) { signal.await() }
        tapSignal = null
    }

    private suspend fun runCountdown(i: Int) {
        val totalMs = if (mode == CaptureMode.GIF && i > 0) AnimationPlan.GIF_BETWEEN_MS else plan.delayBefore(i)
        val start = System.currentTimeMillis()
        // Round D3: countdown voice, one cue per on-screen second.
        val e = event
        val totalSec = Countdown.secondsLeft(totalMs, 0)
        val voiceFile = e?.let { container.eventFiles.file(it.id, it.config.sound.voiceFile) }
        var lastSecond = -1
        while (true) {
            val elapsed = System.currentTimeMillis() - start
            val left = Countdown.secondsLeft(totalMs, elapsed)
            if (left != lastSecond && e != null) {
                lastSecond = left
                container.sounds.countdownTick(e.config.sound, voiceFile, left, totalSec)
            }
            _state.value = CaptureState.Countdown(i + 1, total, left, Countdown.progress(totalMs, elapsed))
            if (elapsed >= totalMs) break
            delay(Countdown.TICK_MS)
        }
    }

    /** One retry, then a capture error (F10 step 8). JPEG decode failure counts as a capture failure. */
    private suspend fun captureWithRetry(i: Int, retries: Int = 0): ShotFile? {
        val e = event ?: return null
        repeat(2) { attempt ->
            _state.value = CaptureState.Capturing(i + 1, total)
            try {
                return if (framesMode) {
                    val bmp = engine.grabFrame()
                    onShutter()
                    saveFrame(bmp, i)
                } else {
                    val (jpeg, rotation) = engine.takeJpeg()
                    onShutter()
                    CaptureEngine.saveShot(jpeg, rotation, container.files.originals(e.id), container.files.thumbs(e.id))
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                AppLog.w("Capture", "Capture attempt ${attempt + 1} failed", ex)
            }
        }
        _state.value = CaptureState.CaptureError(i + 1, total, retries + 1)
        return null
    }

    /** Boomerang: countdown, then ~2 s of frames written straight to temp JPEGs (flat memory). */
    private suspend fun recordBoomerang() {
        sessionId?.let { container.sessions.clearShots(it) }
        _shots.value = emptyList()
        waitForTap(0)
        runCountdown(0)
        onShutter()
        val dir = frameDir()
        val start = System.currentTimeMillis()
        val ticker = viewModelScope.launch {
            while (true) {
                val p = ((System.currentTimeMillis() - start).toFloat() / AnimationPlan.BOOMERANG_RECORD_MS).coerceIn(0f, 1f)
                _state.value = CaptureState.Recording(p)
                delay(Countdown.TICK_MS)
            }
        }
        val written = mutableListOf<ShotFile>()
        val count = try {
            engine.recordFrames(AnimationPlan.BOOMERANG_RECORD_MS, AnimationPlan.BOOMERANG_FPS) { bmp, n ->
                val f = File(dir, "f_%03d.jpg".format(n))
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                synchronized(written) { written += ShotFile(f.path, f.path, f.name, bmp.width, bmp.height, f.length(), System.currentTimeMillis()) }
            }
        } catch (ex: Exception) {
            AppLog.w("Capture", "Boomerang recording failed", ex)
            0
        } finally {
            ticker.cancel()
        }
        if (count < 3) {
            _state.value = CaptureState.CaptureError(1, 1, 1)
            return
        }
        val frames = synchronized(written) { written.sortedBy { it.fileName } }
        sessionId?.let { sid -> frames.forEach { container.sessions.addShot(sid, it) } }
        _shots.value = frames
        afterLastShot()
    }

    private fun frameDir(): File = File(container.files.sessionTemp(), sessionId ?: "frames").apply { mkdirs() }

    private suspend fun saveFrame(bmp: Bitmap, i: Int): ShotFile {
        val f = File(frameDir(), "g_%02d.jpg".format(i))
        return withContext(Dispatchers.IO) { writeFrame(bmp, f) }
    }

    fun retryCapture() {
        val s = _state.value as? CaptureState.CaptureError ?: return
        if (mode == CaptureMode.BOOMERANG) { startLoop(0); return }
        loop = viewModelScope.launch {
            val shot = captureWithRetry(s.shot - 1, s.retries) ?: return@launch
            _shots.value = _shots.value + shot
            sessionId?.let { container.sessions.addShot(it, shot) }
            _state.value = CaptureState.Review(s.shot, total, shot.path)
            delay(plan.displayMs)
            if (_shots.value.size < total) startLoop(_shots.value.size) else afterLastShot()
        }
    }

    /** App paused mid-sequence (F10 step 9). */
    fun onStopped() {
        val st = _state.value
        val running = st is CaptureState.Countdown || st is CaptureState.Capturing || st is CaptureState.Review || st is CaptureState.Recording ||
            st is CaptureState.WaitingForTap
        if (running && loop?.isActive == true) {
            loop?.cancel()
            _state.value = CaptureState.Interrupted(_shots.value.size, total)
        }
    }

    fun resume() {
        if (mode == CaptureMode.BOOMERANG) startLoop(0)
        else if (_shots.value.size >= total) afterLastShot() else startLoop(_shots.value.size)
    }

    fun restart() {
        viewModelScope.launch {
            sessionId?.let { container.sessions.clearShots(it) }
            _shots.value = emptyList()
            startLoop(0)
        }
    }

    fun cancel() {
        loop?.cancel()
        viewModelScope.launch {
            sessionId?.let { container.sessions.discard(it) }
            _state.value = CaptureState.Cancelled
        }
    }

    /** F10 step 10: show the consent/survey gate if the event needs it, otherwise process. */
    private fun afterLastShot() {
        val e = event ?: return
        if (SurveyRules.gateNeeded(e.config.disclaimer, e.config.survey)) {
            engine.unbind()
            _state.value = CaptureState.Gate(e)
        } else process()
    }

    /** Gate finished: store answers and signature, then process. */
    fun submitGate(disclaimerAccepted: Boolean, answers: List<Pair<String, String>>, signature: Bitmap?) {
        val e = event ?: return
        val sid = sessionId ?: return
        _state.value = CaptureState.Processing
        viewModelScope.launch {
            runCatching { container.saveGate(e, sid, disclaimerAccepted, answers, signature) }
                .onFailure { AppLog.w("Capture", "Saving survey failed", it) }
            signature?.recycle()
            process()
        }
    }

    /** Disclaimer declined (confirmed by the guest): the session and its photos are discarded (F12). */
    fun declineGate() = cancel()

    fun process() {
        val sid = sessionId ?: return
        val e = event ?: return
        _state.value = CaptureState.Processing
        viewModelScope.launch {
            try {
                when (mode) {
                    CaptureMode.GIF -> container.finishAnimation(e, sid, boomerang = false)
                    CaptureMode.BOOMERANG -> container.finishAnimation(e, sid, boomerang = true)
                    else -> container.finishSession(e, sid)
                }
                _state.value = CaptureState.Done(sid)
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Throwable) {
                AppLog.e("Capture", "Processing failed", ex)
                _state.value = CaptureState.ProcessingError(ex.message ?: ex.javaClass.simpleName)
            }
        }
    }

    private fun onShutter() {
        val o = _options.value
        if (o.flash) _flashes.tryEmit(Unit)
        event?.let { container.sounds.shutter(it.config.sound, o.shutterSound) }
    }

    fun unbindCamera() = engine.unbind()

    override fun onCleared() {
        engine.release()
        container.sounds.stopVoice()
    }

    private companion object {
        const val GIF_REVIEW_MS = 600L
        /** Round C: with "tap for each shot", the countdown starts by itself after this long without a tap. */
        const val TAP_WAIT_MS = 45_000L
    }
}

/** Writes a GIF-mode frame as JPEG and recycles the bitmap (called on the IO dispatcher). */
@androidx.annotation.WorkerThread
private fun writeFrame(bmp: Bitmap, f: File): ShotFile {
    FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    val s = ShotFile(f.path, f.path, f.name, bmp.width, bmp.height, f.length(), System.currentTimeMillis())
    bmp.recycle()
    return s
}
