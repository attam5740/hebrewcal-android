package com.hebrewcal.data

import com.hebrewcal.data.TableText.AFTER_BLESSINGS
import com.hebrewcal.data.TableText.BIRKAT_HAMAZON
import com.hebrewcal.data.TableText.KIDDUSH_DAY
import com.hebrewcal.data.TableText.KIDDUSH_EVENING
import com.hebrewcal.data.TableText.KIDDUSH_ROSH_HASHANAH_EVENING
import com.hebrewcal.data.TableText.KIDDUSH_YOM_TOV_DAY
import com.hebrewcal.data.TableText.KIDDUSH_YOM_TOV_EVENING
import com.hebrewcal.data.TableText.SHEVA_BRACHOT
import com.hebrewcal.data.TableText.TEFILAT_HADERECH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class TableTextsTest {

    private val always = listOf(BIRKAT_HAMAZON, AFTER_BLESSINGS, TEFILAT_HADERECH, SHEVA_BRACHOT)

    private val hour = 3_600_000L
    private val midnight = 1_000_000_000_000L
    private val sunrise = Date(midnight + 6 * hour)
    private val beforeSunrise = Date(midnight + 5 * hour)
    private val noon = Date(midnight + 12 * hour)
    private val candles = Date(midnight + 17 * hour)
    private val afterCandles = Date(midnight + 18 * hour)

    private fun times(
        erevShabbat: Boolean = false, shabbat: Boolean = false,
        erevYomTov: Boolean = false, yomTov: Boolean = false, candleLighting: Date? = null, havdalah: Date? = null
    ) = ShabbatTimesResult(
        isErevShabbat = erevShabbat, isShabbat = shabbat, isErevYomTov = erevYomTov, isYomTov = yomTov,
        candleLighting = candleLighting, havdalah = havdalah, havdalahRt = null, parshaName = null, yomTovName = null
    )

    private val weekday = times()
    private val erevShabbat = times(erevShabbat = true, candleLighting = candles)
    private val shabbat = times(shabbat = true)

    @Test fun weekdayRowsHaveNoKiddush() =
        assertEquals(always, TableTexts.rowsFor(weekday, noon, sunrise))

    @Test fun noTimesMeansNoKiddush() =
        assertEquals(always, TableTexts.rowsFor(null, noon, sunrise))

    @Test fun fridayAfterCandleLightingLeadsWithEveningKiddush() =
        assertEquals(listOf(KIDDUSH_EVENING) + always, TableTexts.rowsFor(erevShabbat, afterCandles, sunrise))

    @Test fun fridayBeforeCandleLightingHasNoKiddush() {
        assertEquals(always, TableTexts.rowsFor(erevShabbat, noon, sunrise))
        // From candle lighting itself.
        assertEquals(KIDDUSH_EVENING, TableTexts.rowsFor(erevShabbat, candles, sunrise).first())
    }

    @Test fun missingCandleLightingMeansNotYet() =
        assertEquals(always, TableTexts.rowsFor(times(erevShabbat = true), afterCandles, sunrise))

    @Test fun shabbatMorningLeadsWithDayKiddush() {
        assertEquals(listOf(KIDDUSH_DAY) + always, TableTexts.rowsFor(shabbat, noon, sunrise))
        assertEquals(KIDDUSH_DAY, TableTexts.rowsFor(shabbat, sunrise, sunrise).first())
    }

    @Test fun shabbatBeforeSunriseOrWithoutOneHasNoKiddush() {
        assertEquals(always, TableTexts.rowsFor(shabbat, beforeSunrise, sunrise))
        assertEquals(always, TableTexts.rowsFor(shabbat, noon, null))
    }

    @Test fun yomTovUsesTheYomTovKiddush() {
        val erevYomTov = times(erevYomTov = true, candleLighting = candles)
        assertEquals(listOf(KIDDUSH_YOM_TOV_EVENING) + always, TableTexts.rowsFor(erevYomTov, afterCandles, sunrise))
        assertEquals(listOf(KIDDUSH_YOM_TOV_DAY) + always, TableTexts.rowsFor(times(yomTov = true), noon, sunrise))
    }

    @Test fun yomTovOnFridayGivesTheDayKiddushByDayAndShabbatKiddushAtNight() {
        val yomTovFriday = times(erevShabbat = true, yomTov = true, candleLighting = candles)
        assertEquals(listOf(KIDDUSH_YOM_TOV_DAY) + always, TableTexts.rowsFor(yomTovFriday, noon, sunrise))
        assertEquals(listOf(KIDDUSH_EVENING) + always, TableTexts.rowsFor(yomTovFriday, afterCandles, sunrise))
    }

    @Test fun shabbatIntoYomTovGivesShabbatDayKiddushThenYomTovEvening() {
        val saturdayErevYomTov = times(shabbat = true, erevYomTov = true, candleLighting = candles)
        assertEquals(listOf(KIDDUSH_DAY) + always, TableTexts.rowsFor(saturdayErevYomTov, noon, sunrise))
        assertEquals(listOf(KIDDUSH_YOM_TOV_EVENING) + always, TableTexts.rowsFor(saturdayErevYomTov, afterCandles, sunrise))
    }

    @Test fun fridayIntoYomTovGivesTheYomTovEveningKiddush() {
        // On a Friday ShabbatTimesResult says Erev Shabbat only; the caller says tonight is Yom Tov.
        assertEquals(listOf(KIDDUSH_YOM_TOV_EVENING) + always,
            TableTexts.rowsFor(erevShabbat, afterCandles, sunrise, tonightYomTov = true))
        assertEquals(listOf(KIDDUSH_ROSH_HASHANAH_EVENING) + always,
            TableTexts.rowsFor(erevShabbat, afterCandles, sunrise, tonightYomTov = true, tonightRoshHashanah = true))
    }

    @Test fun saturdayIntoRoshHashanahGivesItsOwnKiddush() {
        val saturdayErevYomTov = times(shabbat = true, yomTov = true, erevYomTov = true, candleLighting = candles)
        assertEquals(KIDDUSH_ROSH_HASHANAH_EVENING, TableTexts.rowsFor(
            saturdayErevYomTov, afterCandles, sunrise, tonightYomTov = true, todayYomTov = true, tonightRoshHashanah = true
        ).first())
    }

    @Test fun shabbatThatIsYomTovGivesTheYomTovDayKiddush() {
        assertEquals(listOf(KIDDUSH_YOM_TOV_DAY) + always, TableTexts.rowsFor(times(shabbat = true, yomTov = true), noon, sunrise))
        assertEquals(listOf(KIDDUSH_YOM_TOV_DAY) + always, TableTexts.rowsFor(shabbat, noon, sunrise, todayYomTov = true))
    }

    @Test fun noDayKiddushAfterHavdalah() {
        val havdalah = Date(midnight + 20 * hour)
        val saturday = times(shabbat = true, havdalah = havdalah)
        assertEquals(listOf(KIDDUSH_DAY) + always, TableTexts.rowsFor(saturday, noon, sunrise))
        assertEquals(always, TableTexts.rowsFor(saturday, Date(midnight + 21 * hour), sunrise))   // 21:00
        assertEquals(always, TableTexts.rowsFor(saturday, havdalah, sunrise))
    }

    @Test fun prayerPillNoteIsTheKiddushFallbackOnly() {
        assertEquals("Shown from Nusach Sefard",
            TableTexts.noteForPrayer(PrayerButton.KIDDUSH, KIDDUSH_YOM_TOV_EVENING, Nusach.ASHKENAZ, false))
        assertEquals("מוצג מנוסח ספרד",
            TableTexts.noteForPrayer(PrayerButton.KIDDUSH, KIDDUSH_EVENING, Nusach.CHABAD, true))
        assertNull(TableTexts.noteForPrayer(PrayerButton.KIDDUSH, KIDDUSH_EVENING, Nusach.ASHKENAZ, false))
        assertNull(TableTexts.noteForPrayer(PrayerButton.KIDDUSH, KIDDUSH_ROSH_HASHANAH_EVENING, Nusach.EDOT_HAMIZRACH, false))
        assertNull(TableTexts.noteForPrayer(PrayerButton.SHACHARIT, null, Nusach.CHABAD, false))
    }

    @Test fun neverOnYomKippur() {
        // Erev Yom Kippur (its evening) and Yom Kippur itself, even on Shabbat.
        assertEquals(always, TableTexts.rowsFor(times(erevYomTov = true, candleLighting = candles), afterCandles, sunrise, yomKippur = true))
        assertEquals(always, TableTexts.rowsFor(times(shabbat = true, yomTov = true), noon, sunrise, yomKippur = true))
    }

    @Test fun noteNamesTheNusachTheTextIsShownFrom() {
        assertNull(TableTexts.noteFor(null, false))
        assertNull(TableTexts.noteFor(null, true))
        assertEquals("Shown from Nusach Sefard", TableTexts.noteFor(Nusach.SEFARD, false))
        assertEquals("מוצג מנוסח ספרד", TableTexts.noteFor(Nusach.SEFARD, true))
        assertEquals("Shown from Nusach Ashkenaz", TableTexts.noteFor(Nusach.ASHKENAZ, false))
        assertEquals("מוצג מנוסח אשכנז", TableTexts.noteFor(Nusach.ASHKENAZ, true))
        assertEquals("Shown from Edot HaMizrach", TableTexts.noteFor(Nusach.EDOT_HAMIZRACH, false))
        assertEquals("מוצג מנוסח עדות המזרח", TableTexts.noteFor(Nusach.EDOT_HAMIZRACH, true))
        assertEquals("Shown from Nusach Chabad", TableTexts.noteFor(Nusach.CHABAD, false))
        assertEquals("מוצג מנוסח חב״ד", TableTexts.noteFor(Nusach.CHABAD, true))
    }

    @Test fun everyKiddushVariantMapsToTheOneKiddushSection() {
        listOf(KIDDUSH_EVENING, KIDDUSH_DAY, KIDDUSH_YOM_TOV_EVENING, KIDDUSH_YOM_TOV_DAY, KIDDUSH_ROSH_HASHANAH_EVENING)
            .forEach { assertEquals(SiddurSection.KIDDUSH, it.section()) }
        assertEquals(SiddurSection.BIRKAT_HAMAZON, BIRKAT_HAMAZON.section())
        assertEquals(SiddurSection.SHEVA_BRACHOT, SHEVA_BRACHOT.section())
    }

    @Test fun disablingASectionDropsItsRow() {
        val noTefilat = SiddurSection.values().toSet() - SiddurSection.TEFILAT_HADERECH
        assertEquals(
            listOf(BIRKAT_HAMAZON, AFTER_BLESSINGS, SHEVA_BRACHOT),
            TableTexts.rowsFor(weekday, noon, sunrise, enabled = noTefilat)
        )
    }

    @Test fun disablingKiddushHidesTheDueKiddush() =
        assertEquals(always, TableTexts.rowsFor(
            erevShabbat, afterCandles, sunrise, enabled = SiddurSection.values().toSet() - SiddurSection.KIDDUSH
        ))

    @Test fun disablingEverySectionGivesAnEmptyList() =
        assertEquals(emptyList<TableText>(), TableTexts.rowsFor(erevShabbat, afterCandles, sunrise, enabled = emptySet()))
}
