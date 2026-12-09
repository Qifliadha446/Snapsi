package com.snapsi.booth.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measured
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.VerticalAlignmentLine
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * Phone polish round: guest screens never scroll. FitColumn is a Column that, when its content is taller than the
 * screen (small phone, large font scale), scales the whole block down uniformly instead of cutting it off.
 *
 *  - Children without weight are measured once at full width with unbounded height (like Column).
 *  - Weighted children (previews, pagers) share what is left but keep at least [minFlex] together; they are what
 *    shrinks first.
 *  - Only if fixed content + [minFlex] still doesn't fit is everything scaled by s = available / needed, never
 *    below [minScale] (so 64 dp pills stay ≥ 48 dp on phones; tablets keep ≥ 64 dp). Scaled content is drawn on
 *    a graphics layer, so touch targets scale with it and hit-testing stays correct.
 * Each child is measured exactly once (no intrinsics, no subcomposition), so lazy lists and pagers are safe.
 */

private data class FitData(var weight: Float = 0f, var fill: Boolean = true, var align: Alignment.Horizontal? = null)

private class FitWeight(val weight: Float, val fill: Boolean) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any =
        ((parentData as? FitData) ?: FitData()).also { it.weight = weight; it.fill = fill }
}

private class FitAlign(val align: Alignment.Horizontal) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any =
        ((parentData as? FitData) ?: FitData()).also { it.align = align }
}

/** ColumnScope for [FitColumn]: weight and horizontal align work as in Column; alignBy is not used by guest screens. */
private object FitColumnScope : ColumnScope {
    override fun Modifier.weight(weight: Float, fill: Boolean): Modifier {
        require(weight > 0f) { "invalid weight $weight; must be greater than zero" }
        return this.then(FitWeight(weight, fill))
    }
    override fun Modifier.align(alignment: Alignment.Horizontal): Modifier = this.then(FitAlign(alignment))
    override fun Modifier.alignBy(alignmentLine: VerticalAlignmentLine): Modifier = this
    override fun Modifier.alignBy(alignmentLineBlock: (Measured) -> Int): Modifier = this
}

/** Pure fit maths (unit-tested): the scale that makes [needed] px fit in [available] px, floored at [minScale]. */
object FitMath {
    fun scale(available: Int, needed: Int, minScale: Float): Float =
        if (needed <= available || needed <= 0) 1f else (available.toFloat() / needed).coerceIn(minScale, 1f)
}

@Composable
fun FitColumn(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    minScale: Float = 0.75f,
    minFlex: Dp = 160.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val policy = remember(verticalArrangement, horizontalAlignment, minScale, minFlex) {
        androidx.compose.ui.layout.MeasurePolicy { measurables, constraints ->
            val maxW = constraints.maxWidth
            val bounded = constraints.hasBoundedHeight
            val maxH = constraints.maxHeight
            val gap = verticalArrangement.spacing.roundToPx()
            val data = measurables.map { (it.parentData as? FitData) ?: FitData() }
            val placeables = arrayOfNulls<Placeable>(measurables.size)
            val loose = Constraints(maxWidth = maxW)
            var fixed = 0
            measurables.forEachIndexed { i, m ->
                if (data[i].weight == 0f) placeables[i] = m.measure(loose).also { fixed += it.height }
            }
            val gaps = gap * (measurables.size - 1).coerceAtLeast(0)
            val totalWeight = data.sumOf { it.weight.toDouble() }.toFloat()
            val flexMin = if (totalWeight > 0f) minFlex.roundToPx() else 0
            val scale = if (bounded) FitMath.scale(maxH, fixed + gaps + flexMin, minScale) else 1f
            // Virtual (unscaled) height the content is laid out in.
            val virtualH = if (bounded) (maxH / scale).toInt() else Constraints.Infinity
            val left = if (bounded) (virtualH - fixed - gaps).coerceAtLeast(0) else 0
            measurables.forEachIndexed { i, m ->
                val d = data[i]
                if (d.weight > 0f) {
                    val h = if (bounded) (left * d.weight / totalWeight).roundToInt() else 0
                    placeables[i] = m.measure(Constraints(maxWidth = maxW, minHeight = if (d.fill) h else 0, maxHeight = h))
                }
            }
            val ps = placeables.map { it!! }
            val usedH = ps.sumOf { it.height } + gaps
            val layoutH = if (bounded) maxH else usedH
            val sizes = IntArray(ps.size) { ps[it].height }
            val ys = IntArray(ps.size)
            // Arrangement.spacedBy clamps positions into totalSize (items would overlap when content still
            // overflows at minScale), so arrange in the larger of the two; on overflow the content is top-aligned.
            with(verticalArrangement) { arrange(if (bounded) maxOf(virtualH, usedH) else usedH, sizes, ys) }
            val offsetX = ((maxW - maxW * scale) / 2f).roundToInt()
            layout(maxW, layoutH) {
                ps.forEachIndexed { i, p ->
                    val align = data[i].align ?: horizontalAlignment
                    val x = align.align(p.width, maxW, layoutDirection)
                    if (scale == 1f) {
                        p.place(x, ys[i])
                    } else {
                        p.placeWithLayer(offsetX + (x * scale).roundToInt(), (ys[i] * scale).roundToInt()) {
                            scaleX = scale; scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                    }
                }
            }
        }
    }
    Layout(content = { FitColumnScope.content() }, modifier = modifier, measurePolicy = policy)
}
