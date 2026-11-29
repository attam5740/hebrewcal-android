package com.hebrewcal.data

import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import java.time.LocalDate

/** One special-day reading: a dotted Sefaria [ref] for the reader, its aliyot in the calendar feed's form. */
data class SpecialReading(val ref: String, val aliyot: List<String> = emptyList(), val labelEn: String, val labelHe: String)

/**
 * A day's own readings (null fields where it has none). On Shabbat only [maftir] (Shabbat Rosh Chodesh,
 * Shabbat Chanukah) and [megillah] are set: Sefaria's feed carries the rest of every Shabbat reading.
 */
data class DayReadings(
    val nameEn: String, val nameHe: String,
    val torah: SpecialReading?,
    val maftir: SpecialReading?,
    val haftarah: SpecialReading?,
    val megillah: SpecialReading?
)

/**
 * The special-day Torah readings, maftirs, haftarot and Megillot, morning readings only (Minchah,
 * Jonah and Shushan Purim are out). Refs follow Hebcal's leyning table; Israel Chol HaMoed Sukkot follows
 * Shulchan Arukh OC 663:1 (the day's korban for all four aliyot). See SpecialReadingsTest for the sources.
 */
object SpecialReadings {

    // Lookup tables first: the shared readings below are built from them at initialization.
    private val MONTHS_EN = listOf("Nisan", "Iyar", "Sivan", "Tammuz", "Av", "Elul",
        "Tishrei", "Cheshvan", "Kislev", "Tevet", "Shevat", "Adar")
    private val MONTHS_HE = listOf("ניסן", "אייר", "סיון", "תמוז", "אב", "אלול",
        "תשרי", "חשון", "כסלו", "טבת", "שבט", "אדר")

    private val HEBREW_BOOKS = mapOf(
        "Genesis" to "בראשית", "Exodus" to "שמות", "Leviticus" to "ויקרא", "Numbers" to "במדבר",
        "Deuteronomy" to "דברים", "Joshua" to "יהושע", "I Samuel" to "שמואל א", "II Samuel" to "שמואל ב",
        "I Kings" to "מלכים א", "II Kings" to "מלכים ב", "Isaiah" to "ישעיהו", "Jeremiah" to "ירמיהו",
        "Ezekiel" to "יחזקאל", "Habakkuk" to "חבקוק", "Zechariah" to "זכריה"
    )

    private val TENS = listOf("", "י", "כ", "ל", "מ", "נ", "ס", "ע", "פ", "צ")
    private val ONES = listOf("", "א", "ב", "ג", "ד", "ה", "ו", "ז", "ח", "ט")

    /** Chapters of each Megillah: a bare book ref would fetch only its first chapter. */
    private val MEGILLAH_CHAPTERS = mapOf(
        "Esther" to 10, "Song of Songs" to 8, "Ruth" to 4, "Lamentations" to 5, "Ecclesiastes" to 12
    )

    /** The whole book [book] as one ref ("Esther" -> "Esther.1-10"), as the reader opens it; any other ref unchanged. */
    fun megillahRef(book: String): String = MEGILLAH_CHAPTERS[book]?.let { "$book.1-$it" } ?: book

    fun forDate(date: LocalDate, israel: Boolean, nusach: Nusach): DayReadings? =
        forDay(JewishCalendar(date).apply { inIsrael = israel }, nusach)

    fun forDay(cal: JewishCalendar, nusach: Nusach): DayReadings? {
        val entry = entry(cal, nusach) ?: return null
        return if (cal.dayOfWeek == SHABBAT)
            entry.readings.copy(torah = null, haftarah = null, maftir = entry.shabbatMaftir)
        else entry.readings
    }

    /** The day as read on a weekday, plus the maftir it gets when it falls on Shabbat (Rosh Chodesh, Chanukah). */
    private class Entry(val readings: DayReadings, val shabbatMaftir: SpecialReading? = null)

    private const val SHABBAT = 7

