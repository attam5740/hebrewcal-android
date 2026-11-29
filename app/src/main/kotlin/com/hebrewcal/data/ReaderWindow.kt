package com.hebrewcal.data

data class ReaderWindow(
    val bookEn: String,
    val chapters: List<Chapter>,
    val firstChapter: Int,
    val lastChapter: Int,
    val firstPartial: Boolean,
    val lastPartial: Boolean,
    val firstBookEn: String = bookEn,
    /**
     * A window of several spans ("Numbers.28.1-15||Numbers.7.42-47"): the book of each chapter, in
     * order. Such a window holds exactly what is read and does not grow; null for one-ref windows.
     */
    val spanBooks: List<String>? = null
)

/** Pure bookkeeping for a reader that grows chapter by chapter in either direction. */
object ReaderWindows {
    private val torah = TorahNavigation.BOOKS.map { it.en }

    private val tanya = NavBooks.TANYA.map { it.ref }
    private val prophetBooks = NavBooks.PROPHETS.flatMap { it.books }
    private val prophets = prophetBooks.map { it.ref }

    fun chapterCount(bookEn: String): Int? =
        if (bookEn == DafSequence.BOOK) DafSequence.size
        else if (bookEn == "Psalms") TorahNavigation.TEHILLIM_CHAPTERS
        else TorahNavigation.BOOKS.firstOrNull { it.en == bookEn }?.chapters
            ?: NavBooks.TANYA.firstOrNull { it.ref == bookEn }?.chapters
            ?: prophetBooks.firstOrNull { it.ref == bookEn }?.chapters

    /** The books [bookEn] reads on through, in order: Tanya's five parts, the 21 books of the Prophets, or the Torah's five. */
    private fun sequence(bookEn: String): List<String> = when (bookEn) {
        in tanya -> tanya
        in prophets -> prophets
        else -> torah
    }

    /** The Sefaria ref of one chapter: "Genesis.3", but "Tanya, Part I; Likkutei Amarim 3" (no dot). */
    fun refFor(bookEn: String, chapter: Int): String =
        if (bookEn == DafSequence.BOOK) DafSequence.ref(chapter)
        else if (bookEn in tanya) "$bookEn $chapter" else "$bookEn.$chapter"

    /** Verse counts for the partial-edge test; Sefaria refs mark partial edges with a verse component. */
    fun fromRef(ref: String, text: SefariaText): ReaderWindow {
        // A Tanya chapter ("Tanya, Part I; Likkutei Amarim 4") has no dotted spec. A day's lesson
        // ("… 12:3-13:5") is bounded by segment, so its edge chapters are partial like a Torah range's.
        NavBooks.TANYA.firstOrNull { ref.startsWith(it.ref) }?.let { part ->
            val chapters = text.chapters
            val first = chapters.firstOrNull()?.number ?: 1
            val spec = ref.removePrefix(part.ref).trim()
            val start = spec.substringBefore('-')
            val end = spec.substringAfter('-', start)
            val startSegment = start.substringAfter(':', "").toIntOrNull()
            return ReaderWindow(
                part.ref, chapters, first, chapters.lastOrNull()?.number ?: first,
                firstPartial = startSegment != null && startSegment > 1,
                lastPartial = end.contains(':')
            )
        }
        // Sefaria writes "I_Samuel" in some refs; the books are named with a space.
        val book = ref.substringBefore(".").replace('_', ' ')
        val spec = ref.substringAfter(".", "")
        val dashIdx = spec.indexOf("-")
        val startSpec = if (dashIdx >= 0) spec.substring(0, dashIdx) else spec
        val endSpec = if (dashIdx >= 0) spec.substring(dashIdx + 1) else startSpec
        val startVerse = startSpec.substringAfter(".", "").ifBlank { null }?.toIntOrNull()
        // Sefaria omits the chapter in the end spec when start and end share a chapter
        // (e.g. "Psalms.119.1-96"), so a dot-less end spec after a verse-bearing start
        // is itself the end verse number, not a bare chapter.
        val endVerse = if (endSpec.contains(".")) {
            endSpec.substringAfter(".", "").ifBlank { null }?.toIntOrNull()
        } else if (startSpec.contains(".")) {
            endSpec.toIntOrNull()
        } else null
        val chapters = text.chapters
        val first = chapters.firstOrNull()?.number ?: startSpec.substringBefore(".").toIntOrNull() ?: 1
        val last = chapters.lastOrNull()?.number ?: first
        return ReaderWindow(
            bookEn = book, chapters = chapters, firstChapter = first, lastChapter = last,
            firstPartial = startVerse != null && startVerse > 1,
            // A verse-bounded end is partial unless the fetched last chapter shows the range ran to its end;
            // we cannot know a chapter's full length offline, so any explicit end verse counts as partial.
            lastPartial = endVerse != null
        )
    }

