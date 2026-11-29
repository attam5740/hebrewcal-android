package com.hebrewcal.ui.reader

/** A link row above a special day's reading (and the way back from what it opens). */
enum class ReaderLink { WEEKLY, MEGILLAH, RETURN }

/**
 * The link rows the reader shows above the first section, as (label, link); the row draws the "›".
 * [hebrew] is the language the titles were resolved in (the intent's), so prefix and name agree.
 */
object ReaderLinks {
    fun rows(state: ReaderViewModel.UiState, hebrew: Boolean): List<Pair<String, ReaderLink>> = buildList {
        state.weeklyAlternative?.let { add((if (hebrew) "השבוע: " else "This week: ") + it.title to ReaderLink.WEEKLY) }
        state.megillah?.let { add((if (hebrew) it.labelHe else it.labelEn) to ReaderLink.MEGILLAH) }
        state.specialReturn?.let { add((if (hebrew) "קריאת היום: " else "Today's reading: ") + it.title to ReaderLink.RETURN) }
    }

    /** Chapters of each Megillah: a bare book ref would fetch only its first chapter. */
    private val MEGILLAH_CHAPTERS = mapOf(
        "Esther" to 10, "Song of Songs" to 8, "Ruth" to 4, "Lamentations" to 5, "Ecclesiastes" to 12
    )

    /** The whole book [book] as one ref ("Esther" -> "Esther.1-10"); any other ref unchanged. */
    fun megillahRef(book: String): String = MEGILLAH_CHAPTERS[book]?.let { "$book.1-$it" } ?: book
}
