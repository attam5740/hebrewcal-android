package com.hebrewcal.ui.reader

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.MenuBook
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.contentDescription
import com.hebrewcal.R
import com.hebrewcal.data.DafSequence
import com.hebrewcal.data.NavBooks
import com.hebrewcal.data.TanyaSpan
import com.hebrewcal.data.SegmentPortions
import com.hebrewcal.data.LearningPick
import com.hebrewcal.data.AliyotPartitioner
import com.hebrewcal.data.MaftirSections
import com.hebrewcal.data.Instructions
import com.hebrewcal.data.CalendarLanguage
import com.hebrewcal.data.HebrewVocalization
import com.hebrewcal.data.Reading
import com.hebrewcal.data.SefariaText
import com.hebrewcal.data.TikkunLayout
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/** Text rendering modes: English, Hebrew, or Tikkun (unvocalized STaM sofer script). */
private const val MODE_EN = "EN"
private const val MODE_HE = "HE"
private const val MODE_TIKKUN = "TIKKUN"

class TextReaderActivity : ComponentActivity() {
    private val vm: ReaderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra(EXTRA_MODE) ?: "tehillim"
        val ref = intent.getStringExtra(EXTRA_REF) ?: ""
        val title = intent.getStringExtra(EXTRA_TITLE) ?: ""
        val diaspora = intent.getBooleanExtra(EXTRA_DIASPORA, true)
        val textMode0 = if (intent.getStringExtra(EXTRA_LANG) == CalendarLanguage.HEBREW.name) MODE_HE else MODE_EN
        val nikkud0 = intent.getBooleanExtra(EXTRA_NIKKUD, true)
        val teamim0 = intent.getBooleanExtra(EXTRA_TEAMIM, false)
        val elulRef = intent.getStringExtra(EXTRA_ELUL_REF) ?: ""
        val aliyot = intent.getStringArrayListExtra(EXTRA_ALIYOT)?.toList() ?: emptyList()
        val advancedDate = intent.getStringExtra(EXTRA_ADVANCED_DATE) ?: ""
        vm.start(mode, ref, title, diaspora, elulRef, presetAliyot = aliyot, advancedDate = advancedDate,
            segment = intent.getStringExtra(EXTRA_SEGMENT), hebrew = textMode0 == MODE_HE,
            note = intent.getStringExtra(EXTRA_NOTE).orEmpty())

