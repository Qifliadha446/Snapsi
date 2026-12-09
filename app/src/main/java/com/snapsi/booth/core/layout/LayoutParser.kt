package com.snapsi.booth.core.layout

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/** Result of parsing and validating a layout document (F09-layout-format, Validation). */
data class ParseResult(val layout: BoothLayout?, val errors: List<String>, val warnings: List<String>) {
    val ok: Boolean get() = layout != null && errors.isEmpty()
}

/**
 * Tolerant parser + validator for `layout.json`. Unknown keys and layer types become warnings; hard errors reject.
 * [assetExists] tells whether a relative asset path exists inside the package.
 */
object LayoutParser {
    const val FORMAT = "boothlayout"
    const val SUPPORTED_VERSION = 1

    private val COMMON_KEYS = setOf("id", "type", "x", "y", "w", "h", "rotation", "z", "opacity", "visible", "shadow", "name")
    private val TEXT_KEYS = setOf("text", "font", "color", "align", "valign", "autoShrink")
    private val TYPE_KEYS = mapOf(
        "photo" to setOf("shot", "fit", "focus", "cornerRadius", "border", "filter"),
        "image" to setOf("src", "fit", "border"),
        "text" to TEXT_KEYS,
        "shape" to setOf("shape", "fill", "stroke", "cornerRadius"),
        "field" to (TEXT_KEYS - "text" + setOf("source", "answerIndex", "format", "placeholder")),
        "qr" to setOf("content", "value", "foreground", "background", "errorCorrection", "quietZone"),
    )
    private val TOP_KEYS = setOf("format", "formatVersion", "id", "name", "canvas", "print", "layers", "tags")

    fun parse(text: String, assetExists: (String) -> Boolean = { true }): ParseResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (e: Exception) {
            null
        } ?: return ParseResult(null, listOf("layout.json is not valid JSON"), emptyList())

        if (root.str("format") != FORMAT) errors += "Not a boothlayout document (format must be \"$FORMAT\")"
        val version = root.int("formatVersion")
        when {
            version == null -> errors += "Missing formatVersion"
            version > SUPPORTED_VERSION -> return ParseResult(null, listOf("This layout was made with a newer app (format version $version)"), emptyList())
            version < 1 -> errors += "Invalid formatVersion $version"
        }
        val id = root.str("id")
        if (id.isNullOrBlank()) errors += "Missing layout id"
        val name = root.str("name")
        if (name.isNullOrBlank()) errors += "Missing layout name"
        (root.keys - TOP_KEYS).forEach { warnings += "Unknown key \"$it\"" }

        val canvasObj = root["canvas"] as? JsonObject
        val cw = canvasObj?.int("width")
        val ch = canvasObj?.int("height")
        if (cw == null || ch == null || cw <= 0 || ch <= 0) errors += "Missing or invalid canvas size"
        var dpi = canvasObj?.int("dpi") ?: 300
        if (dpi !in 72..1200) { warnings += "canvas.dpi $dpi out of range; using 300"; dpi = 300 }
        val bg = color(canvasObj?.get("background"), WHITE, "canvas.background", warnings)
        val canvas = Canvas(cw ?: 1, ch ?: 1, dpi, bg)

