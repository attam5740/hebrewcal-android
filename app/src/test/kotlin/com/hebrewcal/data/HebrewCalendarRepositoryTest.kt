package com.hebrewcal.data

import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HebrewCalendarRepositoryTest {
    private val repo = HebrewCalendarRepository()

    private fun nameOn(year: Int, month: Int, day: Int, language: CalendarLanguage): String? =
        repo.getDateInfo(
            JewishDate(year, month, day).gregorianCalendar.time,
            language, CalendarLocation.DIASPORA
        ).holidayName

    @Test fun everyChanukahDayCarriesItsCount() {
        for (d in 1..8) {
            assertEquals("Chanukah 🕯️$d", chanukahLabel(d, false))
            assertEquals("חנוכה 🕯️$d", chanukahLabel(d, true))
        }
    }

    @Test fun chanukahLabelOnTheRealDate() {
        // Kislev = 9, Tevet = 10; day 8 is 2 Tevet, or 3 Tevet when Kislev has 29 days.
        val kislevDays = JewishDate(5787, 9, 1).daysInJewishMonth
        val (m8, d8) = if (kislevDays == 30) 10 to 2 else 10 to 1
        assertEquals("Chanukah 🕯️1", nameOn(5787, 9, 25, CalendarLanguage.ENGLISH))
        assertEquals("חנוכה 🕯️1", nameOn(5787, 9, 25, CalendarLanguage.HEBREW))
        assertEquals("Chanukah 🕯️8", nameOn(5787, m8, d8, CalendarLanguage.ENGLISH))
        assertEquals("חנוכה 🕯️8", nameOn(5787, m8, d8, CalendarLanguage.HEBREW))
    }
}