        setContent {
            val state by vm.state.collectAsState()
            val persistedSize by vm.textSize.collectAsState()
            val opacity by vm.opacity.collectAsState()
            var textMode by rememberSaveable { mutableStateOf(textMode0) }
            var nikkud by rememberSaveable { mutableStateOf(nikkud0) }
            var teamim by rememberSaveable { mutableStateOf(teamim0) }
            // null until the user taps the toggle; until then the Portion segment follows its open aliyah.
            var byAliyotChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
            var showNav by rememberSaveable { mutableStateOf(false) }
            var barExpanded by rememberSaveable { mutableStateOf(false) }
            val contentInteractionSource = remember { MutableInteractionSource() }
            val segments by vm.segments.collectAsState()
            val haftarahChoices by vm.haftarahChoices.collectAsState()
            val commentary by vm.commentary.collectAsState()
            val byAliyot = partitionByAliyot(byAliyotChoice, state.openAliyah, state.foldAliyot)
            // What this segment offers: a toggle it lacks is hidden, and its setting does not apply.
            val opts = DisplayOptions.forMode(state.mode)
            val shownTextMode = if (textMode == MODE_TIKKUN && !opts.tikkun) MODE_HE else textMode
            val shownNikkud = nikkud && opts.nikkud
            val shownTeamim = teamim && opts.teamim
            val hebrewUi = textMode != MODE_EN
            // Each segment keeps its own scroll position while the reader switches between them.
            val segmentScrolls = rememberSaveableStateHolder()

            // A haftarah is chanted, so it wants te'amim; the scroll layout has no haftarot.
            // Force only on the false→true transition (never on activity recreation, where
            // state.mode is already "haftarah" and inHaftarah is already true), and restore
            // the reader's own settings when leaving haftarah mode.
            var inHaftarah by rememberSaveable { mutableStateOf(false) }
            var savedNikkud by rememberSaveable { mutableStateOf(nikkud0) }
            var savedTeamim by rememberSaveable { mutableStateOf(teamim0) }
            var savedTextMode by rememberSaveable { mutableStateOf(textMode0) }
            LaunchedEffect(state.mode) {
                val enteringHaftarah = state.mode == "haftarah"
                if (enteringHaftarah && !inHaftarah) {
                    savedNikkud = nikkud; savedTeamim = teamim; savedTextMode = textMode
                    nikkud = true; teamim = true
                    if (textMode == MODE_TIKKUN) textMode = MODE_HE
                    inHaftarah = true
                } else if (!enteringHaftarah && inHaftarah) {
                    nikkud = savedNikkud; teamim = savedTeamim; textMode = savedTextMode
                    inHaftarah = false
                }
            }

            // Live text size driven by pinch-to-zoom; persisted (debounced) to DataStore.
            var textSize by remember { mutableStateOf(persistedSize) }
            LaunchedEffect(persistedSize) {
                if (textSize == 18f && persistedSize != 18f) textSize = persistedSize
            }
            LaunchedEffect(Unit) {
                snapshotFlow { textSize }.drop(1).collectLatest {
                    delay(500)
                    vm.setTextSize(it)
                }
            }

            Box(
                Modifier.fillMaxSize()
                    .background(Color(0xFF2E2E2E).copy(alpha = opacity / 100f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { finish() }, // tap scrim to dismiss
                contentAlignment = Alignment.Center
            ) {
                // Content is 92% height so ~4% scrim strips remain tappable top/bottom to dismiss.
                Column(
                    Modifier.fillMaxWidth().fillMaxHeight(0.92f).align(Alignment.Center).clickable(
                        interactionSource = contentInteractionSource,
                        indication = null
                    ) {}
                ) {
                    ReaderBar(
                        title = state.title,
                        expanded = barExpanded,
                        onToggleExpanded = { barExpanded = !barExpanded },
                        textMode = shownTextMode,
                        nikkud = shownNikkud, teamim = shownTeamim,
                        options = opts,
                        showAliyotToggle = opts.aliyot && state.aliyot.isNotEmpty(),
                        byAliyot = byAliyot,
                        picks = segments.picks, hebrew = hebrewUi,
                        onTogglePick = { vm.togglePick(it) },
                        onNav = { showNav = true },
                        onTextMode = { m ->
                            textMode = m
                        },
                        onNikkud = { nikkud = !nikkud; if (!nikkud) teamim = false },
                        onTeamim = { teamim = !teamim; if (teamim) nikkud = true },
                        onAliyot = { byAliyotChoice = !byAliyot },
                        onClose = { finish() }
                    )
                    // A prayer shown from another nusach says so, quietly, under the title.
                    if (state.note.isNotBlank()) Text(
                        state.note, color = INSTRUCTION, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    // One segment per pick; prayers are not learning, so they have none.
                    if (state.mode != "tefillah" && segments.picks.isNotEmpty()) Box(Modifier.fillMaxWidth().background(Color(0x73181818))) {
                        LearningToggle(
                            picks = segments.picks, selected = segments.active, hebrew = hebrewUi,
                            onSelect = { vm.openSegment(it) }
                        )
                    }
                    // Keyed by segment and content: a fresh load (new day, navigator) opens at its top.
                    segmentScrolls.SaveableStateProvider(SegmentState.scrollKey(state.mode, state.contentId)) {
                        when {
                            state.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Color.White) }
                            state.unavailable -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                                Text(unavailableLine(state.mode, hebrewUi), color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp)
                            }
                            state.error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                                Text(if (textMode != MODE_EN) "אין חיבור לאינטרנט" else "No internet connection", color = Color.White)
                            }
                            state.text != null -> ReaderBody(
                                text = state.text!!, textMode = shownTextMode, nikkud = shownNikkud, teamim = shownTeamim,
                                sizeSp = textSize, mode = state.mode, bookNameEn = state.bookNameEn,
                                aliyot = if (byAliyot) state.aliyot else emptyList(),
                                openAliyah = state.openAliyah, foldAliyot = state.foldAliyot, contentId = state.contentId,
                                // The link names are in the intent's language (as the titles are), so their prefix is too.
                                links = ReaderLinks.rows(state, textMode0 == MODE_HE), onLink = { vm.openLink(it) },
                                maftir = state.maftir, maftirText = state.maftirText,
                                elulText = state.elulText,
                                tikkunLines = state.tikkunLines,
                                extendingUp = state.extendingUp,
                                extendingDown = state.extendingDown,
                                prependedSections = state.prependedSections,
                                onExtendUp = { vm.extendUp() },
                                onExtendDown = { vm.extendDown() },
                                onPrependConsumed = { vm.consumedPrepend() },
                                onZoom = { factor -> textSize = (textSize * factor).coerceIn(14f, 40f) },
                                onHoldVerse = if (state.mode in COMMENTARY_MODES) { section, chapter, verse, book ->
                                    vm.openCommentary(section, chapter, verse, book, textMode != MODE_EN)
                                } else null
                            )
                        }
                    }
                }
                if (showNav) {
                    val parshiyotMap by vm.parshiyot.collectAsState()
                    // The dial follows what is being read.
                    val navKind = when (state.mode) {
                        "parsha" -> NavKind.TORAH
                        "haftarah" -> NavKind.PROPHETS
                        "tanya" -> NavKind.TANYA
                        "daf" -> NavKind.TALMUD
                        else -> NavKind.TEHILLIM
                    }
                    // The Prophets, Tanya and Talmud dials open at the place being read.
                    val navStart = state.ref.takeIf { navKind == NavKind.PROPHETS || navKind == NavKind.TANYA || navKind == NavKind.TALMUD }?.ifBlank { null }
                    NavDialOverlay(
                        kind = navKind,
                        startRef = navStart,
                        hebrew = textMode != MODE_EN,
                        parshiyot = parshiyotMap,
                        ensureParshiyot = { vm.ensureParshiyot(it) },
                        onPick = { m, ref, title, aliyot -> showNav = false; vm.navigateTo(m, ref, title, aliyot) },
                        onDismiss = { showNav = false }
                    )
                }
                commentary?.let { c ->
                    androidx.activity.compose.BackHandler { vm.closeCommentary() }
                    CommentaryPopup(c, textMode != MODE_EN, textSize, onToggle = { vm.toggleCommentator(it) }, onDismiss = { vm.closeCommentary() })
                }
                // A festival week with several haftarot: the first is open, the others are offered.
                if (haftarahChoices.isNotEmpty()) HaftarahChooser(
                    haftarahChoices, hebrewUi,
                    onPick = { vm.openHaftarah(it, hebrewUi) },
                    onDismiss = { vm.haftarahChoices.value = emptyList() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "mode"
        const val EXTRA_REF = "ref"
        const val EXTRA_TITLE = "title"
        const val EXTRA_DIASPORA = "diaspora"
        const val EXTRA_LANG = "lang"
        const val EXTRA_NIKKUD = "nikkud"
        const val EXTRA_TEAMIM = "teamim"
        const val EXTRA_ELUL_REF = "elul_ref"
        const val EXTRA_ALIYOT = "aliyot"
        /**
         * ISO-8601 nightfall-advanced Gregorian date whose portions the learning reader (mode
         * "learning", or the legacy "chitas") shows; today, at nightfall, when absent.
         */
        const val EXTRA_ADVANCED_DATE = "advanced_date"
        /** With mode "learning": the [LearningPick] name of the segment to open on; else the first pick. */
        const val EXTRA_SEGMENT = "segment"
        /** A grey line under the title, e.g. "Shown from Nusach Sefard"; none when blank. */
        const val EXTRA_NOTE = "note"

        /** The Havdalah text, as the notification's Havdalah button opens it (from the widget and the day sheet). */
        fun havdalahIntent(
            context: android.content.Context, nusach: com.hebrewcal.data.Nusach, language: com.hebrewcal.data.CalendarLanguage
        ) = android.content.Intent(context, TextReaderActivity::class.java).apply {
            val hebrew = language == com.hebrewcal.data.CalendarLanguage.HEBREW
            putExtra(EXTRA_MODE, "tefillah")
            putExtra(EXTRA_REF, com.hebrewcal.data.Tefillot.havdalahRefs(nusach).joinToString(com.hebrewcal.data.Tefillot.REF_SEPARATOR))
            putExtra(EXTRA_TITLE, if (hebrew) "הבדלה" else "Havdalah")
            putExtra(EXTRA_LANG, language.name)
            putExtra(EXTRA_NIKKUD, true)
            putExtra(EXTRA_TEAMIM, false)
            data = android.net.Uri.parse("hebrewcal://reader/prayer/havdalah")
        }
    }
}

/** The link rows above a special day's reading, styled like the day sheet's: gold label and "›". */
@Composable
private fun SpecialLinkRows(links: List<Pair<String, ReaderLink>>, onLink: (ReaderLink) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        links.forEach { (label, link) ->
            Row(
                Modifier.fillMaxWidth().clickable { onLink(link) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = ACTIVE_GOLD, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("  ›", color = ACTIVE_GOLD, fontSize = 16.sp)
            }
        }
    }
}

/** How far, in dp, the text must be pulled against its end to load the next or previous chapter. */
private const val EDGE_PULL_DP = 72

/** The same at the top, where the reader rests and downward drags are common: a longer pull. */
private const val EDGE_PULL_UP_DP = 160

internal val ACTIVE_GOLD = Color(0xFFFFD255)   // vivid warm amber
private val ACTIVE_BG = Color(0x47FFC94D)     // stronger amber pill behind active toggles
internal val INACTIVE = Color(0xE6FFFFFF)      // near-white, clearly legible
private val DISABLED = Color(0x66FFFFFF)
private val MINT = Color(0xFF6EE7B7)         // haftarah accent (matches the banner's haftarah ref)
private val SKY = Color(0xFF7EC8E3)          // Elul supplement accent (app secondary)
private val INSTRUCTION = Color(0xFFB4B4B4)  // light grey: siddur instructions and notes

@Composable
private fun BarToggle(label: String, active: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label,
        color = if (!enabled) DISABLED else if (active) ACTIVE_GOLD else INACTIVE,
        fontSize = 14.sp,
        modifier = Modifier
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active && enabled) ACTIVE_BG else Color.Transparent)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

/** A learning pick's glyph and name in the ⚙ row: gold when the pick is on, faded when off. */
@Composable
private fun PickToggle(pick: LearningPick, on: Boolean, hebrew: Boolean, onClick: () -> Unit) {
    val color = if (on) ACTIVE_GOLD else ACTIVE_GOLD.copy(alpha = 0.35f)
    Row(
        Modifier.padding(horizontal = 3.dp).clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }.padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LearningGlyph(pick, color, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(if (hebrew) pick.labelHe else pick.labelEn, color = color, fontSize = 13.sp, maxLines = 1)
    }
}

/** The quiet line for a segment with nothing this week (or, for the Daf, today). */
private fun unavailableLine(mode: String, hebrew: Boolean): String =
    if (mode == "daf") (if (hebrew) "אין דף היום" else "Not available today")
    else (if (hebrew) "אין קריאה השבוע" else "Not available this week")

/** Small popup listing the week's haftarot when there is more than one. */
@Composable
private fun HaftarahChooser(readings: List<Reading>, hebrew: Boolean, onPick: (Reading) -> Unit, onDismiss: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }, Alignment.Center) {
        Column(Modifier.fillMaxWidth(0.8f).clip(RoundedCornerShape(14.dp)).background(Color(0xE6202020)).padding(8.dp)) {
            Text(if (hebrew) "הפטרה" else "Haftarah", color = ACTIVE_GOLD, fontSize = 13.sp, modifier = Modifier.padding(8.dp))
            readings.forEach { r ->
                Text(if (hebrew) r.nameHe else r.nameEn, color = INACTIVE, fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(r) }.padding(horizontal = 12.dp, vertical = 10.dp))
            }
        }
    }
}