        val printObj = root["print"] as? JsonObject
        val print = PrintHints(
            media = printObj?.str("media"),
            twoPerPage = printObj?.bool("twoPerPage") ?: false,
            sendToSecondPrinter = printObj?.bool("sendToSecondPrinter") ?: false,
        )
        val tags = (root["tags"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content } ?: emptyList()

        val layersArr = root["layers"] as? JsonArray
        if (layersArr == null || layersArr.isEmpty()) errors += "The layout has no layers"
        val layers = mutableListOf<Layer>()
        val seenIds = mutableSetOf<String>()
        layersArr?.forEachIndexed { index, el ->
            val o = el as? JsonObject ?: run { warnings += "Layer #${index + 1} is not an object; skipped"; return@forEachIndexed }
            val lid = o.str("id")
            if (lid.isNullOrBlank()) { errors += "Layer #${index + 1} has no id"; return@forEachIndexed }
            if (!seenIds.add(lid)) errors += "Duplicate layer id \"$lid\""
            val type = o.str("type")
            val allowed = TYPE_KEYS[type]
            if (allowed == null) { warnings += "Layer \"$lid\": unknown type \"$type\"; skipped"; return@forEachIndexed }
            (o.keys - COMMON_KEYS - allowed).forEach { warnings += "Layer \"$lid\": unknown key \"$it\"" }
            val w = o.int("w") ?: 0
            val h = o.int("h") ?: 0
            if (w <= 0 || h <= 0) { errors += "Layer \"$lid\" needs w and h > 0"; return@forEachIndexed }
            val common = LayerCommon(
                id = lid, x = o.int("x") ?: 0, y = o.int("y") ?: 0, w = w, h = h,
                rotation = (o.num("rotation") ?: 0.0).toFloat().coerceIn(-360f, 360f),
                z = o.int("z") ?: 0,
                opacity = (o.num("opacity") ?: 1.0).toFloat().coerceIn(0f, 1f),
                visible = o.bool("visible") ?: true,
                shadow = (o["shadow"] as? JsonObject)?.let { s ->
                    Shadow(color(s["color"], 0x80000000.toInt(), "$lid.shadow.color", warnings), (s.num("dx") ?: 0.0).toFloat(), (s.num("dy") ?: 0.0).toFloat(), (s.num("blur") ?: 0.0).toFloat().coerceAtLeast(0f))
                },
            )
            if (cw != null && ch != null && (common.x >= cw || common.y >= ch || common.x + w <= 0 || common.y + h <= 0)) {
                warnings += "Layer \"$lid\" is completely outside the canvas"
            }
            val layer: Layer? = when (type) {
                "photo" -> {
                    val shot = o.int("shot")
                    if (shot == null || shot < 1) { errors += "Photo layer \"$lid\" needs shot ≥ 1"; null } else {
                        val focus = o["focus"] as? JsonObject
                        Layer.Photo(
                            common, shot,
                            fit = if (o.str("fit") == "contain") Fit.CONTAIN else Fit.COVER,
                            focusX = (focus?.num("x") ?: 0.5).toFloat().coerceIn(0f, 1f),
                            focusY = (focus?.num("y") ?: 0.5).toFloat().coerceIn(0f, 1f),
                            cornerRadius = (o.int("cornerRadius") ?: 0).coerceAtLeast(0),
                            border = border(o["border"], lid, warnings),
                        )
                    }
                }
                "image" -> {
                    val src = o.str("src")
                    when {
                        src.isNullOrBlank() -> { errors += "Image layer \"$lid\" has no src"; null }
                        !isSafeRelativePath(src) -> { errors += "Image layer \"$lid\": unsafe path \"$src\""; null }
                        !assetExists(src) -> { errors += "Image layer \"$lid\": asset \"$src\" missing from the package"; null }
                        else -> Layer.Image(common, src, fit(o.str("fit"), Fit.STRETCH), border(o["border"], lid, warnings))
                    }
                }
                "text" -> Layer.Text(common, o.str("text") ?: "", textStyle(o, lid, warnings, errors, assetExists))
                "shape" -> Layer.Shape(
                    common,
                    shape = if (o.str("shape") == "ellipse") ShapeKind.ELLIPSE else ShapeKind.RECT,
                    fill = color(o["fill"], TRANSPARENT, "$lid.fill", warnings),
                    stroke = (o["stroke"] as? JsonObject)?.let { s -> Stroke((s.int("width") ?: 1).coerceAtLeast(0), color(s["color"], BLACK, "$lid.stroke.color", warnings)) },
                    cornerRadius = (o.int("cornerRadius") ?: 0).coerceAtLeast(0),
                )
                "field" -> {
                    val src = fieldSource(o.str("source"))
                    if (src == null) { warnings += "Field layer \"$lid\": unknown source \"${o.str("source")}\"; skipped"; null } else {
                        val ai = o.int("answerIndex")
                        if (src == FieldSource.SURVEY_ANSWER && (ai == null || ai !in 1..10)) { errors += "Field layer \"$lid\": answerIndex 1–10 required"; null }
                        else Layer.Field(common, src, ai, o.str("format"), o.str("placeholder") ?: "", textStyle(o, lid, warnings, errors, assetExists))
                    }
                }
                "qr" -> {
                    val content = when (o.str("content")) {
                        "shareLink" -> QrContent.SHARE_LINK
                        "custom" -> QrContent.CUSTOM
                        null, "offlineLink" -> QrContent.OFFLINE_LINK
                        else -> { warnings += "QR layer \"$lid\": unknown content; using offlineLink"; QrContent.OFFLINE_LINK }
                    }
                    val ec = o.str("errorCorrection")?.firstOrNull()?.uppercaseChar()?.takeIf { it in "LMQH" } ?: 'M'
                    Layer.Qr(
                        common, content, o.str("value"),
                        color(o["foreground"], BLACK, "$lid.foreground", warnings),
                        color(o["background"], WHITE, "$lid.background", warnings),
                        ec, (o.int("quietZone") ?: 2).coerceIn(0, 10),
                    )
                }
                else -> null
            }
            if (layer != null) layers += layer
        }

        // Shot numbers must be the contiguous set 1…N (our rule).
        val shots = BoothLayout.shotNumbers(layers)
        if (shots.isNotEmpty() && shots != (1..shots.size).toSet()) {
            errors += "Shot numbers must be 1…${shots.size} without gaps (found ${shots.joinToString()})"
        }
        if (layers.none { it is Layer.Photo }) warnings += "The layout has no photo slots"

        val layout = BoothLayout(version ?: 1, id ?: "", name ?: "", canvas, print, layers, tags)
        if (layout.isThermal) {
            if (canvas.width != 576 && canvas.width != 384) warnings += "Thermal layout is ${canvas.width} px wide (expected 576 or 384); it will be scaled"
            if (canvas.height > 3000) warnings += "Thermal layout is ${canvas.height} px tall; long strips use a lot of paper"
        }
        return ParseResult(if (errors.isEmpty()) layout else null, errors, warnings)
    }

