package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderWindowTest {
    private fun ch(n: Int, verses: Int, from: Int = 1) =
        Chapter(n, (from until from + verses).map { Verse(it, "he$it", "en$it") })

    @Test fun parshaRefWithPartialEdges() {
        val w = ReaderWindows.fromRef("Genesis.1.1-6.8", SefariaText("x", listOf(ch(1, 31), ch(2, 25), ch(3, 24), ch(4, 26), ch(5, 32), ch(6, 8))))
        assertEquals("Genesis", w.bookEn); assertEquals(1, w.firstChapter); assertEquals(6, w.lastChapter)
        assertEquals(false, w.firstPartial)   // starts at 1:1
        assertEquals(true, w.lastPartial)     // 6:8 is not the end of chapter 6 (22 verses)
    }

    @Test fun wholeChapterRangeIsNotPartial() {
        val w = ReaderWindows.fromRef("Psalms.1-9", SefariaText("x", (1..9).map { ch(it, 5) }))
        assertEquals(false, w.firstPartial); assertEquals(false, w.lastPartial)
    }

    @Test fun partialTailRefetchesItself() {
        val w = ReaderWindows.fromRef("Genesis.1.1-6.8", SefariaText("x", listOf(ch(6, 8))))
        assertEquals("Genesis" to 6, ReaderWindows.nextFetch(w))
        val w2 = ReaderWindows.appended(w, "Genesis", ch(6, 22))
        assertEquals(false, w2.lastPartial); assertEquals(22, w2.chapters.last().verses.size)
        assertEquals("Genesis" to 7, ReaderWindows.nextFetch(w2))
    }

    @Test fun torahChainsAcrossBooksAndEndsAtDeuteronomy() {
        val gen50 = ReaderWindows.fromRef("Genesis.50", SefariaText("x", listOf(ch(50, 26))))
        assertEquals("Exodus" to 1, ReaderWindows.nextFetch(gen50))
        val deut34 = ReaderWindows.fromRef("Deuteronomy.34", SefariaText("x", listOf(ch(34, 12))))
        assertNull(ReaderWindows.nextFetch(deut34))
        val ex1 = ReaderWindows.fromRef("Exodus.1", SefariaText("x", listOf(ch(1, 22))))
        assertEquals("Genesis" to 50, ReaderWindows.prevFetch(ex1))
    }

    @Test fun psalmsStopAtBothEnds() {
        assertNull(ReaderWindows.nextFetch(ReaderWindows.fromRef("Psalms.150", SefariaText("x", listOf(ch(150, 6))))))
        assertNull(ReaderWindows.prevFetch(ReaderWindows.fromRef("Psalms.1", SefariaText("x", listOf(ch(1, 6))))))
    }

    @Test fun prependKeepsOrderAndFirstBook() {
        val ex1 = ReaderWindows.fromRef("Exodus.1", SefariaText("x", listOf(ch(1, 22))))
        val w = ReaderWindows.prepended(ex1, "Genesis", ch(50, 26))
        assertEquals(listOf(50, 1), w.chapters.map { it.number })
        assertEquals("Genesis", w.firstBookEn); assertEquals("Exodus", w.bookEn)
        assertEquals("Genesis" to 49, ReaderWindows.prevFetch(w))
    }

    @Test fun tikkunRangeCoversTheWindow() {
        val w = ReaderWindows.fromRef("Genesis.1.1-6.8", SefariaText("x", listOf(ch(5, 32), ch(6, 8))))
        assertEquals("Genesis.5.1-6.8", ReaderWindows.torahRange(w))
        assertNull(ReaderWindows.torahRange(ReaderWindows.fromRef("Psalms.3", SefariaText("x", listOf(ch(3, 9))))))
    }

    @Test fun singleChapterVerseRangeMarksPartialEdges() {
        val w = ReaderWindows.fromRef("Psalms.119.1-96", SefariaText("x", listOf(ch(119, 96))))
        assertEquals(119, w.firstChapter); assertEquals(119, w.lastChapter)
        assertEquals(false, w.firstPartial); assertEquals(true, w.lastPartial)
        assertEquals("Psalms" to 119, ReaderWindows.nextFetch(w))
        val w2 = ReaderWindows.fromRef("Psalms.119.97-176", SefariaText("x", listOf(ch(119, 80, from = 97))))
        assertEquals(true, w2.firstPartial); assertEquals(true, w2.lastPartial)
        assertEquals("Psalms" to 119, ReaderWindows.prevFetch(w2))
    }

    /**
     * `fromRef` marks any verse-bounded end partial, because a chapter's true length is
     * unknown offline — so a ref that happens to stop on the chapter's last verse
     * (Genesis.6.9-11.32; chapter 11 really does end at 32) refetches that chapter to
     * identical content. The window does not grow, but the partial flag clears, which is
     * what lets ReaderViewModel.extend detect "no growth" and continue to chapter 12 in
     * the same gesture instead of leaving a spinner and no new text.
     */
    @Test fun partialTailThatWasAlreadyCompleteDoesNotGrow() {
        val w = ReaderWindows.fromRef("Genesis.6.9-11.32", SefariaText("x", listOf(ch(11, 32))))
        assertEquals(true, w.lastPartial)
        assertEquals("Genesis" to 11, ReaderWindows.nextFetch(w))
        val w2 = ReaderWindows.appended(w, "Genesis", ch(11, 32))
        assertEquals(false, w2.lastPartial)                        // partial flag cleared
        assertEquals(w.chapters.size, w2.chapters.size)            // no chapter added
        assertEquals(32, w2.chapters.last().verses.size)           // and no verse added
        assertEquals("Genesis" to 12, ReaderWindows.nextFetch(w2)) // the retry reaches real new text
    }

    /** Same at the head: a start verse of 1 is not partial, so no wasted refetch. */
    @Test fun partialHeadThatWasAlreadyCompleteDoesNotGrow() {
        val w = ReaderWindows.fromRef("Genesis.6.1-11.32", SefariaText("x", listOf(ch(6, 22))))
        assertEquals(false, w.firstPartial)
        assertEquals("Genesis" to 5, ReaderWindows.prevFetch(w))
    }

    @Test fun torahRangeIsNullForEmptyEdgeChapter() {
        val w = ReaderWindows.fromRef("Genesis.1", SefariaText("x", listOf(Chapter(1, emptyList()))))
        assertNull(ReaderWindows.torahRange(w))
    }

    @Test fun bookOutsideEverySequenceDoesNotGrow() {
        val w = ReaderWindows.fromRef("Esther.1-10", SefariaText("x", (1..10).map { ch(it, 5) }))
        assertEquals("Esther", w.bookEn)
        assertNull(ReaderWindows.nextFetch(w))
        assertNull(ReaderWindows.prevFetch(w))
    }

    @Test fun spansKeepRealChapterNumbersInReadingOrder() {
        val w = ReaderWindows.fromSpans(
            listOf("Numbers.28.1-15", "Numbers.7.42-47"),
            listOf(SefariaText("a", listOf(ch(28, 15))), SefariaText("b", listOf(ch(7, 6, from = 42))))
        )
        assertEquals(listOf(28, 7), w.chapters.map { it.number })
        assertEquals(listOf("Numbers", "Numbers"), ReaderWindows.booksOf(w))
        assertNull(ReaderWindows.nextFetch(w))
        assertNull(ReaderWindows.prevFetch(w))
        assertNull(ReaderWindows.torahRange(w))
    }

    @Test fun crossBookSpansNameEachChapterBookAndDoNotGrow() {
        val w = ReaderWindows.fromSpans(
            listOf("Deuteronomy.33.1-34.12", "Genesis.1.1-2.3"),
            listOf(SefariaText("a", listOf(ch(33, 29), ch(34, 12))), SefariaText("b", listOf(ch(1, 31), ch(2, 3))))
        )
        assertEquals(listOf(33, 34, 1, 2), w.chapters.map { it.number })
        assertEquals(listOf("Deuteronomy", "Deuteronomy", "Genesis", "Genesis"), ReaderWindows.booksOf(w))
        assertEquals("Deuteronomy", w.firstBookEn)
        assertNull(ReaderWindows.nextFetch(w))
        assertNull(ReaderWindows.prevFetch(w))
    }

    @Test fun spansOfOneChapterMergeIntoIt() {
        val w = ReaderWindows.fromSpans(
            listOf("II_Kings.23.1-9", "II_Kings.23.21-25"),
            listOf(SefariaText("a", listOf(ch(23, 9))), SefariaText("b", listOf(ch(23, 5, from = 21))))
        )
        assertEquals(listOf(23), w.chapters.map { it.number })
        assertEquals((1..9).toList() + (21..25).toList(), w.chapters.single().verses.map { it.num })
        assertEquals(listOf("II Kings"), ReaderWindows.booksOf(w))
    }

    @Test fun aliyotOutsideTheRefAreAddedAsSpans() {
        assertEquals(
            "Genesis.41.1-44.17||Numbers.28.9-15||Numbers.7.42-47",
            ReaderWindows.refCoveringAliyot("Genesis.41.1-44.17",
                listOf("Genesis 41:1-41:14", "Genesis 44:11-44:17", "Numbers 28:9-28:15", "Numbers 7:42-7:47"))
        )
    }

    @Test fun aliyotInsideTheRefLeaveItUnchanged() {
        assertEquals("Numbers.25.10-30.1",
            ReaderWindows.refCoveringAliyot("Numbers.25.10-30.1", listOf("Numbers 25:10-26:4", "Numbers 28:9-28:15")))
        assertEquals("Numbers.28.1-15||Numbers.7.42-47",
            ReaderWindows.refCoveringAliyot("Numbers.28.1-15||Numbers.7.42-47",
                listOf("Numbers 28:1-28:5", "Numbers 7:42-7:47")))
    }
}
