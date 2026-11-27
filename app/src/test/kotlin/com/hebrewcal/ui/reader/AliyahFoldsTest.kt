package com.hebrewcal.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AliyahFoldsTest {
    private val aliyot = (1..7).toList()   // section 0 is a leading chapter

    @Test fun onlyTodaysAliyahStartsOpen() {
        assertEquals(setOf(1, 3, 4, 5, 6, 7), AliyahFolds.initialFolded(9, aliyot, 1))
    }

    @Test fun extensionChaptersNeverFold() {
        val folded = AliyahFolds.initialFolded(9, aliyot, 0)
        assertEquals(false, 0 in folded)
        assertEquals(false, 8 in folded)
    }

    @Test fun navigatorOpenFoldsNothing() {
        assertEquals(emptySet<Int>(), AliyahFolds.initialFolded(9, aliyot, null))
        assertNull(AliyahFolds.scrollTarget(aliyot, null))
    }

    @Test fun scrollTargetIsTodaysAliyah() {
        assertEquals(3, AliyahFolds.scrollTarget(aliyot, 2))
    }
}