    /** Relative, no "..", no absolute or drive paths, no backslashes (zip-slip for asset references). */
    fun isSafeRelativePath(p: String): Boolean {
        if (p.isBlank() || p.startsWith("/") || p.startsWith("\\") || p.contains('\\') || p.contains(':')) return false
        return p.split('/').none { it == ".." }
    }

    /** "#RRGGBB" or "#AARRGGBB" → ARGB; null if invalid. */
    fun parseColor(s: String?): Int? {
        if (s == null || !s.startsWith("#")) return null
        val hex = s.substring(1)
        if (hex.any { it !in "0123456789abcdefABCDEF" }) return null
        return when (hex.length) {
            6 -> (0xFF000000 or hex.toLong(16)).toInt()
            8 -> hex.toLong(16).toInt()
            else -> null
        }
    }

    private fun color(el: JsonElement?, default: Int, what: String, warnings: MutableList<String>): Int {
        if (el == null || el is JsonNull) return default
        val s = (el as? JsonPrimitive)?.takeIf { it.isString }?.content
        return parseColor(s) ?: run { warnings += "Invalid colour for $what; using default"; default }
    }

    private fun border(el: JsonElement?, lid: String, warnings: MutableList<String>): Border? {
        val o = el as? JsonObject ?: return null
        val w = (o.int("width") ?: 0).coerceAtLeast(0)
        if (w == 0) return null
        return Border(w, color(o["color"], WHITE, "$lid.border.color", warnings))
    }

    private fun fit(s: String?, default: Fit) = when (s) {
        "cover" -> Fit.COVER
        "contain" -> Fit.CONTAIN
        "stretch" -> Fit.STRETCH
        else -> default
    }

    private fun fieldSource(s: String?) = when (s) {
        "date" -> FieldSource.DATE
        "datetime" -> FieldSource.DATETIME
        "eventName" -> FieldSource.EVENT_NAME
        "sessionId" -> FieldSource.SESSION_ID
        "fileName" -> FieldSource.FILE_NAME
        "surveyAnswer" -> FieldSource.SURVEY_ANSWER
        "signature" -> FieldSource.SIGNATURE
        "coupleNames" -> FieldSource.COUPLE_NAMES
        "hashtag" -> FieldSource.HASHTAG
        "customText" -> FieldSource.CUSTOM_TEXT
        else -> null
    }

    private fun textStyle(o: JsonObject, lid: String, warnings: MutableList<String>, errors: MutableList<String>, assetExists: (String) -> Boolean): TextStyle {
        val f = o["font"] as? JsonObject
        var src = f?.str("src")
        if (src != null) {
            if (!isSafeRelativePath(src)) { errors += "Layer \"$lid\": unsafe font path \"$src\""; src = null }
            else if (!assetExists(src)) { warnings += "Layer \"$lid\": font \"$src\" missing; using the system font"; src = null }
        }
        val font = FontSpec(
            family = f?.str("family") ?: "sans-serif",
            src = src,
            size = (f?.num("size") ?: 32.0).toFloat().coerceIn(4f, 2000f),
            weight = (f?.int("weight") ?: 400).coerceIn(100, 900),
            italic = f?.bool("italic") ?: false,
        )
        return TextStyle(
            font = font,
            color = color(o["color"], BLACK, "$lid.color", warnings),
            align = when (o.str("align")) { "left" -> HAlign.LEFT; "right" -> HAlign.RIGHT; else -> HAlign.CENTER },
            valign = when (o.str("valign")) { "top" -> VAlign.TOP; "bottom" -> VAlign.BOTTOM; else -> VAlign.MIDDLE },
            autoShrink = o.bool("autoShrink") ?: true,
        )
    }

    private fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.int(k: String): Int? = (this[k] as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }
    private fun JsonObject.num(k: String): Double? = (this[k] as? JsonPrimitive)?.doubleOrNull
    private fun JsonObject.bool(k: String): Boolean? = (this[k] as? JsonPrimitive)?.booleanOrNull
}
