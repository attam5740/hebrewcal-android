package com.hebrewcal.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray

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
    private val format = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(PersonalDate.serializer())

    /** The entries in [stored] that can be read; an unreadable element is skipped, not the whole list. */
    fun decode(stored: String?): List<PersonalDate> = split(stored)?.first ?: emptyList()

    fun encode(list: List<PersonalDate>): String = format.encodeToString(serializer, list)

    /**
     * [stored] with [transform] applied to its readable entries. Elements that fail to decode (say,
     * written by a newer version) are kept verbatim, so editing never destroys them. Returns null,
     * meaning "do not overwrite", when [stored] is non-blank but not a JSON array.
     */
    fun edit(stored: String?, transform: (List<PersonalDate>) -> List<PersonalDate>): String? {
        val (entries, unreadable) = split(stored) ?: return null
        val kept = format.encodeToJsonElement(serializer, transform(entries)).jsonArray
        return JsonArray(kept + unreadable).toString()
    }

    /** Readable entries and the raw undecodable elements, or null if [stored] is non-blank and not an array. */
    private fun split(stored: String?): Pair<List<PersonalDate>, List<JsonElement>>? {
        if (stored.isNullOrBlank()) return emptyList<PersonalDate>() to emptyList()
        val array = runCatching { format.parseToJsonElement(stored).jsonArray }.getOrNull() ?: return null
        val entries = mutableListOf<PersonalDate>()
        val unreadable = mutableListOf<JsonElement>()
        for (element in array) {
            runCatching { format.decodeFromJsonElement(PersonalDate.serializer(), element) }
                .onSuccess { entries += it }
                .onFailure { unreadable += element }
        }
        return entries to unreadable
    }
}

/** Comma-separated `"<id>@<hebrewYear>"` keys, as stored for silenced and alerted occurrences. */
internal fun decodeOccurrenceKeys(raw: String?): Set<String> =
    raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

internal fun encodeOccurrenceKeys(keys: Set<String>): String = keys.sorted().joinToString(",")
