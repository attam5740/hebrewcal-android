package com.hebrewcal.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalLinesTest {
    private val today = LocalDate.of(2026, 11, 27)

    private fun item(id: String, away: Int, kind: AgendaItem.Kind = AgendaItem.Kind.UPCOMING) = AgendaItem(
        PersonalDate(id, "N$id", Occasion.BIRTHDAY, Sex.FEMALE, HebrewDay(5760, 9, 12), leadDays = 7),
        5787, today.plusDays(away.toLong()), away, kind, null, 27
    )

    @Test fun notificationListsUpToThreeThenCountsTheRest() {
        val five = (1..5).map { item("$it", it) }
        val shown = PersonalLines.list(five, PersonalLines.NOTIFICATION_MAX)
        assertEquals(five.take(3), shown.items)
        assertEquals(2, shown.more)
        assertEquals("+2 more", PersonalLines.moreText(2, false))
        assertEquals("+2 נוספים", PersonalLines.moreText(2, true))
        val two = (1..2).map { item("$it", it) }
        assertEquals(PersonalLines.Shown(two, 0), PersonalLines.list(two, PersonalLines.NOTIFICATION_MAX))
    }

    @Test fun collapsedSlotAloneWhenNoHoliday() {
        val items = listOf(item("a", 3))
        assertEquals(PersonalAgenda.line(items[0], false), PersonalLines.collapsedLine("", items, false))
        assertEquals(PersonalAgenda.line(items[0], false), PersonalLines.collapsedLine("  ", items, false))
        assertEquals("", PersonalLines.collapsedLine("", emptyList(), false))
    }

    @Test fun collapsedHolidayAloneWithoutItems() {
        assertEquals("חנוכה", PersonalLines.collapsedLine("חנוכה", emptyList(), false))
    }

    @Test fun collapsedPutsTodaysYahrzeitBeforeTheHoliday() {
        val today = item("y", 0, AgendaItem.Kind.TODAY)
        val tonight = item("t", 1, AgendaItem.Kind.BEGINS_TONIGHT)
        assertEquals("${PersonalAgenda.line(today, false)} · Omer 5", PersonalLines.collapsedLine("Omer 5", listOf(today), false))
        assertEquals("${PersonalAgenda.line(tonight, true)} · שַׁבָּת", PersonalLines.collapsedLine("שַׁבָּת", listOf(tonight), true))
        // Today's item leads even when upcoming ones are listed with it.
        val mixed = listOf(today, item("b", 3), item("c", 4))
        assertEquals("${PersonalAgenda.line(today, false)} · Chanukah", PersonalLines.collapsedLine("Chanukah", mixed, false))
    }

    @Test fun collapsedPutsUpcomingAfterTheHoliday() {
        val three = (1..3).map { item("$it", it) }
        assertEquals("Chanukah · 3 upcoming dates", PersonalLines.collapsedLine("Chanukah", three, false))
        val one = listOf(item("a", 3))
        assertEquals("Chanukah · ${PersonalAgenda.line(one[0], false)}", PersonalLines.collapsedLine("Chanukah", one, false))
    }

    @Test fun onlyUpcomingRemindersCanBeSilenced() {
        assertTrue(PersonalLines.silenceable(item("a", 3)))
        assertFalse(PersonalLines.silenceable(item("a", 0, AgendaItem.Kind.TODAY)))
        assertFalse(PersonalLines.silenceable(item("a", 1, AgendaItem.Kind.BEGINS_TONIGHT)))
    }

    @Test fun smallWidgetShowsTheSummaryLargeShowsTwoLines() {
        val three = (1..3).map { item("$it", it) }
        assertEquals(PersonalLines.Widget.Summary("3 upcoming dates"), PersonalLines.widget(three, large = false, hebrew = false))
        assertEquals(PersonalLines.Widget.Lines(PersonalLines.Shown(three.take(2), 1)), PersonalLines.widget(three, large = true, hebrew = false))
        assertNull(PersonalLines.widget(emptyList(), large = true, hebrew = false))
        assertNull(PersonalLines.widget(emptyList(), large = false, hebrew = false))
    }

    @Test fun alertIdsAreStableAndClearOfTheOtherNotifications() {
        val keys = listOf("a@5787", "b@5787", "a@5788", "", "x".repeat(40))
        keys.forEach { key ->
            val id = PersonalLines.notificationId(key)
            assertEquals(id, PersonalLines.notificationId(key))
            assertTrue(id in PersonalLines.ALERT_ID_RANGE)
        }
        // The persistent notification and the request codes in use (0, 2000s, 3000s) are outside the range.
        listOf(0, 1001, 2000, 2500, 3001, 3017).forEach { assertFalse(it in PersonalLines.ALERT_ID_RANGE) }
        assertNotEquals(PersonalLines.notificationId("a@5787"), PersonalLines.notificationId("a@5788"))
    }
}
