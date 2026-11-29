package com.hebrewcal.ui.reader

import com.hebrewcal.ui.reader.LearningToggleLayout.Mode
import org.junit.Assert.assertEquals
import org.junit.Test

class LearningToggleLayoutTest {
    private val full5 = List(5) { 60f }

    @Test fun fitsFullWhenRoomy() {
        assertEquals(Mode.FULL, LearningToggleLayout.mode(1000f, full5, 24f, 16f))
    }

    @Test fun labelsGoUnderTheGlyphsWhenTheyDoNotFitInline() {
        val inline = List(5) { 80f }
        val small = List(5) { 50f }
        // Inline needs 5 * (24 + 80) + 16 = 536; stacked needs 5 * 50 + 16 = 266.
        assertEquals(Mode.STACKED, LearningToggleLayout.mode(470f, inline, 24f, 16f, small))
    }

    @Test fun aStackedSegmentIsAsWideAsItsGlyphAtLeast() {
        val inline = List(5) { 80f }
        val small = List(5) { 10f }
        // The glyph (24) is wider than the small label: 5 * 24 + 16 = 136.
        assertEquals(Mode.STACKED, LearningToggleLayout.mode(140f, inline, 24f, 16f, small))
        assertEquals(Mode.GLYPH_ONLY, LearningToggleLayout.mode(130f, inline, 24f, 16f, small))
    }

    @Test fun glyphOnlyWhenEvenSmallLabelsDoNotFit() {
        val inline = List(5) { 80f }
        val small = List(5) { 60f }
        assertEquals(Mode.GLYPH_ONLY, LearningToggleLayout.mode(250f, inline, 24f, 16f, small))
    }

    @Test fun singleSegmentIsFull() {
        assertEquals(Mode.FULL, LearningToggleLayout.mode(300f, listOf(80f), 24f, 16f, listOf(60f)))
    }
}
