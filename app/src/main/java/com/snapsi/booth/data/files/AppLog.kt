package com.snapsi.booth.data.files

import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Small rolling file log (D81): one file per day under files/logs, 7 days kept.
 * Used by Export diagnostics (F36). Emails and phone numbers are masked on write.
 */
object AppLog {
    private const val KEEP_DAYS = 7
    @Volatile private var dir: File? = null
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "applog").apply { isDaemon = true } }
    private val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val phone = Regex("\\+?\\d[\\d -]{7,}\\d")

    fun init(logDir: File) {
        dir = logDir.apply { mkdirs() }
        writer.execute { prune() }
    }

    fun i(tag: String, msg: String) = write("I", tag, msg, null)
    fun w(tag: String, msg: String, t: Throwable? = null) = write("W", tag, msg, t)
    fun e(tag: String, msg: String, t: Throwable? = null) = write("E", tag, msg, t)

    fun mask(s: String): String = phone.replace(email.replace(s, "***@***")) { "***" + it.value.takeLast(3) }

    fun files(): List<File> = dir?.listFiles()?.filter { it.name.endsWith(".log") }?.sortedBy { it.name } ?: emptyList()

    private fun write(level: String, tag: String, msg: String, t: Throwable?) {
        when (level) {
            "E" -> Log.e("Snapsi/$tag", msg, t)
            "W" -> Log.w("Snapsi/$tag", msg, t)
            // Release builds keep logcat quiet: info lines go to the diagnostics file only (warnings/errors still logged).
            else -> if (com.snapsi.booth.BuildConfig.DEBUG) Log.i("Snapsi/$tag", msg)
        }
        val d = dir ?: return
        val now = Date()
        writer.execute {
            runCatching {
                val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
                val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(now)
                val line = buildString {
                    append(time).append(' ').append(level).append(' ').append(tag).append(": ").append(mask(msg))
                    if (t != null) append(" | ").append(t.javaClass.simpleName).append(": ").append(t.message?.let(::mask))
                    append('\n')
                }
                File(d, "$day.log").appendText(line)
            }
        }
    }

    private fun prune() {
        val files = files()
        if (files.size > KEEP_DAYS) files.dropLast(KEEP_DAYS).forEach { it.delete() }
    }
}