    private fun entry(cal: JewishCalendar, nusach: Nusach): Entry? {
        val d = cal.jewishDayOfMonth
        val edot = nusach == Nusach.EDOT_HAMIZRACH
        return when (cal.yomTovIndex) {
            JewishCalendar.ROSH_HASHANA -> roshHashana(d)
            JewishCalendar.YOM_KIPPUR -> yomKippur()
            JewishCalendar.SUCCOS -> sukkot(cal, d)
            JewishCalendar.CHOL_HAMOED_SUCCOS, JewishCalendar.HOSHANA_RABBA -> sukkotCholHamoed(cal, d)
            JewishCalendar.SHEMINI_ATZERES -> if (cal.inIsrael) simchatTorah() else sheminiAtzeret(cal)
            JewishCalendar.SIMCHAS_TORAH -> simchatTorah()
            JewishCalendar.PESACH -> pesach(cal, d, edot)
            JewishCalendar.CHOL_HAMOED_PESACH -> pesachCholHamoed(cal, d)
            JewishCalendar.SHAVUOS -> shavuot(cal, d, edot)
            JewishCalendar.PURIM -> purim()
            JewishCalendar.TISHA_BEAV -> tishaBav()
            JewishCalendar.FAST_OF_GEDALYAH -> fast("Tzom Gedalyah", "צום גדליה")
            JewishCalendar.TENTH_OF_TEVES -> fast("Asara B'Tevet", "עשרה בטבת")
            JewishCalendar.FAST_OF_ESTHER -> fast("Ta'anit Esther", "תענית אסתר")
            JewishCalendar.SEVENTEEN_OF_TAMMUZ -> fast("Shiva Asar B'Tammuz", "י\"ז בתמוז")
            // KosherJava reports Rosh Chodesh Tevet as CHANUKAH; ask the flags, not only the index.
            else -> when {
                cal.isChanukah && cal.dayOfChanukah > 0 -> chanukah(cal)
                cal.isRoshChodesh -> roshChodesh(cal)
                else -> null
            }
        }
    }

    // ---- the table, one function per kind of day ----

    private fun roshChodesh(cal: JewishCalendar): Entry {
        val (en, he) = roshChodeshName(cal)
        return Entry(
            day(en, he, torah = ROSH_CHODESH),
            shabbatMaftir = read("Numbers", "28:9-15")
        )
    }

    private fun chanukah(cal: JewishCalendar): Entry {
        val n = cal.dayOfChanukah
        val nameEn = chanukahLabel(n, false)
        val nameHe = chanukahLabel(n, true)
        val nasi = chanukahNasi(n)
        val s = 6 * n + 6
        val torah = if (cal.isRoshChodesh) {
            // Rosh Chodesh Tevet: three aliyot of Rosh Chodesh, the fourth the day's Chanukah nasi.
            read("Numbers", "28:1-15, 7:$s-${s + 5}",
                aliyot = al("Numbers", "28:1-28:5", "28:6-28:10", "28:11-28:15", "7:$s-7:${s + 5}"))
        } else chanukahWeekday(n)
        // Shabbat Rosh Chodesh Chanukah: Rosh Chodesh is the seventh portion, Chanukah the maftir. Both
        // ride in the one maftir slot, Rosh Chodesh first.
        val shabbatMaftir = if (cal.isRoshChodesh)
            read("Numbers", "28:9-15, 7:$s-${s + 5}", aliyot = al("Numbers", "28:9-28:15", "7:$s-7:${s + 5}"))
        else nasi
        return Entry(day(nameEn, nameHe, torah = torah), shabbatMaftir = shabbatMaftir)
    }

    /** The maftir on Shabbat Chanukah: the day's nasi (day 1 from the start, day 8 to the menorah). */
    private fun chanukahNasi(n: Int): SpecialReading = when (n) {
        1 -> read("Numbers", "7:1-17")
        8 -> read("Numbers", "7:54-8:4")
        else -> { val s = 6 * n + 6; read("Numbers", "7:$s-${s + 5}") }
    }

    /** Weekday Chanukah: the day's nasi in two aliyot, the third reads the next day's. */
    private fun chanukahWeekday(n: Int): SpecialReading = when (n) {
        1 -> read("Numbers", "7:1-17", aliyot = al("Numbers", "7:1-7:11", "7:12-7:14", "7:15-7:17"))
        8 -> read("Numbers", "7:54-8:4", aliyot = al("Numbers", "7:54-7:56", "7:57-7:59", "7:60-8:4"))
        else -> {
            val s = 6 * n + 6
            read("Numbers", "7:$s-${s + 11}",
                aliyot = al("Numbers", "7:$s-7:${s + 2}", "7:${s + 3}-7:${s + 5}", "7:${s + 6}-7:${s + 11}"))
        }
    }

