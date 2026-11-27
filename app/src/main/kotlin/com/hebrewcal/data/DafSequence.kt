package com.hebrewcal.data

import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter

/**
 * The Daf Yomi cycle as one virtual book of sections, indexed 1..[size]. A section is one Bavli
 * amud, one Mishnah chapter (stand-in for the tractates with no Bavli) or one Yerushalmi halakha
 * (Shekalim), in cycle order. The reader scrolls it like a book named [BOOK] (see [ReaderWindows]).
 */
object DafSequence {
    const val BOOK = "DafYomi"

    private enum class Kind { BAVLI, MISHNAH, YERUSHALMI }

    /** One scrollable section: its Sefaria [ref] and its English/Hebrew headers. */
    private data class Section(val ref: String, val kind: Kind, val en: String, val he: String)

    private data class Bavli(val title: String, val he: String, val first: String, val last: String)

    private sealed class Block {
        data class B(val t: Bavli) : Block()
        data class M(val title: String, val he: String, val chapters: Int) : Block()
        data class Y(val title: String, val he: String, val halakhot: List<Int>) : Block()
    }

    private fun b(t: String, he: String, last: String, first: String = "2a") = Block.B(Bavli(t, he, first, last))

    private val BLOCKS = listOf(
        b("Berakhot", "ברכות", "64a"), b("Shabbat", "שבת", "157b"), b("Eruvin", "עירובין", "105a"),
        b("Pesachim", "פסחים", "121b"),
        Block.Y("Shekalim", "שקלים", listOf(4, 5, 3, 5, 4, 4, 3, 4)),
        b("Yoma", "יומא", "88a"), b("Sukkah", "סוכה", "56b"), b("Beitzah", "ביצה", "40b"),
        b("Rosh Hashanah", "ראש השנה", "35a"), b("Taanit", "תענית", "31a"),
        b("Megillah", "מגילה", "32a"), b("Moed Katan", "מועד קטן", "29a"), b("Chagigah", "חגיגה", "27a"),
        b("Yevamot", "יבמות", "122b"), b("Ketubot", "כתובות", "112b"),
        b("Nedarim", "נדרים", "91b"), b("Nazir", "נזיר", "66b"), b("Sotah", "סוטה", "49b"),
        b("Gittin", "גיטין", "90b"), b("Kiddushin", "קידושין", "82b"),
        b("Bava Kamma", "בבא קמא", "119b"), b("Bava Metzia", "בבא מציעא", "119a"),
        b("Bava Batra", "בבא בתרא", "176b"), b("Sanhedrin", "סנהדרין", "113b"),
        b("Makkot", "מכות", "24b"), b("Shevuot", "שבועות", "49b"), b("Avodah Zarah", "עבודה זרה", "76b"),
        b("Horayot", "הוריות", "14a"), b("Zevachim", "זבחים", "120b"),
        b("Menachot", "מנחות", "110a"), b("Chullin", "חולין", "142a"), b("Bekhorot", "בכורות", "61a"),
        b("Arakhin", "ערכין", "34a"), b("Temurah", "תמורה", "34a"),
        b("Keritot", "כריתות", "28b"), b("Meilah", "מעילה", "22a"),
        Block.M("Kinnim", "קינים", 3),
        b("Tamid", "תמיד", "33b", first = "25b"),
        Block.M("Middot", "מדות", 5),
        b("Niddah", "נדה", "73a")
    )

    /**
     * One tractate (or Mishnah / Yerushalmi stand-in) as the navigator dials it: [ref] is the
     * Sefaria prefix that [indicesFor] understands with a number appended ("Arakhin 10",
     * "Mishnah Kinnim 2", "Jerusalem Talmud Shekalim 2"), and the dial runs [first]..[last]
     * (dafim for a Bavli tractate, chapters otherwise).
     */
    data class Unit(val title: String, val he: String, val ref: String, val first: Int, val last: Int)

    /** Every unit of the cycle, by [Unit.title]. */
    val units: Map<String, Unit> by lazy {
        BLOCKS.associate { blk ->
            when (blk) {
                is Block.B -> blk.t.title to Unit(
                    blk.t.title, blk.t.he, blk.t.title,
                    blk.t.first.dropLast(1).toInt(), blk.t.last.dropLast(1).toInt()
                )
                is Block.M -> blk.title to Unit(blk.title, blk.he, "Mishnah ${blk.title}", 1, blk.chapters)
                is Block.Y -> blk.title to Unit(blk.title, blk.he, "Jerusalem Talmud ${blk.title}", 1, blk.halakhot.size)
            }
        }
    }

    private val formatter = HebrewDateFormatter().apply { isUseGershGershayim = true }
    private fun heNum(n: Int) = formatter.formatHebrewNumber(n)

