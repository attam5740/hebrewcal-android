package com.hebrewcal.data

import java.time.LocalDate

/** What one learning segment shows today. */
sealed interface SegmentPortion {
    /** A Sefaria text for a text reader [mode]; [openAliyah] (0 = Rishon .. 6 = Shevi'i) opens that aliyah. */
    data class Text(
        val mode: String,
        val ref: String,
        val title: String,
        val aliyot: List<String> = emptyList(),
        val openAliyah: Int? = null,
        val elulRef: String = "",
        val trimLast: Boolean = false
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
        weekly: ParshaRef?, daily: ParshaRef?, tomorrow: ParshaRef?, elulRef: String, hebrew: Boolean
    ): SegmentPortion = when (pick) {
        LearningPick.TEHILIM -> {
            val p = TehillimSchedule.portionFor(hebrewDay, daysInMonth)
            SegmentPortion.Text("tehillim", p.sefariaRef, ReaderButtons.tehillimLabel(p, hebrew), elulRef = elulRef)
        }
        LearningPick.PORTION ->
            if (weekly == null || weekly.sefariaRef.isBlank()) SegmentPortion.Unavailable
            else SegmentPortion.Text(
                "parsha", weekly.sefariaRef, if (hebrew) weekly.nameHe else weekly.nameEn,
                aliyot = weekly.aliyot, openAliyah = advanced.dayOfWeek.value % 7
            )
        LearningPick.HAFTARAH -> {
            val h = weekly?.haftarot?.firstOrNull()
            if (h == null) SegmentPortion.Unavailable
            else SegmentPortion.Text("haftarah", h.dottedRef, if (hebrew) h.nameHe else h.nameEn)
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

    /** The day sheet's learning rows: the user's [picks] for today, all five (in pick order) for any other day. */
    fun daySheetRows(picks: List<LearningPick>, isToday: Boolean): List<LearningPick> =
        if (isToday) picks else LearningPick.entries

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
