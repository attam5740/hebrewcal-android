package com.hebrewcal.data

import java.time.LocalDate

/** What one learning segment shows today. */
sealed interface SegmentPortion {
    /**
     * A Sefaria text for a text reader [mode]; [openAliyah] (0 = Rishon .. 6 = Shevi'i) opens that aliyah.
     * A multi-span [ref] joins its spans with [Tefillot.REF_SEPARATOR].
     */
    data class Text(
        val mode: String,
        val ref: String,
        val title: String,
        val aliyot: List<String> = emptyList(),
        val openAliyah: Int? = null,
        val elulRef: String = "",
        val trimLast: Boolean = false,
        /** A special day: the weekly parsha this reading stands in for (null when there is none). */
        val weeklyAlternative: Text? = null,
        /** The day's Megillah (Purim, Tisha B'Av, a Shabbat of Pesach or Sukkot, Shavuot), if any. */
        val megillah: SpecialReading? = null,
        /** Partition by aliyot with the first open (special readings); [openAliyah] stays null. */
        val foldAliyot: Boolean = false,
        /**
         * The day's maftir, shown below the reading: on Shabbat Rosh Chodesh or Chanukah after the weekly
         * parsha, on a Yom Tov after the day's own reading.
         */
        val maftir: SpecialReading? = null
    ) : SegmentPortion

    /** Nothing to show (no data for the day, or none fetched). */
    object Unavailable : SegmentPortion

    /** Today's Daf Yomi: the [DafSequence] section [indices] (an amud, or a daf plus a Mishnah stand-in). */
    data class Daf(val indices: IntRange, val title: String) : SegmentPortion
}

/** Pure per-pick resolution of today's portion; every date passed in is already nightfall-advanced. */
object SegmentPortions {
    fun portion(
        pick: LearningPick, advanced: LocalDate, hebrewDay: Int, daysInMonth: Int,
        weekly: ParshaRef?, daily: ParshaRef?, tomorrow: ParshaRef?, elulRef: String, hebrew: Boolean,
        israel: Boolean = false, nusach: Nusach = Nusach.ASHKENAZ
    ): SegmentPortion = when (pick) {
        LearningPick.TEHILIM -> {
            val p = TehillimSchedule.portionFor(hebrewDay, daysInMonth)
            SegmentPortion.Text("tehillim", p.sefariaRef, ReaderButtons.tehillimLabel(p, hebrew), elulRef = elulRef)
        }
        LearningPick.PORTION -> {
            val weeklyText = if (weekly == null || weekly.sefariaRef.isBlank()) null
            else SegmentPortion.Text(
                "parsha", weekly.sefariaRef, if (hebrew) weekly.nameHe else weekly.nameEn,
                aliyot = weekly.aliyot, openAliyah = advanced.dayOfWeek.value % 7
            )
            SpecialReadings.forDate(advanced, israel, nusach)?.let { specialPortion(it, weeklyText, hebrew) }
                ?: weeklyText ?: SegmentPortion.Unavailable
        }
        LearningPick.HAFTARAH -> {
            val s = SpecialReadings.forDate(advanced, israel, nusach)?.haftarah
            val h = weekly?.haftarot?.firstOrNull()
            when {
                s != null -> SegmentPortion.Text("haftarah", s.ref, if (hebrew) s.labelHe else s.labelEn)
                h == null -> SegmentPortion.Unavailable
                else -> SegmentPortion.Text("haftarah", h.dottedRef, if (hebrew) h.nameHe else h.nameEn)
            }
        }
        LearningPick.TANYA -> {
            val leg = daily?.let { ChitasSchedule.tanyaLegRef(it, tomorrow) }
            if (daily == null || leg == null || leg.ref.isBlank()) SegmentPortion.Unavailable
            else SegmentPortion.Text(
                "tanya", leg.ref, (if (hebrew) daily.tanyaLabelHe else daily.tanyaLabel).ifBlank { if (hebrew) LearningPick.TANYA.labelHe else "Tanya" },
                trimLast = leg.trimLast
            )
        }
        LearningPick.DAF -> {
            val items = daily?.dafItems.orEmpty()
            val ranges = items.mapNotNull { DafSequence.indicesFor(it.ref) }
            if (ranges.isEmpty()) SegmentPortion.Unavailable
            else SegmentPortion.Daf(
                ranges.minOf { it.first }..ranges.maxOf { it.last },
                items.joinToString(" · ") { if (hebrew) it.nameHe else it.nameEn }
            )
        }
    }

