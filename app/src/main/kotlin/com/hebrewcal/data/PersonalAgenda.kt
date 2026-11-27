package com.hebrewcal.data

import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import java.time.LocalDate

/** One personal date that is on today's agenda: the day itself, its eve, or an advance reminder. */
data class AgendaItem(
    val entry: PersonalDate,
    val hebrewYear: Int,
    val date: LocalDate,
    val daysAway: Int,
    val kind: Kind,
    val milestone: Milestone?,
    val count: Int
) {
    enum class Kind { TODAY, BEGINS_TONIGHT, UPCOMING }

    /** Identifies this occurrence in the silenced and alerted sets. */
    val key: String get() = "${entry.id}@$hebrewYear"
}

/** Which personal dates and reminders show today, which alerts to post, and their text. */
object PersonalAgenda {
    /** [today] civil date; [afterNightfall] true once tzet has passed (yahrzeit "begins tonight" for tomorrow's). */
    fun items(entries: List<PersonalDate>, today: LocalDate, afterNightfall: Boolean, silenced: Set<String>): List<AgendaItem> =
        entries.mapNotNull { entry ->
            val (year, date) = PersonalCalendar.next(entry, today)
            val away = (date.toEpochDay() - today.toEpochDay()).toInt()
            val lead = entry.leadDays
            val kind = when {
                away == 0 -> AgendaItem.Kind.TODAY
                away == 1 && entry.occasion == Occasion.YAHRZEIT && afterNightfall -> AgendaItem.Kind.BEGINS_TONIGHT
                lead != null && away <= lead && "${entry.id}@$year" !in silenced -> AgendaItem.Kind.UPCOMING
                else -> return@mapNotNull null
            }
            item(entry, year, date, away, kind)
        }.sortedWith(compareBy({ it.date }, { it.entry.name }))

    /**
     * Items to alert for now: upcoming ones in their reminder window (the first day it is seen, so an entry
     * created inside the window alerts once too), and same-day ([PersonalDate.leadDays] 0) ones on the day.
     */
    fun alertsDue(items: List<AgendaItem>, alerted: Set<String>): List<AgendaItem> =
        items.filter { item ->
            item.key !in alerted && when (item.kind) {
                AgendaItem.Kind.UPCOMING -> true
                AgendaItem.Kind.TODAY -> item.entry.leadDays == 0
                AgendaItem.Kind.BEGINS_TONIGHT -> false
            }
        }

    /** Entries that fall on [date] (day sheet, calendar marks), as TODAY items. */
    fun onDay(entries: List<PersonalDate>, date: LocalDate): List<AgendaItem> {
        val year = JewishDate(date).jewishYear
        return entries.mapNotNull { entry ->
            val first = if (entry.occasion == Occasion.YAHRZEIT) entry.hebrew.year + 1 else entry.hebrew.year
            (year - 1..year + 1).firstOrNull { it >= first && PersonalCalendar.occurrence(entry, it) == date }
                ?.let { item(entry, it, date, 0, AgendaItem.Kind.TODAY) }
        }.sortedBy { it.entry.name }
    }

    /** Civil dates in [from]..[to] on which any of [entries] falls (calendar marks), honouring the yahrzeit first anniversary. */
    fun datesIn(entries: List<PersonalDate>, from: LocalDate, to: LocalDate): Set<LocalDate> {
        val years = JewishDate(from).jewishYear..JewishDate(to).jewishYear
        return entries.flatMap { entry ->
            val first = if (entry.occasion == Occasion.YAHRZEIT) entry.hebrew.year + 1 else entry.hebrew.year
            years.filter { it >= first }.map { PersonalCalendar.occurrence(entry, it) }
        }.filter { !it.isBefore(from) && !it.isAfter(to) }.toSet()
    }

    fun line(item: AgendaItem, hebrew: Boolean): String {
        val name = item.entry.name
        return when (item.kind) {
            AgendaItem.Kind.TODAY -> todayLine(item, name, hebrew)
            AgendaItem.Kind.BEGINS_TONIGHT ->
                if (hebrew) "יארצייט $name מתחיל הלילה — הדלקת נר" else "Yahrzeit of $name begins tonight — light a candle"
            AgendaItem.Kind.UPCOMING -> {
                val what = occasionLabel(item, hebrew)
                val date = hebrewDate(item.date, hebrew)
                val n = item.daysAway
                if (hebrew) "$what $name ${if (n == 1) "מחר" else "בעוד $n ימים"} — $date"
                else "$what of $name ${if (n == 1) "tomorrow" else "in $n days"} — $date"
            }
        }
    }

    /**
     * One line for a collapsed agenda: null when empty, the line itself for a single item, otherwise the
     * first of today's items if there are any, else a count of the upcoming dates.
     */
    fun collapsedSummary(items: List<AgendaItem>, hebrew: Boolean): String? {
        if (items.isEmpty()) return null
        if (items.size == 1) return line(items[0], hebrew)
        items.firstOrNull { it.kind != AgendaItem.Kind.UPCOMING }?.let { return line(it, hebrew) }
        val n = items.size
        return if (hebrew) "$n תאריכים קרובים" else "$n upcoming dates"
    }

    private fun item(entry: PersonalDate, year: Int, date: LocalDate, away: Int, kind: AgendaItem.Kind) =
        AgendaItem(entry, year, date, away, kind, PersonalCalendar.milestone(entry, year), PersonalCalendar.count(entry, year))

    private fun todayLine(item: AgendaItem, name: String, hebrew: Boolean): String {
        val n = item.count
        return when (item.milestone) {
            Milestone.BAT_MITZVAH -> if (hebrew) "בת מצווה: $name" else "Bat mitzvah: $name"
            Milestone.BAR_MITZVAH -> if (hebrew) "בר מצווה: $name" else "Bar mitzvah: $name"
            null -> when (item.entry.occasion) {
                Occasion.YAHRZEIT -> if (hebrew) "יארצייט: $name · $n" else "Yahrzeit: $name · $n"
                Occasion.BIRTHDAY -> if (hebrew) "יום הולדת עברי: $name · $n" else "$name's Hebrew birthday · $n"
                Occasion.WEDDING -> if (hebrew) "יום נישואין: $name · $n" else "Wedding anniversary: $name · $n"
            }
        }
    }

    private fun occasionLabel(item: AgendaItem, hebrew: Boolean): String = when (item.milestone) {
        Milestone.BAT_MITZVAH -> if (hebrew) "בת מצווה" else "Bat mitzvah"
        Milestone.BAR_MITZVAH -> if (hebrew) "בר מצווה" else "Bar mitzvah"
        null -> when (item.entry.occasion) {
            Occasion.YAHRZEIT -> if (hebrew) "יארצייט" else "Yahrzeit"
            Occasion.BIRTHDAY -> if (hebrew) "יום הולדת עברי" else "Hebrew birthday"
            Occasion.WEDDING -> if (hebrew) "יום נישואין" else "Wedding anniversary"
        }
    }

    private fun hebrewDate(date: LocalDate, hebrew: Boolean): String {
        val f = HebrewDateFormatter().apply { isHebrewFormat = hebrew; isUseGershGershayim = true }
        return f.format(JewishDate(date))
    }
}
