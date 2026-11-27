package com.hebrewcal.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayOptionsTest {
    @Test fun tanyaHasLanguageOnly() =
        assertEquals(DisplayOptions(true, false, false, false, false), DisplayOptions.forMode("tanya"))

    @Test fun dafHasNikkudNotTeamim() {
        val o = DisplayOptions.forMode("daf")
        assertTrue(o.language && o.nikkud)
        assertFalse(o.teamim)
    }

    @Test fun onlyPortionHasTikkunAndAliyot() {
        for (m in listOf("tehillim", "haftarah", "tanya", "daf", "tefillah")) {
            val o = DisplayOptions.forMode(m)
            assertFalse(m, o.tikkun && m != "tefillah")
            assertFalse(m, o.aliyot)
        }
        assertEquals(DisplayOptions(true, true, true, true, true), DisplayOptions.forMode("parsha"))
    }

    @Test fun tehillimAndHaftarahHaveLanguageAndVocalization() {
        for (m in listOf("tehillim", "haftarah")) assertEquals(DisplayOptions(true, true, true, false, false), DisplayOptions.forMode(m))
    }
}