    private fun amudim(first: String, last: String): List<Pair<Int, Char>> {
        val out = ArrayList<Pair<Int, Char>>()
        var d = first.dropLast(1).toInt(); var s = first.last()
        val ld = last.dropLast(1).toInt(); val ls = last.last()
        while (true) {
            out += d to s
            if (d == ld && s == ls) break
            if (s == 'a') s = 'b' else { s = 'a'; d++ }
        }
        return out
    }

    private val sections: List<Section> by lazy {
        BLOCKS.flatMap { blk ->
            when (blk) {
                is Block.B -> amudim(blk.t.first, blk.t.last).map { (d, s) ->
                    Section(
                        "${blk.t.title} $d$s", Kind.BAVLI, "${blk.t.title} $d$s",
                        "${blk.t.he} ${heNum(d)} ${if (s == 'a') "ע״א" else "ע״ב"}"
                    )
                }
                is Block.M -> (1..blk.chapters).map { c ->
                    Section(
                        "Mishnah ${blk.title} $c", Kind.MISHNAH, "Mishnah ${blk.title} $c",
                        "משנה ${blk.he} פרק ${heNum(c)}"
                    )
                }
                is Block.Y -> blk.halakhot.flatMapIndexed { ci, n ->
                    (1..n).map { h ->
                        Section(
                            "Jerusalem Talmud ${blk.title} ${ci + 1}:$h", Kind.YERUSHALMI,
                            "${blk.title} ${ci + 1}:$h", "ירושלמי ${blk.he} ${heNum(ci + 1)}:${heNum(h)}"
                        )
                    }
                }
            }
        }
    }

    private val indexByRef: Map<String, Int> by lazy { sections.mapIndexed { i, s -> s.ref to i + 1 }.toMap() }

    /** Bavli tractate titles, whose text is pinned to the William Davidson edition. */
    val bavliTitles: Set<String> by lazy { BLOCKS.filterIsInstance<Block.B>().map { it.t.title }.toSet() }

    val size: Int get() = sections.size

    fun ref(index: Int): String = sections[index - 1].ref

    fun header(index: Int, hebrew: Boolean): String = sections[index - 1].let { if (hebrew) it.he else it.en }

    fun isBavli(index: Int): Boolean = sections[index - 1].kind == Kind.BAVLI

    private val BAVLI_REF = Regex("^(.+?) (\\d+)([ab])?$")
    private val RANGE_REF = Regex("^(.+?) (\\d+)(?::(\\d+))?(?::(\\d+))?(?:-(\\d+)(?::(\\d+))?)?$")

    /**
     * The sections a Sefaria calendar ref covers: a whole daf ("Arakhin 10") is both amudim, a Mishnah
     * range ("Mishnah Kinnim 2:1-3:1") its chapters, a Yerushalmi range its halakhot (segment levels like \"1:4:3-21\" are ignored). Null if unknown.
     */
    fun indicesFor(calendarRef: String): IntRange? {
        val ref = calendarRef.trim()
        if (!ref.startsWith("Mishnah ") && !ref.startsWith("Jerusalem Talmud ")) {
            val m = BAVLI_REF.matchEntire(ref) ?: return null
            val (title, daf, side) = m.destructured
            if (title !in bavliTitles) return null
            val hits = (if (side.isEmpty()) listOf("a", "b") else listOf(side))
                .mapNotNull { indexByRef["$title $daf$it"] }
            return if (hits.isEmpty()) null else hits.min()..hits.max()
        }
        val m = RANGE_REF.matchEntire(ref) ?: return null
        val title = m.groupValues[1]
        val c1 = m.groupValues[2].toInt()
        val h1 = m.groupValues[3].toIntOrNull()
        val seg1 = m.groupValues[4].toIntOrNull()
        val end = m.groupValues[5].toIntOrNull()
        val endH = m.groupValues[6].toIntOrNull()
        val c2: Int
        val h2: Int?
        if (seg1 != null) {
            // Three-level "C:H:S1-S2" stays in one halakha; "C:H:S1-H2:S2" ends in another halakha of the chapter.
            c2 = c1
            h2 = if (endH != null) end else h1
        } else {
            // "C:H1-H2" ends in the same chapter; "C1:H1-C2:H2" ends in another; "C1-C2" are bare chapters.
            c2 = if (end == null) c1 else if (endH != null || h1 == null) end else c1
            h2 = endH ?: if (h1 != null) (end ?: h1) else null
        }
        if (title.startsWith("Mishnah ")) {
            val hits = (c1..c2).mapNotNull { indexByRef["$title $it"] }
            return if (hits.isEmpty()) null else hits.first()..hits.last()
        }
        val first = indexByRef["$title $c1:${h1 ?: 1}"] ?: return null
        val last = if (h2 == null) lastHalakha(title, c2) else indexByRef["$title $c2:$h2"]
        return if (last == null) null else first..last
    }

    private fun lastHalakha(title: String, chapter: Int): Int? =
        generateSequence(1) { it + 1 }.map { indexByRef["$title $chapter:$it"] }.takeWhile { it != null }.lastOrNull()
}
