package com.hebrewcal.data

/** One learning pick in the notification: its glyph plus [reference] (null = nothing today, glyph only). */
data class LearningItem(val pick: LearningPick, val reference: PillSpec?)

/** The picks' reference text, shared by the notification (and any surface that shows glyph + reference). */
object LearningItems {
    /**
     * The reference shown next to [pick]'s glyph for today's [portion]: Portion is the parsha plus the
     * aliyah that opens today (a special reading, [SegmentPortion.Text.foldAliyot], shows only its name);
     * every other pick shows its portion title. Null when there is nothing today.
     */
    fun referenceFor(pick: LearningPick, portion: SegmentPortion, hebrew: Boolean): PillSpec? = when (portion) {
        SegmentPortion.Unavailable -> null
        is SegmentPortion.Daf -> PillSpec(portion.title, null)
        is SegmentPortion.Text -> {
            val aliyah = portion.openAliyah
            if (pick == LearningPick.PORTION && aliyah != null && !portion.foldAliyot)
                PillSpec(portion.title + PillLabelFit.SEPARATOR + AliyotPartitioner.aliyahName(aliyah, 7, hebrew), null)
            else PillSpec(portion.title, null)
        }
    }
}

/**
 * Lays the notification's glyph + reference items out in one or two rows of a pixel budget.
 *
 * Pure (text measurement is injected). An item is never dropped: when room runs out its reference is
 * first shortened (title cut, then middle-ellipsised, never below [MIN_TEXT_CHARS]), and only then does
 * it go glyph-only, last item first.
 */
object LearningItemsFit {
    data class Placed(val pick: LearningPick, val text: String?, val row: Int)

    /** Shortest a reference gets before its item goes glyph-only instead. */
    private const val MIN_TEXT_CHARS = 4

    /**
     * Every item in one row (row 0).
     * @param glyphPx width of an item with no text (glyph plus its own padding)
     * @param gapPx space between neighbouring items
     * @param textGapPx extra width an item with text adds between glyph and text
     */
    fun collapsed(
        items: List<LearningItem>, budgetPx: Float, glyphPx: Float, gapPx: Float,
        textGapPx: Float = 0f, measure: (String) -> Float
    ): List<Placed> = fitRow(items, 0, budgetPx, glyphPx, gapPx, textGapPx, measure)

    /** Row 0 takes items greedily with their full text; the rest go to row 1; each row is then fitted alone. */
    fun expanded(
        items: List<LearningItem>, budgetPx: Float, glyphPx: Float, gapPx: Float,
        textGapPx: Float = 0f, measure: (String) -> Float
    ): List<Placed> {
        var used = 0f
        var split = 0
        for (item in items) {
            val w = glyphPx + (item.reference?.let { textGapPx + measure(it.full) } ?: 0f)
            val next = if (split == 0) w else used + gapPx + w
            if (split > 0 && next > budgetPx) break
            used = next
            split++
        }
        return fitRow(items.take(split), 0, budgetPx, glyphPx, gapPx, textGapPx, measure) +
            fitRow(items.drop(split), 1, budgetPx, glyphPx, gapPx, textGapPx, measure)
    }

    private fun fitRow(
        items: List<LearningItem>, row: Int, budgetPx: Float, glyphPx: Float, gapPx: Float,
        textGapPx: Float, measure: (String) -> Float
    ): List<Placed> {
        if (items.isEmpty()) return emptyList()
        val candidates = items.map { it.reference?.let { spec -> allowed(spec) } }
        val step = IntArray(items.size)
        val dropped = BooleanArray(items.size) { candidates[it] == null }
        fun textWidth(i: Int) = if (dropped[i]) 0f else textGapPx + measure(candidates[i]!![step[i]])
        fun total() = items.indices.sumOf { (glyphPx + textWidth(it)).toDouble() }.toFloat() +
            (items.size - 1) * gapPx

        // Stage 1: shorten the widest reference (those with a detail first, as PillLabelFit does).
        while (total() > budgetPx) {
            val shrinkable = items.indices.filter { !dropped[it] && step[it] < candidates[it]!!.lastIndex }
            if (shrinkable.isEmpty()) break
            val withDetail = shrinkable.filter { !items[it].reference!!.detail.isNullOrBlank() }
            val i = withDetail.ifEmpty { shrinkable }.maxByOrNull { measure(candidates[it]!![step[it]]) }!!
            step[i]++
        }
        // Stage 2: still over, so the last items lose their text.
        var i = items.lastIndex
        while (total() > budgetPx && i >= 0) { dropped[i] = true; i-- }

        return items.indices.map { Placed(items[it].pick, if (dropped[it]) null else candidates[it]!![step[it]], row) }
    }

    /** The candidates of [spec] worth showing: from the full label down to [MIN_TEXT_CHARS] characters. */
    private fun allowed(spec: PillSpec): List<String> {
        val all = PillLabelFit.candidatesFor(spec)
        val floor = minOf(MIN_TEXT_CHARS, all.first().length)
        return all.filterIndexed { idx, s -> idx == 0 || s.length >= floor }
    }
}
