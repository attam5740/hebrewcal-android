package com.hebrewcal.ui.settings

import com.hebrewcal.data.Anchor
import com.hebrewcal.data.CalendarLocation
import com.hebrewcal.data.ShabbatCard
import com.hebrewcal.data.ShabbatTimes
import com.hebrewcal.data.ShulDay
import com.hebrewcal.data.ShulLine
import com.hebrewcal.data.ShulTimes
import com.hebrewcal.data.UserPreferences
import com.hebrewcal.data.ZmanimTimeFormat
import com.kosherjava.zmanim.ComplexZmanimCalendar
import com.kosherjava.zmanim.util.GeoLocation
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Texts and times the shul-times screens show for a [ShulLine]. */
object ShulTimePreview {

    fun anchorName(anchor: Anchor, hebrew: Boolean): String = when (anchor) {
        Anchor.SUNSET -> if (hebrew) "שקיעה" else "sunset"
        Anchor.CANDLE_LIGHTING -> if (hebrew) "הדלקת נרות" else "candle lighting"
        Anchor.HAVDALAH -> if (hebrew) "הבדלה" else "havdalah"
        Anchor.SUNRISE -> if (hebrew) "זריחה" else "sunrise"
    }

    /**
     * The anchors a rule on [day] can count from: the eve has sunset and candle lighting, the day has sunrise,
     * sunset and havdalah. Others never resolve on that day, so the editor does not offer them.
     */
    fun allowedAnchors(day: ShulDay): List<Anchor> = when (day) {
        ShulDay.EVE -> listOf(Anchor.SUNSET, Anchor.CANDLE_LIGHTING)
        ShulDay.DAY -> listOf(Anchor.SUNRISE, Anchor.SUNSET, Anchor.HAVDALAH)
    }

    /** [anchor] if a rule on [day] can count from it, else the day's first allowed anchor. */
    fun anchorFor(day: ShulDay, anchor: Anchor): Anchor =
        allowedAnchors(day).let { if (anchor in it) anchor else it.first() }

    /** The rule as a short chip: "fixed" for a clock time, else "sunset − 10", "havdalah + 15", or the bare anchor for 0. */
    fun chip(line: ShulLine, hebrew: Boolean): String {
        if (line.time != null) return if (hebrew) "קבוע" else "fixed"
        val anchor = line.anchor ?: return ""
        val name = anchorName(anchor, hebrew)
        return when {
            line.minutes > 0 -> "$name + ${line.minutes}"
            line.minutes < 0 -> "$name − ${-line.minutes}"
            else -> name
        }
    }

    /**
     * The line's time on the coming run of holy days from [from]: an EVE line on the first eve, a DAY line on the
     * last day, as the Shabbat card resolves them. Null without a location or when the anchor has no time.
     */
    fun coming(line: ShulLine, prefs: UserPreferences, from: LocalDate, zone: TimeZone = TimeZone.getDefault()): Date? {
        val lat = prefs.zmanimManualLat
        val lng = prefs.zmanimManualLng
        if (lat == 0.0 && lng == 0.0) return null
        val israel = prefs.location == CalendarLocation.ISRAEL
        val days = ShabbatCard.run(from, israel)
        val zoneId = zone.toZoneId()
        fun noon(d: LocalDate): Date = Date.from(d.atTime(12, 0).atZone(zoneId).toInstant())
        val geo = GeoLocation("Shul", lat, lng, 0.0, zone)
        fun sun(d: LocalDate) = ComplexZmanimCalendar(geo).apply { calendar.time = noon(d) }
        fun shabbat(d: LocalDate) = ShabbatTimes.calculate(
            noon(d), lat, lng, 0.0, zone, israel, prefs.candleLightingOffsetMinutes, prefs.havdalahOpinion
        )
        return when (line.day) {
            ShulDay.EVE -> {
                val eve = days.first().minusDays(1)
                val s = sun(eve)
                ShulTimes.resolve(line, ShulTimes.DayTimes(s.sunset, shabbat(eve).candleLighting, null, s.sunrise), zone, eve)
            }
            ShulDay.DAY -> {
                val last = days.last()
                val s = sun(last)
                ShulTimes.resolve(line, ShulTimes.DayTimes(s.sunset, null, shabbat(last).havdalah, s.sunrise), zone, last)
            }
        }
    }

    /** [time] in the user's 12/24-hour format. */
    fun format(time: Date, prefs: UserPreferences, zone: TimeZone = TimeZone.getDefault()): String =
        SimpleDateFormat(
            if (prefs.zmanimTimeFormat == ZmanimTimeFormat.TWELVE_HOUR) "h:mm a" else "HH:mm", Locale.getDefault()
        ).apply { timeZone = zone }.format(time)
}
