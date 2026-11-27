package com.hebrewcal.data

/** One reading from Sefaria's calendar (a haftarah), in both ref forms. */
data class Reading(val ref: String, val dottedRef: String, val nameEn: String, val nameHe: String)

data class ParshaRef(
    val sefariaRef: String,
    val heRef: String,
    val nameEn: String,
    val nameHe: String,
    val aliyot: List<String> = emptyList(),
    val haftarot: List<Reading> = emptyList(),
    val tanyaRef: String = "",
    val tanyaLabel: String = "",
    val tanyaLabelHe: String = "",
    /** The day's "Daf Yomi" calendar items, in order (one or two: a daf plus a Mishnah stand-in). */
    val dafItems: List<Reading> = emptyList()
)
