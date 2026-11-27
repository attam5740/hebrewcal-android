package com.hebrewcal.ui.reader

import com.hebrewcal.data.LearningPick.DAF
import com.hebrewcal.data.LearningPick.TEHILIM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SegmentStoreTest {
    private val day = LocalDate.of(2026, 11, 27)

    /** Stands in for the saved UiState: what matters is the content identity it carries. */
    private data class Shown(val mode: String, val contentId: Long)

    @Test fun aRestoredSegmentKeepsItsScrollKey() {
        val store = SegmentStore<Shown>()
        store.onDay(day)
        val left = Shown("tehillim", contentId = 3)
        store.save(TEHILIM, left)
        val back = store.restore(TEHILIM)!!
        assertEquals(SegmentState.scrollKey(left.mode, left.contentId), SegmentState.scrollKey(back.mode, back.contentId))
    }

    @Test fun aFreshLoadOfTheSameSegmentGetsANewScrollKey() {
        val ids = ContentIds()
        val first = ids.next()
        val second = ids.next()
        assertNotEquals(SegmentState.scrollKey("tehillim", first), SegmentState.scrollKey("tehillim", second))
        // Different segments never share a key either, whatever their ids.
        assertNotEquals(SegmentState.scrollKey("tehillim", 1), SegmentState.scrollKey("daf", 1))
    }

    @Test fun aNewDayDropsEverySavedSegment() {
        val store = SegmentStore<Shown>()
        assertTrue(store.onDay(day))
        store.save(TEHILIM, Shown("tehillim", 1)); store.save(DAF, Shown("daf", 2))
        assertTrue(store.onDay(day.plusDays(1)))
        assertNull(store.restore(TEHILIM)); assertNull(store.restore(DAF))
    }

    @Test fun theSameDayKeepsThem() {
        val store = SegmentStore<Shown>()
        store.onDay(day)
        store.save(TEHILIM, Shown("tehillim", 1))
        assertFalse(store.onDay(day))
        assertEquals(Shown("tehillim", 1), store.restore(TEHILIM))
    }

    @Test fun knowingTheDayLaterDoesNotCountAsANewDay() {
        // A plain intent: the day is learnt once preferences (the location) arrive.
        val store = SegmentStore<Shown>()
        store.dayIfUnknown(day)
        assertFalse(store.onDay(day))
        store.dayIfUnknown(day.plusDays(1))   // already known: unchanged
        assertEquals(day, store.day)
    }

    @Test fun droppingASegmentForgetsOnlyThatOne() {
        val store = SegmentStore<Shown>()
        store.onDay(day)
        store.save(TEHILIM, Shown("tehillim", 1)); store.save(DAF, Shown("daf", 2))
        store.drop(TEHILIM)
        assertNull(store.restore(TEHILIM))
        assertEquals(Shown("daf", 2), store.restore(DAF))
    }
}
