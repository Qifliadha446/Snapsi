package com.snapsi.booth.core.event

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** V1 event date helpers: stored as ISO yyyy-MM-dd in [EventConfig.date]; the date picker works in UTC millis. */
object EventDates {
    fun parse(iso: String?): LocalDate? = iso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun label(iso: String?, locale: Locale): String? =
        parse(iso)?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))

    fun toUtcMillis(iso: String?): Long? = parse(iso)?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()

    fun fromUtcMillis(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
}
