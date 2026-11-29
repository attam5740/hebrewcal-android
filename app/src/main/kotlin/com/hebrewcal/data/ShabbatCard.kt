package com.hebrewcal.data

import com.kosherjava.zmanim.ComplexZmanimCalendar
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import com.kosherjava.zmanim.util.GeoLocation
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** What the user chose to include on a shared Shabbat card. */
data class CardOptions(
    val hebrew: Boolean,
    val print: Boolean,
    val morningZmanim: Boolean = false,
    val shulTimes: Boolean = true,
    val credit: Boolean = true,
    val roundShulToFive: Boolean = false
)

/** One evening of candle lighting: [name] is what begins that night ("Shabbat", "Pesach II"). */
data class Eve(
    val name: String,
    /** The civil date of the evening (the day before the holy day). */
    val gregorian: String,
    /** The Hebrew date of the night, which is already the holy day's date (6 Cheshvan for Fri Oct 16, 2026). */
    val hebrewDate: String,
    val candleLighting: String,
    val sunset: String,
    /** A second night: candles are lit from nightfall, not before sunset. */
    val notBefore: Boolean
)

/** The finished strings of a card; [ShabbatCardText] and the renderer lay them out. */
data class Card(
    val title: String,
    val city: String,
    val eves: List<Eve>,
    val dayName: String,
    val dayDates: String,
    val morning: List<Pair<String, String>>,
    val havdalah: String,
    val shul: List<Pair<String, String>>,
    /** The shul's lessons: topic to time. */
    val lessons: List<Pair<String, String>>,
    /** Fast, Shabbat Mevarchim and clock-change lines. */
    val notes: List<String>,
    val footer: String,
    val credit: String?,
    val closing: String
)

/** Builds the shareable card for one run of consecutive holy days (Shabbat and/or Yom Tov). */
object ShabbatCard {

    private const val DASH = "—"

    private val MORNING_KEYS = listOf(
        ZmanimKeys.SOF_ZMAN_SHEMA_GRA, ZmanimKeys.SOF_ZMAN_SHEMA_MGA,
        ZmanimKeys.SOF_ZMAN_TEFILLA_GRA, ZmanimKeys.SOF_ZMAN_TEFILLA_MGA
    )

    private fun jcal(date: LocalDate, israel: Boolean) = JewishCalendar(date).apply { inIsrael = israel }

    private fun holy(date: LocalDate, israel: Boolean) = jcal(date, israel).isAssurBemelacha

    /**
     * The run of consecutive days on which work is forbidden that contains [from], or the next such run.
     * Each day's eve (the evening before it) is when its candles are lit.
     */
    fun run(from: LocalDate, israel: Boolean): List<LocalDate> {
        var start = from
        var guard = 0
        while (!holy(start, israel) && guard++ < 14) start = start.plusDays(1)
        while (holy(start.minusDays(1), israel)) start = start.minusDays(1)
        val days = mutableListOf(start)
        while (holy(days.last().plusDays(1), israel)) days += days.last().plusDays(1)
        return days
    }

