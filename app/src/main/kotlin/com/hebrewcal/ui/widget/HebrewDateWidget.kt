package com.hebrewcal.ui.widget

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.ImageProvider
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import com.hebrewcal.receiver.silenceReminder
import com.hebrewcal.ui.calendar.EXTRA_DATE
import com.hebrewcal.ui.reader.glyphRes
import com.hebrewcal.R
import com.hebrewcal.data.*
import com.hebrewcal.data.TehillimSchedule
import com.hebrewcal.data.CalendarLocation
import com.hebrewcal.ui.reader.TextReaderActivity
import com.hebrewcal.ui.calendar.CalendarActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.util.*

private const val TAG = "HebrewCalWidget"
private val SMALL_SIZE = DpSize(100.dp, 100.dp)
private val LARGE_SIZE = DpSize(220.dp, 180.dp)

/**
 * Each picked segment with today's label (null = nothing to show today, glyph only), in pick order.
 * Resolved like the notification's items; fetches are cached per date, so offline falls back to glyph-only.
 */
private suspend fun learningLabelsFor(
    context: Context, prefs: UserPreferences, dateInfo: HebrewDateInfo, advanced: java.time.LocalDate, hebrew: Boolean
): Map<LearningPick, String?> {
    val picks = prefs.orderedPicks()
    if (picks.isEmpty()) return emptyMap()
    val repo = SefariaRepository(context)
    val diaspora = prefs.location == CalendarLocation.DIASPORA
    // A time limit so a slow network never holds up the redraw; on a timeout the network-backed picks are glyph-only.
    val fetched = withTimeoutOrNull(3_000) {
        val weekly = if (LearningPick.PORTION in picks || LearningPick.HAFTARAH in picks)
            repo.parshaFor(ChitasSchedule.parshaDateFor(advanced), diaspora).getOrNull() else null
        val daily = if (LearningPick.TANYA in picks || LearningPick.DAF in picks)
            repo.dayFor(advanced, diaspora).getOrNull() else null
        val tomorrow = if (LearningPick.TANYA in picks && !daily?.tanyaRef.isNullOrBlank())
            repo.dayFor(advanced.plusDays(1), diaspora).getOrNull() else null
        Triple(weekly, daily, tomorrow)
    }
    val (weekly, daily, tomorrow) = fetched ?: Triple(null, null, null)
    return picks.associateWith { pick ->
        runCatching {
            if (pick == LearningPick.TEHILIM) {
                ReaderButtons.tehillimLabel(TehillimSchedule.portionFor(dateInfo.hebrewDayNumber, dateInfo.daysInMonth), hebrew)
            } else {
                val portion = SegmentPortions.portion(
                    pick, advanced, dateInfo.hebrewDayNumber, dateInfo.daysInMonth, weekly, daily, tomorrow, "", hebrew,
                    israel = prefs.location == CalendarLocation.ISRAEL, nusach = prefs.nusach
                )
                LearningItems.referenceFor(pick, portion, hebrew)?.title
            }
        }.onFailure { Log.e(TAG, "label failed for $pick", it) }.getOrNull()
    }
}

// provideGlance's runCatching only guards data prep; a throw during composition or
// RemoteViews translation would otherwise surface as the system "Can't load widget"
// placeholder. Glance 1.0.0 exposes errorUiLayout as a (final, internal) constructor
// parameter rather than an overridable property, so the fallback layout is passed up.
class HebrewDateWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error) {

