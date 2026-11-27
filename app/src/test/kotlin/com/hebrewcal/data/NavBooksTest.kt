package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavBooksTest {
    @Test fun prophetsAreTwentyOneBooks() {
        assertEquals(21, NavBooks.PROPHETS.sumOf { it.books.size })
        assertEquals(listOf(6, 3, 12), NavBooks.PROPHETS.map { it.books.size })
    }

    @Test fun refsAreBookDotChapterForProphetsAndSpacedForTanya() {
        val sam = NavBooks.PROPHETS[0].books[2]
        assertEquals("I Samuel.31", NavBooks.prophetRef(sam, 31))
        assertEquals("Tanya, Part I; Likkutei Amarim 4", NavBooks.tanyaRef(NavBooks.TANYA[0], 4))
    }

    @Test fun tanyaChapterCountsMatchSefaria() {
        assertEquals(listOf(53, 12, 12, 32, 9), NavBooks.TANYA.map { it.chapters })
    }

    @Test fun locateProphetFromHaftarahAndChapterRefs() {
        assertEquals(Triple(2, 3, 1), NavBooks.locateProphet("Obadiah.1.1-1.21"))
        assertEquals(Triple(0, 2, 1), NavBooks.locateProphet("I_Samuel.1"))
        assertEquals(Triple(0, 3, 12), NavBooks.locateProphet("II Samuel 12:1-25"))
        assertEquals(Triple(1, 0, 40), NavBooks.locateProphet("Isaiah.40.1-26"))
    }

    @Test fun locateProphetDoesNotConfuseOneAndTwoOfABook() {
        assertEquals(Triple(0, 4, 18), NavBooks.locateProphet("I Kings.18"))
        assertEquals(Triple(0, 5, 4), NavBooks.locateProphet("II Kings.4"))
    }

    @Test fun locateProphetRejectsOtherBooks() {
        assertNull(NavBooks.locateProphet("Genesis.1"))
        assertNull(NavBooks.locateProphet(""))
    }

    @Test fun locateTanyaReadsPartAndChapter() {
        assertEquals(0 to 4, NavBooks.locateTanya("Tanya, Part I; Likkutei Amarim 4:35-4:40"))
        assertEquals(4 to 4, NavBooks.locateTanya("Tanya, Part V; Kuntres Acharon 4:35"))
        assertEquals(1 to 12, NavBooks.locateTanya("Tanya, Part II; Shaar HaYichud VehaEmunah 12"))
    }

    @Test fun locateTanyaTitledNodeIsChapterOne() {
        assertEquals(0 to 1, NavBooks.locateTanya("Tanya, Part I; Likkutei Amarim, Compiler's Foreword 9"))
    }

    @Test fun locateTanyaRejectsOtherRefs() {
        assertNull(NavBooks.locateTanya("Psalms.1"))
    }

    @Test fun talmudHasSixSedarimInOrder() {
        assertEquals(listOf("Zeraim", "Moed", "Nashim", "Nezikin", "Kodashim", "Taharot"), NavBooks.TALMUD.map { it.en })
        assertEquals(listOf(1, 12, 7, 8, 11, 1), NavBooks.TALMUD.map { it.books.size })
        // Every unit of the cycle once: the 37 tractates plus Shekalim, Kinnim, Middot are among them.
        assertEquals(DafSequence.units.size, NavBooks.TALMUD.sumOf { it.books.size })
    }

    @Test fun talmudDialsRunOverEachUnitsRange() {
        val kodashim = NavBooks.TALMUD[4].books
        val arakhin = kodashim.first { it.en == "Arakhin" }
        assertEquals(2..34, arakhin.first..arakhin.chapters)
        val tamid = kodashim.first { it.en == "Tamid" }
        assertEquals(25..33, tamid.first..tamid.chapters)
        assertEquals(1..3, kodashim.first { it.en == "Kinnim" }.let { it.first..it.chapters })
        assertEquals(DafSequence.indicesFor("Arakhin 10"), DafSequence.indicesFor(NavBooks.talmudRef(arakhin, 10)))
    }

    @Test fun locateDafFindsArakhin() {
        assertEquals(4 to 4, NavBooks.locateDaf("Arakhin 10a"))
        assertEquals(4 to 8, NavBooks.locateDaf("Mishnah Kinnim 2:1-3:1"))
        assertEquals(1 to 3, NavBooks.locateDaf("Jerusalem Talmud Shekalim 1:1"))
        assertNull(NavBooks.locateDaf("Genesis 1"))
    }
}
