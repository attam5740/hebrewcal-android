package com.hebrewcal.ui.reader

/**
 * Which display toggles the reader offers for a segment: language, vocalization (nikkud, teamim),
 * the scroll layout (tikkun) and the aliyah headings. A toggle a segment has no use for is hidden
 * and its effect ignored, so each segment shows only what applies to it.
 */
data class DisplayOptions(
    val language: Boolean,
    val nikkud: Boolean,
    val teamim: Boolean,
    val tikkun: Boolean,
    val aliyot: Boolean
) {
    companion object
}

/** The options of the reader [mode]; prayers (and any other mode) offer what the bar always has, no aliyot. */
fun DisplayOptions.Companion.forMode(mode: String): DisplayOptions = when (mode) {
    "tehillim", "haftarah" -> DisplayOptions(true, true, true, false, false)
    "parsha" -> DisplayOptions(true, true, true, true, true)
    "tanya" -> DisplayOptions(true, false, false, false, false)
    "daf" -> DisplayOptions(true, true, false, false, false)
    else -> DisplayOptions(true, true, true, true, false)
}
