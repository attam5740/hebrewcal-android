package com.hebrewcal.data

import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShabbatCardTextTest {

    private val ny: TimeZone = TimeZone.getTimeZone("America/New_York")
    private val prefsNy = UserPreferences(
        zmanimManualCity = "New York City", zmanimManualLat = 40.7128, zmanimManualLng = -74.0060,
        shulTimes = listOf(ShulLine("1", "Shacharit", ShulDay.DAY, time = "09:00"))
    )

    private fun text(options: CardOptions, from: LocalDate = LocalDate.of(2026, 10, 13)) =
        ShabbatCardText.format(ShabbatCard.build(from, prefsNy, options, ny, Locale.US)!!)

    @Test
    fun textMatchesTheIdeasLogShape() {
        val t = text(CardOptions(hebrew = false, print = false))
        assertTrue(t, t.startsWith("🕯️ *Shabbat Parashat Noach*\n"))
        assertTrue(t, t.trim().endsWith("Shabbat Shalom!"))
        assertTrue(t, t.contains("📍 New York City"))
        assertTrue(t, t.contains("✨ Havdalah: *"))
        assertTrue(t, t.contains("🕯️ Candle lighting: *"))
        assertTrue(t, t.contains("🌇 Sunset: "))
        assertTrue(t, t.contains("📖 Latest Shema (GRA): "))
        assertTrue(t, t.contains("*At shul*\nShacharit: 9:00 AM"))
        assertTrue(t, t.contains("_Candles 18 min before sunset · Havdalah at 8.5° · via Hebrew Calendar_"))
    }

    @Test
    fun secondNightSaysNotBefore() {
        val t = text(CardOptions(hebrew = false, print = false), LocalDate.of(2027, 4, 19))
        assertTrue(t, t.contains("Candle lighting: not before *"))
        assertTrue(t, t.trim().endsWith("Shabbat Shalom and Chag Sameach!"))
    }

    @Test
    fun hebrewTextMirrorsIt() {
        val t = text(CardOptions(hebrew = true, print = false, credit = false))
        assertTrue(t, t.startsWith("🕯️ *שבת פרשת נח*\n"))
        assertTrue(t, t.contains("📍 ניו יורק"))
        assertTrue(t, t.contains("🕯️ הדלקת נרות: *"))
        assertTrue(t, t.contains("✨ הבדלה: *"))
        assertTrue(t, t.contains("*בבית הכנסת*"))
        assertFalse(t, t.contains("באמצעות"))
        assertTrue(t, t.trim().endsWith("שבת שלום!"))
    }
}
