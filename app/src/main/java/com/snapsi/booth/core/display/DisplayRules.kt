package com.snapsi.booth.core.display

import com.snapsi.booth.core.event.DisplayConfig

/** A media item as the display rules see it (kind names as stored in the media table). */
data class DisplayItem(val id: Long, val sessionId: String, val kind: String, val createdAt: Long)

/**
 * F30 display filter, applied to the guest gallery (F26), session review (F23) and slideshows (F34).
 * Content types map to media kinds: prints → printComposite, singles → single, GIFs → gif (GIF mode),
 * clips → boomerangGif (boomerang mode; the 360/slow-motion clips of F11 are not built), videos → video.
 * The MP4 versions of GIFs/boomerangs are download copies and are not shown separately.
 */
object DisplayRules {
    const val KIND_PRINT = "printComposite"
    const val KIND_SINGLE = "single"
    const val KIND_GIF = "gif"
    const val KIND_BOOMERANG_GIF = "boomerangGif"
    const val KIND_VIDEO = "video"

    fun kinds(d: DisplayConfig): Set<String> = buildSet {
        if (d.prints) add(KIND_PRINT)
        if (d.singles) add(KIND_SINGLE)
        if (d.gifs) add(KIND_GIF)
        if (d.clips) add(KIND_BOOMERANG_GIF)
        if (d.videos) add(KIND_VIDEO)
    }

    fun visible(item: DisplayItem, d: DisplayConfig, now: Long): Boolean =
        item.kind in kinds(d) && (d.lastHours <= 0 || item.createdAt >= now - d.lastHours * 3_600_000L)

    fun <T> filter(items: List<T>, d: DisplayConfig, now: Long, view: (T) -> DisplayItem): List<T> =
        items.filter { visible(view(it), d, now) }

    /** Sessions newest first, each with its visible items in their stored order. */
    fun <T> sessions(items: List<T>, d: DisplayConfig, now: Long, view: (T) -> DisplayItem): List<Pair<String, List<T>>> =
        filter(items, d, now, view)
            .groupBy { view(it).sessionId }
            .map { (sid, list) -> sid to list }
            .sortedByDescending { (_, list) -> list.maxOf { view(it).createdAt } }

    /** Toggling one type off is refused when it is the last one selected (F30: at least one must stay). */
    fun canTurnOff(d: DisplayConfig, flag: (DisplayConfig) -> Boolean): Boolean =
        !flag(d) || listOf(d.prints, d.singles, d.gifs, d.clips, d.videos).count { it } > 1
}
