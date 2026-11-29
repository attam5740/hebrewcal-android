package com.hebrewcal.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShulTimesTest {

    private val zone: TimeZone = TimeZone.getTimeZone("America/New_York")
    private val date: LocalDate = LocalDate.of(2026, 11, 27)

    private fun at(hour: Int, minute: Int, day: LocalDate = date): Date =
        Date.from(ZonedDateTime.of(day.atTime(hour, minute), ZoneId.of("America/New_York")).toInstant())

    private val times = ShulTimes.DayTimes(
        sunset = at(16, 30),
        candleLighting = at(16, 12),
        havdalah = null,
        sunrise = at(6, 55)
    )

    @Test
    fun encodeDecodeRoundTripsHebrewLabelsAndBothKinds() {
        val lines = listOf(
            ShulLine("1", "מנחה \"וקבלת שבת\"", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = -10),
            ShulLine("2", "שחרית", ShulDay.DAY, time = "09:00"),
            ShulLine("3", "Maariv", ShulDay.DAY, anchor = Anchor.HAVDALAH)
        )
        assertEquals(lines, ShulTimes.decode(ShulTimes.encode(lines)))
    }

    @Test
    fun sunsetMinusTenResolvesTenMinutesBeforeSunset() {
        val line = ShulLine("1", "Mincha", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = -10)
        assertEquals(at(16, 20), ShulTimes.resolve(line, times, zone, date))
    }

    @Test
    fun ruleAddsPositiveMinutesToItsAnchor() {
        val line = ShulLine("1", "Kabbalat Shabbat", ShulDay.EVE, anchor = Anchor.CANDLE_LIGHTING, minutes = 15)
        assertEquals(at(16, 27), ShulTimes.resolve(line, times, zone, date))
    }

    @Test
    fun fixedTimeResolvesOnTheDateInTheZone() {
        val line = ShulLine("2", "Shacharit", ShulDay.DAY, time = "09:00")
        val day = date.plusDays(1)
        assertEquals(at(9, 0, day), ShulTimes.resolve(line, times, zone, day))
    }

    @Test
    fun ruleOnMissingAnchorResolvesToNull() {
        val line = ShulLine("3", "Maariv", ShulDay.EVE, anchor = Anchor.HAVDALAH)
        assertNull(ShulTimes.resolve(line, times, zone, date))
    }

    @Test
    fun lineWithNeitherTimeNorAnchorResolvesToNull() {
        assertNull(ShulTimes.resolve(ShulLine("4", "Kiddush", ShulDay.DAY), times, zone, date))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val stored = """[{"id":"1","label":"Mincha","day":"EVE","anchor":"SUNSET","minutes":-10,"color":"blue"}]"""
        assertEquals(
            listOf(ShulLine("1", "Mincha", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = -10)),
            ShulTimes.decode(stored)
        )
    }

    @Test
    fun aRepeatedIdKeepsOnlyItsFirstLine() {
        val stored = ShulTimes.encode(listOf(
            ShulLine("1", "Mincha", ShulDay.EVE, time = "16:00"),
            ShulLine("2", "Shacharit", ShulDay.DAY, time = "09:00"),
            ShulLine("1", "Maariv", ShulDay.DAY, anchor = Anchor.HAVDALAH)
        ))
        assertEquals(listOf("Mincha", "Shacharit"), ShulTimes.decode(stored).map { it.label })
    }

    @Test
    fun corruptOrMissingStringDecodesToEmpty() {
        assertEquals(emptyList<ShulLine>(), ShulTimes.decode("not json {"))
        assertEquals(emptyList<ShulLine>(), ShulTimes.decode(null))
        assertEquals(emptyList<ShulLine>(), ShulTimes.decode(""))
    }

    @Test
    fun invalidFixedTimeResolvesToNull() {
        assertNull(ShulTimes.resolve(ShulLine("5", "Bad", ShulDay.DAY, time = "25:99"), times, zone, date))
        assertNull(ShulTimes.resolve(ShulLine("6", "Unpadded", ShulDay.DAY, time = "9:00"), times, zone, date))
    }

    @Test
    fun ruleAcrossTheDstChangeAddsExactMinutes() {
        // 2026-11-01 01:30 EDT; clocks fall back at 02:00, so +60 minutes is 01:30 EST, not 02:30.
        val dstDay = LocalDate.of(2026, 11, 1)
        val anchor = Date.from(java.time.OffsetDateTime.parse("2026-11-01T01:30-04:00").toInstant())
        val dayTimes = ShulTimes.DayTimes(sunset = anchor, candleLighting = null, havdalah = null, sunrise = null)
        val line = ShulLine("7", "Late", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = 60)
        assertEquals(Date(anchor.time + 60 * 60_000L), ShulTimes.resolve(line, dayTimes, zone, dstDay))
    }
}