/** Reader modes whose text Sefaria has commentaries on (not Tanya or the siddur). */
private val COMMENTARY_MODES = setOf("tehillim", "parsha", "haftarah", "daf")

/**
 * The commentaries on a held verse or Daf passage, over the dimmed reader: each commentator a
 * gold heading that folds open to its words (fetched when first opened). Tapping outside or ✕ closes it.
 */
@Composable
private fun CommentaryPopup(
    c: ReaderViewModel.CommentaryState, hebrew: Boolean, sizeSp: Float,
    onToggle: (String) -> Unit, onDismiss: () -> Unit
) {
    val muted = Color(0xFFAA9977)
    CompositionLocalProvider(LocalLayoutDirection provides if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Box(
            Modifier.fillMaxSize().background(Color(0x99000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            Alignment.Center
        ) {
            Column(
                Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.8f).clip(RoundedCornerShape(14.dp))
                    .background(Color(0xF0202020))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (if (hebrew) "מפרשים · " else "Commentaries · ") + c.title,
                        color = ACTIVE_GOLD, fontSize = 15.sp, modifier = Modifier.weight(1f)
                    )
                    Text("✕", color = INACTIVE, fontSize = 18.sp, modifier = Modifier.clickable { onDismiss() }.padding(8.dp))
                }
                when {
                    c.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = ACTIVE_GOLD) }
                    c.commentators.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Text(
                            if (c.error != null) (if (hebrew) "אין חיבור לאינטרנט" else "No internet connection")
                            else if (hebrew) "אין מפרשים לפסוק זה" else "No commentaries on this verse",
                            color = INACTIVE, fontSize = 14.sp
                        )
                    }
                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        c.commentators.forEach { com ->
                            val open = com.titleEn in c.open
                            item(key = "h:" + com.titleEn) {
                                Row(
                                    Modifier.fillMaxWidth().clickable { onToggle(com.titleEn) }.padding(top = 10.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (open) "▾" else if (hebrew) "◂" else "▸", color = ACTIVE_GOLD, fontSize = (sizeSp * 0.75f).sp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (hebrew) com.titleHe else com.titleEn, color = ACTIVE_GOLD, fontSize = (sizeSp * 0.85f).sp)
                                }
                            }
                            if (open) {
                                val entries = c.texts[com.titleEn]
                                when {
                                    com.titleEn in c.failed -> item(key = "f:" + com.titleEn) {
                                        Text(if (hebrew) "אין חיבור לאינטרנט" else "No internet connection", color = muted, fontSize = 13.sp)
                                    }
                                    entries == null -> item(key = "l:" + com.titleEn) {
                                        CircularProgressIndicator(color = ACTIVE_GOLD, modifier = Modifier.padding(6.dp).size(18.dp), strokeWidth = 2.dp)
                                    }
                                    else -> items(entries, key = { "e:" + com.titleEn + ":" + it.ref }) { e ->
                                        // Hebrew when the reader is in Hebrew and the comment has it; else the English.
                                        val body = if (hebrew) e.he.ifBlank { e.en } else e.en.ifBlank { e.he }
                                        Text(
                                            body, color = Color.White, fontSize = (sizeSp * 0.8f).sp,
                                            lineHeight = (sizeSp * 0.8f * 1.6f).sp,
                                            style = TextStyle(textDirection = TextDirection.Content),
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                        item { Text(if (hebrew) "מקור: ספריא" else "Source: Sefaria", color = muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 10.dp)) }
                    }
                }
            }
        }
    }
}

