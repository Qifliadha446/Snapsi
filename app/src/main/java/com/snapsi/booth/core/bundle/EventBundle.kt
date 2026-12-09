package com.snapsi.booth.core.bundle

import com.snapsi.booth.core.event.EventConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * `.boothevent` bundle manifest (F05 import whole event, F36 export event, D85). The zip holds:
 * `event.json` (this manifest), `layouts/<id>/…` (unpacked layout packages), `assets/<sha256>.<ext>`,
 * and optionally `records/records.json`.
 */
@Serializable
data class BundleManifest(
    val format: String = FORMAT,
    val formatVersion: Int = VERSION,
    val exportedAt: Long,
    val app: String,
    val event: BundleEvent,
    val layoutIds: List<String>,
    val assets: List<BundleAsset>,
    val includesRecords: Boolean = false,
) {
    companion object {
        const val FORMAT = "boothevent"
        const val VERSION = 1
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

        fun encode(m: BundleManifest): String = json.encodeToString(serializer(), m)

        /** Parses and validates a manifest; returns the reasons it can't be imported, if any. */
        fun decode(text: String): Pair<BundleManifest?, List<String>> {
            val m = try { json.decodeFromString(serializer(), text) } catch (e: Exception) { return null to listOf("event.json is not readable") }
            val errors = mutableListOf<String>()
            if (m.format != FORMAT) errors += "Not a .boothevent bundle"
            if (m.formatVersion > VERSION) errors += "This bundle was made with a newer app (version ${m.formatVersion})"
            if (m.event.id.isBlank() || m.event.name.isBlank()) errors += "The bundle has no event id or name"
            if (EventConfig.decode(m.event.configJson).second) errors += "The event settings in the bundle can't be read"
            if (m.assets.any { !it.sha256.matches(Regex("[0-9a-f]{64}")) || it.ext.any { c -> !c.isLetterOrDigit() } }) errors += "The bundle has an invalid asset entry"
            if (m.layoutIds.any { !it.matches(Regex("[A-Za-z0-9-]{1,64}")) }) errors += "The bundle has an invalid layout id"
            return (if (errors.isEmpty()) m else null) to errors
        }
    }
}

@Serializable
data class BundleEvent(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val configJson: String,
)

@Serializable
data class BundleAsset(
    val id: String,
    val sha256: String,
    val ext: String,
    val mime: String,
    val sizeBytes: Long,
    val width: Int? = null,
    val height: Int? = null,
    val originalName: String,
    val category: String,
    val role: String,
    val order: Int = 0,
) {
    val path: String get() = "assets/$sha256.$ext"
}
