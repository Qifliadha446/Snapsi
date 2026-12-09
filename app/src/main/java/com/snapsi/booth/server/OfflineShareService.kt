package com.snapsi.booth.server

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.snapsi.booth.R
import com.snapsi.booth.core.http.GuestPage
import com.snapsi.booth.core.http.ServedItem
import com.snapsi.booth.core.http.Share
import com.snapsi.booth.core.http.ShareResolver
import com.snapsi.booth.core.http.ShareServer
import com.snapsi.booth.core.id.Tokens
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.MediaKind
import com.snapsi.booth.data.db.ShareTokenEntity
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class ServerState(val running: Boolean = false, val port: Int = 0, val error: String? = null)

/**
 * Offline QR sharing (F18): the on-device server, per-session tokens and links.
 * Lifetime (D63): started when an event's welcome screen opens, stopped on close/reset or after 10 minutes in
 * the background.
 */
class OfflineShareService(
    private val context: Context,
    private val db: AppDatabase,
    private val files: AppFiles,
    private val scope: CoroutineScope,
) {
    val network = NetworkInfo(context)
    private val _state = MutableStateFlow(ServerState())
    val state: StateFlow<ServerState> = _state
    private var backgroundStop: Job? = null

    private val resolver = object : ShareResolver {
        override fun resolve(token: String): Share? = runBlocking(Dispatchers.IO) {
            val t = db.shareTokens().get(token) ?: return@runBlocking null
            val event = db.events().get(t.eventId)
            // Media are looked up by session, so a token printed on the strip before the media rows existed
            // still lists the composite and the singles.
            val media = db.media().forSession(t.sessionId)
            val order = listOf(MediaKind.COMPOSITE, MediaKind.GIF, MediaKind.BOOMERANG_GIF, MediaKind.ANIMATION, MediaKind.BOOMERANG, MediaKind.VIDEO, MediaKind.SINGLE)
            val items = order.flatMap { k -> media.filter { it.kind == k } }
                .filter { !it.deleted && File(it.path).isFile }
                .map { ServedItem(File(it.path), it.thumbPath?.let(::File), isVideo = it.path.endsWith(".mp4", true)) }
            Share(event?.name ?: "Snapsi", items, expired = t.expiresAt < System.currentTimeMillis())
        }

        override fun testFile(): File = sampleImage()

        override fun onDownload(token: String, index: Int) {
            scope.launch(Dispatchers.IO) { db.shareTokens().get(token)?.let { db.shares().countDownload(it.sessionId) } }
        }

        override fun labels(): GuestPage.Labels = GuestPage.Labels(
            download = context.getString(R.string.web_download),
            downloadAll = context.getString(R.string.web_download_all),
            of = context.getString(R.string.web_of),
            hint = context.getString(R.string.web_hint),
            expired = context.getString(R.string.web_expired),
            notFound = context.getString(R.string.web_not_found),
            welcome = context.getString(R.string.web_welcome),
        )

        override fun lang(): String = if (Locale.getDefault().language in setOf("in", "id")) "id" else "en"
    }

    private val server = ShareServer(resolver)

    /** Starts the server if needed; returns the port or null on failure. */
    suspend fun ensureRunning(): Int? = withContext(Dispatchers.IO) {
        backgroundStop?.cancel()
        try {
            val p = server.start()
            if (!_state.value.running) AppLog.i("Share", "Server on port $p")
            _state.value = ServerState(true, p, null)
            p
        } catch (e: Exception) {
            AppLog.e("Share", "Server failed to start", e)
            _state.value = ServerState(false, 0, e.message)
            null
        }
    }

    fun stop() {
        backgroundStop?.cancel()
        if (server.isRunning) AppLog.i("Share", "Server stopped")
        server.stop()
        _state.value = ServerState()
    }

    fun onAppBackground() {
        backgroundStop?.cancel()
        backgroundStop = scope.launch {
            delay(BACKGROUND_STOP_MS)
            stop()
        }
    }

    fun onAppForeground() {
        backgroundStop?.cancel()
    }

    /** The share token for a session: reused while valid, else created with the event's lifetime (D61). */
    suspend fun tokenFor(eventId: String, sessionId: String, lifetimeHours: Int): ShareTokenEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.shareTokens().activeForSession(sessionId, now)?.let { return@withContext it }
        val ids = db.media().forSession(sessionId).map { it.id }
        val t = ShareTokenEntity(Tokens.next(), eventId, sessionId, ids.joinToString(","), now, now + lifetimeHours * 3_600_000L)
        db.shareTokens().insert(t)
        db.shareTokens().deleteExpired(now - 7 * 86_400_000L)
        t
    }

    /**
     * Builds the photo-page URL for a session, refreshing the device IP each time (F18). Null when there is no
     * local network address or the server can't start.
     */
    suspend fun linkFor(eventId: String, sessionId: String, lifetimeHours: Int): String? {
        val ip = network.localIpv4() ?: return null
        val port = ensureRunning() ?: return null
        val token = tokenFor(eventId, sessionId, lifetimeHours)
        return "http://$ip:$port/s/${token.token}"
    }

    suspend fun testLink(): String? {
        val ip = network.localIpv4() ?: return null
        val port = ensureRunning() ?: return null
        return "http://$ip:$port/test"
    }

    /** Bundled-style sample image for the test QR, generated once into the cache. */
    private fun sampleImage(): File {
        val f = File(files.cache, "test_sample.jpg")
        if (f.isFile) return f
        val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(103, 80, 164))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 96f; textAlign = Paint.Align.CENTER }
        c.drawText("Snapsi", 600f, 420f, p)
        p.textSize = 48f
        c.drawText("Offline download works!", 600f, 520f, p)
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
        return f
    }

    companion object {
        const val BACKGROUND_STOP_MS = 10 * 60_000L
    }
}
