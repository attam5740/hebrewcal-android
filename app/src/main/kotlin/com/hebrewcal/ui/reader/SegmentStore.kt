package com.hebrewcal.ui.reader

import com.hebrewcal.data.LearningPick
import java.time.LocalDate

/**
 * What each learning segment showed when the reader left it, for one nightfall-advanced [day].
 * Moving to another day drops everything: the new day's portions open fresh.
 */
internal class SegmentStore<T> {
    private val saved = HashMap<LearningPick, T>()

    /** The day the saved segments belong to; null until known. */
    var day: LocalDate? = null
        private set

    /** Moves to [date]; true, with every saved segment dropped, when it differs from [day]. */
    fun onDay(date: LocalDate): Boolean {
        if (date == day) return false
        saved.clear()
        day = date
        return true
    }

    /** Learns the day without dropping anything (a plain intent, once the location is known). */
    fun dayIfUnknown(date: LocalDate) {
        if (day == null) day = date
    }

    fun save(pick: LearningPick, value: T) { saved[pick] = value }

    /** Forgets [pick]'s saved content (it is starting over). */
    fun drop(pick: LearningPick) { saved.remove(pick) }

    fun restore(pick: LearningPick): T? = saved[pick]
}

/** Hands out a new content identity for every fresh load (see ReaderViewModel.UiState.contentId). */
internal class ContentIds {
    private var last = 0L
    fun next(): Long = ++last
}
