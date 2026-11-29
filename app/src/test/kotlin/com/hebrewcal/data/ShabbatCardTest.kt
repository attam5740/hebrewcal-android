package com.hebrewcal.data

import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dates checked against KosherJava's JewishCalendar for 5787 (Diaspora unless noted). */
class ShabbatCardTest {

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    private val ny: TimeZone = TimeZone.getTimeZone("America/New_York")
    private val prefsNy = UserPreferences(
        location = CalendarLocation.DIASPORA,
        zmanimManualCity = "New York City",
        zmanimManualLat = 40.7128,
        zmanimManualLng = -74.0060
    )
    private val en = CardOptions(hebrew = false, print = false, morningZmanim = true)
    private val he = CardOptions(hebrew = true, print = false, morningZmanim = true)

    private fun card(from: LocalDate, prefs: UserPreferences = prefsNy, options: CardOptions = en) =
        ShabbatCard.build(from, prefs, options, ny)!!

    @Test
    fun aPlainWeekIsFridayEveAndShabbat() {
        assertEquals(listOf(d(2026, 12, 12)), ShabbatCard.run(d(2026, 12, 8), israel = false))
        val c = card(d(2026, 12, 8))
        assertEquals(1, c.eves.size)
        assertEquals("Shabbat", c.eves[0].name)
        assertTrue(c.eves[0].gregorian, c.eves[0].gregorian.startsWith("Fri Dec 11"))
        assertFalse(c.eves[0].notBefore)
        assertEquals("Shabbat Parashat Miketz", c.title)
        assertEquals("Shabbat", c.dayName)
        assertEquals("Fri Dec 11 – Shabbat Dec 12, 2026 · 2 Teves 5787", c.dayDates)
        assertEquals("New York City", c.city)
        assertEquals("Shabbat Shalom!", c.closing)
        assertEquals("The night of Fri Dec 11 is already 2 Teves", "2 Teves 5787", c.eves[0].hebrewDate)
    }

    @Test
    fun onShabbatItselfTheRunIsThisOne() {
        assertEquals(listOf(d(2026, 12, 12)), ShabbatCard.run(d(2026, 12, 12), israel = false))
    }

    /** Shavuot 5787 is Fri–Sat, so the three-day run is Pesach: Thu 15, Fri 16 Nisan, Shabbat Chol HaMoed. */
    @Test
    fun diasporaYomTovIntoShabbatIsThreeEves() {
        assertEquals(listOf(d(2027, 4, 22), d(2027, 4, 23), d(2027, 4, 24)), ShabbatCard.run(d(2027, 4, 19), israel = false))
        val c = card(d(2027, 4, 19))
        assertEquals(3, c.eves.size)
        assertEquals(listOf("Pesach I", "Pesach II", "Shabbat"), c.eves.map { it.name })
        assertFalse(c.eves[0].notBefore)
        assertTrue(c.eves[1].notBefore)
        assertFalse("Friday Yom Tov lights before sunset for Shabbat", c.eves[2].notBefore)
        assertTrue(c.havdalah.isNotBlank() && c.havdalah != "—")
        assertEquals("Pesach · Shabbat Chol HaMoed", c.title)
        assertEquals("Pesach I – Shabbat", c.dayName)
        assertEquals("Wed Apr 21 – Shabbat Apr 24, 2027 · 15–17 Nissan 5787", c.dayDates)
        assertEquals("Shabbat Shalom and Chag Sameach!", c.closing)
    }

    @Test
    fun israelPesachIsOneDay() {
        assertEquals(listOf(d(2027, 4, 22)), ShabbatCard.run(d(2027, 4, 19), israel = true))
    }

    @Test
    fun diasporaShavuotOnFridayAndShabbatIsTwoEves() {
        val c = card(d(2027, 6, 9))
        assertEquals(2, c.eves.size)
        assertEquals(listOf("Shavuot I", "Shavuot II · Shabbat"), c.eves.map { it.name })
        assertFalse(c.eves[1].notBefore)
        assertEquals("Shavuot · Shabbat", c.title)
    }

    @Test
    fun roshHashanahSecondNightIsNotBefore() {
        val c = card(d(2026, 9, 10))
        assertEquals(listOf("Rosh Hashanah I · Shabbat", "Rosh Hashanah II"), c.eves.map { it.name })
        assertTrue(c.eves[1].notBefore)
        assertEquals("Shabbat Shalom and Chag Sameach!", c.closing)
    }

