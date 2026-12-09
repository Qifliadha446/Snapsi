package com.snapsi.booth.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import com.snapsi.booth.core.qr.QrMatrix
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * QR bitmaps (one pixel per module) cached by payload. Phone polish: encoding runs off the main thread; screens
 * that know the next QR ([prewarm]) generate it before the transition so it shows on the first frame.
 */
object QrCache {
    private val cache = LruCache<String, ImageBitmap>(16)
    private fun key(text: String, ec: Char) = "$ec|$text"

    fun cached(text: String, ec: Char = 'M'): ImageBitmap? = cache.get(key(text, ec))

    /** Blocking encode + cache; call from a background thread (or tests). */
    fun getOrCreate(text: String, ec: Char = 'M'): ImageBitmap =
        cache.get(key(text, ec)) ?: qrBitmap(text, ec).also { cache.put(key(text, ec), it) }

    suspend fun prewarm(text: String, ec: Char = 'M') { withContext(Dispatchers.Default) { getOrCreate(text, ec) } }
}

/** Renders [text] as a sharp QR code (scaled without filtering); a white square until the code is ready. */
@Composable
fun QrImage(text: String, size: Dp, modifier: Modifier = Modifier, ec: Char = 'M') {
    val bmp by produceState(QrCache.cached(text, ec), text, ec) {
        if (value == null) value = withContext(Dispatchers.Default) { QrCache.getOrCreate(text, ec) }
    }
    val b = bmp
    if (b != null) Image(b, contentDescription = null, modifier = modifier.size(size), filterQuality = FilterQuality.None)
    else Box(modifier.size(size).background(BoothTheme.colors.qrBackground))
}

fun qrBitmap(text: String, ec: Char = 'M', quietZone: Int = 4): ImageBitmap {
    val m = QrMatrix.encode(text, ec, quietZone)
    val px = IntArray(m.size * m.size) { i -> if (m[i % m.size, i / m.size]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return Bitmap.createBitmap(px, m.size, m.size, Bitmap.Config.ARGB_8888).asImageBitmap()
}
