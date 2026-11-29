package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderWindowTanyaTest {
    private val part1 = "Tanya, Part I; Likkutei Amarim"
    private val part2 = "Tanya, Part II; Shaar HaYichud VehaEmunah"

    private fun window(book: String, first: Int, last: Int = first) = ReaderWindow(
        bookEn = book, chapters = (first..last).map { Chapter(it, listOf(Verse(1, "א", "a"))) },
        firstChapter = first, lastChapter = last, firstPartial = false, lastPartial = false
    )

    @Test fun refForUsesASpaceForTanyaAndADotForTheTorah() {
        assertEquals("$part1 4", ReaderWindows.refFor(part1, 4))
        assertEquals("Genesis.4", ReaderWindows.refFor("Genesis", 4))
    }

    @Test fun fromRefReadsATanyaChapter() {
        val text = SefariaText("", listOf(Chapter(4, listOf(Verse(1, "א", "a")))))
        val w = ReaderWindows.fromRef("$part1 4", text)
        assertEquals(part1, w.bookEn)
        assertEquals(4, w.firstChapter)
        assertEquals(4, w.lastChapter)
        assertEquals(false, w.lastPartial)
    }

    @Test fun aMidChapterLessonHasPartialEdges() {
        // Today's Tanya Yomi lesson: the rest of chapter 12 and the start of 13 come next/before.
        val text = SefariaText("", listOf(Chapter(12, listOf(Verse(3, "א", "a"))), Chapter(13, listOf(Verse(1, "א", "a")))))
        val w = ReaderWindows.fromRef("$part1 12:3-13:5", text)
        assertEquals(part1, w.bookEn)
        assertEquals(true, w.firstPartial)
        assertEquals(true, w.lastPartial)
        assertEquals(part1 to 13, ReaderWindows.nextFetch(w))
        assertEquals(part1 to 12, ReaderWindows.prevFetch(w))
    }

    @Test fun aLessonFromAChaptersStartIsNotPartialAtTheTop() {
        val text = SefariaText("", listOf(Chapter(4, listOf(Verse(1, "א", "a")))))
        val w = ReaderWindows.fromRef("$part1 4:1-4:9", text)
        assertEquals(false, w.firstPartial)
        assertEquals(true, w.lastPartial)
        assertEquals(true, ReaderWindows.fromRef("$part1 4:6", text).lastPartial)
    }

    @Test fun nextAndPreviousChapterWithinAPart() {
        val w = window(part1, 4)
        assertEquals(part1 to 5, ReaderWindows.nextFetch(w))
        assertEquals(part1 to 3, ReaderWindows.prevFetch(w))
    }

    @Test fun nextCrossesFromOnePartToTheNext() {
        assertEquals(part2 to 1, ReaderWindows.nextFetch(window(part1, 53)))
    }

    @Test fun previousCrossesBackToTheLastChapterOfThePartBefore() {
        assertEquals(part1 to 53, ReaderWindows.prevFetch(window(part2, 1)))
    }

    @Test fun theBooksEndStopsTheWindow() {
        assertNull(ReaderWindows.prevFetch(window(part1, 1)))
        assertNull(ReaderWindows.nextFetch(window("Tanya, Part V; Kuntres Acharon", 9)))
    }

    @Test fun theTorahStillCrossesBooks() {
        assertEquals("Exodus" to 1, ReaderWindows.nextFetch(window("Genesis", 50)))
    }
}

class ReaderWindowProphetsTest {
    private fun window(book: String, first: Int, last: Int = first, lastPartial: Boolean = false) = ReaderWindow(
        bookEn = book, chapters = (first..last).map { Chapter(it, listOf(Verse(1, "א", "a"))) },
        firstChapter = first, lastChapter = last, firstPartial = false, lastPartial = lastPartial
    )

    @Test fun aOneChapterBookContinuesIntoTheNextProphet() {
        // This week's haftarah is Obadiah, which has a single chapter.
        assertEquals("Jonah" to 1, ReaderWindows.nextFetch(window("Obadiah", 1)))
        assertEquals("Amos" to 9, ReaderWindows.prevFetch(window("Obadiah", 1)))
    }

    @Test fun chaptersWithinAProphetStepByOne() {
        assertEquals("Isaiah" to 41, ReaderWindows.nextFetch(window("Isaiah", 40)))
        assertEquals("Isaiah" to 39, ReaderWindows.prevFetch(window("Isaiah", 40)))
    }

    @Test fun theEndOfABookRunsIntoTheNext() {
        assertEquals("II Samuel" to 1, ReaderWindows.nextFetch(window("I Samuel", 31)))
        assertEquals("Isaiah" to 1, ReaderWindows.nextFetch(window("II Kings", 25)))
        assertEquals("Hosea" to 1, ReaderWindows.nextFetch(window("Ezekiel", 48)))
    }

    @Test fun theProphetsStartAndEndStopTheWindow() {
        assertNull(ReaderWindows.prevFetch(window("Joshua", 1)))
        assertNull(ReaderWindows.nextFetch(window("Malachi", 3)))
    }

    @Test fun anUnderscoredBookNameIsRead() {
        val text = SefariaText("", listOf(Chapter(5, listOf(Verse(1, "א", "a")))))
        assertEquals("I Samuel", ReaderWindows.fromRef("I_Samuel.5.1-5.10", text).bookEn)
    }

    @Test fun eachChapterKnowsItsBookAcrossABookBoundary() {
        // Obadiah 1 then Jonah 1-2: the chapter number resets where the book changes.
        val w = ReaderWindow(
            bookEn = "Jonah", firstBookEn = "Obadiah",
            chapters = listOf(1, 1, 2).map { Chapter(it, listOf(Verse(1, "א", "a"))) },
            firstChapter = 1, lastChapter = 2, firstPartial = false, lastPartial = false
        )
        assertEquals(listOf("Obadiah", "Jonah", "Jonah"), ReaderWindows.booksOf(w))
        assertEquals(listOf("Isaiah", "Isaiah"), ReaderWindows.booksOf(window("Isaiah", 40, 41)))
    }

    @Test fun aPartialLastChapterIsRefetchedFirst() {
        assertEquals("Obadiah" to 1, ReaderWindows.nextFetch(window("Obadiah", 1, lastPartial = true)))
    }
}
