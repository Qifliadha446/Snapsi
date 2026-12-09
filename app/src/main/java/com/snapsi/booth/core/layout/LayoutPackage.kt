package com.snapsi.booth.core.layout

import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Safe `.boothlayout` (ZIP) extraction and validation (F09-layout-format, Package / Import rules).
 */
object LayoutPackage {
    const val MAX_BYTES = 50L * 1024 * 1024
    const val MAX_ENTRIES = 200

    class ImportException(message: String) : Exception(message)

    data class Extracted(val dir: File, val layout: BoothLayout, val warnings: List<String>)

    /** Resolves an entry inside [dir]; null when it is absolute or escapes the folder (zip-slip). */
    fun safeTarget(dir: File, entryName: String): File? {
        val name = entryName.replace('\\', '/')
        if (name.startsWith("/") || name.contains(':') || name.split('/').any { it == ".." }) return null
        val base = dir.canonicalFile
        val target = File(base, name).canonicalFile
        return if (target.path == base.path || target.path.startsWith(base.path + File.separator)) target else null
    }

    /**
     * Extracts [input] into [dir] (which must be empty) and validates it. Throws [ImportException] with a
     * staff-readable reason on any hard error; the caller deletes [dir] on failure.
     */
    fun extract(input: InputStream, dir: File): Extracted {
        dir.mkdirs()
        var entries = 0
        var total = 0L
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                entries++
                if (entries > MAX_ENTRIES) throw ImportException("Package has more than $MAX_ENTRIES files")
                val target = safeTarget(dir, e.name) ?: throw ImportException("Unsafe path in package: ${e.name}")
                if (e.isDirectory) { target.mkdirs(); continue }
                target.parentFile?.mkdirs()
                target.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw ImportException("Package is larger than 50 MB")
                        out.write(buf, 0, n)
                    }
                }
            }
        }
        val doc = File(dir, "layout.json")
        if (!doc.isFile) throw ImportException("layout.json is missing")
        if (!File(dir, "thumbnail.png").isFile) throw ImportException("thumbnail.png is missing")
        val result = LayoutParser.parse(doc.readText()) { rel -> safeTarget(dir, rel)?.isFile == true }
        if (!result.ok) throw ImportException(result.errors.joinToString("\n"))
        return Extracted(dir, result.layout!!, result.warnings)
    }
}
