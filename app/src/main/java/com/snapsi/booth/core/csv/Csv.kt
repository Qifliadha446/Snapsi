package com.snapsi.booth.core.csv

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** CSV for spreadsheet apps (F32 Export): UTF-8 with BOM, CRLF rows, RFC 4180 quoting. */
object Csv {
    const val BOM = "\uFEFF"

    fun escape(v: String?): String {
        val s = v ?: ""
        val needs = s.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || s.startsWith(" ") || s.endsWith(" ")
        // Guard against formula injection in spreadsheet apps.
        val safe = if (s.isNotEmpty() && s[0] in "=+-@" && s.toDoubleOrNull() == null) "'$s" else s
        return if (needs || safe != s) "\"" + safe.replace("\"", "\"\"") + "\"" else s
    }

    fun write(header: List<String>, rows: List<List<String?>>): String = buildString {
        append(BOM)
        append(header.joinToString(",") { escape(it) }).append("\r\n")
        for (r in rows) append(r.joinToString(",") { escape(it) }).append("\r\n")
    }

    /** ISO 8601 in the device's time zone with its offset, e.g. 2026-12-08T15:04:05+07:00. */
    fun time(ms: Long?, zone: ZoneId = ZoneId.systemDefault()): String =
        if (ms == null) "" else DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.ofEpochMilli(ms).atZone(zone).withNano(0))
}
