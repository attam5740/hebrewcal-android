package com.hebrewcal.data

/** Sefaria refs for the prayer services the app shows, per the user's custom. */
object Tefillot {

    /**
     * The moon blessing through its concluding Aleinu, in reading order. Verified against
     * Sefaria 2026-10: the Ashkenaz and Edot HaMizrach services end before Aleinu, so it is
     * appended from its own section; the Sefard Kiddush Levanah already ends with Aleinu
     * and Kaddish, so it stands alone.
     */
    fun kiddushLevanaRefs(nusach: Nusach): List<String> = when (nusach) {
        Nusach.ASHKENAZ -> listOf(
            "Siddur Ashkenaz, Weekday, Maariv, Birkat HaLevana",
            "Siddur Ashkenaz, Shabbat, Maariv, Aleinu"
        )
        Nusach.SEFARD -> listOf(
            "Siddur Sefard, Kiddush Levanah"
        )
        Nusach.EDOT_HAMIZRACH -> listOf(
            "Siddur Edot HaMizrach, Blessing of the Moon",
            "Siddur Edot HaMizrach, Weekday Arvit, Alenu"
        )
        Nusach.CHABAD -> listOf("$CHABAD, Kiddush Levanah")   // ends with Aleinu
    }

    /**
     * Chabad follows Siddur Torah Or. Sefaria's "Weekday Siddur Chabad" is that text (taken
     * from Wikisource); Torah Or's Shabbat-eve page comes from Wikisource directly. Neither has
     * the Shabbat-day services, Havdalah or candle lighting: those use Nusach Sefard, from which
     * Chabad's Nusach Ari derives.
     */
    private const val CHABAD = "Weekday Siddur Chabad"
    private fun torahOr(heading: String) = WikisourceText.ref(WikisourceText.TORAH_OR_SHABBAT_EVE, heading)

    /** The Motzei Shabbat Havdalah service. Verified against Sefaria 2026-10 (the Sefard
     *  title really has a space before its comma; Sefard's text is Hebrew-only). */
    fun havdalahRefs(nusach: Nusach): List<String> = when (nusach) {
        Nusach.ASHKENAZ -> listOf("Siddur Ashkenaz, Shabbat, Havdalah")
        Nusach.SEFARD, Nusach.CHABAD -> listOf("Siddur Sefard, Motzaei Shabbat , Havdala")
        Nusach.EDOT_HAMIZRACH -> listOf("Siddur Edot HaMizrach, Havdalah, Havdala")
    }

    /**
     * Birchot HaShachar: from Modeh Ani through the end of Birkat Kohanim, in each siddur's own
     * order. Sefaria splits that span across sections and sometimes mid-section (a trailing
     * number range selects paragraphs); Shacharit then starts right after it.
     */
    fun birchotHashacharRefs(nusach: Nusach): List<String> = when (nusach) {
        Nusach.ASHKENAZ -> listOf(
            "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Modeh Ani",
            "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Netilat Yadayim",
            "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Asher Yatzar",
            "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Elokai Neshama",
            "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Tzitzit",
            "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Torah Blessings",
            "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Torah Study 1"   // Birkat Kohanim
        )
        Nusach.SEFARD -> listOf(
            all("Siddur Sefard, Upon Arising"),                                // Modeh Ani, tallit, tefillin, ...
            "Siddur Sefard, Weekday Shacharit, Morning Blessings",
            "Siddur Sefard, Weekday Shacharit, Blessings on Torah 1-6"         // through Birkat Kohanim
        )
        Nusach.EDOT_HAMIZRACH -> listOf(all("Siddur Edot HaMizrach, Preparatory Prayers"))  // Modeh Ani .. Torah Blessings
        Nusach.CHABAD -> listOf("$CHABAD, Shacharit, Upon Arising", "$CHABAD, Shacharit, Morning Blessings 1-31")
    }

    private fun all(path: String) = SiddurIndex.ALL_UNDER + path
    private fun after(path: String, leaf: String) = SiddurIndex.ALL_UNDER + path + SiddurIndex.AFTER + leaf

