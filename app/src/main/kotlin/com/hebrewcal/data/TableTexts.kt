package com.hebrewcal.data

import java.util.Date

/** The prayers the day sheet's Siddur section can list; the user chooses which appear. */
enum class SiddurSection(val key: String, val labelEn: String, val labelHe: String) {
    KIDDUSH("siddur_kiddush", "Kiddush", "קידוש"),
    BIRKAT_HAMAZON("siddur_birkat_hamazon", "Birkat Hamazon", "ברכת המזון"),
    AFTER_BLESSINGS("siddur_after_blessings", "After-blessings", "ברכות אחרונות"),
    TEFILAT_HADERECH("siddur_tefilat_haderech", "Tefilat HaDerech", "תפילת הדרך"),
    SHEVA_BRACHOT("siddur_sheva_brachot", "Sheva Brachot", "שבע ברכות");

    companion object { val ALL_KEYS: Set<String> = values().map { it.key }.toSet() }
}

/** The logical Siddur prayer a [TableText] belongs to (every Kiddush variant is one Kiddush). */
fun TableText.section(): SiddurSection = when (this) {
    TableText.BIRKAT_HAMAZON -> SiddurSection.BIRKAT_HAMAZON
    TableText.AFTER_BLESSINGS -> SiddurSection.AFTER_BLESSINGS
    TableText.TEFILAT_HADERECH -> SiddurSection.TEFILAT_HADERECH
    TableText.SHEVA_BRACHOT -> SiddurSection.SHEVA_BRACHOT
    TableText.KIDDUSH_EVENING, TableText.KIDDUSH_DAY, TableText.KIDDUSH_YOM_TOV_EVENING,
    TableText.KIDDUSH_YOM_TOV_DAY, TableText.KIDDUSH_ROSH_HASHANAH_EVENING -> SiddurSection.KIDDUSH
}

/** Which table texts the day sheet's Siddur section lists, and the fallback note for each. */
object TableTexts {

    /**
     * The rows for a day: a Kiddush first when one is due at [now], then Birkat Hamazon,
     * the after-blessings, Tefilat HaDerech and Sheva Brachot.
     *
     * The evening Kiddush is due on Erev Shabbat / Erev Yom Tov from candle lighting (none
     * while candle lighting is unknown); the day Kiddush on Shabbat / Yom Tov from [sunrise]
     * until Havdalah time. Only one is listed: the evening one once candles are lit, otherwise
     * the day one. Yom Tov wins over Shabbat (its text carries the Shabbat inserts):
     * [tonightYomTov] (tonight is Yom Tov, which [ShabbatTimesResult] cannot say on a Friday)
     * and [todayYomTov] pick the Yom Tov texts, [tonightRoshHashanah] Rosh Hashanah's own.
     * [yomKippur] (the day is Yom Kippur or its eve) suppresses Kiddush altogether.
     */
    fun rowsFor(
        times: ShabbatTimesResult?, now: Date, sunrise: Date?, yomKippur: Boolean = false,
        tonightYomTov: Boolean = false, todayYomTov: Boolean = false, tonightRoshHashanah: Boolean = false,
        enabled: Set<SiddurSection> = SiddurSection.values().toSet()
    ): List<TableText> {
        val kiddush = when {
            times == null || yomKippur -> null
            (times.isErevShabbat || times.isErevYomTov) && times.candleLighting?.let { !now.before(it) } == true -> when {
                tonightRoshHashanah -> TableText.KIDDUSH_ROSH_HASHANAH_EVENING
                tonightYomTov || !times.isErevShabbat -> TableText.KIDDUSH_YOM_TOV_EVENING
                else -> TableText.KIDDUSH_EVENING
            }
            (times.isShabbat || times.isYomTov) && sunrise != null && !now.before(sunrise) &&
                times.havdalah?.let { now.before(it) } != false ->
                if (todayYomTov || times.isYomTov) TableText.KIDDUSH_YOM_TOV_DAY else TableText.KIDDUSH_DAY
            else -> null
        }
        return (listOfNotNull(kiddush) + listOf(
            TableText.BIRKAT_HAMAZON, TableText.AFTER_BLESSINGS, TableText.TEFILAT_HADERECH, TableText.SHEVA_BRACHOT
        )).filter { it.section() in enabled }
    }

    /** The reader note for a notification prayer pill: a Kiddush shown from another nusach; else null. */
    fun noteForPrayer(button: PrayerButton, kiddushKind: TableText?, nusach: Nusach, hebrew: Boolean): String? =
        if (button != PrayerButton.KIDDUSH) null
        else noteFor(Tefillot.tableRefs(kiddushKind ?: TableText.KIDDUSH_EVENING, nusach).shownFrom, hebrew)

    /** The reader's grey note when a text is another nusach's ([TableRefs.shownFrom]); null when it is the user's own. */
    fun noteFor(shownFrom: Nusach?, hebrew: Boolean): String? = when (shownFrom) {
        null -> null
        Nusach.SEFARD -> if (hebrew) "מוצג מנוסח ספרד" else "Shown from Nusach Sefard"
        Nusach.ASHKENAZ -> if (hebrew) "מוצג מנוסח אשכנז" else "Shown from Nusach Ashkenaz"
        Nusach.EDOT_HAMIZRACH -> if (hebrew) "מוצג מנוסח עדות המזרח" else "Shown from Edot HaMizrach"
        Nusach.CHABAD -> if (hebrew) "מוצג מנוסח חב״ד" else "Shown from Nusach Chabad"
    }
}
