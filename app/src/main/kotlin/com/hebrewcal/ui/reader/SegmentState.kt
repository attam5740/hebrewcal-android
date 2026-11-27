package com.hebrewcal.ui.reader

import com.hebrewcal.data.LearningPick

/**
 * Which learning segments the reader's toggle shows ([picks], in pick order) and which one is
 * selected ([active], always one of [picks] or null). [failedPicks] are segments whose last load
 * failed; a failure belongs to that segment alone, every segment stays selectable.
 */
class SegmentState(
    val picks: List<LearningPick>,
    active: LearningPick?,
    private val failedPicks: Set<LearningPick> = emptySet()
) {
    val active: LearningPick? = active?.takeIf { it in picks }

    /**
     * The picks changed (Settings or the reader's ⚙ row): the active segment stays when still
     * picked; when it was removed, the segment that took its position is selected, else the last
     * one (it was the last), else none.
     */
    fun withPicks(newPicks: List<LearningPick>): SegmentState {
        val next = when {
            active == null -> null
            active in newPicks -> active
            else -> newPicks.getOrNull(picks.indexOf(active)) ?: newPicks.lastOrNull()
        }
        return SegmentState(newPicks, next, failedPicks)
    }

    /** Selects [pick]; a pick not in [picks] leaves the selection as it is. */
    fun select(pick: LearningPick): SegmentState =
        if (pick in picks) SegmentState(picks, pick, failedPicks) else this

    /** The content on screen is segment [pick]'s: it is selected when picked, else nothing is. */
    fun showing(pick: LearningPick?): SegmentState = SegmentState(picks, pick, failedPicks)

    /** Records how the last load of [pick] went. */
    fun withResult(pick: LearningPick, ok: Boolean): SegmentState =
        SegmentState(picks, active, if (ok) failedPicks - pick else failedPicks + pick)

    fun failed(pick: LearningPick): Boolean = pick in failedPicks

    override fun equals(other: Any?): Boolean =
        other is SegmentState && other.picks == picks && other.active == active && other.failedPicks == failedPicks

    override fun hashCode(): Int = (picks.hashCode() * 31 + active.hashCode()) * 31 + failedPicks.hashCode()

    companion object {
        private val CHITAS_ORDER = listOf(LearningPick.PORTION, LearningPick.TEHILIM, LearningPick.TANYA)

        /**
         * The segment a learning-reader intent opens on: the intent's [segment] (a [LearningPick]
         * name) when valid, else the first enabled of [picks]; a legacy `chitas` intent prefers its
         * old parts in their old order (Chumash, Tehilim, Tanya). With no picks at all it still
         * opens something: the Portion for Chitas, else Tehilim.
         */
        fun openingPick(mode: String, segment: String?, picks: List<LearningPick>): LearningPick {
            LearningPick.values().firstOrNull { it.name == segment }?.let { return it }
            if (mode == "chitas") CHITAS_ORDER.firstOrNull { it in picks }?.let { return it }
            return picks.firstOrNull() ?: if (mode == "chitas") LearningPick.PORTION else LearningPick.TEHILIM
        }

        /** The segment a plain reader mode belongs to; null for prayers. */
        fun pickForMode(mode: String): LearningPick? = when (mode) {
            "tehillim" -> LearningPick.TEHILIM
            "parsha" -> LearningPick.PORTION
            "haftarah" -> LearningPick.HAFTARAH
            "tanya" -> LearningPick.TANYA
            "daf" -> LearningPick.DAF
            else -> null
        }

        /**
         * The key a segment's scroll position is saved under: its segment (or, for prayers, the
         * mode) and the content's identity, so a fresh load never inherits an old position.
         */
        fun scrollKey(mode: String, contentId: Long): String = "${pickForMode(mode)?.name ?: mode}#$contentId"

        /** The reader mode a segment's text opens in. */
        fun modeFor(pick: LearningPick): String = when (pick) {
            LearningPick.TEHILIM -> "tehillim"
            LearningPick.PORTION -> "parsha"
            LearningPick.HAFTARAH -> "haftarah"
            LearningPick.TANYA -> "tanya"
            LearningPick.DAF -> "daf"
        }
    }
}
