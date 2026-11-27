package com.hebrewcal.ui.reader

import com.hebrewcal.data.LearningPick.DAF
import com.hebrewcal.data.LearningPick.HAFTARAH
import com.hebrewcal.data.LearningPick.PORTION
import com.hebrewcal.data.LearningPick.TANYA
import com.hebrewcal.data.LearningPick.TEHILIM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentStateTest {
    @Test fun keepsActiveWhenStillPicked() {
        val s = SegmentState(listOf(TEHILIM, PORTION, HAFTARAH), PORTION).withPicks(listOf(PORTION, HAFTARAH))
        assertEquals(PORTION, s.active)
        assertEquals(listOf(PORTION, HAFTARAH), s.picks)
    }

    @Test fun disablingActiveSegmentSelectsNeighbour() {
        val s = SegmentState(listOf(TEHILIM, PORTION, HAFTARAH), PORTION)
        // The segment that slides into its place.
        assertEquals(HAFTARAH, s.withPicks(listOf(TEHILIM, HAFTARAH)).active)
        // The last one removed: the previous segment.
        assertEquals(PORTION, SegmentState(listOf(TEHILIM, PORTION, HAFTARAH), HAFTARAH).withPicks(listOf(TEHILIM, PORTION)).active)
    }

    @Test fun emptyPicksHaveNoActive() {
        assertNull(SegmentState(listOf(TEHILIM), TEHILIM).withPicks(emptyList()).active)
        assertNull(SegmentState(emptyList(), null).active)
    }

    @Test fun addingAPickKeepsActive() {
        val s = SegmentState(listOf(TEHILIM, TANYA), TANYA).withPicks(listOf(TEHILIM, PORTION, TANYA))
        assertEquals(TANYA, s.active)
    }

    @Test fun noActiveStaysNone() =
        assertNull(SegmentState(listOf(TEHILIM), null).withPicks(listOf(TEHILIM, PORTION)).active)

    @Test fun activeOutsidePicksIsDropped() = assertNull(SegmentState(listOf(TEHILIM), TANYA).active)

    @Test fun segmentFailureDoesNotBlockOthers() {
        val s = SegmentState(listOf(TEHILIM, PORTION), TEHILIM)
            .withResult(TEHILIM, ok = false)
            .withResult(PORTION, ok = true)
        assertTrue(s.failed(TEHILIM))
        assertFalse(s.failed(PORTION))
        // Both stay selectable; a failure is that segment's own, never the reader's.
        assertEquals(PORTION, s.select(PORTION).active)
        assertEquals(TEHILIM, s.select(PORTION).select(TEHILIM).active)
        assertTrue(s.select(PORTION).failed(TEHILIM))
        // A later success clears it.
        assertFalse(s.withResult(TEHILIM, ok = true).failed(TEHILIM))
    }

    @Test fun selectIgnoresAnUnpickedSegment() =
        assertEquals(TEHILIM, SegmentState(listOf(TEHILIM), TEHILIM).select(TANYA).active)

    @Test fun openingPickPrefersTheIntentsSegment() =
        assertEquals(DAF, SegmentState.openingPick("learning", "DAF", listOf(TEHILIM)))

    @Test fun openingPickIsTheFirstEnabled() {
        assertEquals(PORTION, SegmentState.openingPick("learning", null, listOf(PORTION, DAF)))
        assertEquals(TEHILIM, SegmentState.openingPick("learning", "bogus", listOf(TEHILIM, DAF)))
    }

    @Test fun legacyChitasOpensItsFirstEnabledPart() {
        assertEquals(PORTION, SegmentState.openingPick("chitas", null, listOf(TEHILIM, PORTION, TANYA)))
        assertEquals(TANYA, SegmentState.openingPick("chitas", null, listOf(HAFTARAH, TANYA)))
        assertEquals(HAFTARAH, SegmentState.openingPick("chitas", null, listOf(HAFTARAH, DAF)))
        assertEquals(PORTION, SegmentState.openingPick("chitas", null, emptyList()))
    }

    @Test fun noPicksStillOpensSomething() =
        assertEquals(TEHILIM, SegmentState.openingPick("learning", null, emptyList()))

    @Test fun plainModesMapToTheirSegment() {
        assertEquals(TEHILIM, SegmentState.pickForMode("tehillim"))
        assertEquals(PORTION, SegmentState.pickForMode("parsha"))
        assertEquals(HAFTARAH, SegmentState.pickForMode("haftarah"))
        assertEquals(TANYA, SegmentState.pickForMode("tanya"))
        assertEquals(DAF, SegmentState.pickForMode("daf"))
        assertNull(SegmentState.pickForMode("tefillah"))
        assertEquals("parsha", SegmentState.modeFor(PORTION))
    }
}
