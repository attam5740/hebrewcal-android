package com.hebrewcal.data

import java.time.LocalDate
import java.time.LocalTime
import java.util.Date
import java.util.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Which day of Shabbat a [ShulLine] falls on: Friday evening or Shabbat day. */
@Serializable
enum class ShulDay { EVE, DAY }

/** The zman a rule-based [ShulLine] counts from. */
@Serializable
enum class Anchor { SUNSET, CANDLE_LIGHTING, HAVDALAH, SUNRISE }

/** One line of the shul's schedule: either a fixed [time] or [minutes] from an [anchor]. */
@Serializable
data class ShulLine(
    /** A UUID. */
    val id: String,
    val label: String,
    val day: ShulDay,
    /** A fixed clock time, `"HH:mm"`. */
    val time: String? = null,
    val anchor: Anchor? = null,
    /** Offset from [anchor]; negative means before it. */
    val minutes: Int = 0,
    /** A lesson (the label is its topic) rather than a prayer; the card lists lessons apart. */
    val lesson: Boolean = false
)

/** Storage format for the schedule (one JSON array in a single preference string) and its resolution to times. */
object ShulTimes {
    private val format = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(ShulLine.serializer())

    fun encode(lines: List<ShulLine>): String = format.encodeToString(serializer, lines)

    /**
     * The lines in [stored], or an empty list if it is missing or unreadable. A repeated id (a hand-edited
     * backup) keeps only its first line, since the editor list is keyed by id.
     */
    fun decode(stored: String?): List<ShulLine> {
        if (stored.isNullOrBlank()) return emptyList()
        return runCatching { format.decodeFromString(serializer, stored) }.getOrDefault(emptyList()).distinctBy { it.id }
    }

    /** The zmanim of one day that rules can count from. */
    data class DayTimes(val sunset: Date?, val candleLighting: Date?, val havdalah: Date?, val sunrise: Date?)

    /**
     * The clock time of a line on its day, or null when its anchor has no time that day.
     *
     * A fixed [ShulLine.time] (strict `"HH:mm"`; anything else, like "9:00" or "25:99", gives null) is that
     * wall-clock time on [date] in [zone]. A rule is the anchor's instant plus [ShulLine.minutes] of
     * elapsed time, so it stays exact across a DST change. A line with neither gives null.
     */
    fun resolve(line: ShulLine, times: DayTimes, zone: TimeZone, date: LocalDate): Date? {
        line.time?.let { text ->
            val clock = runCatching { LocalTime.parse(text) }.getOrNull() ?: return null
            return Date.from(date.atTime(clock).atZone(zone.toZoneId()).toInstant())
        }
        val base = when (line.anchor ?: return null) {
            Anchor.SUNSET -> times.sunset
            Anchor.CANDLE_LIGHTING -> times.candleLighting
            Anchor.HAVDALAH -> times.havdalah
            Anchor.SUNRISE -> times.sunrise
        } ?: return null
        return Date(base.time + line.minutes * 60_000L)
    }
}
