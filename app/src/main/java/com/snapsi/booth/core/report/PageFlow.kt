package com.snapsi.booth.core.report

/**
 * Vertical layout cursor for multi-page reports (V1: the PDF report continues on extra pages instead of
 * cutting off). Pure, so the page-break rule is unit-tested.
 */
class PageFlow(private val top: Float, private val bottom: Float) {
    var y: Float = top
    var page: Int = 1
        private set

    /** Makes room for a block of height [dy]; returns true when it had to start a new page first. */
    fun reserve(dy: Float): Boolean {
        if (y + dy <= bottom || y <= top) return false
        page++
        y = top
        return true
    }

    fun advance(dy: Float) { y += dy }
}
