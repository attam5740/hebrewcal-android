package com.hebrewcal.ui.share

import com.hebrewcal.data.Card
import com.hebrewcal.data.Eve
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardLayoutTest {

    private fun eve(name: String, date: String, notBefore: Boolean = false) =
        Eve(name, date, "6 Cheshvan 5787", "5:56 PM", "6:14 PM", notBefore)

    private fun card(eves: Int, shul: Int, notes: Int, title: String = "Shabbat Parashat Noach") = Card(
        title = title,
        city = "New York City",
        eves = listOf(eve("Shabbat", "Fri Oct 16"), eve("Shavuot I", "Sat Oct 17", true), eve("Shavuot II", "Sun Oct 18", true)).take(eves),
        dayName = "Shabbat",
        dayDates = "Fri Oct 16 – Sat Oct 17, 2026 · 6 Cheshvan 5787",
        morning = listOf("Latest Shema (GRA)" to "9:55 AM", "Latest Shacharit (GRA)" to "10:50 AM"),
        havdalah = "6:53 PM",
        rabbeinuTam = "7:24 PM",
        shul = List(shul) { "Mincha & Kabbalat Shabbat $it" to "6:04 PM" },
        notes = List(notes) { "Shabbat Mevarchim: Rosh Chodesh Kislev is on Tuesday" },
        footer = "Candles 18 min before sunset · Havdalah at 8.5°",
        credit = "via Hebrew Calendar",
        closing = "Shabbat Shalom!"
    )

    @Test
    fun plainCardFits() {
        assertTrue(CardLayout.fits(CardLayout.blocks(card(eves = 1, shul = 4, notes = 1))))
    }

    @Test
    fun plainCardHeightsWithinTheMargins() {
        val total = CardLayout.blocks(card(eves = 1, shul = 4, notes = 1)).sumOf { it.height }
        assertTrue("total $total", total <= 1350 - CardLayout.TOP - CardLayout.BOTTOM)
    }

    @Test
    fun threeEveCardWithSixShulLinesAndThreeNotesFits() {
        val c = card(eves = 3, shul = 6, notes = 3, title = "Shavuot · Shabbat Parashat Naso")
        assertTrue(CardLayout.fits(CardLayout.blocks(c)))
    }

    @Test
    fun thirtyShulLinesDoNotFit() {
        assertFalse(CardLayout.fits(CardLayout.blocks(card(eves = 1, shul = 30, notes = 1))))
    }

    @Test
    fun extraEvesBecomeCandleLightingRows() {
        val sections = CardLayout.sections(card(eves = 3, shul = 0, notes = 0))
        val candles = sections.first()
        assertTrue(candles.title, candles.title == "CANDLE LIGHTING")
        assertTrue(candles.rows.size == 2)
        assertTrue(candles.rows[0].second.startsWith("not before"))
    }
}
