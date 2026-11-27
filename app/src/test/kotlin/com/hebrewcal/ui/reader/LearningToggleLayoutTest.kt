package com.hebrewcal.ui.reader

import com.hebrewcal.ui.reader.LearningToggleLayout.Mode
import org.junit.Assert.assertEquals
import org.junit.Test

class LearningToggleLayoutTest {
    private val full5 = List(5) { 60f }

    @Test fun fitsFullWhenRoomy() {
        assertEquals(Mode.FULL, LearningToggleLayout.mode(1000f, full5, 24f, 16f))
    }

    @Test fun shrinksBeforeDroppingLabels() {
        val at14 = List(5) { 80f }
        val at11 = List(5) { 60f }
        assertEquals(Mode.SHRUNK, LearningToggleLayout.mode(470f, at14, 24f, 16f, at11))
    }

    @Test fun glyphOnlyWhenEvenSmallLabelsDoNotFit() {
        val at14 = List(5) { 80f }
        val at11 = List(5) { 60f }
        assertEquals(Mode.GLYPH_ONLY, LearningToggleLayout.mode(250f, at14, 24f, 16f, at11))
    }

    @Test fun singleSegmentIsFull() {
        assertEquals(Mode.FULL, LearningToggleLayout.mode(300f, listOf(80f), 24f, 16f, listOf(60f)))
    }
}
