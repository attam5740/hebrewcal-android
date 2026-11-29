package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    // ---- special days (dates checked in SpecialReadingsTest, names asserted here too) ----

    private val sevenAliyot = (1..7).map { "Genesis 41:$it-41:$it" }
    private val weeklyMiketz = weekly.copy(sefariaRef = "Genesis.41.1-44.17", nameEn = "Miketz", nameHe = "מקץ",
        aliyot = sevenAliyot)

    @Test fun roshChodeshReplacesTheParshaPortion() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2026, 11, 11), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals("parsha", p.mode)
        assertEquals("Numbers.28.1-15", p.ref); assertEquals("Rosh Chodesh Kislev", p.title)
        assertEquals(listOf("Numbers 28:1-28:3", "Numbers 28:3-28:5", "Numbers 28:6-28:10", "Numbers 28:11-28:15"), p.aliyot)
        assertTrue(p.foldAliyot); assertNull(p.openAliyah); assertNull(p.megillah)
        val alt = p.weeklyAlternative!!
        assertEquals(weeklyMiketz.sefariaRef, alt.ref); assertEquals("Miketz", alt.title)
        assertEquals(sevenAliyot, alt.aliyot); assertEquals(3, alt.openAliyah); assertFalse(alt.foldAliyot)
        val he = portion(LearningPick.PORTION, advanced = LocalDate.of(2026, 11, 11), weekly = weeklyMiketz, hebrew = true) as SegmentPortion.Text
        assertEquals("ראש חודש כסלו", he.title); assertEquals("מקץ", he.weeklyAlternative!!.title)
    }

    @Test fun aMultiSpanSpecialReadingPassesItsRefThrough() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2026, 12, 10), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals(chanukahLabel(6, false), p.title)                             // 30 Kislev 5787: Rosh Chodesh Tevet in Chanukah
        assertEquals("Numbers.28.1-15||Numbers.7.42-47", p.ref)
        assertEquals("Numbers 7:42-7:47", p.aliyot.last())
    }

    @Test fun aSpecialDayWithoutAWeeklyParshaStillHasItsReading() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2026, 11, 11), weekly = null) as SegmentPortion.Text
        assertEquals("Numbers.28.1-15", p.ref); assertNull(p.weeklyAlternative)
    }

    @Test fun purimCarriesEsther() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2027, 3, 23), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals("Purim", p.title); assertEquals("Exodus.17.8-16", p.ref)
        assertEquals("Esther", p.megillah!!.ref)
    }

    @Test fun theEveningBeforePurimIsPurim() {
        // The caller passes the nightfall-advanced date: the evening of 13 Adar resolves as 14 Adar.
        val fast = portion(LearningPick.PORTION, advanced = LocalDate.of(2027, 3, 22), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals("Ta'anit Esther", fast.title); assertNull(fast.megillah)
        val evening = portion(LearningPick.PORTION, advanced = LocalDate.of(2027, 3, 23), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals("Purim", evening.title); assertEquals("Esther", evening.megillah!!.ref)
    }

    @Test fun shabbatRoshChodeshKeepsTheParshaAndCarriesTheMaftir() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2027, 1, 9), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals(weeklyMiketz.sefariaRef, p.ref); assertEquals("Miketz", p.title)
        assertEquals(sevenAliyot, p.aliyot)
        assertEquals("Numbers.28.9-15", p.maftir!!.ref)
        assertEquals(6, p.openAliyah); assertFalse(p.foldAliyot); assertNull(p.weeklyAlternative)
    }

    @Test fun shabbatRoshChodeshChanukahCarriesBothMaftirReadings() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2025, 12, 20), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals(weeklyMiketz.sefariaRef, p.ref); assertEquals(weeklyMiketz.aliyot, p.aliyot)
        assertEquals("Numbers.28.9-15||Numbers.7.42-47", p.maftir!!.ref)
        assertEquals(listOf("Numbers 28:9-28:15", "Numbers 7:42-7:47"), p.maftir!!.aliyot)
    }

    @Test fun shabbatCholHamoedKeepsTheParshaWithItsMegillah() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2027, 4, 24), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals(weeklyMiketz.sefariaRef, p.ref); assertEquals(sevenAliyot, p.aliyot)
        assertEquals("Song of Songs", p.megillah!!.ref)
    }

    @Test fun anOrdinaryDayIsUnchanged() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2026, 12, 1)) as SegmentPortion.Text
        assertEquals(weekly.sefariaRef, p.ref); assertFalse(p.foldAliyot)
        assertNull(p.weeklyAlternative); assertNull(p.megillah)
    }

    @Test fun yomTovHaftarahComesFromTheTable() {
        val p = portion(LearningPick.HAFTARAH, advanced = LocalDate.of(2027, 4, 22)) as SegmentPortion.Text
        assertEquals("haftarah", p.mode)
        assertEquals("Joshua.3.5-7||Joshua.5.2-6.1||Joshua.6.27", p.ref)
        val r = SpecialReadings.forDate(LocalDate.of(2027, 4, 22), false, Nusach.ASHKENAZ)!!
        assertEquals("Pesach I", r.nameEn); assertEquals(r.haftarah!!.labelEn, p.title)
        assertEquals("Joshua.3.5-7||Joshua.5.2-6.1||Joshua.6.27",
            (portion(LearningPick.HAFTARAH, advanced = LocalDate.of(2027, 4, 22), weekly = null) as SegmentPortion.Text).ref)
    }

    @Test fun weekdayYomTovCarriesItsMaftir() {
        val p = portion(LearningPick.PORTION, advanced = LocalDate.of(2027, 4, 22), weekly = weeklyMiketz) as SegmentPortion.Text
        assertEquals("Pesach I", p.title); assertEquals("Exodus.12.21-51", p.ref)
        assertEquals("Numbers.28.16-25", p.maftir!!.ref)
        assertEquals("Numbers.29.1-6", (portion(LearningPick.PORTION, advanced = LocalDate.of(2026, 9, 13), weekly = weeklyMiketz)
            as SegmentPortion.Text).maftir!!.ref)                                 // 2 Tishrei 5787, Sunday
    }

    @Test fun theHaftarahLabelIsTodaysOnAHolyDay() {
        val pesach = SpecialReadings.forDate(LocalDate.of(2027, 4, 22), false, Nusach.ASHKENAZ)
        assertEquals(pesach!!.haftarah!!.labelEn, SegmentPortions.haftarahLabel(pesach, weekly, hebrew = false))
        assertEquals(pesach.haftarah!!.labelHe, SegmentPortions.haftarahLabel(pesach, weekly, hebrew = true))
        assertEquals(pesach.haftarah!!.labelEn, SegmentPortions.haftarahLabel(pesach, null, hebrew = false))
        // A special day without its own haftarah (Rosh Chodesh on a weekday) and an ordinary day: the feed's.
        val roshChodesh = SpecialReadings.forDate(LocalDate.of(2026, 11, 11), false, Nusach.ASHKENAZ)
        assertNull(roshChodesh!!.haftarah)
        assertEquals("Isaiah 60:1-22", SegmentPortions.haftarahLabel(roshChodesh, weekly, hebrew = false))
        assertEquals("ישעיהו ס", SegmentPortions.haftarahLabel(null, weekly, hebrew = true))
        assertNull(SegmentPortions.haftarahLabel(null, null, hebrew = false))
    }

    @Test fun israelAndNusachReachTheTable() {
        // Pesach II: Yom Tov in the Diaspora, Chol HaMoed (no haftarah) in Israel.
        val day2 = LocalDate.of(2027, 4, 23)
        val di = SegmentPortions.portion(LearningPick.PORTION, day2, 16, 30, weeklyMiketz, null, null, "", false, israel = false) as SegmentPortion.Text
        val il = SegmentPortions.portion(LearningPick.PORTION, day2, 16, 30, weeklyMiketz, null, null, "", false, israel = true) as SegmentPortion.Text
        assertEquals("Pesach II", di.title); assertEquals("Chol HaMoed Pesach Day 1", il.title)
        fun haftarah(nusach: Nusach) = (SegmentPortions.portion(LearningPick.HAFTARAH, LocalDate.of(2025, 6, 3), 7, 30,
            weekly, null, null, "", false, nusach = nusach) as SegmentPortion.Text).ref
        assertEquals("Habakkuk.2.20-3.19", haftarah(Nusach.EDOT_HAMIZRACH))       // Shavuot II 5785
        assertEquals("Habakkuk.3.1-19", haftarah(Nusach.ASHKENAZ))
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

    @Test fun aShabbatWithOnlyAMaftirStillHasTodaysReading() {
        val shabbatChanukah = SpecialReadings.forDate(LocalDate.of(2026, 12, 12), israel = false, nusach = Nusach.ASHKENAZ)
        assertNull(shabbatChanukah?.torah)
        assertTrue(SegmentPortions.hasTodaysReading(shabbatChanukah))
        assertTrue(SegmentPortions.hasTodaysReading(SpecialReadings.forDate(LocalDate.of(2026, 12, 10), false, Nusach.ASHKENAZ)))
        assertFalse(SegmentPortions.hasTodaysReading(SpecialReadings.forDate(LocalDate.of(2026, 11, 3), false, Nusach.ASHKENAZ)))
        assertFalse(SegmentPortions.hasTodaysReading(null))
    }

    @Test fun theSpecialRowsSitWhereTheParshaRowIsOrWouldBe() {
        val P = LearningPick.PORTION
        assertEquals(1, SegmentPortions.daySheetSpecialIndex(LearningPick.entries))
        assertEquals(2, SegmentPortions.daySheetSpecialIndex(listOf(LearningPick.DAF, LearningPick.TEHILIM, P)))
        // Parsha not picked: just before the first pick that follows it in the default order.
        assertEquals(1, SegmentPortions.daySheetSpecialIndex(listOf(LearningPick.TEHILIM, LearningPick.TANYA)))
        assertEquals(0, SegmentPortions.daySheetSpecialIndex(listOf(LearningPick.DAF)))
        assertEquals(1, SegmentPortions.daySheetSpecialIndex(listOf(LearningPick.TEHILIM)))
        assertEquals(0, SegmentPortions.daySheetSpecialIndex(emptyList()))
    }
}
