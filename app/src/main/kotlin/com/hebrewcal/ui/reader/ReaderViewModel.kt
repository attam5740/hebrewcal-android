package com.hebrewcal.ui.reader

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hebrewcal.data.ChitasSchedule
import com.hebrewcal.data.ChitasSections
import com.hebrewcal.data.DafSequence
import com.hebrewcal.data.ElulTehillim
import com.hebrewcal.data.LearningPick
import com.hebrewcal.data.NavBooks
import com.hebrewcal.data.TanyaSpan
import com.hebrewcal.data.Nusach
import com.hebrewcal.data.Commentaries
import com.hebrewcal.data.ParshaRef
import com.hebrewcal.data.Reading
import com.hebrewcal.data.ReaderWindow
import com.hebrewcal.data.ReaderWindows
import com.hebrewcal.data.SefariaRepository
import com.hebrewcal.data.SefariaText
import com.hebrewcal.data.SegmentPortion
import com.hebrewcal.data.SegmentPortions
import com.hebrewcal.data.SpecialReading
import com.hebrewcal.data.SpecialReadings
import com.hebrewcal.data.Tefillot
import com.hebrewcal.data.TikkunLayout
import com.hebrewcal.data.TikkunLayoutRepository
import com.hebrewcal.data.TorahNavigation
import com.hebrewcal.data.TorahNavigationRepository
import com.hebrewcal.data.UserPreferences
import com.hebrewcal.data.UserPreferencesRepository
import com.hebrewcal.data.ZmanimRepository
import com.hebrewcal.data.chitasAdvancedDate
import java.time.LocalDate
import java.util.Date
import java.util.TimeZone
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReaderViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SefariaRepository(app)
    private val tikkunRepo = TikkunLayoutRepository(app)
    private val navRepo = TorahNavigationRepository(app)

    /** Parsha lists per Torah book for the navigation dial (loaded on demand). */
    val parshiyot = MutableStateFlow<Map<String, List<TorahNavigation.Parsha>>>(emptyMap())
    fun ensureParshiyot(bookEn: String) {
        if (parshiyot.value.containsKey(bookEn)) return
        viewModelScope.launch {
            val list = navRepo.parshiyot(bookEn)
            parshiyot.value = parshiyot.value + (bookEn to list)
        }
    }

    private val prefsRepo = UserPreferencesRepository(app)

    data class UiState(
        val loading: Boolean = true,
        val error: String? = null,
        val title: String = "",
        val text: SefariaText? = null,
        val mode: String = "tehillim",
        val bookNameEn: String? = null,
        val aliyot: List<String> = emptyList(),
        val elulText: SefariaText? = null,
        val tikkunLines: List<TikkunLayout.Line>? = null,
        val extendingUp: Boolean = false,
        val extendingDown: Boolean = false,
        /** Sections added at the top by the last prepend; the UI consumes this to keep its scroll still. */
        val prependedSections: Int = 0,
        /** The segment has nothing for this week or day (not a failure); the reader shows a quiet line. */
        val unavailable: Boolean = false,
        /** Portion segment opened on today's portion: today's aliyah (0 = Rishon .. 6 = Shevi'i); else null. */
        val openAliyah: Int? = null,
        /** The ref the reader is showing (the navigator opens near it); empty for prayers. */
        val ref: String = "",
        /**
         * Which load this content came from: new for every fresh load, kept when a segment is
         * restored or grows. The UI keys each segment's saved scroll position by it, so a fresh
         * load never opens at the place an earlier content of that segment was left.
         */
        val contentId: Long = 0,
        /** A special day's reading: the weekly parsha it stands in for, offered as a link. */
        val weeklyAlternative: SegmentPortion.Text? = null,
        /** The day's Megillah, offered as a link. */
        val megillah: SpecialReading? = null,
        /** Partition by aliyot with only the first open (a special day's reading). */
        val foldAliyot: Boolean = false,
        /** A text opened from a special day's links: the day's reading, offered as the way back. */
        val specialReturn: SegmentPortion.Text? = null,
        /** Shabbat Rosh Chodesh or Chanukah: the day's maftir (its aliyot name the sections of [maftirText]). */
        val maftir: SpecialReading? = null,
        /** The maftir's text, shown after the parsha; null when there is none or it could not be fetched. */
        val maftirText: SefariaText? = null,
        /** A grey line under the title (a prayer shown from another nusach); blank for none. */
        val note: String = ""
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private val contentIds = ContentIds()
    /** The [UiState.contentId] of the load in progress or shown; [freshLoad] starts a new one. */
    private var contentId = 0L
    private fun freshLoad() { contentId = contentIds.next() }
    /** Shows a state of the current load (its loading, failure or result). */
    private fun show(s: UiState) { _state.value = s.copy(contentId = contentId) }

    val textSize = prefsRepo.preferences.map { it.readerTextSizeSp }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 18f)
    val opacity = prefsRepo.preferences.map { it.readerOpacity }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 50)

    private var window: ReaderWindow? = null
    private var loadedKey: String? = null
    private var diasporaPref = true
    private var elulRefPref = ""
    private var extendJob: Job? = null
    private var loadJob: Job? = null
    private var generation = 0
    private var started = false

    // --- Learning segments ---

    private val _segments = MutableStateFlow(SegmentState(emptyList(), null))
    /** The user's picks as toggle segments, and the one selected. */
    val segments: StateFlow<SegmentState> = _segments
    /**
     * The segment whose content is on screen. Unlike [SegmentState.active] it may be a segment the
     * user has not picked (the day sheet opened a Tehillim portion); null for prayers.
     */
    private var currentPick: LearningPick? = null
    /** What a segment showed when the reader left it, restored on return. */
    private data class Saved(val state: UiState, val window: ReaderWindow?, val loadedKey: String?)
    /** Saved segments, and the nightfall-advanced day they and the day caches belong to. */
    private val saved = SegmentStore<Saved>()
    /** The day the intent asked for (the day sheet's browsed day, a notification's); else today, recomputed. */
    private var pinnedDate: LocalDate? = null
    private var weeklyCache: ParshaRef? = null
    private var dailyCache: ParshaRef? = null
    private var tomorrowCache: ParshaRef? = null
    /** Resolving a segment's portion (calendar fetches) before its text loads. */
    private var resolveJob: Job? = null
    private var hebrewTitles = false
    private var latestPrefs: UserPreferences? = null
    /** Set when the Haftarah segment opens on a week with several haftarot: the UI offers the choice. */
    val haftarahChoices = MutableStateFlow<List<Reading>>(emptyList())

    /**
     * The commentary popup of a verse (or Daf passage) held down: its heading, the commentators, which
     * are open, and the words of those fetched so far (a missing key is still loading).
     */
    data class CommentaryState(
        val ref: String,
        val title: String,
        val loading: Boolean = true,
        val commentators: List<Commentaries.Commentator> = emptyList(),
        val open: Set<String> = emptySet(),
        val texts: Map<String, List<Commentaries.Entry>> = emptyMap(),
        val failed: Set<String> = emptySet(),
        val error: String? = null
    )
    val commentary = MutableStateFlow<CommentaryState?>(null)
    /** The popup's fetches: cancelled together when it closes or another verse is held. */
    private var commentaryScope: kotlinx.coroutines.CoroutineScope? = null

    /**
     * Opens the popup for verse [verse] of [chapter], held in reader section [section]. [book] names the
     * book of a section outside the window (the Elul Tehillim, a Shabbat maftir); null: the window's.
     * Where Sefaria has no commentaries (Tanya, prayers) nothing opens.
     */
    fun openCommentary(section: Int, chapter: Int, verse: Int, book: String?, hebrew: Boolean) {
        val book = book ?: bookOfChapter(section, chapter) ?: return
        val ref = Commentaries.verseRef(book, chapter, verse) ?: return
        commentaryScope?.cancel()
        val scope = kotlinx.coroutines.CoroutineScope(
            viewModelScope.coroutineContext + kotlinx.coroutines.SupervisorJob(viewModelScope.coroutineContext[Job])
        )
        commentaryScope = scope
        commentary.value = CommentaryState(ref, commentaryTitle(book, chapter, verse, hebrew))
        scope.launch {
            val result = repo.fetchCommentators(ref)
            val list = result.getOrDefault(emptyList())
            // Every commentator starts folded; a name's text is fetched when it is first tapped.
            updateCommentary(ref) {
                it.copy(loading = false, commentators = list, open = emptySet(), error = if (result.isFailure) OFFLINE else null)
            }
        }
    }

    /** Opens or folds commentator [titleEn]; its words are fetched the first time it opens. */
    fun toggleCommentator(titleEn: String) {
        val cur = commentary.value ?: return
        val opening = titleEn !in cur.open
        commentary.value = cur.copy(open = if (opening) cur.open + titleEn else cur.open - titleEn)
        val c = cur.commentators.firstOrNull { it.titleEn == titleEn } ?: return
        if (opening && (titleEn !in cur.texts || titleEn in cur.failed)) {
            commentary.value = commentary.value?.copy(failed = cur.failed - titleEn)
            commentaryScope?.launch { loadComments(cur.ref, c) }
        }
    }

    private suspend fun loadComments(ref: String, c: Commentaries.Commentator) {
        val results = kotlinx.coroutines.coroutineScope { c.refs.map { r -> async { repo.fetchComment(r) } }.map { it.await() } }
        val entries = results.mapNotNull { it.getOrNull() }.filter { it.he.isNotBlank() || it.en.isNotBlank() }
        updateCommentary(ref) {
            if (entries.isEmpty() && results.any { r -> r.isFailure }) it.copy(failed = it.failed + c.titleEn)
            else it.copy(texts = it.texts + (c.titleEn to entries))
        }
    }

    /** Applies [f] to the popup only if it still shows [ref] (a newer hold may have replaced it). */
    private fun updateCommentary(ref: String, f: (CommentaryState) -> CommentaryState) {
        val cur = commentary.value ?: return
        if (cur.ref == ref) commentary.value = f(cur)
    }

    /**
     * The book of [chapter] as shown in reader section [section]: the window can span books (Obadiah 1
     * then Jonah 1), so a chapter number seen twice is told apart by its section.
     */
    private fun bookOfChapter(section: Int, chapter: Int): String? {
        val w = window ?: return _state.value.bookNameEn
        val books = ReaderWindows.booksOf(w)
        val hits = w.chapters.indices.filter { w.chapters[it].number == chapter }
        val k = if (hits.size > 1 && section in hits) section else hits.firstOrNull() ?: return null
        return books.getOrNull(k)
    }

    private fun commentaryTitle(book: String, chapter: Int, verse: Int, hebrew: Boolean): String {
        val g = com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter()
        fun n(v: Int) = if (hebrew) g.formatHebrewNumber(v) else v.toString()
        if (book == DafSequence.BOOK) return DafSequence.header(chapter, hebrew) + " · " + n(verse)
        val b = book.replace('_', ' ')
        val name = if (!hebrew) b else when (b) {
            "Psalms" -> "תהילים"
            "Esther" -> "אסתר"
            "Lamentations" -> "איכה"
            "Song of Songs" -> "שיר השירים"
            "Ruth" -> "רות"
            "Ecclesiastes" -> "קהלת"
            else -> TorahNavigation.BOOKS.firstOrNull { it.en == b }?.he
                ?: NavBooks.PROPHETS.flatMap { it.books }.firstOrNull { it.ref == b }?.he ?: b
        }
        return "$name ${n(chapter)}:${n(verse)}"
    }

    fun closeCommentary() { commentaryScope?.cancel(); commentaryScope = null; commentary.value = null }

    init {
        viewModelScope.launch {
            prefsRepo.preferences.collect { p ->
                latestPrefs = p
                // A plain intent's day, now that the location (for nightfall) is known; so the first
                // switch to another segment keeps the intent's content rather than seeing a new day.
                if (started) saved.dayIfUnknown(pinnedDate ?: advancedToday())
                onPicks(p.orderedPicks())
            }
        }
    }

    /** The picks changed (or first arrived): update the toggle; leave a segment the user unpicked. */
    private fun onPicks(picks: List<LearningPick>) {
        val before = _segments.value
        if (before.picks == picks) return
        var next = before.withPicks(picks)
        val cur = currentPick
        if (next.active == null && cur != null && cur in picks) next = next.select(cur)
        _segments.value = next
        val a = next.active
        if (before.active != null && a != null && a != before.active) openSegment(a)
    }

    /**
     * The activity's opening load, once per ViewModel: after a rotation the reader keeps
     * whatever it has navigated or scrolled to instead of reloading the intent's ref.
     * Mode `learning` (and the legacy `chitas`) opens the learning reader on [segment] or the
     * first enabled pick; any other mode opens its ref as the content of the matching segment.
     */
    fun start(mode: String, ref: String, title: String, diaspora: Boolean, elulRef: String = "",
              presetAliyot: List<String> = emptyList(), advancedDate: String = "",
              segment: String? = null, hebrew: Boolean = false, note: String = "") {
        if (started) return
        started = true
        diasporaPref = diaspora
        hebrewTitles = hebrew
        pinnedDate = advancedDate.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (mode == "learning" || mode == "chitas") {
            freshLoad(); show(UiState(loading = true, title = title))
            viewModelScope.launch {
                val prefs = runCatching { prefsRepo.preferences.first() }.getOrNull()
                latestPrefs = prefs ?: latestPrefs
                val picks = prefs?.orderedPicks() ?: _segments.value.picks
                if (_segments.value.picks != picks) _segments.value = _segments.value.withPicks(picks)
                openSegment(SegmentState.openingPick(mode, segment, picks))
            }
            return
        }
        currentPick = SegmentState.pickForMode(mode)
        _segments.value = _segments.value.showing(currentPick)
        // So the first switch to another segment keeps this content for its segment. Without a
        // pinned day this waits for the preferences (see init): before them nightfall is unknown.
        if (pinnedDate != null || latestPrefs != null) saved.dayIfUnknown(pinnedDate ?: advancedToday())
        load(mode, ref, title, diaspora, elulRef, presetAliyot, note = note)
    }

    /**
     * Shows segment [pick]: what it showed when last left (same day), else today's portion.
     * The segment being left is kept as it is, unless it was still loading or had failed.
     * Choosing the segment already shown restores its today portion afresh (also retrying a failure).
     */
    fun openSegment(pick: LearningPick) {
        val date = pinnedDate ?: advancedToday()
        // A new day (nightfall passed): every segment starts again on the new day's portion.
        val newDay = saved.onDay(date)
        if (newDay) { weeklyCache = null; dailyCache = null; tomorrowCache = null }
        val cur = currentPick
        val s = _state.value
        // Still loading it: nothing to restore yet. Otherwise choosing the shown segment starts it over.
        if (cur == pick && s.loading) return
        // The segment being left is kept, unless it belongs to the day just ended.
        if (!newDay && cur != null && cur != pick) saveLeaving(cur, s)
        if (cur == pick) saved.drop(pick)
        currentPick = pick
        _segments.value = _segments.value.showing(pick)
        resolveJob?.cancel(); loadJob?.cancel(); extendJob?.cancel()
        generation++
        haftarahChoices.value = emptyList()
        saved.restore(pick)?.let { back ->
            window = back.window; loadedKey = back.loadedKey
            // The same content, so the UI finds its saved scroll position under the same key.
            contentId = back.state.contentId
            _state.value = back.state.copy(extendingUp = false, extendingDown = false, prependedSections = 0)
            return
        }
        window = null; loadedKey = null
        val label = if (hebrewTitles) pick.labelHe else pick.labelEn
        val mode = SegmentState.modeFor(pick)
        freshLoad(); show(UiState(loading = true, title = label, mode = mode))
        resolveJob = viewModelScope.launch {
            val needsWeekly = pick == LearningPick.PORTION || pick == LearningPick.HAFTARAH
            val needsDaily = pick == LearningPick.TANYA || pick == LearningPick.DAF
            val weekly = if (!needsWeekly) null else (weeklyCache
                ?: repo.parshaFor(ChitasSchedule.parshaDateFor(date), diasporaPref).getOrNull()?.also { weeklyCache = it })
            val daily = if (!needsDaily) null else (dailyCache
                ?: repo.dayFor(date, diasporaPref).getOrNull()?.also { dailyCache = it })
            if ((needsWeekly && weekly == null) || (needsDaily && daily == null)) {
                show(UiState(loading = false, error = OFFLINE, title = label, mode = mode))
                return@launch
            }
            // Tomorrow's start ends today's Tanya lesson; without it the lesson is just its start.
            val tomorrow = if (pick != LearningPick.TANYA || daily?.tanyaRef.isNullOrBlank()) null else (tomorrowCache
                ?: repo.dayFor(date.plusDays(1), diasporaPref).getOrNull()?.also { tomorrowCache = it })
            val jd = com.kosherjava.zmanim.hebrewcalendar.JewishDate(date)
            val elul = if (pick == LearningPick.TEHILIM && latestPrefs?.showElulTehillim != false)
                ElulTehillim.portionFor(jd.jewishMonth, jd.jewishDayOfMonth)?.sefariaRef.orEmpty() else ""
            val portion = SegmentPortions.portion(
                pick, date, jd.jewishDayOfMonth, jd.daysInJewishMonth, weekly, daily, tomorrow, elul, hebrewTitles,
                israel = !diasporaPref, nusach = latestPrefs?.nusach ?: Nusach.ASHKENAZ
            )
            when (portion) {
                SegmentPortion.Unavailable -> {
                    show(UiState(loading = false, title = label, mode = mode, unavailable = true))
                }
                is SegmentPortion.Daf -> loadDaf(portion.indices, portion.title)
                is SegmentPortion.Text -> {
                    // A special day's reading (or a parsha carrying the day's maftir or Megillah) brings them along.
                    val special = portion.takeIf { it.weeklyAlternative != null || it.megillah != null || it.foldAliyot || it.maftir != null }
                    load(portion.mode, portion.ref, portion.title, diasporaPref, portion.elulRef, portion.aliyot,
                        trimLast = portion.trimLast,
                        fallbackRef = if (pick == LearningPick.TANYA) daily?.tanyaRef.orEmpty() else portion.weeklyAlternative?.ref.orEmpty(),
                        openAliyah = portion.openAliyah, special = special)
                    // A festival week with several haftarot: the first opens, and the reader offers the others;
                    // not when the table gave today's own haftarah (the feed's alternatives are the coming Shabbat's).
                    val ownHaftarah = SpecialReadings.forDate(date, !diasporaPref, latestPrefs?.nusach ?: Nusach.ASHKENAZ)?.haftarah != null
                    if (pick == LearningPick.HAFTARAH && !ownHaftarah) weekly?.haftarot?.takeIf { it.size > 1 }?.let { haftarahChoices.value = it }
                }
            }
        }
    }

    /** Keeps what segment [cur] shows ([s]) for its return, unless it was still loading or had failed. */
    private fun saveLeaving(cur: LearningPick, s: UiState) {
        if (!s.loading && s.error == null) saved.save(cur, Saved(s, window, loadedKey))
    }

    /** Turns a pick on or off; the toggle follows through [segments]. Same preference and follow-through as Settings. */
    fun togglePick(pick: LearningPick) = viewModelScope.launch { prefsRepo.toggleLearningPickAndRefresh(pick) }

    /** Today's nightfall-advanced date at the user's location (civil date without one). */
    private fun advancedToday(): LocalDate {
        val now = Date()
        val tz = TimeZone.getDefault()
        val p = latestPrefs
        val tzet = p?.let { runCatching { ZmanimRepository().getTzetHakochavim(it.zmanimManualLat, it.zmanimManualLng, tz, now) }.getOrNull() }
        return LocalDate.parse(chitasAdvancedDate(now, tz, tzet))
    }

    /**
     * Loads [ref] in [mode]. For a day's Tanya lesson, [trimLast] drops its final segment (tomorrow's
     * start), and when the lesson's range cannot be had, [fallbackRef] (the lesson's start) is shown
     * untrimmed instead. [openAliyah] is passed through to the state for the Portion segment.
     * A [special] day's reading puts its links and folding in the state; when it cannot be had,
     * [fallbackRef] (its weekly alternative's ref) is shown instead, with the way back to it.
     * [specialReturn]: the special reading a linked text was opened from.
     */
    fun load(mode: String, ref: String, title: String, diaspora: Boolean, elulRef: String = "",
             presetAliyot: List<String> = emptyList(), trimLast: Boolean = false, fallbackRef: String = "",
             openAliyah: Int? = null, special: SegmentPortion.Text? = null, specialReturn: SegmentPortion.Text? = null,
             note: String = "") {
        if (mode == "daf") {
            // The ref is "first-last" DafSequence indices (see loadDaf).
            val first = ref.substringBefore('-').toIntOrNull()
            val last = ref.substringAfter('-', ref).toIntOrNull()
            if (first != null && last != null && first in 1..last && last <= DafSequence.size) {
                diasporaPref = diaspora
                loadDaf(first..last, title)
                return
            }
        }
        val key = "$mode|$ref|$diaspora|$elulRef|$trimLast"
        if (loadedKey == key) return
        loadedKey = key
        diasporaPref = diaspora
        if (mode == "tehillim") elulRefPref = elulRef
        extendJob?.cancel()
        generation++
        window = null
        freshLoad(); show(UiState(loading = true, title = title, mode = mode, note = note))
        // A newer load supersedes one still in flight, so a slow earlier fetch cannot land last.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            var resolvedRef: String
            var resolvedTitle = title
            var aliyot: List<String> = presetAliyot
            if (mode == "parsha" && ref.isBlank()) {
                val p = repo.currentParsha(diaspora).getOrNull()
                if (p == null) {
                    show(UiState(loading = false, error = OFFLINE, title = title, mode = mode))
                    return@launch
                }
                resolvedRef = p.sefariaRef; aliyot = p.aliyot
                if (resolvedTitle.isBlank()) resolvedTitle = p.heRef
            } else resolvedRef = ref
            var bookNameEn = if (mode == "parsha" || mode == "haftarah") resolvedRef.substringBefore('.', "").ifBlank { null } else null
            // Several spans of a reading ("Numbers.28.1-15||Numbers.7.42-47") keep their chapter numbers.
            var spanWindow: ReaderWindow? = null
            var result = if ((mode == "parsha" || mode == "haftarah") && Tefillot.REF_SEPARATOR in resolvedRef)
                fetchSpans(resolvedRef).map { (w, heRef) -> spanWindow = w; SefariaText(heRef, w.chapters) }
            else fetchCombined(resolvedRef, cacheFirst = mode == "tefillah")
            var trim = trimLast
            var shownSpecial = special
            var shownReturn = specialReturn
            var shownOpenAliyah = openAliyah
            val weekly = special?.weeklyAlternative?.takeIf { it.ref == fallbackRef }
            if (mode == "parsha" && weekly != null && result.isFailure) {
                // The day's reading cannot be had (offline): the weekly parsha, with the way back to it.
                val alt = repo.fetchText(weekly.ref)
                if (alt.isSuccess) {
                    result = alt; resolvedRef = weekly.ref; resolvedTitle = weekly.title; aliyot = weekly.aliyot
                    shownOpenAliyah = weekly.openAliyah; shownSpecial = null; shownReturn = special; spanWindow = null
                    bookNameEn = resolvedRef.substringBefore('.', "").ifBlank { null }
                    // So the way back reloads the day's reading rather than finding it already loaded.
                    loadedKey = null
                }
            }
            if (mode == "tanya" && fallbackRef.isNotBlank() && fallbackRef != resolvedRef && result.getOrNull()?.chapters?.none { it.verses.isNotEmpty() } != false) {
                // The range could not be had (offline with only the start segment cached, a failed
                // request): fall back to the lesson's start segment, untrimmed.
                val start = repo.fetchText(fallbackRef)
                if (start.isSuccess) { result = start; resolvedRef = fallbackRef; trim = false }
            }
            result.fold(
                onSuccess = { fetched ->
                    val text = ChitasSections.lessonAfterTrim(fetched, trim)
                    // A Tanya lesson outside the numbered chapters (a foreword's paragraphs) has no
                    // chapter to continue into, so it does not grow.
                    val spans = spanWindow
                    val w = spans ?: if (mode == "tanya" && !isTanyaChapterRef(resolvedRef)) null else ReaderWindows.fromRef(resolvedRef, text)
                    window = w
                    if (spans != null) bookNameEn = spans.spanBooks?.distinct()?.singleOrNull()
                    // The cycle's first days (title page, approbation, foreword) are not chapters: name the node.
                    if (mode == "tanya" && w == null) bookNameEn = TanyaSpan.nodeTitle(resolvedRef)
                    val elulText = if (mode == "tehillim" && elulRef.isNotBlank()) repo.fetchText(elulRef).getOrNull() else null
                    val tikkunLines = if (mode == "parsha" && spans == null) TikkunLayout.parseTorahRef(resolvedRef)?.let { tikkunRepo.linesFor(it) } else null
                    // The Shabbat maftir, shown below the parsha like the Elul Tehillim; without it, no maftir block.
                    val maftir = shownSpecial?.maftir
                    val maftirText = if (mode == "parsha" && maftir != null)
                        fetchSpans(maftir.ref).getOrNull()?.let { (mw, heRef) -> SefariaText(heRef, mw.chapters) } else null
                    val finalTitle = resolvedTitle.ifBlank { text.heRef }
                    show(UiState(false, null, finalTitle, text, mode, bookNameEn, aliyot, elulText, tikkunLines,
                        openAliyah = shownOpenAliyah, ref = resolvedRef,
                        weeklyAlternative = shownSpecial?.weeklyAlternative, megillah = shownSpecial?.megillah,
                        foldAliyot = shownSpecial?.foldAliyot == true, specialReturn = shownReturn,
                        maftir = maftir, maftirText = maftirText, note = note))
                },
                onFailure = {
                    show(UiState(false, OFFLINE, resolvedTitle, null, mode, bookNameEn, aliyot, note = note))
                }
            )
        }
    }

    /** "Tanya, Part I; Likkutei Amarim 12:3-13:5" is; "…, Foreword 1-9" (paragraphs, not chapters) is not. */
    private fun isTanyaChapterRef(ref: String): Boolean =
        NavBooks.TANYA.any { ref.startsWith(it.ref) && ref.removePrefix(it.ref).trim().firstOrNull()?.isDigit() == true }

    /**
     * Daf mode: opens the [DafSequence] sections [indices] (today's amud, or a daf and its Mishnah
     * stand-in) as one growing window. Each section becomes one chapter numbered with its index so
     * [extend] can keep scrolling the cycle. Stops at the first section that cannot be fetched.
     */
    fun loadDaf(indices: IntRange, title: String) {
        val key = "daf|${indices.first}-${indices.last}"
        if (loadedKey == key) return
        loadedKey = key
        extendJob?.cancel()
        generation++
        window = null
        freshLoad(); show(UiState(loading = true, title = title, mode = "daf"))
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val chapters = ArrayList<com.hebrewcal.data.Chapter>()
            for (i in indices) {
                val ch = repo.fetchText(DafSequence.ref(i)).getOrNull()?.let { SegmentPortions.asSection(it, i) } ?: break
                chapters += ch
            }
            if (chapters.isEmpty()) {
                show(UiState(loading = false, error = OFFLINE, title = title, mode = "daf"))
                return@launch
            }
            window = ReaderWindow(DafSequence.BOOK, chapters, chapters.first().number, chapters.last().number, false, false)
            show(UiState(false, null, title, SefariaText(title, chapters), "daf", ref = DafSequence.ref(chapters.first().number)))
        }
    }

    /**
     * A reading of several spans joined with [Tefillot.REF_SEPARATOR], fetched in order into one fixed
     * window that keeps each chapter's real number (the aliyot are matched by it), and the first heRef.
     */
    private suspend fun fetchSpans(ref: String): Result<Pair<ReaderWindow, String>> {
        val refs = ref.split(Tefillot.REF_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
        val texts = kotlinx.coroutines.coroutineScope { refs.map { r -> async { repo.fetchText(r) } }.map { it.await() } }
        texts.firstOrNull { it.isFailure }?.let { return Result.failure(it.exceptionOrNull()!!) }
        val ok = texts.map { it.getOrThrow() }
        return Result.success(ReaderWindows.fromSpans(refs, ok) to ok.first().heRef)
    }

    /**
     * A ref may be several Sefaria refs joined with [Tefillot.REF_SEPARATOR] (a prayer
     * service and its conclusion); they are fetched in order and shown as one text,
     * sections renumbered so every verse key stays unique.
     */
    private suspend fun fetchCombined(ref: String, cacheFirst: Boolean): Result<SefariaText> {
        val refs = repo.expandRefs(ref).getOrElse { return Result.failure(it) }
        if (refs.size == 1 && !cacheFirst) return repo.fetchText(refs[0])
        // A service can be ~100 sections; fetch a few at a time and keep the order. Prayers are
        // read cache first, so once downloaded they open offline.
        val gate = kotlinx.coroutines.sync.Semaphore(8)
        val texts = kotlinx.coroutines.coroutineScope {
            refs.map { r ->
                async { gate.withPermit { if (cacheFirst) repo.fetchTextCacheFirst(r) else repo.fetchText(r) } }
            }.map { it.await().getOrElse { e -> return@coroutineScope Result.failure<List<SefariaText>>(e) } }
                .let { Result.success(it) }
        }.getOrElse { return Result.failure(it) }
        // One chapter per part of the service (consecutive siddur sections merged into its main
        // parts), so the reader can fold and title each one.
        val units = com.hebrewcal.data.PrayerSections.units(refs, texts.map { t -> t.chapters.flatMap { it.verses } })
        val chapters = units.mapIndexed { i, u ->
            com.hebrewcal.data.Chapter(i + 1, u.verses.mapIndexed { k, v -> com.hebrewcal.data.Verse(k + 1, v.he, v.en) })
        }
        val titles = units.map { u ->
            u.title ?: com.hebrewcal.data.SefariaRefs.sectionTitle(refs[u.firstRef], texts[u.firstRef].heRef)
        }
        return Result.success(SefariaText(texts.first().heRef, chapters, titles))
    }

    /**
     * Jump to any chapter or parsha from the navigator: it replaces the content of the segment
     * whose mode it is (the active one, as the navigator follows the active segment). When that
     * is another segment than the one on screen, the one being left is kept as when switching.
     */
    fun navigateTo(mode: String, ref: String, title: String, aliyot: List<String> = emptyList(),
                   openAliyah: Int? = null, special: SegmentPortion.Text? = null,
                   specialReturn: SegmentPortion.Text? = null, fallbackRef: String = "") {
        resolveJob?.cancel()
        haftarahChoices.value = emptyList()
        val target = SegmentState.pickForMode(mode)
        val cur = currentPick
        if (cur != null && cur != target) saveLeaving(cur, _state.value)
        currentPick = target
        _segments.value = _segments.value.showing(currentPick)
        load(mode, ref, title, diaspora = diasporaPref, elulRef = if (mode == "tehillim") elulRefPref else "", presetAliyot = aliyot,
            fallbackRef = fallbackRef, openAliyah = openAliyah, special = special, specialReturn = specialReturn)
    }

    /** Follows a link row of a special day's reading, or back to it. */
    fun openLink(link: ReaderLink) = when (link) {
        ReaderLink.WEEKLY -> openWeeklyParsha()
        ReaderLink.MEGILLAH -> openMegillah()
        ReaderLink.RETURN -> returnToSpecialReading()
    }

    /** The special day's reading on screen, as the portion a linked text returns to. */
    private fun shownSpecial(): SegmentPortion.Text {
        val s = _state.value
        return SegmentPortion.Text("parsha", s.ref, s.title, s.aliyot, s.openAliyah,
            weeklyAlternative = s.weeklyAlternative, megillah = s.megillah, foldAliyot = s.foldAliyot, maftir = s.maftir)
    }

    /** The weekly parsha a special day's reading stands in for. */
    fun openWeeklyParsha() {
        val w = _state.value.weeklyAlternative ?: return
        navigateTo("parsha", w.ref, w.title, w.aliyot, openAliyah = w.openAliyah, specialReturn = shownSpecial())
    }

    /** The day's Megillah, the whole book in one window. */
    fun openMegillah() {
        val m = _state.value.megillah ?: return
        navigateTo("parsha", SpecialReadings.megillahRef(m.ref), if (hebrewTitles) m.labelHe else m.labelEn,
            specialReturn = shownSpecial())
    }

    /** Back from a linked text (or the offline weekly stand-in) to the special day's reading. */
    private fun returnToSpecialReading() {
        val r = _state.value.specialReturn ?: return
        navigateTo(r.mode, r.ref, r.title, r.aliyot, openAliyah = r.openAliyah,
            special = r, fallbackRef = r.weeklyAlternative?.ref.orEmpty())
    }

    fun openHaftarah(r: Reading, hebrew: Boolean) =
        navigateTo("haftarah", r.dottedRef, (if (hebrew) "הפטרה · " else "Haftarah · ") + (if (hebrew) r.nameHe else r.nameEn))

    fun extendDown() = extend(down = true)
    fun extendUp() = extend(down = false)

    private fun extend(down: Boolean) {
        val s = _state.value
        val start = window ?: return
        // A prayer is one complete text, not a chapter in a book to keep reading through.
        if (s.mode == "tefillah") return
        if (s.loading || s.error != null || extendJob?.isActive == true) return
        if ((if (down) ReaderWindows.nextFetch(start) else ReaderWindows.prevFetch(start)) == null) return
        val gen = generation
        _state.value = s.copy(extendingDown = down, extendingUp = !down, prependedSections = 0)
        extendJob = viewModelScope.launch {
            var w = start
            var fetchFailed = false
            // ReaderWindows marks any verse-bounded edge partial, because a chapter's true
            // length is unknown offline. When the ref happened to stop on the chapter's last
            // verse (Genesis.6.9-11.32 — chapter 11 really does end at 32), the refetch
            // replaces that chapter with identical content: nothing grows and the gesture
            // would leave a spinner and no new text. The replace still clears the partial
            // flag, so we immediately continue to the genuinely next chapter in the same
            // job — at most one extra round, so one gesture always yields new text.
            var rounds = 0
            while (rounds < 2) {
                rounds++
                val (book, chNum) = (if (down) ReaderWindows.nextFetch(w) else ReaderWindows.prevFetch(w)) ?: break
                val fetchedText = repo.fetchText(ReaderWindows.refFor(book, chNum)).getOrNull()
                // A Daf section is one amud / chapter / halakha however the response nests it.
                val fetched = if (book == DafSequence.BOOK) fetchedText?.let { SegmentPortions.asSection(it, chNum) }
                    else fetchedText?.chapters?.firstOrNull()
                if (gen != generation) return@launch
                if (fetched == null || fetched.verses.isEmpty()) { fetchFailed = true; break }
                val prevChapters = w.chapters.size
                val prevEdgeVerses = (if (down) w.chapters.lastOrNull() else w.chapters.firstOrNull())?.verses?.size ?: 0
                val grown = if (down) ReaderWindows.appended(w, book, fetched) else ReaderWindows.prepended(w, book, fetched)
                if (gen != generation) return@launch
                window = grown
                val newEdgeVerses = (if (down) grown.chapters.lastOrNull() else grown.chapters.firstOrNull())?.verses?.size ?: 0
                val grewNothing = grown.chapters.size == prevChapters && newEdgeVerses <= prevEdgeVerses
                w = grown
                if (grewNothing) continue
                // The window really changed; let an explicit reload of the same key (e.g. the
                // navigator picking the place being read) rebuild it instead of short-circuiting.
                loadedKey = null
                break
            }
            if (gen != generation) return@launch
            val cur = _state.value
            if (fetchFailed && w === start) {
                _state.value = cur.copy(extendingDown = false, extendingUp = false); return@launch
            }
            val text = SefariaText(cur.text?.heRef ?: "", w.chapters)
            val tikkun = if (cur.mode == "parsha") ReaderWindows.torahRange(w)?.let { TikkunLayout.parseTorahRef(it) }?.let { tikkunRepo.linesFor(it) } else cur.tikkunLines
            val added = w.chapters.size - start.chapters.size
            _state.value = cur.copy(
                text = text, tikkunLines = tikkun, // Once the window spans two books, one book name over every chapter header would be wrong for some.
                bookNameEn = if (w.firstBookEn == w.bookEn) w.bookEn else null,
                extendingDown = false, extendingUp = false, prependedSections = if (down) 0 else added
            )
        }
    }

    fun consumedPrepend() { _state.value = _state.value.copy(prependedSections = 0) }

    fun setTextSize(sp: Float) = viewModelScope.launch { prefsRepo.updateReaderTextSize(sp) }

    companion object {
        const val OFFLINE = "offline"
    }
}