    /**
     * Two size classes: SMALL (width < 220dp or height < 180dp) shows glyph-only picks, LARGE adds labels.
     * Glance picks the largest listed size that fits, so anything short of [LARGE_SIZE] resolves to SMALL.
     */
    override val sizeMode = SizeMode.Responsive(setOf(SMALL_SIZE, LARGE_SIZE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefsRepo = UserPreferencesRepository(context)
        val initialPrefs = runCatching { prefsRepo.preferences.first() }
            .onFailure { if (it is CancellationException) throw it }
            .onFailure { Log.e(TAG, "widget prefs read failed; using defaults", it) }
            .getOrDefault(UserPreferences())
        val initial = build(context, initialPrefs)

        provideContent {
            // Glance keeps a session alive for a while and update() only recomposes it, so content
            // loaded here once would go stale: rebuild whenever the settings differ from those the
            // shown content was built from (picks, personal dates, language, ...).
            val prefs by prefsRepo.preferences.collectAsState(initialPrefs)
            var built by remember { mutableStateOf(initialPrefs to initial) }
            LaunchedEffect(prefs) {
                if (prefs != built.first) built = prefs to build(context, prefs)
            }
            built.second()
        }
    }

    /** Everything the widget shows for [prefs] at this moment, or a date-only fallback if that fails. */
    private suspend fun build(context: Context, prefs: UserPreferences): @Composable () -> Unit {
        val calRepo    = HebrewCalendarRepository()
        val zmanimRepo = ZmanimRepository()

        return runCatching {
            val now      = Date()
            val timeZone = TimeZone.getDefault()

            // Today's tzet hakochavim so the Hebrew date rolls at nightfall, matching the
            // halachic day. Returns null when no location is configured, in which case
            // getDateInfo falls back to civil-midnight rollover.
            val tzetToday = zmanimRepo.getTzetHakochavim(
                latitude  = prefs.zmanimManualLat,
                longitude = prefs.zmanimManualLng,
                timeZone  = timeZone,
                date      = now
            )

            val dateInfo = calRepo.getDateInfo(
                date                 = now,
                language             = prefs.language,
                location             = prefs.location,
                showParshaOnWeekdays = prefs.showParshaOnWeekdays,
                advanceAfter         = tzetToday,
                fastTimes            = { kind, date ->
                    zmanimRepo.getFastTimes(kind, prefs.zmanimManualLat, prefs.zmanimManualLng, timeZone, date)?.let {
                        FastSchedule.label(zmanimRepo.formatTime(it.begin, prefs.zmanimTimeFormat),
                                           zmanimRepo.formatTime(it.end, prefs.zmanimTimeFormat))
                    }
                }
            )

            val zmanimData = if (prefs.showZmanim &&
                prefs.zmanimManualLat != 0.0 && prefs.zmanimManualLng != 0.0
            ) {
                zmanimRepo.getZmanim(
                    latitude                    = prefs.zmanimManualLat,
                    longitude                   = prefs.zmanimManualLng,
                    timeZone                    = timeZone,
                    date                        = now,
                    selectedZmanim              = prefs.selectedZmanim,
                    timeFormat                  = prefs.zmanimTimeFormat,
                    israel                      = prefs.location == CalendarLocation.ISRAEL,
                    candleLightingOffsetMinutes = prefs.candleLightingOffsetMinutes,
                    havdalahOpinion             = prefs.havdalahOpinion
                )
            } else null

            val hebrew = prefs.language == CalendarLanguage.HEBREW
            // Pill data is best-effort: a failure here must never take the widget down.
            val chitasDate = chitasAdvancedDate(now, timeZone, tzetToday)
            val diaspora = prefs.location == CalendarLocation.DIASPORA
            val elulRef = if (prefs.showElulTehillim) {
                runCatching { ElulTehillim.portionFor(dateInfo.jewishMonth, dateInfo.hebrewDayNumber)?.sefariaRef }
                    .onFailure { Log.e(TAG, "elul portion failed", it) }.getOrNull()
            } else null
            val learningLabels = runCatching {
                learningLabelsFor(context, prefs, dateInfo, java.time.LocalDate.parse(chitasDate), hebrew)
            }.onFailure { if (it is CancellationException) throw it }
                .onFailure { Log.e(TAG, "learning labels failed", it) }
                .getOrDefault(prefs.orderedPicks().associateWith { null })

            // Same banner as the lockscreen notification; best-effort like the pill data. Its
            // "Shabbat Shalom · Havdalah" form opens the Havdalah text.
            var havdalahBanner = false
            val shabbatBanner = if (prefs.showShabbatBanner &&
                prefs.zmanimManualLat != 0.0 && prefs.zmanimManualLng != 0.0
            ) {
                runCatching {
                    val st = ShabbatTimes.calculate(
                        date                        = now,
                        latitude                    = prefs.zmanimManualLat,
                        longitude                   = prefs.zmanimManualLng,
                        timeZone                    = timeZone,
                        israel                      = prefs.location == CalendarLocation.ISRAEL,
                        candleLightingOffsetMinutes = prefs.candleLightingOffsetMinutes,
                        havdalahOpinion             = prefs.havdalahOpinion
                    )
                    havdalahBanner = ShabbatBanner.showsHavdalah(st, now.time)
                    ShabbatBanner.text(st, now.time, hebrew, prefs.zmanimTimeFormat)
                }.onFailure { Log.e(TAG, "shabbat banner failed", it) }.getOrNull()
            } else null

            // The prayer whose time is open now (the user's ticked ones), as the notification's first button.
            val prayer = if (prefs.prayerButtonsOn && prefs.zmanimManualLat != 0.0 && prefs.zmanimManualLng != 0.0) {
                runCatching {
                    PrayerWindows.shown(
                        PrayerWindows.status(
                            now, prefs.zmanimManualLat, prefs.zmanimManualLng, timeZone,
                            prefs.location == CalendarLocation.ISRAEL, prefs.candleLightingOffsetMinutes, prefs.havdalahOpinion,
                            PrayerButton.values().filter { it.key in prefs.prayerButtons }.toSet()
                        ).active
                    ).firstOrNull()
                }.onFailure { if (it is CancellationException) throw it }
                    .onFailure { Log.e(TAG, "prayer chip failed", it) }.getOrNull()
            } else null

            // Personal dates and reminders, as in the notification; best-effort like the pill data.
            val personal = runCatching {
                PersonalAgenda.items(
                    prefs.personalDates, java.time.LocalDate.now(),
                    tzetToday != null && !now.before(tzetToday), prefs.silenced
                )
            }.onFailure { Log.e(TAG, "personal agenda failed", it) }.getOrDefault(emptyList())

            val block: @Composable () -> Unit = {
                HebrewDateWidgetContent(
                    context       = context,
                    dateInfo      = dateInfo,
                    zmanimData    = zmanimData,
                    prefs         = prefs,
                    learningLabels = learningLabels,
                    diaspora      = diaspora,
                    elulRef       = elulRef ?: "",
                    advancedDate  = chitasDate,
                    shabbatBanner = shabbatBanner,
                    havdalahBanner = havdalahBanner,
                    personal      = personal,
                    prayer        = prayer
                )
            }
            block
        }.getOrElse { t ->
            Log.e(TAG, "widget content failed; showing fallback", t)
            val fallback = runCatching {
                calRepo.getDateInfo(Date(), prefs.language, prefs.location).hebrewDateString
            }.getOrDefault("Hebrew Calendar")
            ({
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(ColorProvider(Color(0xFF1A1A2E)))
                        .padding(16.dp)
                ) {
                    Text(
                        fallback,
                        style = TextStyle(
                            color    = ColorProvider(Color(0xFFE8D5B7)),
                            fontSize = TextUnit(20f, TextUnitType.Sp)
                        )
                    )
                }
            })
        }
    }
}

