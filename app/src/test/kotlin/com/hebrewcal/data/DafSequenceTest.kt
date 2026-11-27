package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DafSequenceTest {
    private fun indexOf(ref: String) = (1..DafSequence.size).first { DafSequence.ref(it) == ref }
    private fun after(ref: String) = DafSequence.ref(indexOf(ref) + 1)
    private fun before(ref: String) = DafSequence.ref(indexOf(ref) - 1)

    private fun window(book: String, n: Int) = ReaderWindow(
        bookEn = book, chapters = listOf(Chapter(n, listOf(Verse(1, "א", "a")))),
        firstChapter = n, lastChapter = n, firstPartial = false, lastPartial = false
    )

    @Test fun firstSectionIsBerakhot2a() = assertEquals("Berakhot 2a", DafSequence.ref(1))

    @Test fun lastSectionIsNiddah73a() = assertEquals("Niddah 73a", DafSequence.ref(DafSequence.size))

    @Test fun amudStepsAThenB() = assertEquals("Arakhin 10b", after("Arakhin 10a"))

    @Test fun masechetEdgeContinues() {
        assertEquals("Temurah 2a", after("Arakhin 34a"))
        assertEquals("Kiddushin 82b", before("Bava Kamma 2a"))
    }

    @Test fun standInsSitInOrder() {
        assertEquals("Mishnah Kinnim 1", after("Meilah 22a"))
        assertEquals("Tamid 25b", after("Mishnah Kinnim 3"))
        assertEquals("Mishnah Middot 1", after("Tamid 33b"))
        assertEquals("Jerusalem Talmud Shekalim 1:1", after("Pesachim 121b"))
    }

    @Test fun wholeDafCoversBothAmudim() =
        assertEquals(listOf("Arakhin 10a", "Arakhin 10b"), DafSequence.indicesFor("Arakhin 10")!!.map(DafSequence::ref))

    @Test fun twoItemsOnOneDayMapToConsecutiveSections() =
        assertEquals(DafSequence.indicesFor("Meilah 22a")!!.last + 1, DafSequence.indicesFor("Mishnah Kinnim 1:1-4")!!.first)

    @Test fun mishnahRangeCoversItsChapters() = assertEquals(
        listOf("Mishnah Kinnim 2", "Mishnah Kinnim 3"),
        DafSequence.indicesFor("Mishnah Kinnim 2:1-3:1")!!.map(DafSequence::ref)
    )

    @Test fun yerushalmiRangesCoverTheirHalakhot() {
        assertEquals(listOf("Jerusalem Talmud Shekalim 3:2"), DafSequence.indicesFor("Jerusalem Talmud Shekalim 3:2")!!.map(DafSequence::ref))
        assertEquals(
            listOf("Jerusalem Talmud Shekalim 1:4", "Jerusalem Talmud Shekalim 2:1", "Jerusalem Talmud Shekalim 2:2"),
            DafSequence.indicesFor("Jerusalem Talmud Shekalim 1:4-2:2")!!.map(DafSequence::ref)
        )
        assertEquals(2, DafSequence.indicesFor("Jerusalem Talmud Shekalim 1:1-2")!!.count())
    }

    @Test fun yerushalmiThreeLevelCalendarRefs() {
        // Real Sefaria calendar refs (2021-03-25 and 2021-04-05).
        assertEquals(
            listOf("Jerusalem Talmud Shekalim 1:4"),
            DafSequence.indicesFor("Jerusalem Talmud Shekalim 1:4:3-21")!!.map(DafSequence::ref)
        )
        assertEquals(
            listOf("Jerusalem Talmud Shekalim 5:3", "Jerusalem Talmud Shekalim 5:4"),
            DafSequence.indicesFor("Jerusalem Talmud Shekalim 5:3:8-4:17")!!.map(DafSequence::ref)
        )
    }

    @Test fun shekalimDialValueResolves() {
        val shekalim = NavBooks.TALMUD.flatMap { it.books }.first { it.ref == "Jerusalem Talmud Shekalim" }
        val indices = DafSequence.indicesFor(NavBooks.talmudRef(shekalim, 2))
        assertTrue(indices != null && indices.first <= indices.last)
    }

    @Test fun headersInBothLanguages() {
        val a = indexOf("Arakhin 10a")
        assertEquals("ערכין י׳ ע״א", DafSequence.header(a, true))
        assertEquals("Arakhin 10a", DafSequence.header(a, false))
        assertEquals("ערכין י׳ ע״ב", DafSequence.header(a + 1, true))
        val m = indexOf("Mishnah Kinnim 2")
        assertEquals("משנה קינים פרק ב׳", DafSequence.header(m, true))
        assertEquals("Mishnah Kinnim 2", DafSequence.header(m, false))
        val y = indexOf("Jerusalem Talmud Shekalim 3:2")
        assertEquals("ירושלמי שקלים ג׳:ב׳", DafSequence.header(y, true))
        assertEquals("Shekalim 3:2", DafSequence.header(y, false))
    }

    @Test fun onlyBavliSectionsAreBavli() {
        assertTrue(DafSequence.isBavli(1))
        assertTrue(!DafSequence.isBavli(indexOf("Mishnah Kinnim 1")))
        assertTrue(!DafSequence.isBavli(indexOf("Jerusalem Talmud Shekalim 1:1")))
    }

    @Test fun unknownRefIsNull() = assertNull(DafSequence.indicesFor("Genesis 1"))

    @Test fun dafWindowSteps() {
        val n = 100
        assertEquals(DafSequence.BOOK to n + 1, ReaderWindows.nextFetch(window(DafSequence.BOOK, n)))
        assertEquals(DafSequence.BOOK to n - 1, ReaderWindows.prevFetch(window(DafSequence.BOOK, n)))
        assertEquals(DafSequence.ref(n), ReaderWindows.refFor(DafSequence.BOOK, n))
        assertNull(ReaderWindows.prevFetch(window(DafSequence.BOOK, 1)))
        assertNull(ReaderWindows.nextFetch(window(DafSequence.BOOK, DafSequence.size)))
    }

    @Test fun bavliTextIsPinnedToDavidsonAndOthersAreNot() {
        val url = SefariaRefs.textUrl("Arakhin 10a")
        assertTrue(url, url.contains("&vhe=William%20Davidson%20Edition%20-%20Vocalized%20Aramaic"))
        assertTrue(url, url.contains("&ven=William%20Davidson%20Edition%20-%20English"))
        assertTrue(!SefariaRefs.textUrl("Mishnah Kinnim 2").contains("&vhe="))
        assertTrue(!SefariaRefs.textUrl("Jerusalem Talmud Shekalim 3:2").contains("&vhe="))
    }
}