/** The spinner shown at whichever edge is fetching the next/previous chapter. */
@Composable
private fun EdgeLoading() {
    Box(Modifier.fillMaxWidth().padding(10.dp), Alignment.Center) {
        CircularProgressIndicator(color = ACTIVE_GOLD, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}

/**
 * Fires [onExtendUp] / [onExtendDown] when a scroll or fling reaches an edge with travel
 * left over, and keeps the viewport still when new items land on top.
 *
 * [contentCount] counts only the real rows (sections or scroll lines), so the number of
 * rows prepended is its growth since the previous pass — the correction runs in the same
 * pass that brings the rows in, which is what keeps the jump invisible.
 *
 * The top [EdgeLoading] row occupies index 0 while a prepend is in flight and disappears
 * in the very same state update that adds the rows, so an old row moves by `added - 1`.
 * Sitting at index 0 is the only way to ask for a prepend, and there index 0 *was* the
 * spinner, so the row to restore is at `0 + added`; the `else` branch covers the rarer
 * case of the reader scrolling away while the fetch is in flight.
 */
@Composable
private fun rememberEdgeExtension(
    listState: androidx.compose.foundation.lazy.LazyListState,
    contentCount: Int,
    prependSignal: Int,
    onExtendUp: () -> Unit,
    onExtendDown: () -> Unit,
    onPrependConsumed: () -> Unit,
    linkRows: Boolean = false
): NestedScrollConnection {
    // A deliberate pull is needed to load more: dragging the text against its end by about half an
    // inch, once per touch. Flicks that merely reach the end, and small nudges, load nothing.
    val thresholdPx = with(LocalDensity.current) { EDGE_PULL_DP.dp.toPx() }
    val upThresholdPx = with(LocalDensity.current) { EDGE_PULL_UP_DP.dp.toPx() }
    val pull = remember(thresholdPx, upThresholdPx) { EdgePull(thresholdPx, upThresholdPx) }
    val latestUp = rememberUpdatedState(onExtendUp)
    val latestDown = rememberUpdatedState(onExtendDown)
    val connection = remember(pull) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.Drag) return Offset.Zero
                val info = listState.layoutInfo
                val atBottom = info.visibleItemsInfo.lastOrNull()?.index == info.totalItemsCount - 1
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                when (pull.onDrag(consumed.y, available.y, atTop, atBottom)) {
                    1 -> latestDown.value()
                    -1 -> latestUp.value()
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity { pull.release(); return Velocity.Zero }
        }
    }
    val previousCount = remember { mutableStateOf(contentCount) }
    LaunchedEffect(prependSignal, contentCount) {
        val added = contentCount - previousCount.value
        previousCount.value = contentCount
        if (prependSignal > 0) {
            if (added > 0) {
                val first = listState.firstVisibleItemIndex
                listState.scrollToItem(prependScrollTarget(first, added, linkRows), listState.firstVisibleItemScrollOffset)
            }
            onPrependConsumed()
        }
    }
    return connection
}

/**
 * Two slim translucent rows: [✕  title  📖  ⚙] then the toggles the segment's [options] offer —
 * language (EN/עב/תיקון), vocalization (ניקוד/טעמים), and, for a parsha, partitioning
 * (עליות) — followed by the five learning picks ([picks] are the ones on), which turn the
 * segments of the toggle below on and off.
 */
@Composable
private fun ReaderBar(
    title: String, expanded: Boolean, onToggleExpanded: () -> Unit,
    textMode: String, nikkud: Boolean, teamim: Boolean,
    options: DisplayOptions,
    showAliyotToggle: Boolean, byAliyot: Boolean,
    picks: List<LearningPick>, hebrew: Boolean, onTogglePick: (LearningPick) -> Unit,
    onNav: () -> Unit = {},
    onTextMode: (String) -> Unit, onNikkud: () -> Unit, onTeamim: () -> Unit,
    onAliyot: () -> Unit, onClose: () -> Unit
) {
    val tikkun = textMode == MODE_TIKKUN
    Column(Modifier.fillMaxWidth().background(Color(0x73181818))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("✕", color = INACTIVE, fontSize = 14.sp) }
            Text(
                title, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            // Navigation dial (jump to any chapter / parsha).
            TextButton(onClick = onNav) {
                Icon(Icons.Default.MenuBook, contentDescription = "Jump to chapter or parsha", tint = ACTIVE_GOLD, modifier = Modifier.size(24.dp))
            }
            // Collapse/expand the settings row — keeps the text front and center.
            TextButton(onClick = onToggleExpanded) {
                Text(if (expanded) "▲" else "⚙", color = if (expanded) ACTIVE_GOLD else INACTIVE, fontSize = 14.sp)
            }
        }
        if (expanded) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (options.language) {
                BarToggle("EN", active = textMode == MODE_EN) { onTextMode(MODE_EN) }
                BarToggle("עב", active = textMode == MODE_HE) { onTextMode(MODE_HE) }
            }
            if (options.tikkun) BarToggle("תיקון", active = tikkun) { onTextMode(MODE_TIKKUN) }
            if (options.nikkud || options.teamim) Spacer(Modifier.width(10.dp))
            if (options.nikkud) BarToggle("ניקוד", active = nikkud && !tikkun, enabled = !tikkun, onClick = onNikkud)
            if (options.teamim) BarToggle("טעמים", active = teamim && nikkud && !tikkun, enabled = nikkud && !tikkun, onClick = onTeamim)
            if (showAliyotToggle && options.aliyot) {
                Spacer(Modifier.width(10.dp))
                BarToggle("עליות", active = byAliyot, onClick = onAliyot)
            }
            Spacer(Modifier.width(10.dp))
            // The five chips read right to left (Tehilim first on the right) when the reader text is Hebrew.
            CompositionLocalProvider(LocalLayoutDirection provides if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    for (pick in LearningPick.values()) PickToggle(pick, on = pick in picks, hebrew = hebrew) { onTogglePick(pick) }
                }
            }
        }
    }
}

