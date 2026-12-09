package com.snapsi.booth.printing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.snapsi.booth.core.layout.LayoutGeometry
import com.snapsi.booth.core.print.PrinterSlot
import com.snapsi.booth.core.print.ThermalImage

/** A strip converted for the printer: packed rows plus a 1-bit preview bitmap (F41 step 6). */
class RasterJob(val width: Int, val rows: Int, val rowBytes: Int, val packed: ByteArray, val bits: BooleanArray) {
    fun preview(): Bitmap {
        val px = IntArray(width * rows) { if (bits[it]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(px, width, rows, Bitmap.Config.ARGB_8888)
    }
}

object ThermalRaster {
    /** Scales [src] to the paper width (any non-thermal layout too, F41 step 1) and runs the pipeline. */
    fun fromBitmap(src: Bitmap, slot: PrinterSlot): RasterJob {
        val dots = slot.paperDots
        val (w, h) = LayoutGeometry.scaledToWidth(src.width, src.height, dots)
        val scaled = if (src.width == w && src.height == h) src else Bitmap.createScaledBitmap(src, w, h, true)
        // Flatten onto white so transparency prints as paper.
        val flat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(flat).apply { drawColor(Color.WHITE); drawBitmap(scaled, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG)) }
        if (scaled !== src) scaled.recycle()
        val px = IntArray(w * h)
        flat.getPixels(px, 0, w, 0, 0, w, h)
        flat.recycle()
        val (bits, packed) = ThermalImage.process(px, w, h, slot.tuning.sanitised(), slot.bytesPerRow)
        return RasterJob(w, h, slot.bytesPerRow, packed, bits)
    }

    fun fromFile(path: String, slot: PrinterSlot): RasterJob {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, b)
        var sample = 1
        while (b.outWidth / (sample * 2) >= slot.paperDots) sample *= 2
        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw IllegalStateException("Can't read the photo file")
        return try { fromBitmap(bmp, slot) } finally { bmp.recycle() }
    }
}
