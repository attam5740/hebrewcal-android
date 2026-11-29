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

    @Test fun aliyahOutsideWindowIsIgnored() {
        val partial = listOf(-1, 1, 2, -1)
        assertEquals(setOf(2), AliyahFolds.initialFolded(4, partial, 1))
        assertNull(AliyahFolds.scrollTarget(partial, 0))
    }

    @Test fun unknownOpenAliyahFoldsEveryAliyah() {
        assertEquals(aliyot.toSet(), AliyahFolds.initialFolded(9, aliyot, 9))
        assertNull(AliyahFolds.scrollTarget(aliyot, 9))
    }

    @Test fun foldAllOpensOnlyTheFirstAliyah() {
        assertEquals(setOf(1, 2, 3), AliyahFolds.initialFolded(5, listOf(0, 1, 2, 3), null, foldAll = true))
    }

    @Test fun foldAllSkipsAliyotOutsideTheWindow() {
        assertEquals(setOf(3), AliyahFolds.initialFolded(4, listOf(-1, 2, 3), null, foldAll = true))
    }
}