/**
 * Continuous flowing text (like a printed Tanach): verses run inline, separated by
 * small gold numerals (gematria in Hebrew). Hebrew renders in true RTL; תיקון mode
 * renders unvocalized text in STaM sofer script. Partitioned by chapter, or by
 * aliyah when [aliyot] is non-empty. Pinch anywhere on the text to zoom.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderBody(
    text: SefariaText,
    textMode: String,
    nikkud: Boolean,
    teamim: Boolean,
    sizeSp: Float,
    mode: String = "tehillim",
    bookNameEn: String? = null,
    aliyot: List<String> = emptyList(),
    openAliyah: Int? = null,
    /** A special day's reading: every aliyah but the first starts folded, and it opens at the top. */
    foldAliyot: Boolean = false,
    contentId: Long = 0,
    /** Link rows above the first section (a special day's weekly parsha and Megillah, or the way back). */
    links: List<Pair<String, ReaderLink>> = emptyList(),
    onLink: (ReaderLink) -> Unit = {},
    /** A Shabbat maftir fetched apart from the parsha, shown after its sections under its own headings. */
    maftir: com.hebrewcal.data.SpecialReading? = null,
    maftirText: SefariaText? = null,
    elulText: SefariaText? = null,
    tikkunLines: List<TikkunLayout.Line>? = null,
    extendingUp: Boolean = false,
    extendingDown: Boolean = false,
    prependedSections: Int = 0,
    onExtendUp: () -> Unit = {},
    onExtendDown: () -> Unit = {},
    onPrependConsumed: () -> Unit = {},
    onZoom: (Float) -> Unit = {},
    /**
     * A verse (or Daf passage) held down: its reader section index, chapter, verse number, and the book of
     * a section outside the window (the Elul Tehillim, a maftir), else null. Null where there is nothing to
     * show (prayers, Tanya).
     */
    onHoldVerse: ((section: Int, chapter: Int, verse: Int, book: String?) -> Unit)? = null
) {
    // Saveable: inside the activity's per-segment state holder it survives switching segments.
    val listState = rememberLazyListState()
    val hebrew = textMode != MODE_EN
    val tikkun = textMode == MODE_TIKKUN
    val gematria = remember { HebrewDateFormatter() }
    val stam = remember { FontFamily(Font(R.font.stam_ashkenaz)) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    // Heading accent follows the source, matching the widget pills: amber for Tehillim, mint for Torah/haftarah.
    // Heading accent follows the banner: amber for Tehillim and Torah, mint only for haftarah.
    val accent = if (mode == "haftarah") MINT else ACTIVE_GOLD

    // Scroll-spacing markers and source line breaks fold into the flowing text.
    fun layout(t: String): String =
        t.replace("{פ}", "").replace("{ס}", "").replace("\n", " ").trim()

    // flip: this verse was tapped, so show it in the other language.
    // Instruction markers are only meaningful in prayers; everywhere else they are dropped.
    // Letter-size markers stay for [appendSized] to draw.
    fun verseBody(heRaw: String, en: String, flip: Boolean = false): String = when {
        tikkun -> HebrewVocalization.strip(layout(dropInstructionMarks(heRaw)), showNikkud = false, showTeamim = false)
        hebrew != flip -> HebrewVocalization.strip(layout(dropInstructionMarks(heRaw)), nikkud, teamim)
        else -> layout(dropInstructionMarks(en))
    }

    /** A prayer paragraph as display segments: instruction or prayer, vowels as the user chose. */
    fun prayerSegments(heRaw: String, en: String, flip: Boolean, vocalized: Boolean): List<Instructions.Segment> {
        val inHebrew = hebrew != flip
        val raw = layout(if (inHebrew) heRaw else en)
        return Instructions.segments(raw, hebrewVocalized = inHebrew && vocalized).map { s ->
            if (inHebrew) s.copy(text = HebrewVocalization.strip(s.text, nikkud && !tikkun, teamim && !tikkun)) else s
        }
    }

    // Verses tapped into the other language; cleared when the text or the language mode changes.
    var flippedVerses by remember(text, textMode) { mutableStateOf(setOf<String>()) }

    // Section list: one per aliyah when partitioning, else one per chapter.
    val sections = remember(text, mode, bookNameEn, aliyot, hebrew, elulText, maftir, maftirText) {
        // `chapterSections` for the whole window: the shape used whenever the reading is
        // not partitioned by aliyah, and the fallback when partitioning cannot be mapped
        // onto the window. Kept as a function so the aliyot path does not build it.
        fun plainSections(): List<ReaderSection> =
            chapterSections(text, mode, bookNameEn, hebrew, gematria)

        // Verses outside every aliyah (scroll extension) stay as chapter sections on their side.
        val split = if (aliyot.isEmpty()) null else AliyotPartitioner.layout(text.chapters, aliyot)
        val main: List<ReaderSection> = if (split == null) plainSections() else {
            val leadingSections: List<ReaderSection> =
                chapterSections(SefariaText(text.heRef, split.leading), mode, bookNameEn, hebrew, gematria)
            val aliyahSections: List<ReaderSection> = split.sections.map { sec ->
                ReaderSection(
                    AliyotPartitioner.aliyahName(sec.index, aliyot.size, hebrew),
                    sec.verses,
                    markChapters = true,
                    aliyah = sec.index
                )
            }
            val trailingSections: List<ReaderSection> =
                chapterSections(SefariaText(text.heRef, split.trailing), mode, bookNameEn, hebrew, gematria)
            leadingSections + aliyahSections + trailingSections
        }
        val maftirBook = maftir?.ref?.substringBefore('.')?.replace('_', ' ')
        val maftirSections = maftirText?.let { mt ->
            MaftirSections.split(mt.chapters, maftir?.aliyot.orEmpty(), hebrew).map {
                ReaderSection(it.title, it.verses, markChapters = true, book = maftirBook)
            }
        } ?: emptyList()
        val extra = elulText?.let { et ->
            chapterSections(et, mode, bookNameEn, hebrew, gematria).map { it.copy(extra = true) }
        } ?: emptyList()
        main + maftirSections + extra
    }

    // A prayer with several sections opens with every section folded; tapping a heading
    // unfolds it, so the reader can jump between parts of the service.
    val prayerFold = mode == "tefillah" && sections.size > 1
    // Aliyah headings fold too (never in tikkun, which has its own layout): today's aliyah
    // opens, the rest start folded, and the extension chapters around them stay open.
    val aliyahSectionIndices = remember(sections, aliyot) {
        List(aliyot.size) { a -> sections.indexOfFirst { it.aliyah == a } }
    }
    val aliyahFold = !tikkun && aliyahSectionIndices.any { it >= 0 }
    val foldable = prayerFold || aliyahFold
    var folded by remember(text, mode, sections.size) {
        // A section with no heading has no fold affordance, so it must never start folded.
        mutableStateOf(if (prayerFold) sections.indices.filter { sections[it].title.isNotBlank() }.toSet() else emptySet())
    }
    // Aliyah folds are kept by aliyah number, not section index, and re-initialise only per
    // content: pull-extension changes the window and shifts indices but must not refold.
    var foldedAliyot by remember(contentId, openAliyah, aliyahFold, foldAliyot) {
        mutableStateOf(
            if (aliyahFold) AliyahFolds.initialFolded(sections.size, aliyahSectionIndices, openAliyah, foldAll = foldAliyot)
                .mapNotNull { sections[it].aliyah }.toSet()
            else emptySet()
        )
    }
    // One-time scroll to today's aliyah per content; the flag is saved with the segment's state,
    // so returning to the segment keeps its restored position.
    var scrolledToAliyah by rememberSaveable(contentId) { mutableStateOf(false) }
    LaunchedEffect(contentId, aliyahFold) {
        if (scrolledToAliyah || !aliyahFold) return@LaunchedEffect
        AliyahFolds.scrollTarget(aliyahSectionIndices, openAliyah)?.let {
            // The leading EdgeLoading item and the link rows, when shown, precede the sections.
            listState.scrollToItem(it + (if (extendingUp) 1 else 0) + (if (links.isNotEmpty()) 1 else 0))
            scrolledToAliyah = true
        }
    }

    // Authentic scroll layout: tikkun mode on a Torah reading with layout data.
    if (tikkun && tikkunLines != null) {
        Column(Modifier.fillMaxSize()) {
            // The link rows (and the way back to the day's reading) stay reachable in the scroll layout.
            if (links.isNotEmpty()) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(Modifier.padding(horizontal = 16.dp)) { SpecialLinkRows(links, onLink) }
            }
            Box(Modifier.weight(1f)) {
                TikkunScrollBody(
                    tikkunLines, sizeSp, stam,
                    extendingUp = extendingUp, extendingDown = extendingDown, prependedSections = prependedSections,
                    onExtendUp = onExtendUp, onExtendDown = onExtendDown, onPrependConsumed = onPrependConsumed,
                    onZoom = onZoom
                )
            }
        }
        return
    }

    val edgeScroll = rememberEdgeExtension(
        listState, sections.size, prependedSections, onExtendUp, onExtendDown, onPrependConsumed,
        linkRows = links.isNotEmpty()
    )

    val direction = if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr
    Box(Modifier.fillMaxSize().pinchZoom(onZoom)) {
        CompositionLocalProvider(
            LocalLayoutDirection provides direction,
            // The stretch effect absorbs a pull at the end of the text before EdgePull can measure it.
            LocalOverscrollConfiguration provides null
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).nestedScroll(edgeScroll)
            ) {
                if (extendingUp) item { EdgeLoading() }
                if (links.isNotEmpty()) item { SpecialLinkRows(links, onLink) }
                itemsIndexed(sections) { index, section ->
                    if (section.extra && (index == 0 || !sections[index - 1].extra)) {
                        // Visual separation for the Elul supplement: rule + labeled header.
                        Box(
                            Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 2.dp)
                                .height(1.dp).background(SKY.copy(alpha = 0.45f))
                        ) {}
                        Text(
                            if (hebrew) "תהילים לאלול" else "Elul Tehillim",
                            color = SKY, fontSize = (sizeSp * 0.8f).sp,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            textAlign = TextAlign.Start
                        )
                    }
                    val rowFoldable = prayerFold || (aliyahFold && section.aliyah != null)
                    val isFolded = rowFoldable &&
                        if (section.aliyah != null) section.aliyah in foldedAliyot else index in folded
                    if (section.title.isBlank()) Spacer(Modifier.height(12.dp))
                    else if (rowFoldable) Row(
                        Modifier.fillMaxWidth()
                            .clickable {
                                val a = section.aliyah
                                if (a != null) foldedAliyot = if (isFolded) foldedAliyot - a else foldedAliyot + a
                                else folded = if (isFolded) folded - index else folded + index
                            }
                            .padding(top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (!isFolded) "▾" else if (hebrew) "◂" else "▸",
                            color = accent, fontSize = (sizeSp * 0.9f).sp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            section.title, color = accent, fontSize = (sizeSp + 2).sp,
                            modifier = Modifier.weight(1f), textAlign = TextAlign.Start
                        )
                    }
                    else Text(
                        section.title, color = if (section.extra) SKY else accent, fontSize = (sizeSp + 2).sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
                        textAlign = TextAlign.Start
                    )
                    if (!isFolded) {
                    // Prayers: instructions smaller and grey, each on its own line with a half-line
                    // gap from the prayer; mid-paragraph ones stay inline. Decided per section from
                    // whether its Hebrew is vocalized (unvowelled words then mark instructions).
                    val vocalized = mode == "tefillah" &&
                        Instructions.vocalizedShare(section.verses.map { it.verse.he }) >= 0.5f
                    val paragraph = buildAnnotatedString {
                        var lastChapter = -1
                        var lastKind: Boolean? = null   // was the last line an instruction?
                        val instructionSize = (sizeSp - 2f).coerceAtLeast(10f)
                        fun spacer() = withStyle(ParagraphStyle(lineHeight = (sizeSp * 0.5f).sp)) {
                            withStyle(SpanStyle(fontSize = (sizeSp * 0.4f).sp)) { append("\u200B") }
                        }
                        fun line(instruction: Boolean, content: AnnotatedString.Builder.() -> Unit) {
                            if (lastKind != null && lastKind != instruction) spacer()
                            val style = if (instruction) ParagraphStyle(lineHeight = (instructionSize * 1.5f).sp)
                                else ParagraphStyle(lineHeight = (sizeSp * 1.75f).sp)
                            withStyle(style) { content() }
                            lastKind = instruction
                        }
                        section.verses.forEach { tv ->
                            val verseKey = "${if (section.extra) "e" else "m"}:$index:${tv.chapter}:${tv.verse.num}"
                            // If the other language has no text for this verse, keep the original.
                            // A verse with no text in the shown language (e.g. Sefard's Hebrew-only
                            // siddur in English mode) falls back to the other language.
                            val flipped = verseKey in flippedVerses
                            val body = verseBody(tv.verse.he, tv.verse.en, flipped)
                                .ifBlank { verseBody(tv.verse.he, tv.verse.en, !flipped) }
                            if (body.isBlank()) return@forEach
                            if (mode == "tefillah") {
                                val useFlip = if (verseBody(tv.verse.he, tv.verse.en, flipped).isBlank()) !flipped else flipped
                                val segs = prayerSegments(tv.verse.he, tv.verse.en, useFlip, vocalized)
                                pushStringAnnotation("verse", verseKey)
                                // Leading and trailing instructions get their own lines; the rest is one line.
                                val first = segs.indexOfFirst { !it.instruction }
                                val last = segs.indexOfLast { !it.instruction }
                                if (first < 0) {
                                    line(true) { withStyle(SpanStyle(color = INSTRUCTION, fontSize = instructionSize.sp)) { appendSized(segs.joinToString(" ") { it.text }, instructionSize) } }
                                } else {
                                    if (first > 0) line(true) {
                                        withStyle(SpanStyle(color = INSTRUCTION, fontSize = instructionSize.sp)) { appendSized(segs.subList(0, first).joinToString(" ") { it.text }, instructionSize) }
                                    }
                                    line(false) {
                                        segs.subList(first, last + 1).forEachIndexed { k, s ->
                                            if (k > 0) append(" ")
                                            if (s.instruction) withStyle(SpanStyle(color = INSTRUCTION, fontSize = instructionSize.sp)) { appendSized(s.text, instructionSize) }
                                            else appendSized(s.text, sizeSp)
                                        }
                                    }
                                    if (last < segs.lastIndex) line(true) {
                                        withStyle(SpanStyle(color = INSTRUCTION, fontSize = instructionSize.sp)) { appendSized(segs.subList(last + 1, segs.size).joinToString(" ") { it.text }, instructionSize) }
                                    }
                                }
                                pop()
                                return@forEach
                            }
                            if (section.markChapters && tv.chapter != lastChapter) {
                                if (lastChapter != -1) {
                                    withStyle(SpanStyle(color = if (section.extra) SKY else accent, fontSize = (sizeSp * 0.7f).sp)) {
                                        append(if (hebrew) " ‹פרק ${gematria.formatHebrewNumber(tv.chapter)}› " else " ‹Ch. ${tv.chapter}› ")
                                    }
                                }
                                lastChapter = tv.chapter
                            }
                            pushStringAnnotation("verse", verseKey)
                            withStyle(SpanStyle(color = if (section.extra) SKY else accent, fontSize = (sizeSp * 0.62f).sp)) {
                                append(if (hebrew) gematria.formatHebrewNumber(tv.verse.num) else tv.verse.num.toString())
                            }
                            append(" ")
                            appendSized(body, sizeSp)
                            append("  ")
                            pop()
                        }
                    }
                    // Tap a verse to read just that verse in the other language; tap again to
                    // switch back. The scroll layout has no translation, so tikkun ignores taps.
                    // Holding a verse (a passage on the Daf) opens its commentaries.
                    var textLayout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
                    fun verseAt(pos: Offset): String? = textLayout?.getOffsetForPosition(pos)?.let { o ->
                        paragraph.getStringAnnotations("verse", o, o).firstOrNull()?.item
                    }
                    Text(
                        paragraph,
                        style = TextStyle(
                            color = Color.White,
                            fontSize = sizeSp.sp,
                            lineHeight = (sizeSp * if (tikkun) 1.5f else 1.75f).sp,
                            textAlign = TextAlign.Start,
                            textDirection = TextDirection.Content,
                            fontFamily = if (tikkun) stam else null
                        ),
                        onTextLayout = { textLayout = it },
                        modifier = Modifier.fillMaxWidth().pointerInput(paragraph, tikkun, onHoldVerse) {
                            detectTapGestures(
                                onTap = { pos ->
                                    if (!tikkun) verseAt(pos)?.let { key ->
                                        flippedVerses = if (key in flippedVerses) flippedVerses - key else flippedVerses + key
                                    }
                                },
                                onLongPress = onHoldVerse?.let { hold ->
                                    { pos: Offset ->
                                        // The key is "<m|e>:<section index>:<chapter>:<verse>" (e: Elul Tehillim).
                                        verseAt(pos)?.split(':')?.takeIf { it.size == 4 }?.let { k ->
                                            val sec = k[1].toIntOrNull(); val ch = k[2].toIntOrNull(); val v = k[3].toIntOrNull()
                                            if (sec != null && ch != null && v != null) {
                                                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                                hold(sec, ch, v, if (k[0] == "e") "Psalms" else sections.getOrNull(sec)?.book)
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    )
                    }
                }
                item { Text(if (hebrew) "מקור: ספריא" else "Source: Sefaria", color = Color(0xFFAA9977), fontSize = 11.sp, modifier = Modifier.padding(16.dp)) }
                if (onHoldVerse != null && !tikkun) item {
                    Text(
                        if (hebrew) "לחיצה ארוכה על פסוק מציגה את מפרשיו" else "Press and hold a verse to see its commentaries",
                        color = Color(0xFFAA9977), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }
                if (mode == "daf") {
                    // The licence for whatever kinds of text are on screen (Bavli, Mishnah, Yerushalmi).
                    items(SegmentPortions.creditFor(text.chapters.map { it.number })) { line ->
                        Text(line, color = Color(0xFFAA9977), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
                    }
                }
                if (extendingDown) item { EdgeLoading() }
            }
        }
        // Fast-scroll thumb: drag maps to section index. (CenterEnd flips to the left
        // edge in RTL, which is where a Hebrew reader expects the scroller.)
        FastScrollThumb(listState, sections.size + 1, Modifier.align(Alignment.CenterEnd))
    }
}

/**
 * Line-for-line Torah scroll rendering (layout data from the MIT-licensed
 * tikkun.io project): each row is one line of the standard 42-line column, in
 * unvocalized STaM script. Petucha lines end their paragraph with a gap; new
 * columns are marked by a thin rule. Verse numbers are absent — as on a scroll.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TikkunScrollBody(
    lines: List<TikkunLayout.Line>,
    sizeSp: Float,
    stam: FontFamily,
    extendingUp: Boolean = false,
    extendingDown: Boolean = false,
    prependedSections: Int = 0,
    onExtendUp: () -> Unit = {},
    onExtendDown: () -> Unit = {},
    onPrependConsumed: () -> Unit = {},
    onZoom: (Float) -> Unit
) {
    val listState = rememberLazyListState()
    val accent = ACTIVE_GOLD   // tikkun is Torah-only; rule matches the Torah reference amber
    // A prepend re-lays the whole range, so the rows gained at the top are the list's growth.
    val edgeScroll = rememberEdgeExtension(
        listState, lines.size, prependedSections, onExtendUp, onExtendDown, onPrependConsumed
    )
    Box(Modifier.fillMaxSize().pinchZoom(onZoom)) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalOverscrollConfiguration provides null
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).nestedScroll(edgeScroll)
            ) {
                if (extendingUp) item { EdgeLoading() }
                itemsIndexed(lines) { i, line ->
                    if (line.firstLineOfPage && i != 0) {
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 10.dp)
                                .height(1.dp).background(accent.copy(alpha = 0.35f))
                        ) {}
                    }
                    Text(
                        HebrewVocalization.strip(line.text, showNikkud = false, showTeamim = false),
                        style = TextStyle(
                            color = Color.White,
                            fontSize = sizeSp.sp,
                            lineHeight = (sizeSp * 1.45f).sp,
                            textAlign = TextAlign.Start,
                            textDirection = TextDirection.Rtl,
                            fontFamily = stam
                        ),
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                            .padding(bottom = if (line.isPetucha) (sizeSp * 0.9f).dp else 0.dp)
                    )
                }
                item {
                    Text(
                        "פריסת עמודים: tikkun.io · מקור: ספריא",
                        color = Color(0xFFAA9977), fontSize = 11.sp, modifier = Modifier.padding(16.dp)
                    )
                }
                if (extendingDown) item { EdgeLoading() }
            }
        }
        FastScrollThumb(listState, lines.size + 1, Modifier.align(Alignment.CenterEnd))
    }
}

/**
 * Pinch-to-zoom that wins over list scrolling: watch the pointer stream in the Initial pass
 * (before the LazyColumn sees it); with two fingers down, apply the zoom and consume the
 * events so scroll never claims the gesture. One finger passes through untouched.
 */
private fun Modifier.pinchZoom(onZoom: (Float) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } >= 2) {
                val zoom = event.calculateZoom()
                if (zoom != 1f) onZoom(zoom)
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

/** The text without siddur instruction markers; letter-size markers stay. */
private fun dropInstructionMarks(t: String): String =
    t.filter { it != Instructions.OPEN && it != Instructions.CLOSE }

/** Appends [text], drawing marked small / large letters 5sp smaller / larger than [sizeSp]. */
private fun AnnotatedString.Builder.appendSized(text: String, sizeSp: Float) {
    var depth = 0
    for (c in text) when (c) {
        Instructions.SMALL_OPEN -> { pushStyle(SpanStyle(fontSize = (sizeSp - 5f).coerceAtLeast(1f).sp)); depth++ }
        Instructions.BIG_OPEN -> { pushStyle(SpanStyle(fontSize = (sizeSp + 5f).sp)); depth++ }
        Instructions.SMALL_CLOSE, Instructions.BIG_CLOSE -> if (depth > 0) { pop(); depth-- }
        Instructions.OPEN, Instructions.CLOSE -> {}
        else -> append(c)
    }
    while (depth > 0) { pop(); depth-- }
}

private fun chapterSections(
    text: SefariaText,
    mode: String,
    bookNameEn: String?,
    hebrew: Boolean,
    gematria: HebrewDateFormatter
): List<ReaderSection> = if (mode == "tefillah") {
    // A prayer: one section per siddur section, titled in the reader's language, with
    // paragraphs instead of numbered verses.
    text.chapters.mapIndexed { i, ch ->
        val t = text.sectionTitles?.getOrNull(i)
        val title = if (t == null) "" else if (hebrew) t.he.ifBlank { t.en } else t.en
        ReaderSection(title, ch.verses.map { AliyotPartitioner.TaggedVerse(ch.number, it) }, markChapters = false)
    }
} else text.chapters.map { ch ->
    val header = when {
        mode == "daf" -> DafSequence.header(ch.number, hebrew)
        // A Tanya title page, approbation or foreword: its own name, not "Chapter 1".
        mode == "tanya" && bookNameEn != null && NavBooks.TANYA.none { it.ref == bookNameEn } ->
            if (hebrew) TanyaSpan.nodeTitleHe(text.heRef).ifBlank { bookNameEn } else bookNameEn
        hebrew -> "פרק ${gematria.formatHebrewNumber(ch.number)}"
        mode == "parsha" || mode == "haftarah" -> "${(bookNameEn ?: "Chapter").replace('_', ' ')} ${ch.number}"
        mode == "tanya" -> "Chapter ${ch.number}"
        else -> "Psalm ${ch.number}"
    }
    ReaderSection(header, ch.verses.map { AliyotPartitioner.TaggedVerse(ch.number, it) }, markChapters = false)
}

private data class ReaderSection(
    val title: String,
    val verses: List<AliyotPartitioner.TaggedVerse>,
    val markChapters: Boolean,
    val extra: Boolean = false,
    /** Aliyah number (0 = Rishon) when this section is an aliyah, else null. */
    val aliyah: Int? = null,
    /** The book of a section from outside the window (a Shabbat maftir), for its commentaries. */
    val book: String? = null
)

@Composable
private fun FastScrollThumb(
    listState: androidx.compose.foundation.lazy.LazyListState,
    itemCount: Int,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var trackHeight by remember { mutableStateOf(1f) }
    Box(
        modifier
            .fillMaxHeight()
            .width(28.dp)
            .onGloballyPositioned { trackHeight = it.size.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(itemCount, trackHeight) {
                detectVerticalDragGestures { change, _ ->
                    val fraction = (change.position.y / trackHeight).coerceIn(0f, 1f)
                    val target = (fraction * (itemCount - 1)).toInt().coerceAtLeast(0)
                    scope.launch { listState.scrollToItem(target) }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.width(6.dp).fillMaxHeight(0.4f).background(Color.White.copy(alpha = 0.4f)))
    }
}

/**
 * Whether the text is partitioned by aliyot: the user's own choice once made, otherwise on when the
 * segment opens at today's aliyah (so its folds and scroll apply) or on a special day's reading ([foldAliyot]).
 */
internal fun partitionByAliyot(userChoice: Boolean?, openAliyah: Int?, foldAliyot: Boolean = false): Boolean =
    userChoice ?: (openAliyah != null || foldAliyot)
