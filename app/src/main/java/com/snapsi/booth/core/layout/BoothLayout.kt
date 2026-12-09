package com.snapsi.booth.core.layout

/** Parsed `.boothlayout` document (F09-layout-format). Colours are ARGB ints. */
data class BoothLayout(
    val formatVersion: Int,
    val id: String,
    val name: String,
    val canvas: Canvas,
    val print: PrintHints,
    val layers: List<Layer>,
    val tags: List<String>,
) {
    /** Shot count = distinct shot numbers across visible photo layers (F09; visible-only is our design). */
    val shotCount: Int get() = shotNumbers(layers).size

    val isThermal: Boolean
        get() = print.media.equals("80mm", true) || print.media.equals("58mm", true) || "thermal" in tags.map { it.lowercase() }

    /** Physical size in inches, e.g. "2.8 × 9.7 in" (F09 derived values). */
    fun physicalSizeInches(): Pair<Double, Double> = canvas.width.toDouble() / canvas.dpi to canvas.height.toDouble() / canvas.dpi

    companion object {
        fun shotNumbers(layers: List<Layer>): Set<Int> =
            layers.filterIsInstance<Layer.Photo>().filter { it.common.visible && it.shot >= 1 }.map { it.shot }.toSortedSet()
    }
}

data class Canvas(val width: Int, val height: Int, val dpi: Int = 300, val background: Int = WHITE)

data class PrintHints(val media: String? = null, val twoPerPage: Boolean = false, val sendToSecondPrinter: Boolean = false)

data class Shadow(val color: Int, val dx: Float, val dy: Float, val blur: Float)

data class Border(val width: Int, val color: Int)

data class Stroke(val width: Int, val color: Int)

data class FontSpec(val family: String = "sans-serif", val src: String? = null, val size: Float = 32f, val weight: Int = 400, val italic: Boolean = false)

enum class Fit { COVER, CONTAIN, STRETCH }
enum class HAlign { LEFT, CENTER, RIGHT }
enum class VAlign { TOP, MIDDLE, BOTTOM }
enum class ShapeKind { RECT, ELLIPSE }
/** Round D2 adds COUPLE_NAMES, HASHTAG and CUSTOM_TEXT (per-event strip texts). */
enum class FieldSource { DATE, DATETIME, EVENT_NAME, SESSION_ID, FILE_NAME, SURVEY_ANSWER, SIGNATURE, COUPLE_NAMES, HASHTAG, CUSTOM_TEXT }
enum class QrContent { SHARE_LINK, OFFLINE_LINK, CUSTOM }

data class LayerCommon(
    val id: String,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val rotation: Float = 0f,
    val z: Int = 0,
    val opacity: Float = 1f,
    val visible: Boolean = true,
    val shadow: Shadow? = null,
)

data class TextStyle(
    val font: FontSpec,
    val color: Int,
    val align: HAlign,
    val valign: VAlign,
    val autoShrink: Boolean,
)

sealed interface Layer {
    val common: LayerCommon

    data class Photo(
        override val common: LayerCommon,
        val shot: Int,
        val fit: Fit = Fit.COVER,
        val focusX: Float = 0.5f,
        val focusY: Float = 0.5f,
        val cornerRadius: Int = 0,
        val border: Border? = null,
    ) : Layer

    data class Image(override val common: LayerCommon, val src: String, val fit: Fit = Fit.STRETCH, val border: Border? = null) : Layer

    data class Text(override val common: LayerCommon, val text: String, val style: TextStyle) : Layer

    data class Shape(
        override val common: LayerCommon,
        val shape: ShapeKind,
        val fill: Int,
        val stroke: Stroke?,
        val cornerRadius: Int,
    ) : Layer

    data class Field(
        override val common: LayerCommon,
        val source: FieldSource,
        val answerIndex: Int?,
        val format: String?,
        val placeholder: String,
        val style: TextStyle,
    ) : Layer

    data class Qr(
        override val common: LayerCommon,
        val content: QrContent,
        val value: String?,
        val foreground: Int,
        val background: Int,
        val errorCorrection: Char,
        val quietZone: Int,
    ) : Layer
}

const val WHITE = 0xFFFFFFFF.toInt()
const val BLACK = 0xFF000000.toInt()
const val TRANSPARENT = 0
