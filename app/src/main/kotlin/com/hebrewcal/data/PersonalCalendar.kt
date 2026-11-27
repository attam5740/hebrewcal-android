package com.hebrewcal.data

import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import java.time.LocalDate

/** Which coming-of-age a birthday year marks. */
enum class Milestone { BAT_MITZVAH, BAR_MITZVAH }

/** Gregorian to Hebrew conversion and yearly occurrences of [PersonalDate] entries. */
object PersonalCalendar {
    private const val ADAR = 12
    private const val ADAR_II = 13

    /** The Hebrew date of [date]; [afterSunset] means the event fell after nightfall, so it belongs to the next Hebrew day. */
    fun fromGregorian(date: LocalDate, afterSunset: Boolean): HebrewDay {
        val jd = JewishDate(if (afterSunset) date.plusDays(1) else date)
        return HebrewDay(jd.jewishYear, jd.jewishMonth, jd.jewishDayOfMonth)
    }

    /** The occurrence of [entry] in Hebrew year [year], as a Gregorian date (the daytime of that Hebrew date). */
    fun occurrence(entry: PersonalDate, year: Int): LocalDate {
        val h = entry.hebrew
        val storedLeap = JewishDate(h.year, 7, 1).isJewishLeapYear
        val targetLeap = JewishDate(year, 7, 1).isJewishLeapYear
        val month = when {
            h.month == ADAR_II || (h.month == ADAR && storedLeap) ->
                if (targetLeap) h.month else ADAR
            h.month == ADAR && targetLeap ->
                if (entry.occasion == Occasion.YAHRZEIT) ADAR else ADAR_II
            else -> h.month
        }
        val day = minOf(h.day, JewishDate(year, month, 1).daysInJewishMonth)
        return JewishDate(year, month, day).localDate
    }

    /** The first occurrence on or after [from] (a civil date), and its Hebrew year. Yahrzeits never before the first anniversary. */
    fun next(entry: PersonalDate, from: LocalDate): Pair<Int, LocalDate> {
        val first = if (entry.occasion == Occasion.YAHRZEIT) entry.hebrew.year + 1 else entry.hebrew.year
        // The Hebrew year turns at Tishrei, so an occurrence in year N can fall before or after one in N-1; check a window.
        val current = JewishDate(from).jewishYear
        for (year in maxOf(first, current - 1)..maxOf(first, current + 1)) {
            val date = occurrence(entry, year)
            if (!date.isBefore(from)) return year to date
        }
        val year = maxOf(first, current + 2)
        return year to occurrence(entry, year)
    }

    /** "Bat mitzvah" / "Bar mitzvah" label key when [year] is the 12th (female) / 13th (male) Hebrew birthday, else null. */
    fun milestone(entry: PersonalDate, year: Int): Milestone? {
        if (entry.occasion != Occasion.BIRTHDAY) return null
        return when {
            entry.sex == Sex.FEMALE && count(entry, year) == 12 -> Milestone.BAT_MITZVAH
            entry.sex == Sex.MALE && count(entry, year) == 13 -> Milestone.BAR_MITZVAH
            else -> null
        }
    }

    /** Years since the stored year (yahrzeit count, age, anniversary). */
    fun count(entry: PersonalDate, year: Int): Int = year - entry.hebrew.year
}
