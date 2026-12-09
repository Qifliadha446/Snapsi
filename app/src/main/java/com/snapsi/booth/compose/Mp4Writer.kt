package com.snapsi.booth.compose

import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.snapsi.booth.core.anim.AnimationPlan
import com.snapsi.booth.core.anim.Yuv
import java.io.File

/**
 * Silent H.264 MP4 from bitmaps (F10 "animation as an MP4 clip"). Uses ByteBuffer input in YUV 4:2:0
 * written through `getInputImage`, so plane layout (planar or semi-planar, strides) is handled per device,
 * with explicit presentation times.
 */
class Mp4Writer(private val out: File, private val width: Int, private val height: Int, private val fps: Int = AnimationPlan.MP4_FPS) {
    private val codec: MediaCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    private val muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private var track = -1
    private var muxing = false
    private var frame = 0
    private val info = MediaCodec.BufferInfo()

    init {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, width * height * 4)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
    }

    /** Adds one frame; [bmp] must be [width]×[height]. */
    fun add(bmp: Bitmap) {
        require(bmp.width == width && bmp.height == height)
        val argb = IntArray(width * height)
        bmp.getPixels(argb, 0, width, 0, 0, width, height)
        val (y, u, v) = Yuv.argbToI420(argb, width, height)
        val index = dequeueInput()
        val image = codec.getInputImage(index) ?: error("No input image")
        writePlane(image.planes[0], y, width, height)
        writePlane(image.planes[1], u, width / 2, height / 2)
        writePlane(image.planes[2], v, width / 2, height / 2)
        codec.queueInputBuffer(index, 0, width * height * 3 / 2, AnimationPlan.ptsUs(frame++, fps), 0)
        drain(false)
    }

    fun finish() {
        try {
            val index = dequeueInput()
            codec.queueInputBuffer(index, 0, 0, AnimationPlan.ptsUs(frame, fps), MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(true)
        } finally {
            runCatching { codec.stop() }
            codec.release()
            if (muxing) runCatching { muxer.stop() }
            muxer.release()
        }
    }

    fun abort() {
        runCatching { codec.stop() }
        runCatching { codec.release() }
        runCatching { if (muxing) muxer.stop() }
        runCatching { muxer.release() }
        out.delete()
    }

    private fun dequeueInput(): Int {
        repeat(200) {
            val i = codec.dequeueInputBuffer(10_000)
            if (i >= 0) return i
            drain(false)
        }
        error("Encoder input timeout")
    }

    private fun writePlane(plane: android.media.Image.Plane, src: ByteArray, w: Int, h: Int) {
        val buf = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        if (pixelStride == 1 && rowStride == w) {
            buf.position(0)
            buf.put(src, 0, w * h)
            return
        }
        for (row in 0 until h) {
            val base = row * rowStride
            for (col in 0 until w) {
                val pos = base + col * pixelStride
                if (pos < buf.limit()) buf.put(pos, src[row * w + col])
            }
        }
    }

    private fun drain(endOfStream: Boolean) {
        var tries = 0
        while (true) {
            val i = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000 else 0)
            when {
                i == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream || ++tries > 300) return
                }
                i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxing = true
                }
                i >= 0 -> {
                    val data = codec.getOutputBuffer(i)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && muxing && data != null) {
                        data.position(info.offset)
                        data.limit(info.offset + info.size)
                        muxer.writeSampleData(track, data, info)
                    }
                    codec.releaseOutputBuffer(i, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }
}