    @Test
    fun hebrewCardUsesHebrewNames() {
        val c = card(d(2026, 12, 8), options = he)
        assertEquals("ניו יורק", c.city)
        assertEquals(ZmanimKeys.hebrewName(ZmanimKeys.SOF_ZMAN_SHEMA_GRA), c.morning.first().first)
        assertEquals("שבת פרשת מקץ", c.title)
        assertEquals("שבת", c.eves[0].name)
        assertEquals("שבת שלום!", c.closing)
        assertEquals("נרות 18 דק׳ לפני השקיעה · הבדלה 8.5°", c.footer)
        assertEquals("באמצעות לוח שנה עברי", c.credit)
        assertTrue(c.dayDates, c.dayDates.contains("טבת"))
    }

    @Test
    fun morningZmanimAreShemaAndTefillahOfTheFirstDay() {
        val c = card(d(2026, 12, 8))
        assertEquals(listOf("Latest Shema (GRA)", "Latest Shacharit (GRA)"), c.morning.map { it.first })
        assertTrue(c.morning.all { it.second.endsWith("AM") })
        assertTrue(card(d(2026, 12, 8), options = en.copy(morningZmanim = false)).morning.isEmpty())
    }

    @Test
    fun theClockChangeWeekGetsANote() {
        val change = card(d(2027, 3, 9))
        assertTrue(change.notes.toString(), change.notes.any { it.contains("Clocks go forward") && it.contains("Mar 14") })
        val after = card(d(2027, 3, 16))
        assertFalse(after.notes.toString(), after.notes.any { it.contains("Clocks") })
    }

    @Test
    fun shabbatMevarchimNote() {
        val c = card(d(2026, 12, 1))
        val note = c.notes.single { it.contains("Mevarchim") }
        assertTrue(note, note.contains("Molad Teves"))
        assertTrue(note, note.contains("Thu Dec 10") && note.contains("Fri Dec 11"))
        assertTrue(note, note.contains("4 chalakim (Jerusalem)"))
        assertFalse(card(d(2026, 12, 8)).notes.any { it.contains("Mevarchim") })
    }

    @Test
    fun aFastInTheComingWeekIsNoted() {
        val c = card(d(2026, 12, 15))
        assertTrue(c.notes.toString(), c.notes.any { it.contains("Asara B'Tevet") && it.contains("Sun Dec 20") })
        assertFalse(card(d(2026, 12, 8)).notes.any { it.contains("Fast") })
    }

    @Test
    fun hebrewCardInTwelveHourModeHasNoAmPm() {
        val prefs = prefsNy.copy(zmanimTimeFormat = ZmanimTimeFormat.TWELVE_HOUR,
            shulTimes = listOf(ShulLine("1", "שחרית", ShulDay.DAY, time = "09:00")))
        val text = ShabbatCardText.format(card(d(2026, 12, 1), prefs, he))   // Mevarchim week: molad line too
        assertFalse(text, text.contains("AM") || text.contains("PM"))
        assertTrue(text, text.contains("שעון ירושלים"))
    }

    /** The card's language, not the phone's, decides how its times read. */
    @Test
    fun englishCardIgnoresAHebrewOrArabicPhoneLocale() {
        val prefs = prefsNy.copy(zmanimTimeFormat = ZmanimTimeFormat.TWELVE_HOUR)
        val saved = Locale.getDefault()
        for (phone in listOf(Locale("iw"), Locale("ar", "EG"))) {
            try {
                Locale.setDefault(phone)
                val c = card(d(2026, 12, 1), prefs)   // Mevarchim week: molad time too
                val times = c.eves.flatMap { listOf(it.candleLighting, it.sunset) } + c.havdalah + c.morning.map { it.second }
                assertTrue(times.toString(), c.eves[0].candleLighting.endsWith("PM") && c.havdalah.endsWith("PM"))
                val text = ShabbatCardText.format(c)
                assertFalse(text, Regex("[\u0590-\u05FF\u0660-\u0669\u06F0-\u06F9]").containsMatchIn(text))
                assertTrue(times.toString(), times.all { Regex("^\\d{1,2}:\\d{2} [AP]M$").matches(it) })
            } finally {
                Locale.setDefault(saved)
            }
        }
    }

    /** A Hebrew time is not forced left-to-right, so "6:12 אחה״צ" does not read "אחה״צ 6:12" from the right. */
    @Test
    fun hebrewTimesAreNotWrappedInALeftToRightIsolate() {
        val twelve = card(d(2026, 12, 8), prefsNy.copy(zmanimTimeFormat = ZmanimTimeFormat.TWELVE_HOUR), he)
        assertTrue(twelve.havdalah, Regex("^\\d{1,2}:\\d{2} [\u0590-\u05FF״\"]+$").matches(twelve.havdalah))
        val day = card(d(2026, 12, 8), prefsNy.copy(zmanimTimeFormat = ZmanimTimeFormat.TWENTY_FOUR_HOUR), he)
        assertTrue(day.havdalah, Regex("^\\d{2}:\\d{2}$").matches(day.havdalah))
        val text = ShabbatCardText.format(twelve)
        assertFalse(text, text.contains('\u2066') || text.contains('\u2069'))
    }