    /**
     * The Portion pick on a special day: the day's own reading (with the weekly parsha as its alternative),
     * else on Shabbat the weekly parsha carrying the day's maftir; either carries the Megillah.
     * Null when the day changes nothing.
     */
    private fun specialPortion(day: DayReadings, weekly: SegmentPortion.Text?, hebrew: Boolean): SegmentPortion.Text? {
        val torah = day.torah
        val maftir = day.maftir
        return when {
            torah != null -> SegmentPortion.Text(
                "parsha", torah.ref, if (hebrew) day.nameHe else day.nameEn, aliyot = torah.aliyot,
                weeklyAlternative = weekly, megillah = day.megillah, foldAliyot = true, maftir = maftir
            )
            weekly == null -> null
            maftir != null -> weekly.copy(maftir = maftir, megillah = day.megillah)
            day.megillah != null -> weekly.copy(megillah = day.megillah)
            else -> null
        }
    }

    /**
     * The Haftarah row's label: the day's own haftarah from [special] (a Yom Tov, Tisha B'Av) when the table
     * gives one, else the first of the [weekly] feed's (the coming Shabbat's); null when there is neither.
     */
    fun haftarahLabel(special: DayReadings?, weekly: ParshaRef?, hebrew: Boolean): String? {
        special?.haftarah?.let { return if (hebrew) it.labelHe else it.labelEn }
        val h = weekly?.haftarot?.firstOrNull() ?: return null
        return if (hebrew) h.nameHe else h.nameEn
    }

    /** The day sheet's learning rows: the user's [picks] for today, all five (in pick order) for any other day. */
    fun daySheetRows(picks: List<LearningPick>, isToday: Boolean): List<LearningPick> =
        if (isToday) picks else LearningPick.entries

    /** Whether the day sheet offers "Today's reading": the day's own Torah reading, or a Shabbat's maftir. */
    fun hasTodaysReading(day: DayReadings?): Boolean = day?.torah != null || day?.maftir != null

    /**
     * Where the day sheet's special rows (Today's reading, Megillah) go among its learning [rows]: just
     * above the Parsha row, or where it would be (before the first row that follows it in the default order).
     */
    fun daySheetSpecialIndex(rows: List<LearningPick>): Int =
        rows.indexOf(LearningPick.PORTION).takeIf { it >= 0 }
            ?: rows.indexOfFirst { it.ordinal > LearningPick.PORTION.ordinal }.takeIf { it >= 0 }
            ?: rows.size

    /**
     * One fetched Daf section as exactly one chapter numbered [index], its verses renumbered 1..k
     * (nested responses are flattened). Null when the response has no text.
     */
    fun asSection(text: SefariaText, index: Int): Chapter? {
        val verses = text.chapters.flatMap { it.verses }.mapIndexed { k, v -> Verse(k + 1, v.he, v.en) }
        return if (verses.isEmpty()) null else Chapter(index, verses)
    }

    /** The licence credit lines for the Daf sections [indices] on screen (one per kind of text). */
    fun creditFor(indices: Collection<Int>): List<String> {
        val refs = indices.filter { it in 1..DafSequence.size }.map { DafSequence.ref(it) to DafSequence.isBavli(it) }
        return buildList {
            if (refs.any { it.second }) add("Talmud text: William Davidson Edition (Koren), CC BY-NC, via Sefaria")
            if (refs.any { it.first.startsWith("Mishnah ") })
                add("Mishnah text: Torat Emet / Kulp \"Mishnah Yomit\", CC BY, via Sefaria")
            if (refs.any { it.first.startsWith("Jerusalem Talmud ") })
                add("Yerushalmi text: Guggenheimer, CC BY, via Sefaria")
        }
    }
}
