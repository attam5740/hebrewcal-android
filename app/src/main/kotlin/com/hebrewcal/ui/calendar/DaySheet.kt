package com.hebrewcal.ui.calendar

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.hebrewcal.R
import com.hebrewcal.data.PrayerButton
import com.hebrewcal.data.PrayerWindows
import com.hebrewcal.data.SiddurGroup
import com.hebrewcal.data.SiddurPrayer
import com.hebrewcal.data.SiddurSection
import com.hebrewcal.data.section
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.hebrewcal.data.CalendarLocation
import com.hebrewcal.data.CelestialArcData
import com.hebrewcal.data.CelestialCalculator
import com.hebrewcal.data.HebrewDay
import com.hebrewcal.data.LearningPick
import com.hebrewcal.data.PersonalAgenda
import com.hebrewcal.ui.settings.SettingsActivity
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import com.hebrewcal.data.SegmentPortions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date
import com.hebrewcal.data.ReaderButtons
import com.hebrewcal.data.ShabbatTimes
import com.hebrewcal.data.UserPreferences
import com.hebrewcal.data.SpecialReadings
import com.hebrewcal.data.TableTexts
import com.hebrewcal.data.Tefillot
import com.hebrewcal.ui.reader.TextReaderActivity
import com.hebrewcal.ui.reader.glyphRes
import com.hebrewcal.ui.share.ShareCardSheet
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share

/**
 * Bottom sheet for one selected day: the two dates, holiday / fast / parsha / omer
 * labels, reader links, and that day's zmanim.
 */
