package com.hebrewcal.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalAgendaTest {
    private fun entry(
        id: String = "a",
        name: String = "Sara",
        occasion: Occasion = Occasion.YAHRZEIT,
        sex: Sex? = null,
        year: Int = 5780,
        lead: Int? = 7
    ) = PersonalDate(id, name, occasion, sex, HebrewDay(year, 9, 12), leadDays = lead)

    private fun occ(e: PersonalDate, year: Int) = PersonalCalendar.occurrence(e, year)

    @Test fun todayLineForYahrzeit() {
        val e = entry()
        val d = occ(e, 5787)
        val items = PersonalAgenda.items(listOf(e), d, false, emptySet())
        assertEquals(1, items.size)
        assertEquals(AgendaItem.Kind.TODAY, items[0].kind)
        assertEquals("Yahrzeit: Sara · 7", PersonalAgenda.line(items[0], false))
        assertEquals("יארצייט: Sara · 7", PersonalAgenda.line(items[0], true))
    }

    @Test fun beginsTonightOnlyAfterNightfall() {
        val e = entry(lead = null)
        val d = occ(e, 5787)
        assertTrue(PersonalAgenda.items(listOf(e), d.minusDays(1), false, emptySet()).isEmpty())
        val tonight = PersonalAgenda.items(listOf(e), d.minusDays(1), true, emptySet())
        assertEquals(AgendaItem.Kind.BEGINS_TONIGHT, tonight.single().kind)
        assertEquals("Yahrzeit of Sara begins tonight — light a candle", PersonalAgenda.line(tonight.single(), false))
        assertEquals("יארצייט Sara מתחיל הלילה — הדלקת נר", PersonalAgenda.line(tonight.single(), true))
    }

    @Test fun upcomingWithinLeadDays() {
        val e = entry(lead = 7)
        val d = occ(e, 5787)
        val five = PersonalAgenda.items(listOf(e), d.minusDays(5), false, emptySet()).single()
        assertEquals(AgendaItem.Kind.UPCOMING, five.kind)
        assertEquals(5, five.daysAway)
        assertTrue(PersonalAgenda.line(five, false).startsWith("Yahrzeit of Sara in 5 days — "))
        assertTrue(PersonalAgenda.line(five, true).startsWith("יארצייט Sara בעוד 5 ימים — "))
        assertEquals(1, PersonalAgenda.items(listOf(e), d.minusDays(7), false, emptySet()).size)
        assertTrue(PersonalAgenda.items(listOf(e), d.minusDays(8), false, emptySet()).isEmpty())
        val one = PersonalAgenda.items(listOf(e), d.minusDays(1), false, emptySet()).single()
        assertTrue(PersonalAgenda.line(one, false).startsWith("Yahrzeit of Sara tomorrow — "))
        assertTrue(PersonalAgenda.line(one, true).startsWith("יארצייט Sara מחר — "))
    }

    @Test fun silenceIsPerOccurrence() {
        val e = entry()
        val d = occ(e, 5787)
        val silenced = setOf("a@5787")
        assertTrue(PersonalAgenda.items(listOf(e), d.minusDays(3), false, silenced).isEmpty())
        val next = occ(e, 5788)
        assertEquals(1, PersonalAgenda.items(listOf(e), next.minusDays(3), false, silenced).size)
    }

    @Test fun silenceNeverHidesToday() {
        val e = entry()
        val d = occ(e, 5787)
        val silenced = setOf("a@5787")
        assertEquals(AgendaItem.Kind.TODAY, PersonalAgenda.items(listOf(e), d, false, silenced).single().kind)
        assertEquals(AgendaItem.Kind.BEGINS_TONIGHT, PersonalAgenda.items(listOf(e), d.minusDays(1), true, silenced).single().kind)
    }

    @Test fun overlappingRemindersSortedByDate() {
        val late = entry(id = "late", name = "Aaron", lead = 30)
        val soon = PersonalDate("soon", "Zed", Occasion.WEDDING, null, HebrewDay(5780, 9, 5), leadDays = 30)
        val today = occ(soon, 5787).minusDays(10)
        val items = PersonalAgenda.items(listOf(late, soon), today, false, emptySet())
        assertEquals(listOf("soon", "late"), items.map { it.entry.id }.filter { it == "soon" || it == "late" })
        assertEquals(items.sortedBy { it.date }.map { it.key }, items.map { it.key })
    }

    @Test fun alertOnceWhenWindowOpens() {
        val e = entry(lead = 7)
        val d = occ(e, 5787)
        val first = PersonalAgenda.items(listOf(e), d.minusDays(7), false, emptySet())
        assertEquals(1, PersonalAgenda.alertsDue(first, emptySet()).size)
        assertTrue(PersonalAgenda.alertsDue(first, setOf("a@5787")).isEmpty())
    }

    @Test fun entryCreatedInsideWindowAlertsOnce() {
        val e = entry(lead = 7)
        val d = occ(e, 5787)
        val mid = PersonalAgenda.items(listOf(e), d.minusDays(3), false, emptySet())
        assertEquals(1, PersonalAgenda.alertsDue(mid, emptySet()).size)
        assertTrue(PersonalAgenda.alertsDue(mid, setOf("a@5787")).isEmpty())
    }

    @Test fun sameDayLeadAlertsOnTheDay() {
        val e = entry(lead = 0)
        val d = occ(e, 5787)
        assertTrue(PersonalAgenda.items(listOf(e), d.minusDays(1), false, emptySet()).isEmpty())
        val today = PersonalAgenda.items(listOf(e), d, false, emptySet())
        assertEquals(1, PersonalAgenda.alertsDue(today, emptySet()).size)
        assertTrue(PersonalAgenda.alertsDue(today, setOf("a@5787")).isEmpty())
    }

    @Test fun milestoneLine() {
        val e = entry(occasion = Occasion.BIRTHDAY, sex = Sex.FEMALE, year = 5775)
        val item = PersonalAgenda.items(listOf(e), occ(e, 5787), false, emptySet()).single()
        assertEquals(Milestone.BAT_MITZVAH, item.milestone)
        assertEquals("Bat mitzvah: Sara", PersonalAgenda.line(item, false))
        assertEquals("בת מצווה: Sara", PersonalAgenda.line(item, true))
        val bar = entry(occasion = Occasion.BIRTHDAY, sex = Sex.MALE, year = 5774)
        val b = PersonalAgenda.items(listOf(bar), occ(bar, 5787), false, emptySet()).single()
        assertEquals("Bar mitzvah: Sara", PersonalAgenda.line(b, false))
        assertEquals("בר מצווה: Sara", PersonalAgenda.line(b, true))
    }

    @Test fun birthdayAndWeddingLines() {
        val b = entry(occasion = Occasion.BIRTHDAY)
        val bi = PersonalAgenda.items(listOf(b), occ(b, 5787), false, emptySet()).single()
        assertEquals("Sara's Hebrew birthday · 7", PersonalAgenda.line(bi, false))
        assertEquals("יום הולדת עברי: Sara · 7", PersonalAgenda.line(bi, true))
        val w = entry(occasion = Occasion.WEDDING)
        val wi = PersonalAgenda.items(listOf(w), occ(w, 5787), false, emptySet()).single()
        assertEquals("Wedding anniversary: Sara · 7", PersonalAgenda.line(wi, false))
        assertEquals("יום נישואין: Sara · 7", PersonalAgenda.line(wi, true))
    }

    @Test fun onDayFindsOccurrences() {
        val e = entry()
        val d = occ(e, 5787)
        assertEquals(1, PersonalAgenda.onDay(listOf(e), d).size)
        assertTrue(PersonalAgenda.onDay(listOf(e), d.plusDays(1)).isEmpty())
        // Yahrzeit never before its first anniversary.
        assertTrue(PersonalAgenda.onDay(listOf(e), occ(e, 5780)).isEmpty())
    }

    @Test fun collapsedShowsCountWhenMany() {
        val a = entry(id = "a", name = "A", lead = 30)
        val b = entry(id = "b", name = "B", lead = 30)
        val d = occ(a, 5787)
        val two = PersonalAgenda.items(listOf(a, b), d.minusDays(5), false, emptySet())
        assertEquals("2 upcoming dates", PersonalAgenda.collapsedSummary(two, false))
        assertEquals("2 תאריכים קרובים", PersonalAgenda.collapsedSummary(two, true))
        assertEquals(null, PersonalAgenda.collapsedSummary(emptyList(), false))
        val one = two.take(1)
        assertEquals(PersonalAgenda.line(one[0], false), PersonalAgenda.collapsedSummary(one, false))
        val later = PersonalDate("c", "C", Occasion.WEDDING, null, HebrewDay(5780, 9, 20), leadDays = 30)
        val withToday = PersonalAgenda.items(listOf(later, a, b), d, false, emptySet())
        assertEquals(3, withToday.size)
        val summary = PersonalAgenda.collapsedSummary(withToday, false)!!
        assertTrue(summary.startsWith("Yahrzeit: A"))
    }

    @Test fun yahrzeitDayAfterNightfallIsOver() {
        val e = entry(lead = null)
        val d = occ(e, 5787)
        assertTrue(PersonalAgenda.items(listOf(e), d, true, emptySet()).isEmpty())
        assertEquals(AgendaItem.Kind.TODAY, PersonalAgenda.items(listOf(e), d, false, emptySet()).single().kind)
    }

    @Test fun eveOfBirthdayAfterNightfallIsToday() {
        val e = entry(occasion = Occasion.BIRTHDAY, sex = Sex.MALE, year = 5770, lead = 7)
        val d = occ(e, 5787)
        val eve = PersonalAgenda.items(listOf(e), d.minusDays(1), true, emptySet()).single()
        assertEquals(AgendaItem.Kind.TODAY, eve.kind)
        assertEquals(0, eve.daysAway)
        assertEquals(AgendaItem.Kind.UPCOMING, PersonalAgenda.items(listOf(e), d.minusDays(1), false, emptySet()).single().kind)
    }
}