    fun shemaAlHamitaRefs(nusach: Nusach): List<String> = when (nusach) {
        Nusach.ASHKENAZ -> listOf("Siddur Ashkenaz, Weekday, Maariv, Keri'at Shema al Hamita")
        Nusach.SEFARD -> listOf("Siddur Sefard, Bedtime Shema")
        Nusach.EDOT_HAMIZRACH -> listOf("Siddur Edot HaMizrach, Bedtime Shema")
        Nusach.CHABAD -> listOf("$CHABAD, Bedtime Shema")
    }

    /**
     * Candle lighting. Siddur Ashkenaz on Sefaria has no candle-lighting section, so Ashkenaz
     * uses the Sefard linear siddur, whose blessings are worded the same.
     */
    fun candleLightingRefs(nusach: Nusach, kind: CandleKind): List<String> = when (nusach) {
        Nusach.EDOT_HAMIZRACH -> listOf("Siddur Edot HaMizrach, Shabbat Candle Lighting")
        else -> listOf(
            "Shabbat Siddur Sefard Linear, Candle Lighting, " + when (kind) {
                CandleKind.SHABBAT -> "Candle Lighting for Shabbos"
                CandleKind.YOM_TOV -> "Candle Lighting for Yom Tov"
                CandleKind.SHABBAT_YOM_TOV -> "Candle Lighting when Shabbos occurs on Yom Tov"
            }
        )
    }

    /**
     * A full service: every section of the siddur under these paths ([SiddurIndex.ALL_UNDER]),
     * in order. Shabbat swaps in the Shabbat services (with Musaf, and Kabbalat Shabbat
     * before Friday-night Arvit); Nusach Sefard also has its own Friday Mincha.
     */
    fun serviceRefs(button: PrayerButton, nusach: Nusach, day: ServiceDay): List<String> {
        val shabbat = day == ServiceDay.SHABBAT
        return when (nusach) {
            Nusach.ASHKENAZ -> when (button) {
                // Weekday Shacharit begins at Eilu Devarim (Torah Study 2-3); everything before it
                // is the Birchot HaShachar button. On Shabbat the same opening sections are skipped.
                PrayerButton.SHACHARIT -> if (shabbat) listOf(
                    after("Siddur Ashkenaz, Shabbat, Shacharit", "Siddur Ashkenaz, Shabbat, Shacharit, Preparatory Prayers, Tzitzit"),
                    all("Siddur Ashkenaz, Shabbat, Musaf LeShabbat")
                ) else listOf(
                    "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Torah Study 2-3",
                    after("Siddur Ashkenaz, Weekday, Shacharit", "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Torah Study")
                )
                PrayerButton.MINCHA -> listOf(all(if (shabbat) "Siddur Ashkenaz, Shabbat, Minchah" else "Siddur Ashkenaz, Weekday, Minchah"))
                else -> if (shabbat) listOf(all("Siddur Ashkenaz, Shabbat, Kabbalat Shabbat"), all("Siddur Ashkenaz, Shabbat, Maariv"))
                    // Its index ends with Birkat HaLevana and Shema al HaMita, which have their own buttons.
                    else listOf(all("Siddur Ashkenaz, Weekday, Maariv") + SiddurIndex.BEFORE + "Siddur Ashkenaz, Weekday, Maariv, Birkat HaLevana")
            }
            Nusach.SEFARD -> when (button) {
                PrayerButton.SHACHARIT -> if (shabbat) listOf(all("Siddur Sefard, Shabbat Morning Services")) else listOf(
                    "Siddur Sefard, Weekday Shacharit, Blessings on Torah 7-26",   // from Eilu Devarim
                    after("Siddur Sefard, Weekday Shacharit", "Siddur Sefard, Weekday Shacharit, Blessings on Torah")
                )
                PrayerButton.MINCHA -> listOf(all(when (day) {
                    ServiceDay.SHABBAT -> "Siddur Sefard, Shabbat Mincha"
                    ServiceDay.EREV_SHABBAT -> "Siddur Sefard, Shabbat Eve Mincha"
                    ServiceDay.WEEKDAY -> "Siddur Sefard, Weekday Mincha"
                }))
                else -> if (shabbat) listOf(all("Siddur Sefard, Kabbalat Shabbat"), all("Siddur Sefard, Shabbat Eve Maariv"))
                    else listOf(all("Siddur Sefard, Weekday Maariv"))
            }
            Nusach.CHABAD -> when (button) {
                PrayerButton.SHACHARIT -> if (shabbat) listOf(all("Siddur Sefard, Shabbat Morning Services")) else listOf(
                    "$CHABAD, Shacharit, Morning Blessings 32",                  // Eilu Devarim
                    after("$CHABAD, Shacharit", "$CHABAD, Shacharit, Morning Blessings")
                )
                PrayerButton.MINCHA -> when (day) {
                    ServiceDay.SHABBAT -> listOf(all("Siddur Sefard, Shabbat Mincha"))
                    // Torah Or: Hodu and Patach Eliyahu, then weekday Mincha without Tachanun.
                    ServiceDay.EREV_SHABBAT -> listOf(
                        torahOr("מנחה לערב שבת"),
                        all("$CHABAD, Mincha") + SiddurIndex.BEFORE + "$CHABAD, Mincha, Tachanun",
                        "$CHABAD, Mincha, Aleinu"
                    )
                    ServiceDay.WEEKDAY -> listOf(all("$CHABAD, Mincha"))
                }
                else -> if (shabbat) listOf(torahOr("סדר קבלת שבת"), torahOr("מעריב לשבת ויום טוב"))
                    else listOf(all("$CHABAD, Maariv"))
            }
            Nusach.EDOT_HAMIZRACH -> when (button) {
                PrayerButton.SHACHARIT -> if (shabbat) listOf(all("Siddur Edot HaMizrach, Shabbat Shacharit"), all("Siddur Edot HaMizrach, Shabbat Mussaf"))
                    else listOf(all("Siddur Edot HaMizrach, Weekday Shacharit"))
                PrayerButton.MINCHA -> listOf(all(if (shabbat) "Siddur Edot HaMizrach, Shabbat Mincha" else "Siddur Edot HaMizrach, Weekday Mincha"))
                else -> if (shabbat) listOf(all("Siddur Edot HaMizrach, Kabbalat Shabbat"), all("Siddur Edot HaMizrach, Shabbat Arvit"))
                    else listOf(all("Siddur Edot HaMizrach, Weekday Arvit"))
            }
        }
    }

