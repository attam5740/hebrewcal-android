package com.hebrewcal.data

import kotlinx.serialization.json.*
import java.net.URLEncoder

/**
 * The commentaries on one verse of Tanakh or one passage of the Daf, from Sefaria. The links API
 * gives who comments on it ([parseLinks]: only the "Commentary" category, not essays or later works
 * quoting it); each commentator's words are fetched on their own ([parseText]), since a Torah verse
 * can have a hundred commentators and their texts together run to megabytes.
 */
object Commentaries {
    data class Commentator(val titleEn: String, val titleHe: String, val refs: List<String>)
    data class Entry(val ref: String, val he: String, val en: String)

    /** The classic commentators first, roughly as printed; the rest follow alphabetically. */
    private val ORDER = listOf(
        "Rashi", "Ramban", "Ibn Ezra", "Sforno", "Or HaChaim", "Rashbam", "Radak", "Metzudat David",
        "Metzudat Zion", "Malbim", "Tosafot", "Rabbeinu Gershom", "Steinsaltz"
    )

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    fun linksUrl(verseRef: String) = "https://www.sefaria.org/api/links/" + enc(verseRef) + "?with_text=0"
    fun textUrl(commentRef: String) = "https://www.sefaria.org/api/texts/" + enc(commentRef) + "?context=0&commentary=0"

    private val TANAKH = TorahNavigation.BOOKS.map { it.en }.toSet() + "Psalms" +
        NavBooks.PROPHETS.flatMap { g -> g.books.map { it.ref } } +
        listOf("Esther", "Lamentations", "Song of Songs", "Ruth", "Ecclesiastes")

    /**
     * The Sefaria ref of verse (or Daf passage) [verse] of [chapter] in reader book [book], or null
     * where Sefaria has no commentaries (Tanya).
     */
    fun verseRef(book: String, chapter: Int, verse: Int): String? {
        val b = book.replace('_', ' ')
        return when {
            b == DafSequence.BOOK -> if (chapter in 1..DafSequence.size) "${DafSequence.ref(chapter)}:$verse" else null
            b in TANAKH -> "$b $chapter:$verse"
            else -> null
        }
    }

    /** Which commentators open by themselves: all of a short list, else the first two. */
    fun initiallyOpen(list: List<Commentator>): Set<String> =
        (if (list.size <= 4) list else list.take(2)).map { it.titleEn }.toSet()

    private val BR = Regex("<br ?/?>")
    private val TAGS = Regex("<[^>]*>")
    private val SPACES = Regex("\\s+")

    private fun clean(s: String) = SPACES.replace(
        TAGS.replace(BR.replace(s, " "), "")
            .replace("&nbsp;", " ").replace("&thinsp;", " ").replace("&quot;", "\"").replace("&amp;", "&"),
        " "
    ).trim()

    /** A text Sefaria gives as a string or as (nested) lists of strings. */
    private fun flatten(e: JsonElement?): String = when (e) {
        is JsonPrimitive -> e.contentOrNull.orEmpty()
        is JsonArray -> e.map(::flatten).filter { it.isNotBlank() }.joinToString(" ")
        else -> ""
    }

    // "Rashi on Arakhin 12a:3:10" sorts after ":3:2" by its numbers, not as text.
    private val NUMBERS = Regex("\\d+")
    private fun refKey(ref: String) = NUMBERS.findAll(ref.substringAfterLast(' ')).map { it.value.toInt() }.toList()
    private val REF_ORDER = Comparator<String> { a, b ->
        val x = refKey(a); val y = refKey(b)
        (0 until minOf(x.size, y.size)).map { x[it].compareTo(y[it]) }.firstOrNull { it != 0 } ?: x.size.compareTo(y.size)
    }

    fun parseLinks(json: String): List<Commentator> {
        val links = runCatching { Json.parseToJsonElement(json) as? JsonArray }.getOrNull() ?: return emptyList()
        val byTitle = linkedMapOf<String, Pair<String, MutableList<String>>>()
        for (l in links) {
            val o = l as? JsonObject ?: continue
            if ((o["category"] as? JsonPrimitive)?.contentOrNull != "Commentary") continue
            val titles = o["collectiveTitle"] as? JsonObject
            val en = (titles?.get("en") as? JsonPrimitive)?.contentOrNull ?: continue
            val he = (titles["he"] as? JsonPrimitive)?.contentOrNull ?: en
            val ref = (o["ref"] as? JsonPrimitive)?.contentOrNull ?: continue
            val refs = byTitle.getOrPut(en) { he to mutableListOf() }.second
            if (ref !in refs) refs += ref
        }
        return byTitle.map { (en, v) -> Commentator(en, v.first, v.second.sortedWith(REF_ORDER)) }
            .sortedWith(compareBy<Commentator> { ORDER.indexOf(it.titleEn).let { i -> if (i < 0) ORDER.size else i } }.thenBy { it.titleEn })
    }

    /** One comment ([ref]) from Sefaria's texts API: its Hebrew and English, HTML stripped. */
    fun parseText(ref: String, json: String): Entry {
        val o = runCatching { Json.parseToJsonElement(json) as? JsonObject }.getOrNull()
        return Entry(ref, clean(flatten(o?.get("he"))), clean(flatten(o?.get("text"))))
    }
}
