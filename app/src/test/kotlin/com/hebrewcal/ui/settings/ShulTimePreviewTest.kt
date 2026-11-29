package com.hebrewcal.ui.settings

import com.hebrewcal.data.Anchor
import com.hebrewcal.data.ShulDay
import com.hebrewcal.data.ShulLine
import com.hebrewcal.data.UserPreferences
import com.kosherjava.zmanim.ComplexZmanimCalendar
import com.kosherjava.zmanim.util.GeoLocation
import java.time.LocalDate
import java.util.Date
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ShulTimePreviewTest {

    private fun rule(anchor: Anchor, minutes: Int) = ShulLine("id", "Mincha", ShulDay.EVE, anchor = anchor, minutes = minutes)

    @Test fun fixedTime() {
        val line = ShulLine("id", "Shacharit", ShulDay.DAY, time = "09:00")
        assertEquals("fixed", ShulTimePreview.chip(line, hebrew = false))
        assertEquals("קבוע", ShulTimePreview.chip(line, hebrew = true))
    }

    @Test fun englishAnchorsNegative() {
        assertEquals("sunset − 10", ShulTimePreview.chip(rule(Anchor.SUNSET, -10), false))
        assertEquals("candle lighting − 10", ShulTimePreview.chip(rule(Anchor.CANDLE_LIGHTING, -10), false))
        assertEquals("havdalah − 10", ShulTimePreview.chip(rule(Anchor.HAVDALAH, -10), false))
        assertEquals("sunrise − 10", ShulTimePreview.chip(rule(Anchor.SUNRISE, -10), false))
    }

    @Test fun englishPositive() {
        assertEquals("sunset + 15", ShulTimePreview.chip(rule(Anchor.SUNSET, 15), false))
        assertEquals("havdalah + 15", ShulTimePreview.chip(rule(Anchor.HAVDALAH, 15), false))
    }

    @Test fun zeroHasNoSuffix() {
        assertEquals("havdalah", ShulTimePreview.chip(rule(Anchor.HAVDALAH, 0), false))
        assertEquals("הבדלה", ShulTimePreview.chip(rule(Anchor.HAVDALAH, 0), true))
        assertEquals("sunrise", ShulTimePreview.chip(rule(Anchor.SUNRISE, 0), false))
    }

    @Test fun hebrewAnchors() {
        assertEquals("שקיעה − 10", ShulTimePreview.chip(rule(Anchor.SUNSET, -10), true))
        assertEquals("הדלקת נרות + 5", ShulTimePreview.chip(rule(Anchor.CANDLE_LIGHTING, 5), true))
        assertEquals("הבדלה + 15", ShulTimePreview.chip(rule(Anchor.HAVDALAH, 15), true))
        assertEquals("זריחה − 30", ShulTimePreview.chip(rule(Anchor.SUNRISE, -30), true))
    }

    @Test fun lineWithNeitherShowsNothing() {
        assertEquals("", ShulTimePreview.chip(ShulLine("id", "x", ShulDay.EVE), false))
    }

    private val ny = TimeZone.getTimeZone("America/New_York")
    private val nyPrefs = UserPreferences(zmanimManualLat = 40.7128, zmanimManualLng = -74.0060)
    // Sunday Nov 29, 2026: the coming Shabbat is Sat Dec 5, its eve Fri Dec 4.
    private val sunday = LocalDate.of(2026, 11, 29)

    @Test fun comingDayFixedTimeIsOnShabbat() {
        val line = ShulLine("id", "Shacharit", ShulDay.DAY, time = "09:00")
        val expected = Date.from(LocalDate.of(2026, 12, 5).atTime(9, 0).atZone(ny.toZoneId()).toInstant())
        assertEquals(expected, ShulTimePreview.coming(line, nyPrefs, sunday, ny))
    }

    @Test fun comingEveRuleCountsFromFridaySunset() {
        val geo = GeoLocation("t", 40.7128, -74.0060, 0.0, ny)
        val sunset = ComplexZmanimCalendar(geo).apply {
            calendar.time = Date.from(LocalDate.of(2026, 12, 4).atTime(12, 0).atZone(ny.toZoneId()).toInstant())
        }.sunset
        val line = rule(Anchor.SUNSET, -10)
        assertEquals(Date(sunset.time - 10 * 60_000L), ShulTimePreview.coming(line, nyPrefs, sunday, ny))
    }

    @Test fun eachDayOffersOnlyAnchorsThatResolve() {
        assertEquals(listOf(Anchor.SUNSET, Anchor.CANDLE_LIGHTING), ShulTimePreview.allowedAnchors(ShulDay.EVE))
        assertEquals(listOf(Anchor.SUNRISE, Anchor.SUNSET, Anchor.HAVDALAH), ShulTimePreview.allowedAnchors(ShulDay.DAY))
        for (day in ShulDay.values()) for (a in ShulTimePreview.allowedAnchors(day)) {
            assertNotNull("$day $a", ShulTimePreview.coming(ShulLine("id", "x", day, anchor = a), nyPrefs, sunday, ny))
        }
        assertNull(ShulTimePreview.coming(ShulLine("id", "x", ShulDay.EVE, anchor = Anchor.HAVDALAH), nyPrefs, sunday, ny))
        assertNull(ShulTimePreview.coming(ShulLine("id", "x", ShulDay.DAY, anchor = Anchor.CANDLE_LIGHTING), nyPrefs, sunday, ny))
    }

    @Test fun switchingDayResetsAnAnchorTheNewDayLacks() {
        assertEquals(Anchor.SUNRISE, ShulTimePreview.anchorFor(ShulDay.DAY, Anchor.CANDLE_LIGHTING))
        assertEquals(Anchor.SUNSET, ShulTimePreview.anchorFor(ShulDay.EVE, Anchor.HAVDALAH))
        assertEquals(Anchor.SUNSET, ShulTimePreview.anchorFor(ShulDay.EVE, Anchor.SUNRISE))
        assertEquals(Anchor.SUNSET, ShulTimePreview.anchorFor(ShulDay.DAY, Anchor.SUNSET))
        assertEquals(Anchor.HAVDALAH, ShulTimePreview.anchorFor(ShulDay.DAY, Anchor.HAVDALAH))
    }

    @Test fun comingWithoutLocationIsNull() {
        assertNull(ShulTimePreview.coming(rule(Anchor.SUNSET, -10), UserPreferences(), sunday, ny))
    }
}
