package com.snapsi.booth.core.backup

import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** One file in the backup: a file on disk or generated text (CSV/JSON), stored under [name]. */
sealed interface BackupEntry {
    val name: String
    val size: Long

    data class OnDisk(override val name: String, val file: File) : BackupEntry {
        override val size: Long get() = file.length()
    }

    data class Text(override val name: String, val text: String) : BackupEntry {
        private val bytes by lazy { text.toByteArray(Charsets.UTF_8) }
        override val size: Long get() = bytes.size.toLong()
        fun bytes(): ByteArray = bytes
    }
}

class BackupCancelled : Exception("Backup cancelled")

/**
 * End-of-event backup (Round D5): every photo, strip and record of one event in a single zip. Pure JVM, so it is
 * unit-tested; the app streams it to a file-picker Uri or to a cache file for the share sheet.
 */
object BackupZip {
    private val ALREADY_COMPRESSED = setOf("jpg", "jpeg", "png", "gif", "mp4", "webp", "m4a", "mp3", "zip")

    /** Every file under [dir] as "[prefix]/relative/path" entries (sorted, stable). */
    fun folder(dir: File, prefix: String): List<BackupEntry.OnDisk> {
        if (!dir.isDirectory) return emptyList()
        return dir.walkTopDown().filter { it.isFile }.map { f ->
            BackupEntry.OnDisk(prefix.trimEnd('/') + "/" + f.relativeTo(dir).invariantSeparatorsPath, f)
        }.sortedBy { it.name }.toList()
    }

    fun totalBytes(entries: List<BackupEntry>): Long = entries.sumOf { it.size }

    /** "snapsi-backup-Wedding_Rina-2026-12-09.zip" — safe on every file system. */
    fun fileName(eventName: String, at: Long, locale: Locale = Locale.US): String {
        val safe = eventName.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').take(40).ifEmpty { "event" }
        return "snapsi-backup-$safe-" + SimpleDateFormat("yyyy-MM-dd", locale).format(Date(at)) + ".zip"
    }

    /**
     * Writes [entries] to [out] (not closed). [onProgress] gets (bytes read so far, total); [cancelled] is checked
     * between chunks. Names are de-duplicated; photos are stored without recompression (they are already JPEG/PNG).
     */
    fun write(entries: List<BackupEntry>, out: OutputStream, onProgress: (Long, Long) -> Unit = { _, _ -> }, cancelled: () -> Boolean = { false }) {
        val total = totalBytes(entries)
        var done = 0L
        val used = HashSet<String>()
        val zip = ZipOutputStream(out)
        val buf = ByteArray(64 * 1024)
        for (e in entries) {
            if (cancelled()) throw BackupCancelled()
            var name = e.name.trimStart('/')
            if (!used.add(name)) {
                var i = 2
                val dot = name.lastIndexOf('.').takeIf { it > name.lastIndexOf('/') } ?: name.length
                while (!used.add(name.substring(0, dot) + "-$i" + name.substring(dot))) i++
                name = name.substring(0, dot) + "-$i" + name.substring(dot)
            }
            zip.setLevel(if (name.substringAfterLast('.', "").lowercase() in ALREADY_COMPRESSED) Deflater.NO_COMPRESSION else Deflater.BEST_SPEED)
            when (e) {
                is BackupEntry.OnDisk -> {
                    if (!e.file.isFile) continue
                    zip.putNextEntry(ZipEntry(name).apply { time = e.file.lastModified() })
                    e.file.inputStream().use { input ->
                        while (true) {
                            if (cancelled()) throw BackupCancelled()
                            val n = input.read(buf)
                            if (n < 0) break
                            zip.write(buf, 0, n)
                            done += n
                            onProgress(done, total)
                        }
                    }
                }
                is BackupEntry.Text -> {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(e.bytes())
                    done += e.size
                    onProgress(done, total)
                }
            }
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
    }
}
