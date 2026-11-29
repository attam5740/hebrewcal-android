package com.hebrewcal.ui.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartitionByAliyotTest {
    @Test fun opensPartitionedWhenTodaysAliyahIsKnown() = assertTrue(partitionByAliyot(null, 3))
    @Test fun plainWhenNoAliyah() = assertFalse(partitionByAliyot(null, null))
    @Test fun userChoiceWinsAfterwards() {
        assertFalse(partitionByAliyot(false, 3))
        assertTrue(partitionByAliyot(true, null))
    }
    @Test fun foldAliyotPartitionsEvenWithoutAnOpenAliyah() = assertTrue(partitionByAliyot(null, null, foldAliyot = true))
}