    @Test
    fun noLocationGivesNull() {
        assertNull(ShabbatCard.build(d(2026, 12, 8), UserPreferences(), en, ny))
    }

    @Test
    fun sharedTextHasNoUnderscores() {
        val prefs = prefsNy.copy(shulTimes = listOf(
            ShulLine("1", "Mincha_Kabbalat_Shabbat", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = -10),
            ShulLine("2", "_Shacharit_", ShulDay.DAY, time = "09:00")
        ))
        val c = card(d(2026, 12, 8), prefs.copy(zmanimManualCity = "Kfar_Chabad"))
        assertEquals(listOf("Mincha Kabbalat Shabbat", "Shacharit"), c.shul.map { it.first })
        assertEquals("Kfar Chabad", c.city)
        assertTrue(!ShabbatCardText.format(c).contains('_'))
    }

    @Test
    fun shulRuleThatCannotResolveShowsADash() {
        val prefs = prefsNy.copy(shulTimes = listOf(
            ShulLine("1", "Mincha", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = -10),
            ShulLine("2", "Maariv", ShulDay.EVE, anchor = Anchor.HAVDALAH),
            ShulLine("3", "Shacharit", ShulDay.DAY, time = "09:00"),
            ShulLine("4", "Maariv", ShulDay.DAY, anchor = Anchor.HAVDALAH)
        ))
        val c = card(d(2026, 12, 8), prefs)
        assertEquals("—", c.shul[1].second)
        assertEquals("9:00 AM", c.shul[2].second)
        assertEquals(c.havdalah, c.shul[3].second)
        assertTrue(c.shul[0].second.endsWith("PM"))
        assertTrue(card(d(2026, 12, 8), prefs, en.copy(shulTimes = false)).shul.isEmpty())
    }

    @Test
    fun shulTimesRoundToFiveWhenAsked() {
        val prefs = prefsNy.copy(shulTimes = listOf(ShulLine("1", "Mincha", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = -10)))
        val t = card(d(2026, 12, 8), prefs, en.copy(roundShulToFive = true)).shul[0].second
        val minute = t.substringAfter(":").take(2).toInt()
        assertEquals(t, 0, minute % 5)
    }

    @Test
    fun footerAndCredit() {
        val c = card(d(2026, 12, 8))
        assertEquals("Candles 18 min before sunset · Havdalah at 8.5°", c.footer)
        assertEquals("via Hebrew Calendar", c.credit)
        assertNull(card(d(2026, 12, 8), options = en.copy(credit = false)).credit)
        val rt = prefsNy.copy(selectedZmanim = prefsNy.selectedZmanim + ZmanimKeys.HAVDALAH_RT,
            havdalahOpinion = HavdalahOpinion.MINUTES_42, candleLightingOffsetMinutes = 40)
        assertEquals("Candles 40 min before sunset · Havdalah at 42 min", card(d(2026, 12, 8), rt).footer)
    }

    @Test
    fun specialShabbatJoinsTheTitle() {
        assertEquals("Shabbat Parashat Vayakhel · Shabbat Shekalim", card(d(2027, 3, 2)).title)
    }

    @Test
    fun lessonsAreListedApartFromPrayers() {
        val prefs = prefsNy.copy(shulTimes = listOf(
            ShulLine("1", "Shacharit", ShulDay.DAY, time = "09:00"),
            ShulLine("2", "Parsha_shiur", ShulDay.DAY, time = "17:30", lesson = true)
        ))
        val c = card(d(2026, 12, 8), prefs)
        assertEquals(listOf("Shacharit"), c.shul.map { it.first })
        assertEquals(listOf("Parsha shiur"), c.lessons.map { it.first })
        assertTrue(ShabbatCardText.format(c).contains("*Lessons*\nParsha shiur: "))
        assertTrue(card(d(2026, 12, 8), prefs, en.copy(shulTimes = false)).lessons.isEmpty())
    }

    @Test
    fun anOldStoredLineIsNotALesson() {
        val lines = ShulTimes.decode("""[{"id":"1","label":"Shacharit","day":"DAY","time":"09:00"}]""")
        assertFalse(lines.single().lesson)
        assertTrue(ShulTimes.decode(ShulTimes.encode(listOf(ShulLine("2", "Daf", ShulDay.EVE, time = "20:00", lesson = true)))).single().lesson)
    }
}