    /**
     * The book of each of [w]'s chapters, in order: from [ReaderWindow.firstBookEn], moving to the next
     * book of the reading order wherever the chapter number does not go up (Obadiah 1, Jonah 1).
     */
    fun booksOf(w: ReaderWindow): List<String> {
        w.spanBooks?.let { return it }
        val order = sequence(w.firstBookEn)
        var i = order.indexOf(w.firstBookEn)
        var book = w.firstBookEn
        return w.chapters.mapIndexed { k, ch ->
            if (k > 0 && ch.number <= w.chapters[k - 1].number && i >= 0 && i + 1 < order.size) book = order[++i]
            book
        }
    }

    fun nextFetch(w: ReaderWindow): Pair<String, Int>? {
        if (w.spanBooks != null) return null
        if (w.lastPartial) return w.bookEn to w.lastChapter
        // A book outside every sequence (a Megillah) is opened whole: there is nothing to read on into.
        val count = chapterCount(w.bookEn) ?: return null
        if (w.lastChapter < count) return w.bookEn to w.lastChapter + 1
        val order = sequence(w.bookEn)
        val i = order.indexOf(w.bookEn)
        return if (i in 0 until order.lastIndex) order[i + 1] to 1 else null
    }

    fun prevFetch(w: ReaderWindow): Pair<String, Int>? {
        if (w.spanBooks != null) return null
        if (w.firstPartial) return w.firstBookEn to w.firstChapter
        if (w.firstChapter > 1) return w.firstBookEn to w.firstChapter - 1
        val order = sequence(w.firstBookEn)
        val i = order.indexOf(w.firstBookEn)
        return if (i > 0) order[i - 1] to chapterCount(order[i - 1])!! else null
    }

    fun appended(w: ReaderWindow, bookEn: String, ch: Chapter): ReaderWindow {
        val replacing = w.lastPartial && bookEn == w.bookEn && ch.number == w.lastChapter
        val chapters = if (replacing) w.chapters.dropLast(1) + ch else w.chapters + ch
        return w.copy(bookEn = bookEn, chapters = chapters, lastChapter = ch.number, lastPartial = false)
    }

    fun prepended(w: ReaderWindow, bookEn: String, ch: Chapter): ReaderWindow {
        val replacing = w.firstPartial && bookEn == w.firstBookEn && ch.number == w.firstChapter
        val chapters = if (replacing) listOf(ch) + w.chapters.drop(1) else listOf(ch) + w.chapters
        return w.copy(firstBookEn = bookEn, chapters = chapters, firstChapter = ch.number, firstPartial = false)
    }

    /** Dotted Torah ref spanning the window (single book only), for tikkun layout lookup. */
    fun torahRange(w: ReaderWindow): String? {
        if (w.spanBooks != null || w.bookEn !in torah || w.firstBookEn != w.bookEn || w.chapters.isEmpty()) return null
        val f = w.chapters.first(); val l = w.chapters.last()
        if (f.verses.isEmpty() || l.verses.isEmpty()) return null
        return "${w.bookEn}.${f.number}.${f.verses.first().num}-${l.number}.${l.verses.last().num}"
    }