    /** Every prayer spec a user of [nusach] can open, for the offline prefetch. */
    fun allPrayerSpecs(nusach: Nusach): List<String> = buildList {
        for (b in PrayerButton.values()) when (b) {
            PrayerButton.CANDLE_LIGHTING -> CandleKind.values().forEach { addAll(refsFor(b, nusach, it)) }
            PrayerButton.SHACHARIT, PrayerButton.MINCHA, PrayerButton.ARVIT ->
                ServiceDay.values().forEach { addAll(refsFor(b, nusach, null, it)) }
            PrayerButton.KIDDUSH -> KIDDUSH_KINDS.forEach { addAll(refsFor(b, nusach, null, null, it)) }
            else -> addAll(refsFor(b, nusach, null))
        }
    }.distinct()

    private val KIDDUSH_KINDS = listOf(
        TableText.KIDDUSH_EVENING, TableText.KIDDUSH_DAY, TableText.KIDDUSH_YOM_TOV_EVENING, TableText.KIDDUSH_YOM_TOV_DAY,
        TableText.KIDDUSH_ROSH_HASHANAH_EVENING
    )

    fun refsFor(
        button: PrayerButton, nusach: Nusach, candleKind: CandleKind?, serviceDay: ServiceDay? = null,
        kiddushKind: TableText? = null
    ): List<String> = when (button) {
        PrayerButton.SHACHARIT, PrayerButton.MINCHA, PrayerButton.ARVIT ->
            serviceRefs(button, nusach, serviceDay ?: ServiceDay.WEEKDAY)
        PrayerButton.BIRCHOT_HASHACHAR -> birchotHashacharRefs(nusach)
        PrayerButton.CANDLE_LIGHTING -> candleLightingRefs(nusach, candleKind ?: CandleKind.SHABBAT)
        PrayerButton.HAVDALAH -> havdalahRefs(nusach)
        PrayerButton.SHEMA_AL_HAMITA -> shemaAlHamitaRefs(nusach)
        PrayerButton.KIDDUSH -> tableRefs(kiddushKind ?: TableText.KIDDUSH_EVENING, nusach).refs
    }