    fun build(
        from: LocalDate,
        prefs: UserPreferences,
        options: CardOptions,
        zone: TimeZone = TimeZone.getDefault()
    ): Card? {
        val lat = prefs.zmanimManualLat
        val lng = prefs.zmanimManualLng
        if (lat == 0.0 && lng == 0.0) return null
        val israel = prefs.location == CalendarLocation.ISRAEL
        val he = options.hebrew
        val days = run(from, israel)
        val first = days.first()
        val last = days.last()
        val zoneId = zone.toZoneId()
        fun noon(d: LocalDate): Date = Date.from(d.atTime(12, 0).atZone(zoneId).toInstant())
        // The card's language is chosen on the share sheet, not by the phone: a Hebrew card never shows "AM"/"PM",
        // an English one never shows Hebrew or Arabic-Indic digits.
        val timeLocale = if (he) Locale("iw") else Locale.US
        val timeFormat = SimpleDateFormat(
            if (prefs.zmanimTimeFormat == ZmanimTimeFormat.TWELVE_HOUR) "h:mm a" else "HH:mm", timeLocale
        ).apply { timeZone = zone }
        fun fmt(d: Date?): String = d?.let { timeFormat.format(it) } ?: DASH
        val geo = GeoLocation("Card", lat, lng, 0.0, zone)
        fun sun(d: LocalDate) = ComplexZmanimCalendar(geo).apply { calendar.time = noon(d) }
        fun shabbat(d: LocalDate) = ShabbatTimes.calculate(
            noon(d), lat, lng, 0.0, zone, israel, prefs.candleLightingOffsetMinutes, prefs.havdalahOpinion
        )
        val hebrewFormatter = HebrewDateFormatter().apply { isHebrewFormat = he; isUseGershGershayim = true }

        val eves = days.map { day ->
            val eve = day.minusDays(1)
            Eve(
                name = dayName(day, israel, he),
                gregorian = gregorian(eve, he),
                hebrewDate = hebrewDate(jcal(day, israel), hebrewFormatter, he),
                candleLighting = fmt(shabbat(eve).candleLighting),
                sunset = fmt(sun(eve).sunset),
                notBefore = holy(eve, israel) && eve.dayOfWeek != DayOfWeek.FRIDAY
            )
        }

        val morning = if (!options.morningZmanim) emptyList() else {
            ZmanimRepository().getZmanim(
                lat, lng, 0.0, zone, noon(first), prefs.selectedZmanim.intersect(MORNING_KEYS.toSet()),
                prefs.zmanimTimeFormat, israel, prefs.candleLightingOffsetMinutes, prefs.havdalahOpinion
            ).entries.map { (if (he) ZmanimKeys.hebrewName(it.key) else morningName(it.key)) to fmt(it.time) }
        }

        val end = shabbat(last)

        val shul = if (!options.shulTimes) emptyList() else {
            val eveDay = first.minusDays(1)
            val eveTimes = ShulTimes.DayTimes(sun(eveDay).sunset, shabbat(eveDay).candleLighting, null, sun(eveDay).sunrise)
            val dayTimes = ShulTimes.DayTimes(sun(last).sunset, null, end.havdalah, sun(last).sunrise)
            prefs.shulTimes.map { line ->
                val resolved = when (line.day) {
                    ShulDay.EVE -> ShulTimes.resolve(line, eveTimes, zone, eveDay)
                    ShulDay.DAY -> ShulTimes.resolve(line, dayTimes, zone, last)
                }
                // A typed underscore (or a pasted one) reads as a stray mark on a card and in WhatsApp, where it also
                // toggles italics: show a space instead.
                Triple(line.label.replace('_', ' ').trim(), fmt(if (options.roundShulToFive) resolved?.let(::roundToFive) else resolved), line.lesson)
            }
        }

        val notes = listOfNotNull(
            fastNote(last, israel, lat, lng, zone, he, ::fmt),
            mevarchimNote(days, israel, prefs.zmanimTimeFormat, he, timeLocale),
            clockNote(first.minusDays(1), zoneId, he)
        )

        val hasYomTov = days.any { jcal(it, israel).isYomTovAssurBemelacha }
        val hasShabbat = days.any { it.dayOfWeek == DayOfWeek.SATURDAY }
        val yomKippurOnly = days.all { jcal(it, israel).yomTovIndex == JewishCalendar.YOM_KIPPUR }
        val closing = when {
            yomKippurOnly -> if (he) "גמר חתימה טובה!" else "G'mar Chatimah Tovah!"
            hasYomTov && hasShabbat -> if (he) "שבת שלום וחג שמח!" else "Shabbat Shalom and Chag Sameach!"
            hasYomTov -> if (he) "חג שמח!" else "Chag Sameach!"
            else -> if (he) "שבת שלום!" else "Shabbat Shalom!"
        }

        return Card(
            title = title(days, israel, he),
            city = city(prefs, he),
            eves = eves,
            dayName = if (days.size == 1) dayName(first, israel, he)
                else "${dayName(first, israel, he)} – ${dayName(last, israel, he)}",
            dayDates = "${gregorianRange(first.minusDays(1), last, he)} · ${hebrewRange(jcal(first, israel), jcal(last, israel), hebrewFormatter, he)}",
            morning = morning,
            havdalah = fmt(end.havdalah),
            shul = shul.filterNot { it.third }.map { it.first to it.second },
            lessons = shul.filter { it.third }.map { it.first to it.second },
            notes = notes,
            footer = footer(prefs, he),
            credit = if (options.credit) (if (he) "באמצעות לוח שנה עברי" else "via Hebrew Calendar") else null,
            closing = closing
        )
    }

    private fun roundToFive(d: Date): Date {
        val step = 5 * 60_000L
        return Date((d.time + step / 2) / step * step)
    }

    private fun morningName(key: String) = when (key) {
        ZmanimKeys.SOF_ZMAN_SHEMA_GRA -> "Latest Shema (GRA)"
        ZmanimKeys.SOF_ZMAN_SHEMA_MGA -> "Latest Shema (MGA)"
        ZmanimKeys.SOF_ZMAN_TEFILLA_GRA -> "Latest Shacharit (GRA)"
        ZmanimKeys.SOF_ZMAN_TEFILLA_MGA -> "Latest Shacharit (MGA)"
        else -> ZmanimKeys.displayName(key)
    }

