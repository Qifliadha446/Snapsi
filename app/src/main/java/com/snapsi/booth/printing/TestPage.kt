package com.snapsi.booth.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Test page (F41 setup step 4, D55): event name, a ruler across the full printable width, a 16-step grey ramp
 * (to judge dithering), date/time and the app version.
 */
object TestPage {
    fun render(widthDots: Int, eventName: String, appVersion: String, printerName: String): Bitmap {
        val w = widthDots
        val h = 720
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textAlign = Paint.Align.CENTER }
        val line = Paint().apply { color = Color.BLACK; strokeWidth = 2f }

        text.textSize = 40f; text.typeface = Typeface.DEFAULT_BOLD
        c.drawText("Snapsi test print", w / 2f, 52f, text)
        text.textSize = 28f; text.typeface = Typeface.DEFAULT
        c.drawText(eventName.ifBlank { "—" }.take(36), w / 2f, 96f, text)

        // Ruler: full-width bar, ticks every 8 dots, long ticks + labels every 96 dots (12 mm at 203 dpi).
        val top = 120f
        c.drawRect(0f, top, w.toFloat(), top + 6f, line)
        for (x in 0..w step 8) {
            val len = if (x % 96 == 0) 36f else if (x % 48 == 0) 24f else 12f
            c.drawRect(x.toFloat().coerceAtMost(w - 2f), top, x.toFloat().coerceAtMost(w - 2f) + 2f, top + len, line)
        }
        text.textSize = 18f
        for (x in 96 until w step 96) c.drawText(x.toString(), x.toFloat(), top + 58f, text)
        c.drawRect(0f, top, 3f, top + 70f, line)
        c.drawRect(w - 3f, top, w.toFloat(), top + 70f, line)

        // Grey ramp: 16 steps from white to black.
        val rampTop = 220f
        val steps = 16
        val stepW = w / steps.toFloat()
        val fill = Paint()
        for (i in 0 until steps) {
            val v = 255 - (i * 255 / (steps - 1))
            fill.color = Color.rgb(v, v, v)
            c.drawRect(i * stepW, rampTop, (i + 1) * stepW, rampTop + 120f, fill)
        }
        // Smooth gradient below the steps.
        for (x in 0 until w) {
            val v = 255 - (x * 255 / (w - 1))
            fill.color = Color.rgb(v, v, v)
            c.drawRect(x.toFloat(), rampTop + 130f, x + 1f, rampTop + 210f, fill)
        }

        text.textSize = 26f
        val now = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).format(Date())
        c.drawText(now, w / 2f, 500f, text)
        c.drawText("App $appVersion", w / 2f, 540f, text)
        c.drawText(printerName.take(36), w / 2f, 580f, text)
        text.textSize = 22f
        c.drawText("Width $w dots", w / 2f, 620f, text)
        c.drawRect(0f, h - 6f, w.toFloat(), h.toFloat(), line)
        return bmp
    }
}
