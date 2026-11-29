package com.hebrewcal.ui.reader

import kotlin.math.sign

/**
 * Decides when dragging past the end of the reader's text means "load the next/previous chapter".
 * A flick or a stray touch at the edge must not: the finger has to be pulled against the edge, in one
 * direction, and one pull loads one chapter (the next needs the finger lifted first). The top asks for a
 * longer pull ([upThresholdPx]) than the bottom ([thresholdPx]): the reader often rests at the top, where
 * any downward drag would otherwise count.
 *
 * Fed from the list's nested-scroll drag deltas: [onDrag] for each, [release] when the finger lifts.
 */
internal class EdgePull(private val thresholdPx: Float, private val upThresholdPx: Float = thresholdPx) {
    private var pull = 0f
    private var armed = true

    /** +1: extend down (drag up at the bottom), -1: extend up (drag down at the top), 0: nothing yet. */
    fun onDrag(consumedY: Float, availableY: Float, atTop: Boolean, atBottom: Boolean): Int {
        // The list is still moving under the finger: it has not reached the edge, so nothing is pulled.
        if (consumedY != 0f) { pull = 0f; return 0 }
        if (availableY == 0f) return 0
        if (pull != 0f && sign(availableY) != sign(pull)) pull = 0f
        pull += availableY
        val result = when {
            pull <= -thresholdPx && atBottom -> 1
            pull >= upThresholdPx && atTop -> -1
            else -> 0
        }
        if (result == 0) return 0
        pull = 0f
        if (!armed) return 0
        armed = false
        return result
    }

    /** The finger lifted: the next pull starts from nothing and may load again. */
    fun release() { pull = 0f; armed = true }
}

/**
 * Where the reader's list scrolls after [added] sections were prepended above the one on screen, so the
 * text stays put. Before the prepend the list began with the EdgeLoading item, then the special link rows
 * if [linkRows], then the sections; after it EdgeLoading is gone. [first] was the first visible item: on
 * the EdgeLoading item or the link rows the old first section is the target; past them every item moves
 * by [added] less the EdgeLoading item.
 */
internal fun prependScrollTarget(first: Int, added: Int, linkRows: Boolean): Int {
    val top = if (linkRows) 1 else 0
    return if (first <= top) added + top else first + added - 1
}