    private fun fast(nameEn: String, nameHe: String) = Entry(day(nameEn, nameHe, torah = FAST))

    private fun tishaBav() = Entry(day("Tisha B'Av", "תשעה באב",
        torah = read("Deuteronomy", "4:25-40", aliyot = al("Deuteronomy", "4:25-4:29", "4:30-4:35", "4:36-4:40")),
        haftarah = read("Jeremiah", "8:13-9:23"),
        megillah = LAMENTATIONS))

    private fun purim() = Entry(day("Purim", "פורים",
        torah = read("Exodus", "17:8-16", aliyot = al("Exodus", "17:8-17:10", "17:11-17:13", "17:14-17:16")),
        megillah = ESTHER))

    private fun pesach(cal: JewishCalendar, d: Int, edot: Boolean): Entry {
        // Shir HaShirim on a Shabbat of Pesach; in the Diaspora a Shabbat first day defers to the eighth.
        val megillah = if (cal.dayOfWeek == SHABBAT && !(d == 15 && !cal.inIsrael)) SONG_OF_SONGS else null
        val day = when (d) {
            15 -> day("Pesach I", "פסח א׳",
                torah = read("Exodus", "12:21-51", aliyot = al("Exodus",
                    "12:21-12:24", "12:25-12:28", "12:29-12:36", "12:37-12:42", "12:43-12:51")),
                maftir = read("Numbers", "28:16-25"),
                haftarah = if (edot) read("Joshua", "5:2-6:1, 6:27")
                           else read("Joshua", "3:5-7, 5:2-6:1, 6:27"),
                megillah = megillah)
            16 -> day("Pesach II", "פסח ב׳",
                torah = LEVITICUS_23,
                maftir = read("Numbers", "28:16-25"),
                haftarah = read("II Kings", "23:1-9, 21-25"),
                megillah = megillah)
            21 -> day("Pesach VII", "שביעי של פסח",
                torah = read("Exodus", "13:17-15:26", aliyot = al("Exodus",
                    "13:17-13:22", "14:1-14:8", "14:9-14:14", "14:15-14:25", "14:26-15:26")),
                maftir = read("Numbers", "28:19-25"),
                haftarah = read("II Samuel", "22:1-51"),
                megillah = megillah)
            else -> day("Pesach VIII", "אחרון של פסח",
                torah = DEUTERONOMY_16,
                maftir = read("Numbers", "28:19-25"),
                haftarah = read("Isaiah", "10:32-12:6"),
                megillah = megillah)
        }
        return Entry(day)
    }

    private fun pesachCholHamoed(cal: JewishCalendar, d: Int): Entry {
        val nameEn = "Chol HaMoed Pesach Day ${d - 15}"
        val nameHe = "חול המועד פסח"
        if (cal.dayOfWeek == SHABBAT) return Entry(day(nameEn, nameHe, megillah = SONG_OF_SONGS))
        // 16 Nisan in Israel reads Leviticus 22-23. From 17 Nisan the weekdays read in order; a Shabbat
        // Chol HaMoed already read Exodus 33:12-34:26, so Exodus 34 drops. In Israel this matters only when
        // the Shabbat is 17 Nisan (18-20 then read Exodus 13, 22, Numbers 9); with Shabbat on 19 Nisan the
        // sequence is each day's own portion anyway.
        val portion = if (d == 16) PESACH_CHM_LEVITICUS else {
            val shabbatInside = (17..20).any { isShabbat(cal, it) }
            val order = listOfNotNull(PESACH_CHM_13, PESACH_CHM_22, if (shabbatInside) null else PESACH_CHM_34, PESACH_CHM_9)
            order[(17..d).count { !isShabbat(cal, it) } - 1]
        }
        return Entry(day(nameEn, nameHe, torah = portion))
    }