@Composable
fun HebrewDateWidgetContent(
    context: Context,
    dateInfo: HebrewDateInfo,
    zmanimData: ZmanimData?,
    prefs: UserPreferences,
    learningLabels: Map<LearningPick, String?>,
    diaspora: Boolean,
    elulRef: String = "",
    advancedDate: String = "",
    shabbatBanner: String? = null,
    havdalahBanner: Boolean = false,
    personal: List<AgendaItem> = emptyList(),
    /** The prayer whose time is open now, shown as one chip beside the picks; null for none. */
    prayer: PrayerWindows.Window? = null
) {
    val openHavdalah = androidx.glance.appwidget.action.actionStartActivity(TextReaderActivity.havdalahIntent(context, prefs.nusach, prefs.language))
    val goldColor      = ColorProvider(Color(0xFFD4AF37))
    val pillColor      = ColorProvider(Color(0xFFFFD255))
    val parchmentColor = ColorProvider(Color(0xFFE8D5B7))
    val mutedColor     = ColorProvider(Color(0xFFAA9977))
    val blueColor      = ColorProvider(Color(0xFF7EC8E3))

    // Glance's own cornerRadius() modifier fails to render on the OnePlus/OxygenOS
    // launcher (widget silently falls to "Can't load widget"); a shape drawable with
    // baked-in corners gives the same look without going through that code path.
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(widgetBackgroundRes(prefs.widgetOpacity)))
            .clickable(actionStartActivity<CalendarActivity>()),
        contentAlignment = Alignment.TopEnd
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.End
        ) {
            // Hebrew date — large
            Text(
                text  = dateInfo.hebrewDateString,
                style = TextStyle(textAlign = TextAlign.End, 
                    color      = parchmentColor,
                    fontSize   = TextUnit(22f, TextUnitType.Sp),
                    fontWeight = FontWeight.Bold
                )
            )

            Spacer(GlanceModifier.height(2.dp))

            if (prefs.showGregorianDate) {
                Text(
                    text  = dateInfo.gregorianDateString,
                    style = TextStyle(textAlign = TextAlign.End, 
                        color    = mutedColor,
                        fontSize = TextUnit(13f, TextUnitType.Sp)
                    )
                )
            }

            val subLine = listOfNotNull(
                dateInfo.holidayName,
                if (prefs.showParsha) dateInfo.parshaName else null,
                if (prefs.showOmer && dateInfo.omerDay > 0) dateInfo.omerText else null
            ).joinToString(" · ")

            if (subLine.isNotEmpty()) {
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text  = subLine,
                    style = TextStyle(textAlign = TextAlign.End, 
                        color      = goldColor,
                        fontSize   = TextUnit(13f, TextUnitType.Sp),
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            // Candle lighting / Shabbat Shalom · Havdalah, as in the notification. Its gap is
            // padding (not a Spacer) to stay inside Glance's 10-children-per-container limit.
            if (shabbatBanner != null) {
                Text(
                    text  = shabbatBanner,
                    style = TextStyle(textAlign = TextAlign.End,
                        color      = pillColor,
                        fontSize   = TextUnit(13f, TextUnitType.Sp),
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = GlanceModifier.padding(top = 4.dp)
                        .let { if (havdalahBanner) it.clickable(openHavdalah) else it }
                )
            }

            // Personal dates in their own nested Column (one child of the outer Column, which is at
            // Glance's 10-child limit with every optional row on). Gap is padding, not a Spacer.
            val size = LocalSize.current
            val personalShown = PersonalLines.widget(
                personal, large = size.width >= 220.dp && size.height >= 180.dp,
                hebrew = prefs.language == CalendarLanguage.HEBREW
            )
            if (personalShown != null) {
                // The summary shows the first of today's lines when there is one (see collapsedSummary); its tap follows.
                val summaryTarget = personal.firstOrNull { it.kind != AgendaItem.Kind.UPCOMING } ?: personal.first()
                PersonalBlock(personalShown, prefs.language == CalendarLanguage.HEBREW, summaryTarget)
            }

            val nextZman = zmanimData?.entries?.firstOrNull { it.isNext }
            if (nextZman != null) {
                Spacer(GlanceModifier.height(8.dp))
                val havdalahZman = nextZman.key == ZmanimKeys.HAVDALAH || nextZman.key == ZmanimKeys.HAVDALAH_RT
                Row(
                    verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.End,
                    modifier = if (havdalahZman) GlanceModifier.clickable(openHavdalah) else GlanceModifier
                ) {
                    Text(
                        text  = if (prefs.language == CalendarLanguage.HEBREW) "◀ ${ZmanimKeys.hebrewName(nextZman.key)}" else "▶ ${nextZman.displayName}",
                        style = TextStyle(textAlign = TextAlign.End, 
                            color    = blueColor,
                            fontSize = TextUnit(12f, TextUnitType.Sp)
                        )
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text  = nextZman.timeString,
                        style = TextStyle(textAlign = TextAlign.End, 
                            color      = blueColor,
                            fontSize   = TextUnit(12f, TextUnitType.Sp),
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // Glance/RemoteViews containers allow at most 10 children; with all optional
            // rows enabled the outer Column would exceed that, so the picks live in a
            // nested Column / Row (which gets its own child budget).
            if (learningLabels.isNotEmpty() || prayer != null) {
                val hebrew = prefs.language == CalendarLanguage.HEBREW
                // Rows lay out left-to-right unless the phone itself is set to a right-to-left language, where
                // Android mirrors them already: put the glyph first only when the app's language and the phone's
                // direction disagree.
                val deviceRtl = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
                val flip = hebrew != deviceRtl
                fun openPick(pick: LearningPick) = actionStartActivity<TextReaderActivity>(
                    actionParametersOf(
                        ActionParameters.Key<String>(TextReaderActivity.EXTRA_MODE) to "learning",
                        ActionParameters.Key<String>(TextReaderActivity.EXTRA_SEGMENT) to pick.name,
                        ActionParameters.Key<String>(TextReaderActivity.EXTRA_ADVANCED_DATE) to advancedDate,
                        ActionParameters.Key<String>(TextReaderActivity.EXTRA_LANG) to prefs.language.name,
                        ActionParameters.Key<Boolean>(TextReaderActivity.EXTRA_DIASPORA) to diaspora,
                        ActionParameters.Key<String>(TextReaderActivity.EXTRA_ELUL_REF) to elulRef
                    )
                )
                val prayerPick = prayer?.let { w ->
                    val sp = SiddurPrayer.of(w.button)
                    val label = sp.label(hebrew)
                    val refs = Tefillot.refsFor(w.button, prefs.nusach, w.candleKind, w.serviceDay, w.kiddushKind)
                    Triple(
                        sp.emoji, label,
                        actionStartActivity<TextReaderActivity>(
                            actionParametersOf(
                                ActionParameters.Key<String>(TextReaderActivity.EXTRA_MODE) to "tefillah",
                                ActionParameters.Key<String>(TextReaderActivity.EXTRA_REF) to refs.joinToString(Tefillot.REF_SEPARATOR),
                                ActionParameters.Key<String>(TextReaderActivity.EXTRA_TITLE) to label,
                                ActionParameters.Key<String>(TextReaderActivity.EXTRA_LANG) to prefs.language.name,
                                ActionParameters.Key<Boolean>(TextReaderActivity.EXTRA_NIKKUD) to true,
                                ActionParameters.Key<Boolean>(TextReaderActivity.EXTRA_TEAMIM) to false,
                                ActionParameters.Key<Boolean>(TextReaderActivity.EXTRA_DIASPORA) to diaspora,
                                ActionParameters.Key<String>(TextReaderActivity.EXTRA_NOTE) to
                                    (TableTexts.noteForPrayer(w.button, w.kiddushKind, prefs.nusach, hebrew) ?: "")
                            )
                        )
                    )
                }
                if (size.width < 220.dp || size.height < 180.dp) {
                    // SMALL: glyphs only, every pick present.
                    // Each glyph is a full 20dp inside a 28dp tap target (spacing outside the glyph's size).
                    Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.End) {
                        prayerPick?.let { (emoji, label, action) ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = GlanceModifier.size(width = 28.dp, height = 28.dp).clickable(action)
                            ) { Text(emoji, style = TextStyle(fontSize = TextUnit(16f, TextUnitType.Sp))) }
                        }
                        // Right-aligned: in Hebrew the first pick should lead on the right, so reverse.
                        (if (flip) learningLabels.keys.reversed() else learningLabels.keys.toList()).forEach { pick ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = GlanceModifier.size(width = 28.dp, height = 28.dp).clickable(openPick(pick))
                            ) {
                                androidx.glance.Image(
                                    provider = ImageProvider(pick.glyphRes()), contentDescription = if (hebrew) pick.labelHe else pick.labelEn,
                                    colorFilter = androidx.glance.ColorFilter.tint(goldColor),
                                    modifier = GlanceModifier.size(width = 20.dp, height = 20.dp)
                                )
                            }
                        }
                    }
                } else Column(horizontalAlignment = Alignment.End) {
                    // No standalone Spacers: Glance silently drops children beyond its per-container
                    // limit, so each pill carries its own top gap (8dp first, 4dp after).
                    prayerPick?.let { (emoji, label, action) -> EmojiPill(emoji, label, 8.dp, pillColor, action, flip) }
                    learningLabels.entries.forEachIndexed { i, (pick, label) ->
                        PillRow(pick.glyphRes(), label ?: if (hebrew) pick.labelHe else pick.labelEn,
                            if (i == 0 && prayerPick == null) 8.dp else 4.dp, pillColor, openPick(pick), flip)
                    }
                }
            }
        }
    }
}

private val PERSONAL_COLOR = ColorProvider(Color(0xFFE8A0BF))
private val SILENCE_KEY = ActionParameters.Key<String>("key")

private fun openDay(item: AgendaItem) = actionStartActivity<CalendarActivity>(
    actionParametersOf(ActionParameters.Key<String>(EXTRA_DATE) to item.date.toString())
)

/**
 * The widget's personal lines: SMALL shows the one-line summary (tap opens the first date's sheet),
 * LARGE up to two lines, each tapping to its day, with a bell-off tap target on advance reminders.
 */
@Composable
private fun PersonalBlock(shown: PersonalLines.Widget, hebrew: Boolean, first: AgendaItem) {
    val style = TextStyle(textAlign = TextAlign.End, color = PERSONAL_COLOR, fontSize = TextUnit(12f, TextUnitType.Sp))
    Column(modifier = GlanceModifier.padding(top = 4.dp), horizontalAlignment = Alignment.End) {
        when (shown) {
            is PersonalLines.Widget.Summary ->
                Text(shown.text, maxLines = 2, style = style, modifier = GlanceModifier.clickable(openDay(first)))
            is PersonalLines.Widget.Lines -> {
                shown.shown.items.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.End) {
                        val silence: @Composable () -> Unit = {
                            if (PersonalLines.silenceable(item)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = GlanceModifier.size(width = 28.dp, height = 24.dp)
                                        .clickable(actionRunCallback<SilenceReminderCallback>(actionParametersOf(SILENCE_KEY to item.key)))
                                ) {
                                    androidx.glance.Image(
                                        provider = ImageProvider(R.drawable.ic_bell_off),
                                        contentDescription = if (hebrew) "השתק" else "Silence",
                                        colorFilter = androidx.glance.ColorFilter.tint(PERSONAL_COLOR),
                                        modifier = GlanceModifier.size(width = 14.dp, height = 14.dp)
                                    )
                                }
                            }
                        }
                        // The bell sits after the text in reading order: left of Hebrew, right of English.
                        if (hebrew) silence()
                        Text(PersonalAgenda.line(item, hebrew), maxLines = 2, style = style, modifier = GlanceModifier.defaultWeight().clickable(openDay(item)))
                        if (!hebrew) silence()
                    }
                }
                if (shown.shown.more > 0) Text(PersonalLines.moreText(shown.shown.more, hebrew), style = style)
            }
        }
    }
}

