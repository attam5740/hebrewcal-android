package com.hebrewcal.data

import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonalCalendarTest {
    private fun entry(
        occasion: Occasion,
        hebrew: HebrewDay,
        sex: Sex? = null
    ) = PersonalDate(id = "x", name = "n", occasion = occasion, sex = sex, hebrew = hebrew)

    private fun hebrewOf(date: LocalDate) = JewishDate(date).let { HebrewDay(it.jewishYear, it.jewishMonth, it.jewishDayOfMonth) }

    private fun plainYear(after: Int): Int = generateSequence(after) { it + 1 }.first { !JewishDate(it, 7, 1).isJewishLeapYear }
    private fun leapYear(after: Int): Int = generateSequence(after) { it + 1 }.first { JewishDate(it, 7, 1).isJewishLeapYear }

    @Test fun gregorianToHebrew() {
        assertEquals(HebrewDay(5787, 9, 12), PersonalCalendar.fromGregorian(LocalDate.of(2026, 11, 22), false))
    }

    @Test fun afterSunsetAdvancesOneDay() {
        assertEquals(HebrewDay(5787, 9, 13), PersonalCalendar.fromGregorian(LocalDate.of(2026, 11, 22), true))
    }

    @Test fun occurrenceRoundTrips() {
        val e = entry(Occasion.BIRTHDAY, PersonalCalendar.fromGregorian(LocalDate.of(2026, 11, 22), false))
        assertEquals(LocalDate.of(2026, 11, 22), PersonalCalendar.occurrence(e, 5787))
    }

    @Test fun plainAdarYahrzeitGoesToAdarIInLeapYear() {
        val stored = plainYear(5700)
        val target = leapYear(stored + 1)
        val e = entry(Occasion.YAHRZEIT, HebrewDay(stored, 12, 10))
        assertEquals(12, JewishDate(PersonalCalendar.occurrence(e, target)).jewishMonth)
    }

    @Test fun plainAdarBirthdayGoesToAdarIIInLeapYear() {
        val stored = plainYear(5700)
        val target = leapYear(stored + 1)
        for (o in listOf(Occasion.BIRTHDAY, Occasion.WEDDING)) {
            val e = entry(o, HebrewDay(stored, 12, 10))
            assertEquals(13, JewishDate(PersonalCalendar.occurrence(e, target)).jewishMonth)
        }
    }

    @Test fun adarIIStaysAdarII() {
        val stored = leapYear(5700)
        val target = leapYear(stored + 1)
        val e = entry(Occasion.BIRTHDAY, HebrewDay(stored, 13, 10))
        assertEquals(13, JewishDate(PersonalCalendar.occurrence(e, target)).jewishMonth)
    }

    @Test fun leapAdarFallsToAdarInPlainYear() {
        val stored = leapYear(5700)
        val target = plainYear(stored + 1)
        for (m in listOf(12, 13)) {
            val e = entry(Occasion.BIRTHDAY, HebrewDay(stored, m, 10))
            assertEquals(12, JewishDate(PersonalCalendar.occurrence(e, target)).jewishMonth)
        }
    }

    @Test fun adarIKeepsAdarIInLeapYear() {
        val stored = leapYear(5700)
        val target = leapYear(stored + 1)
        val e = entry(Occasion.BIRTHDAY, HebrewDay(stored, 12, 10))
        assertEquals(12, JewishDate(PersonalCalendar.occurrence(e, target)).jewishMonth)
    }

    @Test fun shortCheshvanClampsTo29() {
        val stored = 5780
        val target = generateSequence(stored + 1) { it + 1 }.first { !JewishDate(it, 8, 1).isCheshvanLong }
        val e = entry(Occasion.YAHRZEIT, HebrewDay(stored, 8, 30))
        assertEquals(HebrewDay(target, 8, 29), hebrewOf(PersonalCalendar.occurrence(e, target)))
    }

    @Test fun shortKislevClampsTo29() {
        val stored = 5780
        val target = generateSequence(stored + 1) { it + 1 }.first { JewishDate(it, 9, 1).isKislevShort }
        val e = entry(Occasion.YAHRZEIT, HebrewDay(stored, 9, 30))
        assertEquals(HebrewDay(target, 9, 29), hebrewOf(PersonalCalendar.occurrence(e, target)))
    }

    @Test fun adarIDay30ClampsInPlainYear() {
        val stored = leapYear(5700)
        val target = plainYear(stored + 1)
        val e = entry(Occasion.YAHRZEIT, HebrewDay(stored, 12, 30))
        assertEquals(HebrewDay(target, 12, 29), hebrewOf(PersonalCalendar.occurrence(e, target)))
    }

    @Test fun barMitzvahAt13Male() {
        val e = entry(Occasion.BIRTHDAY, HebrewDay(5750, 9, 12), Sex.MALE)
        assertEquals(Milestone.BAR_MITZVAH, PersonalCalendar.milestone(e, 5763))
        assertNull(PersonalCalendar.milestone(e, 5762))
    }

    @Test fun batMitzvahAt12Female() {
        val e = entry(Occasion.BIRTHDAY, HebrewDay(5750, 9, 12), Sex.FEMALE)
        assertEquals(Milestone.BAT_MITZVAH, PersonalCalendar.milestone(e, 5762))
        assertNull(PersonalCalendar.milestone(e, 5763))
    }

    @Test fun noMilestoneWithoutSex() {
        val e = entry(Occasion.BIRTHDAY, HebrewDay(5750, 9, 12))
        assertNull(PersonalCalendar.milestone(e, 5762))
        assertNull(PersonalCalendar.milestone(e, 5763))
    }

    @Test fun countIsYearsSinceStored() {
        assertEquals(13, PersonalCalendar.count(entry(Occasion.BIRTHDAY, HebrewDay(5750, 9, 12)), 5763))
    }

    @Test fun yahrzeitStartsAtFirstAnniversary() {
        val passing = LocalDate.of(2025, 11, 22) // 5786
        val e = entry(Occasion.YAHRZEIT, PersonalCalendar.fromGregorian(passing, false))
        assertEquals(5786, e.hebrew.year)
        assertEquals(5787, PersonalCalendar.next(e, passing).first)
    }

    @Test fun nextIsOnOrAfterFrom() {
        val e = entry(Occasion.BIRTHDAY, HebrewDay(5750, 9, 12))
        val d = LocalDate.of(2026, 11, 22)
        assertEquals(5787 to d, PersonalCalendar.next(e, d))
        assertEquals(5788, PersonalCalendar.next(e, d.plusDays(1)).first)
    }
}