    // ---- names ---------------------------------------------------------------------------

    /** The Yom Tov's name with its day ("Pesach II"), or null when the day is not Yom Tov. */
    private fun yomTovName(c: JewishCalendar, he: Boolean): String? {
        if (!c.isYomTovAssurBemelacha) return null
        val day = c.jewishDayOfMonth
        val two = !c.inIsrael
        fun n(en: String, hb: String, ord: Int?): String =
            if (ord == null) (if (he) hb else en)
            else if (he) "$hb ${if (ord == 1) "א׳" else "ב׳"}" else "$en ${if (ord == 1) "I" else "II"}"
        return when (c.yomTovIndex) {
            JewishCalendar.ROSH_HASHANA -> n("Rosh Hashanah", "ראש השנה", if (day == 1) 1 else 2)
            JewishCalendar.YOM_KIPPUR -> n("Yom Kippur", "יום כיפור", null)
            JewishCalendar.SUCCOS -> n("Sukkot", "סוכות", if (!two) null else if (day == 15) 1 else 2)
            JewishCalendar.SHEMINI_ATZERES -> n("Shemini Atzeret", "שמיני עצרת", null)
            JewishCalendar.SIMCHAS_TORAH -> n("Simchat Torah", "שמחת תורה", null)
            JewishCalendar.PESACH -> when (day) {
                15 -> n("Pesach", "פסח", if (two) 1 else null)
                16 -> n("Pesach", "פסח", 2)
                21 -> if (he) "שביעי של פסח" else "Pesach VII"
                else -> if (he) "אחרון של פסח" else "Pesach VIII"
            }
            JewishCalendar.SHAVUOS -> n("Shavuot", "שבועות", if (!two) null else if (day == 6) 1 else 2)
            else -> null
        }
    }

    /** The Yom Tov without its day, for the title. */
    private fun yomTovBase(c: JewishCalendar, he: Boolean): String? = when (c.yomTovIndex) {
        JewishCalendar.ROSH_HASHANA -> if (he) "ראש השנה" else "Rosh Hashanah"
        JewishCalendar.SUCCOS -> if (he) "סוכות" else "Sukkot"
        JewishCalendar.PESACH -> if (he) "פסח" else "Pesach"
        JewishCalendar.SHAVUOS -> if (he) "שבועות" else "Shavuot"
        else -> yomTovName(c, he)
    }

    private fun shabbatWord(he: Boolean) = if (he) "שבת" else "Shabbat"

    /** What a run day is called: "Shabbat", "Shavuot I", or "Shavuot II · Shabbat". */
    private fun dayName(date: LocalDate, israel: Boolean, he: Boolean): String {
        val yt = yomTovName(jcal(date, israel), he)
        val sat = date.dayOfWeek == DayOfWeek.SATURDAY
        return when {
            yt != null && sat -> "$yt · ${shabbatWord(he)}"
            yt != null -> yt
            else -> shabbatWord(he)
        }
    }

    /** "Shabbat Parashat Noach · Shabbat Shekalim", "Shabbat Chol HaMoed", or plain "Shabbat". */
    private fun shabbatTitle(c: JewishCalendar, he: Boolean): String {
        val f = HebrewDateFormatter().apply { isHebrewFormat = he; isUseGershGershayim = true }
        if (!c.isYomTovAssurBemelacha) {
            val parsha = if (c.parshah != JewishCalendar.Parsha.NONE) f.formatParsha(c).takeIf { it.isNotBlank() } else null
            if (parsha != null) {
                val base = if (he) "שבת פרשת $parsha" else "Shabbat Parashat $parsha"
                val special = if (c.specialShabbos != JewishCalendar.Parsha.NONE) f.formatSpecialParsha(c).takeIf { it.isNotBlank() } else null
                return if (special != null) "$base · ${shabbatWord(he)} $special" else base
            }
            if (c.isCholHamoed) return if (he) "שבת חול המועד" else "Shabbat Chol HaMoed"
        }
        return shabbatWord(he)
    }

    private fun title(days: List<LocalDate>, israel: Boolean, he: Boolean): String {
        val parts = LinkedHashSet<String>()
        for (day in days) {
            val c = jcal(day, israel)
            yomTovBase(c, he)?.let { parts += it }
            if (day.dayOfWeek == DayOfWeek.SATURDAY) parts += shabbatTitle(c, he)
        }
        return parts.joinToString(" · ")
    }