@Composable
fun DaySheet(
    d: CalendarViewModel.DayDetail,
    hebrew: Boolean,
    prefs: UserPreferences,
    onDismiss: () -> Unit,
    onOpen: (Intent) -> Unit
) {
    val ctx = LocalContext.current
    fun reader(
        mode: String, ref: String, title: String, teamim: Boolean, elul: String = "",
        aliyot: List<String> = emptyList(), advancedDate: String = "", segment: String = ""
    ) =
        Intent(ctx, TextReaderActivity::class.java).apply {
            putExtra(TextReaderActivity.EXTRA_MODE, mode)
            putExtra(TextReaderActivity.EXTRA_REF, ref)
            putExtra(TextReaderActivity.EXTRA_TITLE, title)
            putExtra(TextReaderActivity.EXTRA_LANG, prefs.language.name)
            putExtra(TextReaderActivity.EXTRA_NIKKUD, true)
            putExtra(TextReaderActivity.EXTRA_TEAMIM, teamim)
            putExtra(TextReaderActivity.EXTRA_DIASPORA, prefs.location == CalendarLocation.DIASPORA)
            putExtra(TextReaderActivity.EXTRA_ELUL_REF, elul)
            putExtra(TextReaderActivity.EXTRA_ADVANCED_DATE, advancedDate)
            if (segment.isNotEmpty()) putExtra(TextReaderActivity.EXTRA_SEGMENT, segment)
            putStringArrayListExtra(TextReaderActivity.EXTRA_ALIYOT, ArrayList(aliyot))
        }

    fun openHavdalah() = onOpen(TextReaderActivity.havdalahIntent(ctx, prefs.nusach, prefs.language))

    var showCompass by remember { mutableStateOf(false) }
    var showShare by rememberSaveable { mutableStateOf(false) }

    if (showShare) {
        ShareCardSheet(
            from = d.date,
            prefs = prefs,
            onOpenShulTimes = { onOpen(SettingsActivity.newRouteIntent(ctx, "shul_times")) },
            onDismiss = { showShare = false }
        )
    }

    if (showCompass && d.hasLocation) {
        MizrachCompassDialog(
            latitude = d.latitude,
            longitude = d.longitude,
            isHebrew = hebrew,
            onDismiss = { showCompass = false }
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0x66000000)).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onDismiss() },
            Alignment.BottomCenter
        ) {
            Column(
                Modifier.fillMaxWidth().fillMaxHeight(0.68f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(Color(0xE0141414))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) {}
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Text(d.info.hebrewDateString, color = Color.White, fontSize = 22.sp)
                Text("${d.weekday} · ${d.info.gregorianDateString}", color = INACTIVE, fontSize = 13.sp)
                val labels = listOfNotNull(
                    d.info.holidayName,
                    d.info.parshaName?.let { if (hebrew) "פרשת $it" else it },
                    d.info.omerText
                )
                if (labels.isNotEmpty()) {
                    Text(
                        labels.joinToString(" · "), color = ACTIVE_GOLD, fontSize = 14.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                val timeFormat = remember(prefs.zmanimTimeFormat) {
                    SimpleDateFormat(
                        if (prefs.zmanimTimeFormat == com.hebrewcal.data.ZmanimTimeFormat.TWELVE_HOUR) "h:mm a" else "HH:mm",
                        Locale.getDefault()
                    )
                }

                // Shabbat & Chag Highlight Banner; its line carries the share icon when there is one.
                var shareShown = false
                d.shabbatTimes?.let { st ->
                    if (st.isErevShabbat || st.isErevYomTov) {
                        st.candleLighting?.let { cl ->
                            val clStr = timeFormat.format(cl)
                            shareShown = true
                            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    ShabbatTimes.candles(hebrew, st.fromExistingFlame) + " " + ShabbatTimes.formatCandleLighting(hebrew, clStr),
                                    color = ACTIVE_GOLD,
                                    fontSize = 15.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                ShareIcon(hebrew) { showShare = true }
                            }
                        }
                    } else if (st.isShabbat || st.isYomTov) {
                        st.havdalah?.let { hav ->
                            val havStr = timeFormat.format(hav)
                            val rtStr = st.havdalahRt?.let { timeFormat.format(it) }
                            shareShown = true
                            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "🍷 " + ShabbatTimes.formatHavdalah(hebrew, havStr, rtStr) + "  ›",
                                    color = ACTIVE_GOLD,
                                    fontSize = 15.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    modifier = Modifier.weight(1f, fill = false).clickable { openHavdalah() }
                                )
                                ShareIcon(hebrew) { showShare = true }
                            }
                        }
                    } else {
                        // Regular weekday — no Shabbat/Chag banner
                    }
                }
                if (!shareShown) {
                    Text(
                        (if (hebrew) "שיתוף זמני שבת" else "Share Shabbat times") + "  ›",
                        color = ACTIVE_GOLD, fontSize = 14.sp,
                        modifier = Modifier.padding(top = 4.dp).clickable { showShare = true }.padding(vertical = 4.dp)
                    )
                }

                // Celestial Arc & Shaot Zmaniyot card
                d.celestialArc?.let { liveArc(it, d.latitude, d.longitude, hebrew) }?.let { arc ->
                    Spacer(Modifier.height(10.dp))
                    CelestialArcView(
                        arcData = arc,
                        moonInfo = d.moonInfo,
                        birkatHaLevana = d.birkatHaLevana,
                        isHebrew = hebrew,
                        southern = d.latitude < 0,
                        formatTime = { timeFormat.format(it) },
                        onOpenCompass = { showCompass = true },
                        onOpenBirkatHaLevana = {
                            onOpen(reader(
                                "tefillah",
                                com.hebrewcal.data.Tefillot.kiddushLevanaRefs(prefs.nusach)
                                    .joinToString(com.hebrewcal.data.Tefillot.REF_SEPARATOR),
                                if (hebrew) "ברכת הלבנה" else "Birkat HaLevana", false
                            ))
                        }
                    )
                }

                HorizontalDivider(
                    Modifier.padding(vertical = 10.dp),
                    thickness = 0.5.dp, color = Color.White.copy(alpha = 0.15f)
                )

                // The user's picks on today; every segment on any other day (the reader resolves
                // Tanya and Daf for the browsed date itself, so their rows carry no value here).
                val isToday = d.date == java.time.LocalDate.now()
                val learnDate = d.date.toString()
                fun openLearning(pick: LearningPick) = onOpen(
                    reader("learning", "", if (hebrew) pick.labelHe else pick.labelEn, false, d.elulRef ?: "",
                        advancedDate = learnDate, segment = pick.name)
                )
                val dayParsha = d.parsha
                // Parsha and Haftarah share one fetch, so its loading / offline line is shown once.
                var parshaStatusShown = false
                val rows = SegmentPortions.daySheetRows(prefs.orderedPicks(), isToday)
                // The day's own reading and Megillah are not picks: shown whatever the picks, where the
                // Parsha row is (or would be). With Parsha listed they open through its learning reader
                // (which brings the links); otherwise the text opens directly.
                val special = d.special
                @Composable
                fun SpecialRows() {
                    if (special == null) return
                    if (SegmentPortions.hasTodaysReading(special)) {
                        val name = if (hebrew) special.nameHe else special.nameEn
                        LinkRow(if (hebrew) "קריאת היום" else "Today's reading", name) {
                            if (LearningPick.PORTION in rows) openLearning(LearningPick.PORTION)
                            else (special.torah ?: special.maftir)?.let { r ->
                                onOpen(reader("parsha", r.ref, name, false, aliyot = r.aliyot))
                            }
                        }
                    }
                    special.megillah?.let { m ->
                        val title = if (hebrew) m.labelHe else m.labelEn
                        LinkRow(if (hebrew) "מגילה" else "Megillah", title) {
                            onOpen(reader("parsha", SpecialReadings.megillahRef(m.ref), title, false))
                        }
                    }
                }
                val specialAt = SegmentPortions.daySheetSpecialIndex(rows)
                rows.forEachIndexed { index, pick ->
                    if (index == specialAt) SpecialRows()
                    val rowLabel = when (pick) {
                        LearningPick.TEHILIM -> if (hebrew) "תהילים יומי" else "Daily Tehillim"
                        LearningPick.PORTION -> if (hebrew) "פרשה" else "Parsha"
                        LearningPick.HAFTARAH -> if (hebrew) "הפטרה" else "Haftarah"
                        LearningPick.TANYA -> if (hebrew) "תניא" else "Tanya"
                        LearningPick.DAF -> if (hebrew) "דף יומי" else "Daf Yomi"
                    }
                    when (pick) {
                        LearningPick.TEHILIM ->
                            LinkRow(rowLabel, ReaderButtons.tehillimLabel(d.tehillim, hebrew), pick.glyphRes()) { openLearning(pick) }
                        LearningPick.PORTION, LearningPick.HAFTARAH -> when {
                            d.parshaLoading || dayParsha == null -> if (!parshaStatusShown) {
                                parshaStatusShown = true
                                Text(
                                    if (d.parshaLoading) (if (hebrew) "טוען פרשה…" else "Loading parsha…")
                                    else if (hebrew) "אין חיבור לאינטרנט" else "No internet connection",
                                    color = INACTIVE, fontSize = 12.sp
                                )
                            }
                            pick == LearningPick.PORTION ->
                                LinkRow(rowLabel, if (hebrew) dayParsha.nameHe else dayParsha.nameEn, pick.glyphRes()) { openLearning(pick) }
                            else -> SegmentPortions.haftarahLabel(special, dayParsha, hebrew)?.let { h ->
                                LinkRow(rowLabel, h, pick.glyphRes()) { openLearning(pick) }
                            }
                        }
                        LearningPick.TANYA, LearningPick.DAF -> LinkRow(rowLabel, "", pick.glyphRes()) { openLearning(pick) }
                    }
                }
                if (specialAt == rows.size) SpecialRows()
                HorizontalDivider(
                    Modifier.padding(vertical = 10.dp),
                    thickness = 0.5.dp, color = Color.White.copy(alpha = 0.15f)
                )
                // The Siddur list, in two subsections: the prayers the user ticked in Settings → Siddur that apply
                // on this day. Prayers with a time window (services, candles, Havdalah) come from that day's
                // windows; the table texts (Kiddush while one is due, Birkat Hamazon...) from TableTexts.
                val dayWindows = remember(d.date, d.latitude, d.longitude, prefs.location, prefs.candleLightingOffsetMinutes, prefs.havdalahOpinion, prefs.prayerButtons) {
                    if (d.latitude == 0.0 && d.longitude == 0.0) emptyList()
                    else runCatching {
                        val zone = java.util.TimeZone.getDefault()
                        val noon = Date.from(d.date.atTime(12, 0).atZone(zone.toZoneId()).toInstant())
                        PrayerWindows.windowsFor(
                            noon, d.latitude, d.longitude, zone, prefs.location == CalendarLocation.ISRAEL,
                            prefs.candleLightingOffsetMinutes, prefs.havdalahOpinion
                        ).filter { it.button != PrayerButton.KIDDUSH && it.button.key in prefs.prayerButtons }
                            .distinctBy { it.button }
                    }.getOrDefault(emptyList())
                }
                val siddurEnabled = SiddurSection.values().filter { it.key in prefs.siddurSections }.toSet()
                val tableRows = TableTexts.rowsFor(
                    d.shabbatTimes?.takeIf { isToday }, Date(), d.sunrise, d.yomKippur,
                    d.tonightYomTov, d.todayYomTov, d.tonightRoshHashanah, siddurEnabled
                )
                val siddurEntries = (
                    dayWindows.map { w ->
                        val prayer = SiddurPrayer.of(w.button)
                        prayer to {
                            val label = prayer.label(hebrew)
                            val refs = Tefillot.refsFor(w.button, prefs.nusach, w.candleKind, w.serviceDay, w.kiddushKind)
                            onOpen(
                                reader("tefillah", refs.joinToString(Tefillot.REF_SEPARATOR), label, false)
                                    .putExtra(TextReaderActivity.EXTRA_NOTE, TableTexts.noteForPrayer(w.button, w.kiddushKind, prefs.nusach, hebrew))
                            )
                        }
                    } + tableRows.map { kind ->
                        SiddurPrayer.of(kind.section()) to {
                            val label = if (hebrew) kind.labelHe else kind.labelEn
                            val refs = Tefillot.tableRefs(kind, prefs.nusach)
                            onOpen(
                                reader("tefillah", refs.refs.joinToString(Tefillot.REF_SEPARATOR), label, false)
                                    .putExtra(TextReaderActivity.EXTRA_NOTE, TableTexts.noteFor(refs.shownFrom, hebrew))
                            )
                        }
                    }
                ).sortedBy { it.first.ordinal }
                if (siddurEntries.isNotEmpty()) {
                    var siddurOpen by rememberSaveable { mutableStateOf(false) }
                    Row(
                        Modifier.fillMaxWidth().clickable { siddurOpen = !siddurOpen }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_glyph_siddur), null, tint = ACTIVE_GOLD, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (hebrew) "סידור" else "Siddur", color = ACTIVE_GOLD, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(if (siddurOpen) "▾" else if (hebrew) "◂" else "▸", color = ACTIVE_GOLD, fontSize = 14.sp)
                    }
                    if (siddurOpen) SiddurGroup.values().forEach { group ->
                        val inGroup = siddurEntries.filter { it.first.group == group }
                        if (inGroup.isNotEmpty()) {
                            Text(
                                if (hebrew) group.labelHe else group.labelEn,
                                color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                            inGroup.forEach { (prayer, open) -> LinkRow("${prayer.emoji}  ${prayer.label(hebrew)}", "") { open() } }
                        }
                    }
                    HorizontalDivider(
                        Modifier.padding(vertical = 10.dp),
                        thickness = 0.5.dp, color = Color.White.copy(alpha = 0.15f)
                    )
                }
                if (d.personal.isNotEmpty()) {
                    Text(if (hebrew) "תאריכים אישיים" else "Personal dates", color = ACTIVE_GOLD, fontSize = 14.sp)
                    d.personal.forEach {
                        Text(PersonalAgenda.line(it, hebrew), color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(vertical = 3.dp))
                    }
                }
                Text(
                    if (hebrew) "+ הוספת תאריך אישי ביום זה" else "+ Add a personal date on this day",
                    color = ACTIVE_GOLD, fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().clickable {
                        val jd = JewishDate(d.date)
                        onOpen(SettingsActivity.newPersonalDateIntent(ctx, HebrewDay(jd.jewishYear, jd.jewishMonth, jd.jewishDayOfMonth)))
                    }.padding(vertical = 8.dp)
                )
                HorizontalDivider(
                    Modifier.padding(vertical = 10.dp),
                    thickness = 0.5.dp, color = Color.White.copy(alpha = 0.15f)
                )
                if (!d.hasLocation) {
                    Text(
                        if (hebrew) "הגדר עיר בהגדרות לזמני היום" else "Set a city in Settings to see zmanim",
                        color = INACTIVE, fontSize = 12.sp
                    )
                }
                // Plain rows: no past/next highlighting, since this day may not be today.
                // Havdalah's rows open the Havdalah text, like the notification's button.
                d.zmanim.forEach { z ->
                    val havdalah = z.key == com.hebrewcal.data.ZmanimKeys.HAVDALAH || z.key == com.hebrewcal.data.ZmanimKeys.HAVDALAH_RT
                    Row(Modifier.fillMaxWidth().let { if (havdalah) it.clickable { openHavdalah() } else it }.padding(vertical = 3.dp)) {
                        Text(
                            if (hebrew) com.hebrewcal.data.ZmanimKeys.hebrewName(z.key) else z.displayName,
                            color = if (havdalah) ACTIVE_GOLD else INACTIVE, fontSize = 13.sp, modifier = Modifier.weight(1f)
                        )
                        Text(z.timeString + if (havdalah) "  ›" else "", color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareIcon(hebrew: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        androidx.compose.material3.Icon(
            Icons.Default.Share,
            contentDescription = if (hebrew) "שיתוף זמני שבת" else "Share Shabbat times",
            tint = ACTIVE_GOLD,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun LinkRow(label: String, value: String, glyph: Int? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // A learning pick's glyph leads the row (the sheet's layout direction puts it at the line's start),
        // as on the widget and in the notification.
        if (glyph != null) {
            Icon(painterResource(glyph), null, tint = ACTIVE_GOLD, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = ACTIVE_GOLD, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 14.sp)
        Text("  ›", color = ACTIVE_GOLD, fontSize = 16.sp)
    }
}

/**
 * Today's arc, recomputed against the clock. [arc] is a snapshot from when the sheet was
 * built, so on its own the sun lags whenever the sheet is reopened or the app is resumed.
 * This refreshes it immediately each time the screen starts, then on every minute boundary
 * while it stays visible; ticking stops while the app is in the background. Other days have
 * no "now" and are returned unchanged.
 */
@Composable
private fun liveArc(arc: CelestialArcData, lat: Double, lng: Double, hebrew: Boolean): CelestialArcData {
    val owner = LocalLifecycleOwner.current
    val live by produceState(arc, arc, lat, lng, hebrew) {
        if (!arc.isLive) return@produceState
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = Date()
                value = withContext(Dispatchers.Default) {
                    CelestialCalculator.calculate(
                        latitude = lat, longitude = lng,
                        targetDate = arc.sunrise ?: now, currentRealTime = now, isHebrew = hebrew
                    )
                } ?: arc
                delay(60_000L - now.time % 60_000L)
            }
        }
    }
    return live
}