/** The widget's bell-off tap: silences that occurrence, then redraws the notification and both widgets. */
class SilenceReminderCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val key = parameters[SILENCE_KEY] ?: return
        silenceReminder(context.applicationContext, key)
    }
}

/** Pre-baked rounded backgrounds in 10% steps (Glance cannot tint a drawable's alpha). */
internal fun widgetBackgroundRes(opacityPercent: Int): Int = when ((opacityPercent / 10).coerceIn(1, 10)) {
    1 -> R.drawable.widget_bg_10; 2 -> R.drawable.widget_bg_20; 3 -> R.drawable.widget_bg_30
    4 -> R.drawable.widget_bg_40; 5 -> R.drawable.widget_bg_50; 6 -> R.drawable.widget_bg_60
    7 -> R.drawable.widget_bg_70; 8 -> R.drawable.widget_bg_80; 9 -> R.drawable.widget_bg_90
    else -> R.drawable.widget_bg_100
}

class HebrewDateWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HebrewDateWidget()
}

/** The open prayer's pill: its emoji beside its name, laid out like [PillRow] (emoji first where a line begins). */
@androidx.compose.runtime.Composable
private fun EmojiPill(emoji: String, label: String, top: androidx.compose.ui.unit.Dp, tint: ColorProvider, action: androidx.glance.action.Action, flip: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.padding(top = top).clickable(action)) {
        val labelStyle = TextStyle(textAlign = TextAlign.End, color = tint, fontSize = TextUnit(12f, TextUnitType.Sp), fontWeight = FontWeight.Bold)
        val emojiStyle = TextStyle(fontSize = TextUnit(14f, TextUnitType.Sp))
        if (flip) {
            Text(text = label, style = labelStyle)
            Text(text = emoji, style = emojiStyle, modifier = GlanceModifier.padding(start = 4.dp))
        } else {
            Text(text = emoji, style = emojiStyle)
            Text(text = label, style = labelStyle, modifier = GlanceModifier.padding(start = 4.dp))
        }
    }
}

