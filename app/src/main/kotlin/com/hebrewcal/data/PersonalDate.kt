package com.hebrewcal.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** What a [PersonalDate] marks. */
@Serializable
enum class Occasion { YAHRZEIT, BIRTHDAY, WEDDING }

/** Needed for birthdays only, to know bar versus bat mitzvah. */
@Serializable
enum class Sex { FEMALE, MALE }

/** A Hebrew date in KosherJava numbering: Nisan = 1 ... Adar = 12, Adar II = 13; Tishrei = 7. */
@Serializable
data class HebrewDay(val year: Int, val month: Int, val day: Int)

/** One yahrzeit, birthday or wedding anniversary the user keeps, anchored to a Hebrew date. */
@Serializable
data class PersonalDate(
    /** A UUID. */
    val id: String,
    val name: String,
    val occasion: Occasion,
    val sex: Sex? = null,
    val hebrew: HebrewDay,
    /** ISO date as entered, for display only. */
    val gregorian: String? = null,
    val afterSunset: Boolean = false,
    /** Days of advance notice (0, 1, 3, 7, 14 or 30); null means no advance reminder. */
    val leadDays: Int? = null,
    val note: String = ""
)

/** Storage format for the entry list: one JSON array in a single preference string. */
object PersonalDates {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(PersonalDate.serializer())

    /** The stored entries, or an empty list when [json] is null or unreadable. */
    fun decode(json: String?): List<PersonalDate> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching { this.json.decodeFromString(serializer, json) }.getOrDefault(emptyList())
    }

    fun encode(list: List<PersonalDate>): String = json.encodeToString(serializer, list)
}

/** Comma-separated `"<id>@<hebrewYear>"` keys, as stored for silenced and alerted occurrences. */
internal fun decodeOccurrenceKeys(raw: String?): Set<String> =
    raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

internal fun encodeOccurrenceKeys(keys: Set<String>): String = keys.sorted().joinToString(",")