    private fun city(prefs: UserPreferences, he: Boolean): String {
        val typed = prefs.zmanimManualCity.trim()
        val known = CityDatabase.findByDisplayName(typed)
            ?: CityDatabase.cities.firstOrNull { it.name.equals(typed, ignoreCase = true) }
        if (typed.isBlank()) {
            val near = CityDatabase.findNearest(prefs.zmanimManualLat, prefs.zmanimManualLng)
            val close = Math.abs(near.latitude - prefs.zmanimManualLat) < 0.3 && Math.abs(near.longitude - prefs.zmanimManualLng) < 0.3
            return if (!close) "" else if (he) near.displayNameHe else near.name
        }
        return when {
            he -> CityDatabase.hebrewNameFor(typed).replace('_', ' ')
            known != null -> known.name
            else -> typed.replace('_', ' ')   // a typed underscore would show (and italicise in WhatsApp)
        }
    }

    private fun footer(prefs: UserPreferences, he: Boolean): String {
        val n = prefs.candleLightingOffsetMinutes
        return if (he) {
            val opinion = when (prefs.havdalahOpinion) {
                HavdalahOpinion.STANDARD_8_5 -> "8.5°"
                HavdalahOpinion.MINUTES_42 -> "42 דק׳"
                HavdalahOpinion.MINUTES_50 -> "50 דק׳"
                HavdalahOpinion.MINUTES_72_RT -> "72 דק׳ (רבנו תם)"
            }
            "נרות $n דק׳ לפני השקיעה · הבדלה $opinion"
        } else {
            val opinion = when (prefs.havdalahOpinion) {
                HavdalahOpinion.STANDARD_8_5 -> "8.5°"
                HavdalahOpinion.MINUTES_42 -> "42 min"
                HavdalahOpinion.MINUTES_50 -> "50 min"
                HavdalahOpinion.MINUTES_72_RT -> "72 min (Rabbeinu Tam)"
            }
            "Candles $n min before sunset · Havdalah at $opinion"
        }
    }

    // ---- dates ---------------------------------------------------------------------------

    private val HE_DAYS = listOf("יום ב׳", "יום ג׳", "יום ד׳", "יום ה׳", "יום ו׳", "שבת", "יום א׳") // Monday first, as DayOfWeek
    private val HE_MONTHS = listOf("בינואר", "בפברואר", "במרץ", "באפריל", "במאי", "ביוני", "ביולי",
        "באוגוסט", "בספטמבר", "באוקטובר", "בנובמבר", "בדצמבר")