    private fun shavuot(cal: JewishCalendar, d: Int, edot: Boolean): Entry {
        val maftir = read("Numbers", "28:26-31")
        val day = if (d == 6) day("Shavuot I", "שבועות א׳",
            torah = read("Exodus", "19:1-20:23", aliyot = al("Exodus",
                "19:1-19:6", "19:7-19:13", "19:14-19:19", "19:20-20:14", "20:15-20:23")),
            maftir = maftir,
            haftarah = read("Ezekiel", "1:1-28, 3:12"),
            megillah = if (cal.inIsrael) RUTH else null)
        else day("Shavuot II", "שבועות ב׳",
            torah = DEUTERONOMY_16,
            maftir = maftir,
            haftarah = if (edot) read("Habakkuk", "2:20-3:19") else read("Habakkuk", "3:1-19"),
            megillah = RUTH)
        return Entry(day)
    }

    private fun roshHashana(d: Int): Entry = Entry(
        if (d == 1) day("Rosh Hashana", "ראש השנה",
            torah = read("Genesis", "21:1-34", aliyot = al("Genesis",
                "21:1-21:4", "21:5-21:12", "21:13-21:21", "21:22-21:27", "21:28-21:34")),
            maftir = read("Numbers", "29:1-6"),
            haftarah = read("I Samuel", "1:1-2:10"))
        else day("Rosh Hashana", "ראש השנה",
            torah = read("Genesis", "22:1-24", aliyot = al("Genesis",
                "22:1-22:3", "22:4-22:8", "22:9-22:14", "22:15-22:19", "22:20-22:24")),
            maftir = read("Numbers", "29:1-6"),
            haftarah = read("Jeremiah", "31:2-20"))
    )

    private fun yomKippur() = Entry(day("Yom Kippur", "יום כיפור",
        torah = read("Leviticus", "16:1-34", aliyot = al("Leviticus",
            "16:1-16:6", "16:7-16:11", "16:12-16:17", "16:18-16:24", "16:25-16:30", "16:31-16:34")),
        maftir = read("Numbers", "29:7-11"),
        haftarah = read("Isaiah", "57:14-58:14")))

    private fun sukkot(cal: JewishCalendar, d: Int): Entry = Entry(
        day(if (d == 15) "Sukkot I" else "Sukkot II", if (d == 15) "סוכות א׳" else "סוכות ב׳",
            torah = LEVITICUS_23,
            maftir = read("Numbers", "29:12-16"),
            haftarah = if (d == 15) read("Zechariah", "14:1-21") else read("I Kings", "8:2-21"),
            // No Shabbat Chol HaMoed: Israel reads Kohelet on a Shabbat first day, the Diaspora on Shemini Atzeret.
            megillah = if (cal.dayOfWeek == SHABBAT && cal.inIsrael) ECCLESIASTES else null)
    )

    private fun sukkotCholHamoed(cal: JewishCalendar, d: Int): Entry {
        val nameEn = if (d == 21) "Hoshana Raba" else "Chol HaMoed Sukkot Day ${d - 15}"
        val nameHe = if (d == 21) "הושענא רבה" else "חול המועד סוכות"
        if (cal.dayOfWeek == SHABBAT) return Entry(day(nameEn, nameHe, megillah = ECCLESIASTES))
        val k = d - 14                                     // day of Sukkot, 2..7
        val torah = if (cal.inIsrael) {
            val (s, e) = korban(k)
            read("Numbers", "29:$s-$e", aliyot = List(4) { "Numbers 29:$s-29:$e" })
        } else {
            // Diaspora (Rema, OC 663:1): two aliyot of the doubtful days, the next day, then both doubtful days again.
            val first = if (k == 7) 5 else k - 1
            val (a, _) = korban(first)
            val (_, z) = korban(first + 2)
            val doubt = if (k == 7) 6 else k - 1
            read("Numbers", "29:$a-$z", aliyot = al("Numbers",
                sec(first), sec(first + 1), sec(first + 2),
                "29:${korban(doubt).first}-29:${korban(doubt + 1).second}"))
        }
        return Entry(day(nameEn, nameHe, torah = torah))
    }

