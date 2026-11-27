package com.hebrewcal.ui.settings

import com.hebrewcal.data.HebrewDay
import com.hebrewcal.data.Occasion
import com.hebrewcal.data.PersonalCalendar
import com.hebrewcal.data.PersonalDate
import com.hebrewcal.data.Sex
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import java.time.LocalDate

/** Editor state for one [PersonalDate]; the date is either a Gregorian one (plus sunset flag) or a Hebrew one. */
internal data class PersonalDateForm(
    val name: String = "",
    val occasion: Occasion = Occasion.YAHRZEIT,
    val sex: Sex? = null,
    val useHebrew: Boolean = false,
    val gregorian: LocalDate? = null,
    val afterSunset: Boolean = false,
    val hebrew: HebrewDay? = null,
    val leadDays: Int? = null,
    val note: String = ""
) {
    /** The Hebrew date this form stands for, or null while none is chosen. Adar II in a plain year becomes Adar; the day is clamped to the month. */
    fun resolvedHebrew(): HebrewDay? {
        if (!useHebrew) return gregorian?.let { PersonalCalendar.fromGregorian(it, afterSunset) }
        val h = hebrew ?: return null
        val month = if (h.month == 13 && !JewishDate(h.year, 7, 1).isJewishLeapYear) 12 else h.month
        return HebrewDay(h.year, month, minOf(h.day, JewishDate(h.year, month, 1).daysInJewishMonth))
    }

    /**
     * This form with the date mode switched. Going to Hebrew starts from the date currently shown
     * (resolved while still in Gregorian mode), then any earlier Hebrew pick, then [fallback].
     */
    fun withHebrewMode(on: Boolean, fallback: HebrewDay): PersonalDateForm =
        if (on == useHebrew) this
        else if (on) copy(useHebrew = true, hebrew = resolvedHebrew() ?: hebrew ?: fallback)
        else copy(useHebrew = false)

    /** The entry to store under [id], or null when the name is blank or no date is chosen. */
    fun toEntry(id: String): PersonalDate? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val resolved = resolvedHebrew() ?: return null
        val entered = if (useHebrew) null else gregorian
        return PersonalDate(
            id = id,
            name = trimmed,
            occasion = occasion,
            sex = if (occasion == Occasion.BIRTHDAY) sex else null,
            hebrew = resolved,
            gregorian = entered?.toString(),
            afterSunset = entered != null && afterSunset,
            leadDays = leadDays,
            note = note.trim()
        )
    }
}

/** The editor state for an existing entry; entries entered in Gregorian reopen in Gregorian. */
internal fun PersonalDate.toForm(): PersonalDateForm {
    val greg = gregorian?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    return PersonalDateForm(
        name = name, occasion = occasion, sex = sex,
        useHebrew = greg == null, gregorian = greg, afterSunset = afterSunset,
        hebrew = hebrew, leadDays = leadDays, note = note
    )
}

/** Saves a form across activity recreation. */
internal val PersonalDateFormSaver: androidx.compose.runtime.saveable.Saver<PersonalDateForm, Any> =
    androidx.compose.runtime.saveable.listSaver(
        save = { f ->
            listOf(
                f.name, f.occasion.ordinal, f.sex?.ordinal ?: -1, f.useHebrew, f.gregorian?.toEpochDay() ?: Long.MIN_VALUE,
                f.afterSunset, f.hebrew?.year ?: -1, f.hebrew?.month ?: -1, f.hebrew?.day ?: -1, f.leadDays ?: -1, f.note
            )
        },
        restore = { l ->
            PersonalDateForm(
                name = l[0] as String, occasion = Occasion.values()[l[1] as Int],
                sex = (l[2] as Int).takeIf { it >= 0 }?.let { Sex.values()[it] },
                useHebrew = l[3] as Boolean,
                gregorian = (l[4] as Long).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay),
                afterSunset = l[5] as Boolean,
                hebrew = (l[6] as Int).takeIf { it >= 0 }?.let { HebrewDay(it, l[7] as Int, l[8] as Int) },
                leadDays = (l[9] as Int).takeIf { it >= 0 }, note = l[10] as String
            )
        }
    )