    private fun weekday(d: LocalDate, he: Boolean): String = when {
        he -> HE_DAYS[d.dayOfWeek.value - 1]
        d.dayOfWeek == DayOfWeek.SATURDAY -> "Shabbat"
        else -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH)
    }

    /** "Fri Dec 11" / "יום ו׳ 11 בדצמבר", without the year. */
    private fun gregorian(d: LocalDate, he: Boolean): String =
        if (he) "${weekday(d, true)} ${d.dayOfMonth} ${HE_MONTHS[d.monthValue - 1]}"
        else "${weekday(d, false)} ${d.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH)} ${d.dayOfMonth}"

    private fun gregorianRange(a: LocalDate, b: LocalDate, he: Boolean): String {
        val start = if (a.year != b.year) (if (he) "${gregorian(a, he)} ${a.year}" else "${gregorian(a, he)}, ${a.year}") else gregorian(a, he)
        val end = if (he) "${gregorian(b, he)} ${b.year}" else "${gregorian(b, he)}, ${b.year}"
        return "$start – $end"
    }

    private fun hebrewDate(c: JewishCalendar, f: HebrewDateFormatter, he: Boolean): String =
        if (he) f.format(c) else "${c.jewishDayOfMonth} ${f.formatMonth(c)} ${c.jewishYear}"

    private fun hebrewRange(a: JewishCalendar, b: JewishCalendar, f: HebrewDateFormatter, he: Boolean): String {
        if (a.jewishDayOfMonth == b.jewishDayOfMonth && a.jewishMonth == b.jewishMonth) return hebrewDate(b, f, he)
        if (a.jewishMonth == b.jewishMonth && a.jewishYear == b.jewishYear) {
            val firstDay = if (he) f.formatHebrewNumber(a.jewishDayOfMonth) else a.jewishDayOfMonth.toString()
            return "$firstDay–${hebrewDate(b, f, he)}"
        }
        return "${hebrewDate(a, f, he)} – ${hebrewDate(b, f, he)}"
    }

    // ---- notes ---------------------------------------------------------------------------

    private fun fastName(index: Int, he: Boolean): String = when (index) {
        JewishCalendar.FAST_OF_GEDALYAH -> if (he) "צום גדליה" else "Tzom Gedalyah"
        JewishCalendar.YOM_KIPPUR -> if (he) "יום כיפור" else "Yom Kippur"
        JewishCalendar.TENTH_OF_TEVES -> if (he) "עשרה בטבת" else "Asara B'Tevet"
        JewishCalendar.FAST_OF_ESTHER -> if (he) "תענית אסתר" else "Ta'anit Esther"
        JewishCalendar.SEVENTEEN_OF_TAMMUZ -> if (he) "י״ז בתמוז" else "Shiva Asar B'Tammuz"
        else -> if (he) "תשעה באב" else "Tisha B'Av"
    }

    /** The first fast in the seven days after [last], with its start and end. */
    private fun fastNote(
        last: LocalDate, israel: Boolean, lat: Double, lng: Double, zone: TimeZone, he: Boolean, fmt: (Date?) -> String
    ): String? {
        for (i in 1..7) {
            val day = last.plusDays(i.toLong())
            val index = jcal(day, israel).yomTovIndex
            val kind = FastSchedule.kindFor(index) ?: continue
            val noonDay = Date.from(day.atTime(12, 0).atZone(zone.toZoneId()).toInstant())
            val times = ZmanimRepository().getFastTimes(kind, lat, lng, zone, noonDay) ?: return null
            val begin = if (kind == FastKind.MAJOR) "${weekday(day.minusDays(1), he)} ${fmt(times.begin)}" else fmt(times.begin)
            return if (he) "⏳ צום: ${fastName(index, true)}, ${gregorian(day, true)} · $begin – ${fmt(times.end)}"
            else "⏳ Fast: ${fastName(index, false)}, ${gregorian(day, false)} · $begin – ${fmt(times.end)}"
        }
        return null
    }

    /** On Shabbat Mevarchim: the coming month's molad (Jerusalem time) and its Rosh Chodesh day(s). */
    private fun mevarchimNote(
        days: List<LocalDate>, israel: Boolean, format: ZmanimTimeFormat, he: Boolean, locale: Locale
    ): String? {
        val shabbat = days.firstOrNull { it.dayOfWeek == DayOfWeek.SATURDAY && jcal(it, israel).isShabbosMevorchim } ?: return null
        val roshChodesh = (1..12L).map { shabbat.plusDays(it) }
            .dropWhile { !jcal(it, israel).isRoshChodesh }
            .takeWhile { jcal(it, israel).isRoshChodesh }
        if (roshChodesh.isEmpty()) return null
        val month = jcal(roshChodesh.last(), israel)
        val f = HebrewDateFormatter().apply { isHebrewFormat = he; isUseGershGershayim = true }
        val monthName = f.formatMonth(month)
        val molad = month.molad
        val moladDay = LocalDate.of(molad.gregorianYear, molad.gregorianMonth + 1, molad.gregorianDayOfMonth)
        val clock = LocalTime.of(molad.moladHours, molad.moladMinutes)
        val pattern = if (format == ZmanimTimeFormat.TWELVE_HOUR) "h:mm a" else "HH:mm"
        val time = java.time.format.DateTimeFormatter.ofPattern(pattern, locale).format(clock)
        val chalakim = molad.moladChalakim
        val rc = roshChodesh.joinToString(if (he) " ו" else " & ") { gregorian(it, he) }
        return if (he) "🌙 שבת מברכים · מולד $monthName: ${weekday(moladDay, true)} $time ו-$chalakim חלקים (שעון ירושלים) · ראש חודש: $rc"
        else "🌙 Shabbat Mevarchim · Molad $monthName: ${weekday(moladDay, false)} $time and $chalakim chalakim (Jerusalem) · Rosh Chodesh: $rc"
    }

    /** A warning when the zone's offset changes in the week from [eve]. */
    private fun clockNote(eve: LocalDate, zone: ZoneId, he: Boolean): String? {
        val start = eve.atTime(12, 0).atZone(zone).toInstant()
        val rules = zone.rules
        val later = eve.plusDays(7).atTime(12, 0).atZone(zone).toInstant()
        if (rules.getOffset(start) == rules.getOffset(later)) return null
        val transition = rules.nextTransition(start) ?: return null
        val day = transition.dateTimeAfter.toLocalDate()
        val forward = transition.isGap
        return if (he) "🕐 ${if (forward) "השעון מתקדם בשעה" else "השעון חוזר שעה אחורה"} ב${gregorian(day, true)}"
        else "🕐 Clocks go ${if (forward) "forward" else "back"} 1 hour on ${gregorian(day, false)}"
    }
}
