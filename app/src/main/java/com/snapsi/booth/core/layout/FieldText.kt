package com.snapsi.booth.core.layout

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Values available to data-field and QR layers at composite time. */
data class CompositeContext(
    val eventName: String,
    val sessionId: String,
    val fileName: String,
    val nowMs: Long,
    val offlineLink: String? = null,
    val shareLink: String? = null,
    /** Survey answers in question order (F12); field answerIndex is 1-based. */
    val surveyAnswers: List<String> = emptyList(),
    /** PNG of the guest's signature (F12 disclaimer), drawn contain-fit by the compositor. */
    val signaturePath: String? = null,
    val timeZone: TimeZone = TimeZone.getDefault(),
    val locale: Locale = Locale.getDefault(),
    /** Round D2 per-event strip texts; blank = nothing printed. */
    val coupleNames: String = "",
    val hashtag: String = "",
    val customText: String = "",
    /** Event date format; when set it replaces the layout's own format for date and datetime fields. */
    val dateFormat: String? = null,
)

object FieldText {
    const val DEFAULT_DATE = "MM/dd/yyyy"
    const val DEFAULT_DATETIME = "MM/dd/yyyy h:mm a"

    /** Text for a field layer; null means "draw the placeholder". A signature is drawn as an image, not text. */
    fun value(field: Layer.Field, ctx: CompositeContext): String? = when (field.source) {
        FieldSource.DATE -> formatDate(ctx.dateFormat?.takeIf { it.isNotBlank() } ?: field.format ?: DEFAULT_DATE, ctx)
        FieldSource.DATETIME -> formatDate(ctx.dateFormat?.takeIf { it.isNotBlank() } ?: field.format ?: DEFAULT_DATETIME, ctx)
        FieldSource.COUPLE_NAMES -> ctx.coupleNames.trim().ifBlank { null }
        FieldSource.HASHTAG -> hashtag(ctx.hashtag)
        FieldSource.CUSTOM_TEXT -> ctx.customText.trim().ifBlank { null }
        FieldSource.EVENT_NAME -> ctx.eventName
        FieldSource.SESSION_ID -> ctx.sessionId
        FieldSource.FILE_NAME -> ctx.fileName
        FieldSource.SURVEY_ANSWER -> field.answerIndex?.let { ctx.surveyAnswers.getOrNull(it - 1) }?.takeIf { it.isNotBlank() }
        FieldSource.SIGNATURE -> null
    }

    fun display(field: Layer.Field, ctx: CompositeContext): String = value(field, ctx) ?: field.placeholder

    /** "#" added when missing; spaces removed (hashtags have none). Blank → null. */
    fun hashtag(raw: String): String? {
        val t = raw.trim().replace(" ", "")
        if (t.isEmpty() || t == "#") return null
        return if (t.startsWith("#")) t else "#$t"
    }

    /**
     * Placeholders in text layers (Round D2): {event}, {couple}, {hashtag}, {custom}, {date}. Unknown braces stay
     * as they are, so ordinary text is never changed.
     */
    fun expand(text: String, ctx: CompositeContext): String {
        if ('{' !in text) return text
        return text
            .replace("{event}", ctx.eventName)
            .replace("{couple}", ctx.coupleNames.trim())
            .replace("{hashtag}", hashtag(ctx.hashtag).orEmpty())
            .replace("{custom}", ctx.customText.trim())
            .replace("{date}", formatDate(ctx.dateFormat?.takeIf { it.isNotBlank() } ?: DEFAULT_DATE, ctx))
    }

    private fun formatDate(pattern: String, ctx: CompositeContext): String = try {
        SimpleDateFormat(pattern, ctx.locale).apply { timeZone = ctx.timeZone }.format(Date(ctx.nowMs))
    } catch (e: IllegalArgumentException) {
        SimpleDateFormat(DEFAULT_DATE, ctx.locale).apply { timeZone = ctx.timeZone }.format(Date(ctx.nowMs))
    }

    /** QR layer content; null → skip the layer (F09-layout-format qr: content unavailable). */
    fun qrContent(qr: Layer.Qr, ctx: CompositeContext): String? = when (qr.content) {
        QrContent.OFFLINE_LINK -> ctx.offlineLink
        QrContent.SHARE_LINK -> ctx.shareLink
        QrContent.CUSTOM -> qr.value?.takeIf { it.isNotEmpty() }
    }
}
