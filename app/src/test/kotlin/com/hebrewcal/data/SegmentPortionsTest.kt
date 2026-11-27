package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SegmentPortionsTest {
    private val weekly = ParshaRef(
        sefariaRef = "Deuteronomy.26.1-29.8", heRef = "", nameEn = "Ki Tavo", nameHe = "כי תבוא",
        aliyot = listOf("Deuteronomy 26:1-26:11", "Deuteronomy 26:12-26:15"),
        haftarot = listOf(
            Reading("Isaiah 60:1-22", "Isaiah.60.1-22", "Isaiah 60:1-22", "ישעיהו ס"),
            Reading("Isaiah 61:1-9", "Isaiah.61.1-9", "Isaiah 61:1-9", "ישעיהו סא")
        )
    )
    private val day = LocalDate.of(2026, 11, 22)

    private fun portion(
        pick: LearningPick, advanced: LocalDate = day, weekly: ParshaRef? = this.weekly,
        daily: ParshaRef? = null, tomorrow: ParshaRef? = null, hebrew: Boolean = false
    ) = SegmentPortions.portion(pick, advanced, 12, 29, weekly, daily, tomorrow, "", hebrew)

    @Test fun tehilimUsesDayOfMonth() {
        val p = portion(LearningPick.TEHILIM) as SegmentPortion.Text
        assertEquals("tehillim", p.mode)
        assertEquals(TehillimSchedule.portionFor(12, 29).sefariaRef, p.ref)
    }

    @Test fun portionOpensTodaysAliyah() {
        fun open(d: LocalDate) = (portion(LearningPick.PORTION, advanced = d) as SegmentPortion.Text).openAliyah
        assertEquals(0, open(LocalDate.of(2026, 11, 22)))
        assertEquals(5, open(LocalDate.of(2026, 11, 27)))
        assertEquals(6, open(LocalDate.of(2026, 11, 28)))
        val p = portion(LearningPick.PORTION) as SegmentPortion.Text
        assertEquals("parsha", p.mode); assertEquals(weekly.aliyot, p.aliyot); assertEquals("Ki Tavo", p.title)
    }

    @Test fun noParshaGivesUnavailable() {
        assertEquals(SegmentPortion.Unavailable, portion(LearningPick.PORTION, weekly = null))
    }

    @Test fun haftarahFirstOfTheWeek() {
        val p = portion(LearningPick.HAFTARAH) as SegmentPortion.Text
        assertEquals("haftarah", p.mode); assertEquals("Isaiah.60.1-22", p.ref)
    }

    @Test fun noHaftarahGivesUnavailable() {
        assertEquals(SegmentPortion.Unavailable, portion(LearningPick.HAFTARAH, weekly = weekly.copy(haftarot = emptyList())))
        assertEquals(SegmentPortion.Unavailable, portion(LearningPick.HAFTARAH, weekly = null))
    }

    @Test fun tanyaKeepsTrimFlag() {
        val d = weekly.copy(tanyaRef = "Tanya, Part V; Kuntres Acharon 4:35", tanyaLabel = "x")
        val t = weekly.copy(tanyaRef = "Tanya, Part V; Kuntres Acharon 4:40")
        val p = portion(LearningPick.TANYA, daily = d, tomorrow = t) as SegmentPortion.Text
        assertEquals("tanya", p.mode)
        assertEquals(ChitasSchedule.tanyaLegRef(d, t).ref, p.ref)
        assertTrue(p.trimLast)
        assertEquals(SegmentPortion.Unavailable, portion(LearningPick.TANYA, daily = weekly))
    }

    @Test fun dafJoinsTwoItems() {
        val daily = weekly.copy(dafItems = listOf(
            Reading("Meilah 22a", "Meilah.22a", "Meilah 22a", "מעילה"),
            Reading("Mishnah Kinnim 1:1-4", "Mishnah_Kinnim.1.1-4", "Mishnah Kinnim 1:1-4", "משנה קינים")
        ))
        val p = portion(LearningPick.DAF, daily = daily) as SegmentPortion.Daf
        assertEquals(DafSequence.indicesFor("Meilah 22a")!!.first, p.indices.first)
        assertEquals(DafSequence.indicesFor("Mishnah Kinnim 1:1-4")!!.last, p.indices.last)
        assertEquals(DafSequence.indicesFor("Meilah 22a")!!.last + 1, DafSequence.indicesFor("Mishnah Kinnim 1:1-4")!!.first)
    }

    @Test fun noDafItemGivesUnavailable() {
        assertEquals(SegmentPortion.Unavailable, portion(LearningPick.DAF, daily = weekly))
        assertEquals(SegmentPortion.Unavailable, portion(LearningPick.DAF, daily = null))
    }

    @Test fun flattenRenumbersToOneChapter() {
        val t = SefariaText("x", listOf(
            Chapter(10, listOf(Verse(3, "a", "A"), Verse(4, "b", "B"))),
            Chapter(11, listOf(Verse(1, "c", "C")))
        ))
        val ch = SegmentPortions.asSection(t, 77)!!
        assertEquals(77, ch.number)
        assertEquals(listOf(1, 2, 3), ch.verses.map { it.num })
        assertEquals(listOf("a", "b", "c"), ch.verses.map { it.he })
    }

    @Test fun creditFollowsKindOnScreen() {
        val bavli = DafSequence.indicesFor("Meilah 22a")!!.first
        val mishnah = DafSequence.indicesFor("Mishnah Kinnim 1:1-4")!!.first
        assertTrue(SegmentPortions.creditFor(listOf(bavli)).any { it.contains("William Davidson") })
        assertTrue(SegmentPortions.creditFor(listOf(mishnah)).none { it.contains("William Davidson") })
        assertEquals(2, SegmentPortions.creditFor(listOf(bavli, mishnah)).size)
    }

    @Test fun browsedDayShowsAllFive() {
        assertEquals(LearningPick.entries, SegmentPortions.daySheetRows(listOf(LearningPick.DAF), isToday = false))
        assertEquals(listOf(LearningPick.DAF), SegmentPortions.daySheetRows(listOf(LearningPick.DAF), isToday = true))
    }
}