    /**
     * The texts said at the table and on the road, per nusach. Verified against Sefaria
     * 2026-11-28 (every leaf ref fetched and its Hebrew checked; each siddur's index walked).
     * Where a siddur on Sefaria lacks a text, another nusach's is used and [TableRefs.shownFrom]
     * says which:
     * - Siddur Ashkenaz has no Yom Tov Kiddush and no Sheva Brachot: Sefard's.
     * - Siddur Edot HaMizrach has no Yom Tov Kiddush (its Shabbat Kiddush is no substitute):
     *   Sefard's. Its Borei Nefashot sits inside "Blessings on Enjoyments" (paragraphs 12-13).
     * - Chabad: "Weekday Siddur Chabad" has no Kiddush. Siddur Torah Or's Wikisource page
     *   "סידור תורה אור/קידוש לליל שבת" has no section headings for [WikisourceText.section]
     *   and is marked as needing proofreading, and there is no Shabbat-day or Yom Tov page, so
     *   all four Kiddushim are Sefard's, as for Chabad's other Shabbat-day texts.
     * - Rosh Hashanah night: the siddurim's Yom Tov Eve Kiddush is the three festivals' and lacks
     *   Rosh Hashanah's wording, so it comes from the machzorim. Verified against Sefaria
     *   2026-11-29 (each ref fetched; each has the Rosh Hashanah wording, "זכרון"):
     *   "Machzor Rosh Hashanah Ashkenaz, Kiddush", "Machzor Rosh Hashanah Sefard, Kiddush" and
     *   "Machzor Rosh Hashanah Edot HaMizrach, Nighttime Kiddush". Chabad has no machzor on
     *   Sefaria: Sefard's.
     */
    fun tableRefs(kind: TableText, nusach: Nusach): TableRefs = when (nusach) {
        Nusach.ASHKENAZ -> when (kind) {
            TableText.KIDDUSH_EVENING -> own("Siddur Ashkenaz, Shabbat, Shabbat Evening, Kiddush")
            TableText.KIDDUSH_DAY -> own("Siddur Ashkenaz, Shabbat, Daytime Meal, Kiddusha Rabba")
            TableText.BIRKAT_HAMAZON -> own("Siddur Ashkenaz, Berachot, Birkat HaMazon")
            // Al Hamichyah, then Borei Nefashot.
            TableText.AFTER_BLESSINGS -> own(all("Siddur Ashkenaz, Berachot, Birkat Hanehenin, Eating, Brachot Achronot"))
            TableText.TEFILAT_HADERECH -> own("Siddur Ashkenaz, Berachot, Tefillat HaDerech")
            TableText.KIDDUSH_ROSH_HASHANAH_EVENING -> own("Machzor Rosh Hashanah Ashkenaz, Kiddush")
            TableText.KIDDUSH_YOM_TOV_EVENING, TableText.KIDDUSH_YOM_TOV_DAY, TableText.SHEVA_BRACHOT -> sefard(kind)
        }
        Nusach.SEFARD -> sefard(kind).copy(shownFrom = null)
        Nusach.EDOT_HAMIZRACH -> when (kind) {
            TableText.KIDDUSH_EVENING -> own("Siddur Edot HaMizrach, Shabbat Evening, Kiddush")
            TableText.KIDDUSH_DAY -> own("Siddur Edot HaMizrach, Daytime Meal, Kiddush")
            TableText.BIRKAT_HAMAZON -> own("Siddur Edot HaMizrach, Post Meal Blessing")
            TableText.AFTER_BLESSINGS -> own(
                "Siddur Edot HaMizrach, Al Hamihya",
                "Siddur Edot HaMizrach, Blessings on Enjoyments 12-13"            // Borei Nefashot
            )
            TableText.TEFILAT_HADERECH -> own("Siddur Edot HaMizrach, Assorted Blessings and Prayers, Traveler's Prayer")
            TableText.SHEVA_BRACHOT -> own("Siddur Edot HaMizrach, Assorted Blessings and Prayers, Sheva Berachot")
            TableText.KIDDUSH_ROSH_HASHANAH_EVENING -> own("Machzor Rosh Hashanah Edot HaMizrach, Nighttime Kiddush")
            TableText.KIDDUSH_YOM_TOV_EVENING, TableText.KIDDUSH_YOM_TOV_DAY -> sefard(kind)
        }
        Nusach.CHABAD -> when (kind) {
            TableText.BIRKAT_HAMAZON -> own("$CHABAD, Blessings, Birkat HaMazon")
            TableText.AFTER_BLESSINGS -> own("$CHABAD, Blessings, Berakha Acharona")   // Al Hamichyah and Borei Nefashot
            TableText.TEFILAT_HADERECH -> own("$CHABAD, Blessings, The Travelers' Prayer")
            TableText.SHEVA_BRACHOT -> own("$CHABAD, Blessings, Sheva Berakhot")
            TableText.KIDDUSH_EVENING, TableText.KIDDUSH_DAY, TableText.KIDDUSH_YOM_TOV_EVENING,
            TableText.KIDDUSH_YOM_TOV_DAY, TableText.KIDDUSH_ROSH_HASHANAH_EVENING -> sefard(kind)
        }
    }

