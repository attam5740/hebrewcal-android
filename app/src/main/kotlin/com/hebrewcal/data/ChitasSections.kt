package com.hebrewcal.data

/** Pure trimming of a day's Tanya lesson, so it is testable without Compose. */
object ChitasSections {
    /** Removes the final verse of the final chapter, and that chapter if it is left empty. */
    fun dropLastVerse(text: SefariaText): SefariaText {
        val last = text.chapters.lastOrNull() ?: return text
        val trimmed = last.copy(verses = last.verses.dropLast(1))
        val chapters = text.chapters.dropLast(1) + if (trimmed.verses.isEmpty()) emptyList() else listOf(trimmed)
        return text.copy(chapters = chapters)
    }

    /**
     * Drops tomorrow's first segment from a Tanya lesson when [trim]. A lesson with a single
     * verse is left alone (a server that returned only the start segment).
     */
    fun lessonAfterTrim(text: SefariaText, trim: Boolean): SefariaText =
        if (trim && text.chapters.sumOf { it.verses.size } > 1) dropLastVerse(text) else text
}