    /** The verses of Numbers 29 for the korban of Sukkot day [k] (2..7). */
    private fun korban(k: Int): Pair<Int, Int> { val s = 17 + 3 * (k - 2); return s to s + 2 }
    private fun sec(k: Int) = korban(k).let { (s, e) -> "29:$s-29:$e" }

    private fun sheminiAtzeret(cal: JewishCalendar) = Entry(day("Shemini Atzeret", "שמיני עצרת",
        torah = read("Deuteronomy", "14:22-16:17", aliyot = al("Deuteronomy",
            "14:22-14:29", "15:1-15:18", "15:19-16:3", "16:4-16:8", "16:9-16:17")),
        maftir = SHEMINI_MAFTIR,
        haftarah = read("I Kings", "8:54-66"),
        megillah = if (cal.dayOfWeek == SHABBAT) ECCLESIASTES else null))

    /** Simchat Torah: the Diaspora's 23 Tishrei, Israel's Shemini Atzeret. */
    private fun simchatTorah() = Entry(day("Simchat Torah", "שמחת תורה",
        torah = readAll(listOf("Deuteronomy" to "33:1-34:12", "Genesis" to "1:1-2:3"), aliyot = al("Deuteronomy",
            "33:1-33:7", "33:8-33:12", "33:13-33:17", "33:18-33:21", "33:22-33:26", "33:27-34:12") +
            al("Genesis", "1:1-2:3")),
        maftir = SHEMINI_MAFTIR,
        haftarah = read("Joshua", "1:1-18")))

    // ---- shared readings ----

    private val ROSH_CHODESH = read("Numbers", "28:1-15",
        aliyot = al("Numbers", "28:1-28:3", "28:3-28:5", "28:6-28:10", "28:11-28:15"))
    private val FAST = read("Exodus", "32:11-14, 34:1-10",
        aliyot = al("Exodus", "32:11-32:14", "34:1-34:3", "34:4-34:10"))
    private val LEVITICUS_23 = read("Leviticus", "22:26-23:44", aliyot = al("Leviticus",
        "22:26-23:3", "23:4-23:14", "23:15-23:22", "23:23-23:32", "23:33-23:44"))
    private val DEUTERONOMY_16 = read("Deuteronomy", "15:19-16:17", aliyot = al("Deuteronomy",
        "15:19-15:23", "16:1-16:3", "16:4-16:8", "16:9-16:12", "16:13-16:17"))
    private val SHEMINI_MAFTIR = read("Numbers", "29:35-30:1")

    /** A weekday of Chol HaMoed Pesach: the day's portion in three aliyot, the fourth Numbers 28:19-25. */
    private fun pesachChm(book: String, spans: String, vararg aliyot: String) =
        readAll(listOf(book to spans, "Numbers" to "28:19-25"), aliyot = al(book, *aliyot) + "Numbers 28:19-28:25")
    private val PESACH_CHM_LEVITICUS = pesachChm("Leviticus", "22:26-23:44", "22:26-23:8", "23:9-23:14", "23:15-23:44")
    private val PESACH_CHM_13 = pesachChm("Exodus", "13:1-16", "13:1-13:4", "13:5-13:10", "13:11-13:16")
    private val PESACH_CHM_22 = pesachChm("Exodus", "22:24-23:19", "22:24-22:26", "22:27-23:5", "23:6-23:19")
    private val PESACH_CHM_34 = pesachChm("Exodus", "34:1-26", "34:1-34:10", "34:11-34:17", "34:18-34:26")
    private val PESACH_CHM_9 = pesachChm("Numbers", "9:1-14", "9:1-9:5", "9:6-9:8", "9:9-9:14")

    private val ESTHER = SpecialReading("Esther", labelEn = "Megillat Esther", labelHe = "מגילת אסתר")
    private val SONG_OF_SONGS = SpecialReading("Song of Songs", labelEn = "Shir HaShirim", labelHe = "שיר השירים")
    private val RUTH = SpecialReading("Ruth", labelEn = "Megillat Ruth", labelHe = "מגילת רות")
    private val LAMENTATIONS = SpecialReading("Lamentations", labelEn = "Eicha", labelHe = "איכה")
    private val ECCLESIASTES = SpecialReading("Ecclesiastes", labelEn = "Kohelet", labelHe = "קהלת")