    private fun own(vararg refs: String) = TableRefs(refs.toList(), null)

    /** Siddur Sefard has every table text; as a fallback it is marked [Nusach.SEFARD]. */
    private fun sefard(kind: TableText) = TableRefs(when (kind) {
        TableText.KIDDUSH_EVENING -> listOf("Siddur Sefard, Shabbat Evening Meal, Shabbat Eve Kiddush")
        TableText.KIDDUSH_DAY -> listOf("Siddur Sefard, Shabbat Day Meal, Shabbat Day Kiddush")
        TableText.KIDDUSH_YOM_TOV_EVENING -> listOf("Siddur Sefard, Holidays, Yom Tov Eve Kiddush")
        TableText.KIDDUSH_YOM_TOV_DAY -> listOf("Siddur Sefard, Holidays, Yom Tov Daytime Kiddush")
        TableText.KIDDUSH_ROSH_HASHANAH_EVENING -> listOf("Machzor Rosh Hashanah Sefard, Kiddush")
        TableText.BIRKAT_HAMAZON -> listOf("Siddur Sefard, Birchat HaMazon, Birchat HaMazon")
        TableText.AFTER_BLESSINGS -> listOf("Siddur Sefard, Blessings, Me'ein Shalosh", "Siddur Sefard, Blessings, Borei Nefashot")
        TableText.TEFILAT_HADERECH -> listOf("Siddur Sefard, Blessings, Traveler's Prayer")
        TableText.SHEVA_BRACHOT -> listOf("Siddur Sefard, Various Blessings, Sheva Berachot")
    }, Nusach.SEFARD)

    /** Every table-text spec a user of [nusach] can open, for the offline prefetch. */
    fun tableSpecs(nusach: Nusach): List<String> =
        TableText.values().flatMap { tableRefs(it, nusach).refs }.distinct()

    /** Several refs joined for one reader screen; [ReaderViewModel] splits on this. */
    const val REF_SEPARATOR = "||"
}

/** A text said at the table (or on the road), opened from the siddur card. */
enum class TableText(val labelEn: String, val labelHe: String) {
    KIDDUSH_EVENING("Kiddush (evening)", "קידוש לליל שבת"), KIDDUSH_DAY("Kiddush (day)", "קידושא רבה"),
    KIDDUSH_YOM_TOV_EVENING("Yom Tov Kiddush (evening)", "קידוש לליל יום טוב"), KIDDUSH_YOM_TOV_DAY("Yom Tov Kiddush (day)", "קידוש ליום טוב"),
    KIDDUSH_ROSH_HASHANAH_EVENING("Rosh Hashanah Kiddush (evening)", "קידוש לליל ראש השנה"),
    BIRKAT_HAMAZON("Birkat Hamazon", "ברכת המזון"), AFTER_BLESSINGS("After-blessings", "ברכות אחרונות"),
    TEFILAT_HADERECH("Tefilat HaDerech", "תפילת הדרך"), SHEVA_BRACHOT("Sheva Brachot", "שבע ברכות")
}

/** The refs for a [TableText]; [shownFrom] is non-null when they are another nusach's (a fallback). */
data class TableRefs(val refs: List<String>, val shownFrom: Nusach?)