/** One reader pill: a glyph (tinted like the text) before its label, the whole row tapping through. */
@androidx.compose.runtime.Composable
private fun PillRow(glyph: Int, label: String, top: androidx.compose.ui.unit.Dp, tint: ColorProvider, action: androidx.glance.action.Action, flip: Boolean) {
    // Glance lays the row out left-to-right, so to lead with the glyph a Hebrew line (which the column flushes
    // to the right edge) puts the label first and the glyph last: the glyph then sits on the right, where a
    // right-to-left line begins. [flip] is that case; an English line keeps the glyph first (left).
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier.padding(top = top).clickable(action)
    ) {
        val glyphImage = GlanceModifier.size(width = 19.dp, height = 19.dp)
        val labelStyle = TextStyle(textAlign = TextAlign.End, color = tint, fontSize = TextUnit(12f, TextUnitType.Sp), fontWeight = FontWeight.Bold)
        if (flip) {
            Text(text = label, style = labelStyle)
            androidx.glance.Image(
                provider = ImageProvider(glyph), contentDescription = null,
                colorFilter = androidx.glance.ColorFilter.tint(tint),
                modifier = glyphImage.padding(start = 4.dp)
            )
        } else {
            androidx.glance.Image(
                provider = ImageProvider(glyph), contentDescription = null,
                colorFilter = androidx.glance.ColorFilter.tint(tint),
                modifier = glyphImage
            )
            Text(text = label, style = labelStyle, modifier = GlanceModifier.padding(start = 4.dp))
        }
    }
}
