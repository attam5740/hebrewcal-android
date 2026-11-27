package com.hebrewcal.ui.settings

import com.hebrewcal.data.HebrewDay
import com.hebrewcal.data.Occasion
import com.hebrewcal.data.PersonalDate
import com.hebrewcal.data.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PersonalDateFormTest {

    @Test
    fun blankNameCannotSave() {
        val form = PersonalDateForm(name = "   ", useHebrew = true, hebrew = HebrewDay(5787, 9, 13))
        assertNull(form.toEntry("x"))
        assertNull(PersonalDateForm(name = "Dad").toEntry("x")) // no date yet
    }

    @Test
    fun gregorianFormResolvesToHebrew() {
        val form = PersonalDateForm(
            name = "Dad", occasion = Occasion.YAHRZEIT,
            gregorian = LocalDate.of(2026, 11, 22), afterSunset = true
        )
        assertEquals(HebrewDay(5787, 9, 13), form.resolvedHebrew())
        val entry = form.toEntry("id1")!!
        assertEquals("2026-11-22", entry.gregorian)
        assertEquals(true, entry.afterSunset)
        assertEquals(HebrewDay(5787, 9, 13), entry.hebrew)
        assertEquals(HebrewDay(5787, 9, 12), form.copy(afterSunset = false).resolvedHebrew())
    }

    @Test
    fun hebrewFormKeepsAdarII() {
        // 5784 is a leap year: Adar II stays; in 5785 (plain) it collapses to Adar.
        val leap = PersonalDateForm(name = "Mom", useHebrew = true, hebrew = HebrewDay(5784, 13, 15))
        assertEquals(HebrewDay(5784, 13, 15), leap.toEntry("a")!!.hebrew)
        assertNull(leap.toEntry("a")!!.gregorian)
        val plain = leap.copy(hebrew = HebrewDay(5785, 13, 15))
        assertEquals(HebrewDay(5785, 12, 15), plain.resolvedHebrew())
    }

    @Test
    fun editingKeepsId() {
        val original = PersonalDate(
            id = "keep-me", name = "Rivka", occasion = Occasion.BIRTHDAY, sex = Sex.FEMALE,
            hebrew = HebrewDay(5787, 9, 13), gregorian = "2026-11-22", afterSunset = true, leadDays = 7, note = "n"
        )
        val form = original.toForm()
        assertEquals(false, form.useHebrew)
        assertEquals(LocalDate.of(2026, 11, 22), form.gregorian)
        assertEquals(original, form.toEntry("keep-me"))
        assertNotNull(original.copy(gregorian = null).toForm().hebrew)
        assertEquals(true, original.copy(gregorian = null).toForm().useHebrew)
    }

    @Test
    fun sexOnlyForBirthdays() {
        val f = PersonalDateForm(name = "A", occasion = Occasion.WEDDING, sex = Sex.MALE, useHebrew = true, hebrew = HebrewDay(5787, 1, 1))
        assertNull(f.toEntry("i")!!.sex)
    }

    @Test
    fun switchingToHebrewShowsTheCurrentGregorianDate() {
        val stale = HebrewDay(5700, 1, 1)
        val form = PersonalDateForm(name = "A", gregorian = LocalDate.of(2026, 11, 22), hebrew = stale)
        assertEquals(HebrewDay(5787, 9, 12), form.withHebrewMode(true, stale).hebrew)
        // No Gregorian date picked yet: fall back to the earlier Hebrew pick, then the default.
        assertEquals(stale, PersonalDateForm(hebrew = stale).withHebrewMode(true, HebrewDay(1, 1, 1)).hebrew)
        assertEquals(HebrewDay(1, 1, 1), PersonalDateForm().withHebrewMode(true, HebrewDay(1, 1, 1)).hebrew)
    }

    @Test
    fun dayIsClampedToMonthLength() {
        // Iyar always has 29 days.
        val form = PersonalDateForm(name = "A", useHebrew = true, hebrew = HebrewDay(5787, 2, 30))
        assertEquals(HebrewDay(5787, 2, 29), form.resolvedHebrew())
    }
}