    // ---- helpers ----

    private fun day(nameEn: String, nameHe: String, torah: SpecialReading? = null, maftir: SpecialReading? = null,
                    haftarah: SpecialReading? = null, megillah: SpecialReading? = null) =
        DayReadings(nameEn, nameHe, torah, maftir, haftarah, megillah)

    /** Aliyot in the feed's form: al("Numbers", "28:1-28:3") -> "Numbers 28:1-28:3". */
    private fun al(book: String, vararg spans: String) = spans.map { "$book $it" }

    /** A reading of [book] at [spans]: "4:25-40", "7:54-8:4", or several in reading order: "23:1-9, 21-25". */
    private fun read(book: String, spans: String, aliyot: List<String> = emptyList()) =
        readAll(listOf(book to spans), aliyot)

    /**
     * A reading of one or more (book, spans) parts in reading order. A reading that is not one contiguous
     * range carries every span as its own dotted ref, joined with [Tefillot.REF_SEPARATOR], so the window
     * holds exactly what is read: "Exodus.32.11-14||Exodus.34.1-10".
     */
    private fun readAll(parts: List<Pair<String, String>>, aliyot: List<String> = emptyList()) =
        SpecialReading(
            ref = parts.flatMap { (book, spans) -> dottedSpans(book, spans) }.joinToString(Tefillot.REF_SEPARATOR),
            aliyot = aliyot,
            labelEn = parts.joinToString("; ") { (book, spans) -> "$book $spans" },
            labelHe = parts.joinToString("; ") { (book, spans) ->
                "${HEBREW_BOOKS.getValue(book)} " + Regex("\\d+").replace(spans) { hebrewNumber(it.value.toInt()) }
            }
        )

    /**
     * "28:1-15" -> ["Numbers.28.1-15"]; "7:54-8:4" -> ["Numbers.7.54-8.4"]; "23:1-9, 21-25" ->
     * ["II Kings.23.1-9", "II Kings.23.21-25"] (a span without a chapter continues the previous one's).
     */
    private fun dottedSpans(book: String, spans: String): List<String> {
        var chapter = ""
        return spans.split(',').map { it.trim() }.map { span ->
            val from = span.substringBefore('-')
            val to = span.substringAfter('-', "")
            val start = if (':' in from) from.replace(':', '.') else "$chapter.$from"
            chapter = start.substringBefore('.')
            if (':' in to) chapter = to.substringBefore(':')
            "$book.$start" + if (to.isEmpty()) "" else "-" + to.replace(':', '.')
        }
    }

    private fun isShabbat(cal: JewishCalendar, dayOfMonth: Int): Boolean =
        Math.floorMod(cal.dayOfWeek - 1 + (dayOfMonth - cal.jewishDayOfMonth), 7) == SHABBAT - 1

    /** "Rosh Chodesh Tevet": on the 30th it is the month that begins tomorrow. */
    private fun roshChodeshName(cal: JewishCalendar): Pair<String, String> {
        val c = if (cal.jewishDayOfMonth == 30) JewishCalendar(cal.localDate.plusDays(1)) else cal
        val m = c.jewishMonth
        val leap = c.isJewishLeapYear
        val en = when {
            m == JewishCalendar.ADAR && leap -> "Adar I"
            m == JewishCalendar.ADAR_II -> "Adar II"
            else -> MONTHS_EN[m - 1]
        }
        val he = when {
            m == JewishCalendar.ADAR && leap -> "אדר א׳"
            m == JewishCalendar.ADAR_II -> "אדר ב׳"
            else -> MONTHS_HE[m - 1]
        }
        return "Rosh Chodesh $en" to "ראש חודש $he"
    }

    /** Chapter and verse numbers as Hebrew letters, without punctuation: 15 -> "טו", 40 -> "מ". */
    private fun hebrewNumber(n: Int): String {
        val hundreds = if (n >= 100) "ק" else ""
        val rest = n % 100
        val tail = when (rest) {
            15 -> "טו"
            16 -> "טז"
            else -> TENS[rest / 10] + ONES[rest % 10]
        }
        return hundreds + tail
    }
}