    /** "I_Samuel.1.1-2.10" -> "I Samuel". */
    private fun bookOfRef(ref: String) = ref.substringBefore('.').replace('_', ' ')

    /**
     * The fixed window of [refs] fetched as [texts] (one per ref), in reading order with their real
     * chapter numbers; consecutive spans of one chapter ("II_Kings.23.1-9", "II_Kings.23.21-25") merge.
     */
    fun fromSpans(refs: List<String>, texts: List<SefariaText>): ReaderWindow {
        val chapters = ArrayList<Chapter>()
        val books = ArrayList<String>()
        refs.zip(texts).forEach { (ref, text) ->
            val book = bookOfRef(ref)
            text.chapters.forEach { ch ->
                if (chapters.isNotEmpty() && books.last() == book && chapters.last().number == ch.number) {
                    chapters[chapters.lastIndex] = Chapter(ch.number, chapters.last().verses + ch.verses)
                } else { chapters += ch; books += book }
            }
        }
        return ReaderWindow(
            bookEn = books.lastOrNull() ?: "", chapters = chapters,
            firstChapter = chapters.firstOrNull()?.number ?: 1, lastChapter = chapters.lastOrNull()?.number ?: 1,
            firstPartial = false, lastPartial = false, firstBookEn = books.firstOrNull() ?: "", spanBooks = books
        )
    }

    /** One span's book and (chapter, verse) bounds; a bare chapter runs over all its verses. */
    private data class Bounds(val book: String, val start: Pair<Int, Int>, val end: Pair<Int, Int>)

    private fun spanBounds(ref: String): Bounds? {
        val spec = ref.substringAfter('.', "").ifBlank { return null }
        val startSpec = spec.substringBefore('-')
        val endSpec = spec.substringAfter('-', startSpec)
        val sc = startSpec.substringBefore('.').toIntOrNull() ?: return null
        val sv = startSpec.substringAfter('.', "").toIntOrNull() ?: 1
        val (ec, ev) = when {
            endSpec.contains('.') -> endSpec.substringBefore('.').toIntOrNull() to endSpec.substringAfter('.').toIntOrNull()
            startSpec.contains('.') -> sc to endSpec.toIntOrNull()
            else -> endSpec.toIntOrNull() to Int.MAX_VALUE
        }
        return Bounds(bookOfRef(ref), sc to sv, (ec ?: return null) to (ev ?: return null))
    }

    private operator fun Pair<Int, Int>.compareTo(o: Pair<Int, Int>) = compareValuesBy(this, o, { it.first }, { it.second })

    /**
     * [ref] with a span added for each aliyah it does not hold (the weekly parsha's Shabbat Rosh Chodesh
     * or Chanukah maftir: "Numbers 28:9-28:15"), so the window has every aliyah; [ref] unchanged otherwise.
     */
    fun refCoveringAliyot(ref: String, aliyot: List<String>): String {
        val spans = ref.split(Tefillot.REF_SEPARATOR).mapNotNull { spanBounds(it) }
        val missing = aliyot.mapNotNull { a ->
            val r = AliyotPartitioner.parseRange(a) ?: return@mapNotNull null
            val book = a.substringBeforeLast(' ').replace('_', ' ')
            val start = r.startChapter to r.startVerse
            val end = r.endChapter to r.endVerse
            if (spans.any { it.book == book && it.start <= start && end <= it.end }) null
            else if (r.startChapter == r.endChapter) "$book.${r.startChapter}.${r.startVerse}-${r.endVerse}"
            else "$book.${r.startChapter}.${r.startVerse}-${r.endChapter}.${r.endVerse}"
        }
        return if (missing.isEmpty()) ref else (listOf(ref) + missing).joinToString(Tefillot.REF_SEPARATOR)
    }
}
