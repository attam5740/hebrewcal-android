package com.hebrewcal.ui.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.TextPaint
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.hebrewcal.R
import com.hebrewcal.data.AgendaItem
import com.hebrewcal.data.HebrewDateInfo
import com.hebrewcal.data.PersonalAgenda
import com.hebrewcal.data.PersonalLines
import com.hebrewcal.data.LearningItem
import com.hebrewcal.data.LearningItemsFit
import com.hebrewcal.data.LearningPick
import com.hebrewcal.data.ZmanEntry
import com.hebrewcal.data.ZmanimData
import com.hebrewcal.receiver.SilenceReminderReceiver
import com.hebrewcal.ui.calendar.CalendarActivity
import com.hebrewcal.ui.calendar.EXTRA_DATE
import com.hebrewcal.ui.reader.TextReaderActivity
import com.hebrewcal.ui.reader.glyphRes

object LockscreenNotificationBuilder {

    // Channel ID bumped to v3: OxygenOS requires IMPORTANCE_HIGH (4) for lockscreen display.
    // IMPORTANCE_DEFAULT (3) sets mShowBanner=false in OxygenOS and is silently excluded
    // from the lockscreen regardless of VISIBILITY_PUBLIC. Sound/vibration are suppressed
    // at the channel level so HIGH importance is silent-but-visible.
    const val CHANNEL_ID = "hebrew_calendar_lockscreen_v3"
    const val NOTIFICATION_ID = 1001
    /** First of the request codes for learning-item actions; one per [LearningPick] ordinal. */
    const val LEARNING_ACTION_REQUEST_CODE_BASE = 3001
    /** First of the request codes for prayer actions; one per [PrayerButton] ordinal. */
    const val PRAYER_ACTION_REQUEST_CODE_BASE = 3010
    /** One-time reminder alerts for personal dates (ids from [PersonalLines.notificationId]). */
    const val PERSONAL_CHANNEL_ID = "personal_dates"
    /** Personal-date line text and silence-glyph tint (the calendar's personal-date rose). */
    private const val PERSONAL_COLOR = 0xFFE8A0BF.toInt()

    /**
     * Horizontal "chrome" the pill row cannot use, in dp. These are DELIBERATELY
     * CONSERVATIVE ESTIMATES: the notification card margin, the decorated-style
     * icon column and the card's end padding are not readable at runtime, and the
     * custom view's own padding is mirrored here by hand from the layout XML.
     * Over-estimating only trims a little pill text; under-estimating clips the
     * LAST pill (Chitas) off the edge. Calibrate on a device; change only here.
     *
     * Calibrated on a OnePlus Nord 2 (OxygenOS, Android 13, 360dp wide) from a
     * screenshot: the pill row starts 36.7dp from the screen edge and the date text
     * ends 36.7dp from the other edge. The custom view's own padding is 4dp a side
     * (collapsed), so the system contributes 32.7dp a side = 65.4dp in total.
     * There is no decorated icon column on this layout, so the content runs nearly
     * edge to edge. 72 adds ~6.7dp of deliberate safety: the earlier guess of 128
     * left ~74dp of the row unused and needlessly shortened the text.
     */
    private const val CARD_CHROME_DP = 72f
    /**
     * Widest screen width we trust, dp. In landscape, multi-window or on foldables
     * the card is NOT `widthPixels - chrome`, and we cannot read its real width,
     * so the width is capped at a phone-portrait maximum: those cases shorten
     * more rather than clip. Deliberate known limit.
     */
    private const val MAX_SCREEN_WIDTH_DP = 600f
    /** Root padding of notification_hebrew_date.xml (4dp each side). */
    private const val COLLAPSED_LAYOUT_PADDING_DP = 8f
    /** Root side padding of notification_hebrew_date_expanded.xml (4dp each side, as the collapsed layout). */
    private const val EXPANDED_LAYOUT_PADDING_DP = 8f
    /** Pill text sizes, sp (match textSize in the layouts). */
    private const val COLLAPSED_PILL_TEXT_SP = 9f
    private const val EXPANDED_PILL_TEXT_SP = 9f
    /** Pill horizontal padding (left + right) and inter-pill margin, dp (match layouts). */
    private const val COLLAPSED_PILL_PADDING_DP = 22f
    private const val EXPANDED_PILL_PADDING_DP = 22f
    private const val COLLAPSED_PILL_GAP_DP = 6f
    private const val EXPANDED_PILL_GAP_DP = 6f

    /** Glyph size, dp (matches notification_learning_item.xml). */
    private const val GLYPH_DP = 14f
    /** Gap between a glyph and its text, dp (matches the text's marginStart in the item layout). */
    private const val GLYPH_TEXT_GAP_DP = 4f

    private fun learningColor(pick: LearningPick): Int = when (pick) {
        LearningPick.TEHILIM, LearningPick.TANYA, LearningPick.DAF -> 0xFFFFDCB0.toInt()
        LearningPick.PORTION, LearningPick.HAFTARAH -> 0xFFC3F6DF.toInt()
    }

    private fun learningBackground(pick: LearningPick): Int = when (pick) {
        LearningPick.TEHILIM, LearningPick.TANYA, LearningPick.DAF -> R.drawable.bg_pill_tehillim
        LearningPick.PORTION, LearningPick.HAFTARAH -> R.drawable.bg_pill_parsha
    }

    /** Places [items] for one layout: one row when [twoRows] is false, else wrapping to a second. */
    private fun fitItems(
        context: Context,
        items: List<LearningItem>,
        twoRows: Boolean,
        textSizeSp: Float,
        layoutPaddingDp: Float,
        pillPaddingDp: Float,
        gapDp: Float
    ): List<LearningItemsFit.Placed> {
        val metrics = context.resources.displayMetrics
        val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeSp, metrics)
        }
        fun dp(v: Float) = v * metrics.density
        // Each item carries a trailing margin of one gap (also the last), so it comes off the budget.
        val budget = minOf(metrics.widthPixels.toFloat(), dp(MAX_SCREEN_WIDTH_DP)) - dp(CARD_CHROME_DP + layoutPaddingDp + gapDp)
        val glyphPx = dp(GLYPH_DP + pillPaddingDp)
        return if (twoRows) LearningItemsFit.expanded(items, budget, glyphPx, dp(gapDp), dp(GLYPH_TEXT_GAP_DP)) { paint.measureText(it) }
        else LearningItemsFit.collapsed(items, budget, glyphPx, dp(gapDp), dp(GLYPH_TEXT_GAP_DP)) { paint.measureText(it) }
    }

    /** One item's RemoteViews: glyph, optional text, pill background, and a click that opens its segment. */
    private fun itemView(
        context: Context, placed: LearningItemsFit.Placed, vertPaddingDp: Float,
        onClick: PendingIntent
    ): RemoteViews {
        val view = RemoteViews(context.packageName, R.layout.notification_learning_item)
        val color = learningColor(placed.pick)
        view.setImageViewResource(R.id.iv_learn_glyph, placed.pick.glyphRes())
        view.setInt(R.id.iv_learn_glyph, "setColorFilter", color)
        if (placed.text != null) {
            view.setTextViewText(R.id.tv_learn_ref, placed.text)
            view.setInt(R.id.tv_learn_ref, "setTextColor", color)
            view.setViewVisibility(R.id.tv_learn_ref, android.view.View.VISIBLE)
        } else {
            view.setViewVisibility(R.id.tv_learn_ref, android.view.View.GONE)
        }
        view.setInt(R.id.learn_item, "setBackgroundResource", learningBackground(placed.pick))
        val d = context.resources.displayMetrics.density
        view.setViewPadding(R.id.learn_item, (11 * d).toInt(), (vertPaddingDp * d).toInt(), (11 * d).toInt(), (vertPaddingDp * d).toInt())
        view.setOnClickPendingIntent(R.id.learn_item, onClick)
        return view
    }

    /** A time-limited prayer shortcut shown as a standard notification action. */
    data class PrayerAction(
        val key: String, val label: String, val title: String, val ref: String, val requestCode: Int,
        /** The reader's grey note (a text shown from another nusach); null for none. */
        val note: String? = null
    )

    fun createNotificationChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Hebrew Calendar",
            NotificationManager.IMPORTANCE_HIGH   // OxygenOS requires HIGH to set mShowBanner=true
        ).apply {
            description = "Hebrew date and zmanim on lockscreen"
            setShowBadge(false)
            setSound(null, null)          // silent — no alert sound despite HIGH importance
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)            // show through Bedtime/DND if user grants policy access
        }
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    /** The "Personal dates" channel, named in the app language (re-creating it only updates the name). */
    fun createPersonalDatesChannel(context: Context, hebrew: Boolean) {
        val channel = NotificationChannel(
            PERSONAL_CHANNEL_ID,
            if (hebrew) "תאריכים אישיים" else "Personal dates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = if (hebrew) "תזכורות ליארצייט, ימי הולדת וימי נישואין" else "Reminders for yahrzeits, birthdays and anniversaries"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Opens the day sheet for [item]'s date; one request code (and data URI) per occurrence. */
    private fun openDayIntent(context: Context, item: AgendaItem): PendingIntent {
        val intent = Intent(context, CalendarActivity::class.java).apply {
            putExtra(EXTRA_DATE, item.date.toString())
            data = android.net.Uri.parse("hebrewcal://personal/open/${item.key}")
        }
        return PendingIntent.getActivity(
            context, PersonalLines.notificationId(item.key), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Silences [item]'s reminder via [SilenceReminderReceiver]; one request code per occurrence. */
    fun silenceIntent(context: Context, item: AgendaItem): PendingIntent {
        val intent = Intent(context, SilenceReminderReceiver::class.java).apply {
            action = SilenceReminderReceiver.ACTION_SILENCE
            putExtra(SilenceReminderReceiver.EXTRA_KEY, item.key)
            data = android.net.Uri.parse("hebrewcal://personal/silence/${item.key}")
        }
        return PendingIntent.getBroadcast(
            context, PersonalLines.notificationId(item.key), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** The one-time alert when [item]'s reminder period starts (or on the day, for a same-day reminder). */
    fun buildPersonalAlert(context: Context, item: AgendaItem, hebrew: Boolean): Notification {
        val line = PersonalAgenda.line(item, hebrew)
        return NotificationCompat.Builder(context, PERSONAL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_star_of_david)
            // A short title, the reminder as the body: Android shows both, so the line must not be both.
            .setContentTitle(if (hebrew) "תאריך אישי" else "Personal date")
            .setContentText(line)
            .setStyle(NotificationCompat.BigTextStyle().bigText(line))
            .setContentIntent(openDayIntent(context, item))
            .setAutoCancel(true)
            .setColor(PERSONAL_COLOR)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .apply {
                if (PersonalLines.silenceable(item)) {
                    addAction(R.drawable.ic_bell_off, if (hebrew) "השתק" else "Silence", silenceIntent(context, item))
                }
            }
            .build()
    }

    /** One personal line: its text (tap opens that day), and the silence button for an advance reminder. */
    private fun personalLineView(context: Context, text: String, item: AgendaItem?, hebrew: Boolean): RemoteViews {
        val view = RemoteViews(context.packageName, R.layout.notification_personal_line)
        view.setTextViewText(R.id.tv_personal_text, text)
        view.setInt(R.id.tv_personal_text, "setTextColor", PERSONAL_COLOR)
        if (item != null) view.setOnClickPendingIntent(R.id.tv_personal_text, openDayIntent(context, item))
        if (item != null && PersonalLines.silenceable(item)) {
            view.setInt(R.id.btn_personal_silence, "setColorFilter", PERSONAL_COLOR)
            view.setContentDescription(R.id.btn_personal_silence, if (hebrew) "השתק" else "Silence")
            view.setOnClickPendingIntent(R.id.btn_personal_silence, silenceIntent(context, item))
            view.setViewVisibility(R.id.btn_personal_silence, android.view.View.VISIBLE)
        } else {
            view.setViewVisibility(R.id.btn_personal_silence, android.view.View.GONE)
        }
        return view
    }

    fun build(
        context: Context,
        dateInfo: HebrewDateInfo,
        zmanimData: ZmanimData?,
        showZmanim: Boolean,
        showGregorian: Boolean,
        showParsha: Boolean,
        showOmer: Boolean = true,
        /** The learning picks in pick order, each with today's reference (null = glyph only). */
        learningItems: List<LearningItem> = emptyList(),
        diaspora: Boolean = true,
        languageName: String = "ENGLISH",
        shabbatTimes: com.hebrewcal.data.ShabbatTimesResult? = null,
        showShabbatBanner: Boolean = true,
        timeFormat: com.hebrewcal.data.ZmanimTimeFormat = com.hebrewcal.data.ZmanimTimeFormat.TWELVE_HOUR,
        /** Prayers whose time window is open now (see PrayerWindows). */
        prayerActions: List<PrayerAction> = emptyList(),
        /** Nightfall-advanced civil date (ISO-8601) the learning reader should show. */
        chitasAdvancedDate: String = "",
        /** Today's personal dates and reminders, in date order (PersonalAgenda.items). */
        personal: List<AgendaItem> = emptyList()
    ): Notification {
        val contentIntent = Intent(context, CalendarActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 0, contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Use custom RemoteViews for rich lockscreen layout
        val remoteViews = RemoteViews(context.packageName, R.layout.notification_hebrew_date)
        val expandedViews = RemoteViews(context.packageName, R.layout.notification_hebrew_date_expanded)

        val omerText = if (showOmer && dateInfo.omerDay > 0) dateInfo.omerText else null

        val isHeb = languageName == "HEBREW"
        val nowMs = System.currentTimeMillis()
        val shabbatBannerText: String? = if (showShabbatBanner)
            com.hebrewcal.data.ShabbatBanner.text(shabbatTimes, nowMs, isHeb, timeFormat)
        else null

        val primaryHolidayText = shabbatBannerText
            ?: dateInfo.holidayName
            ?: if (dateInfo.isShabbat) "שַׁבָּת"
            else omerText ?: ""

        // --- Collapsed view ---
        // Personal dates share the one holiday/omer line (never a new row, so the learning pills stay):
        // "<personal> · <holiday>" for today's/tonight's date, else "<holiday> · <reminders>", one line, ellipsized.
        remoteViews.setTextViewText(R.id.tv_hebrew_date, dateInfo.hebrewDateString)
        remoteViews.setTextViewText(R.id.tv_holiday, PersonalLines.collapsedLine(primaryHolidayText, personal, isHeb))
        if (personal.isNotEmpty()) {
            remoteViews.setInt(R.id.tv_holiday, "setMaxLines", 1)
            // Rose when the line is personal only; a combined line keeps the holiday gold.
            if (primaryHolidayText.isBlank()) remoteViews.setInt(R.id.tv_holiday, "setTextColor", PERSONAL_COLOR)
        }
        if (showGregorian) {
            remoteViews.setTextViewText(R.id.tv_gregorian, dateInfo.gregorianDateString)
            remoteViews.setViewVisibility(R.id.tv_gregorian, android.view.View.VISIBLE)
        } else {
            remoteViews.setViewVisibility(R.id.tv_gregorian, android.view.View.GONE)
        }

        // Highlight next zman in collapsed view
        val nextZman = zmanimData?.entries?.firstOrNull { it.isNext }
        if (showZmanim && nextZman != null) {
            val nextLine = if (isHeb) {
                "◀ ${com.hebrewcal.data.ZmanimKeys.hebrewName(nextZman.key)}  ${com.hebrewcal.data.ShabbatTimes.ltr(nextZman.timeString)}"
            } else {
                "▶ ${nextZman.displayName}  ${nextZman.timeString}"
            }
            remoteViews.setTextViewText(R.id.tv_next_zman, nextLine)
            remoteViews.setViewVisibility(R.id.tv_next_zman, android.view.View.VISIBLE)
        } else {
            remoteViews.setViewVisibility(R.id.tv_next_zman, android.view.View.GONE)
        }

        // --- Expanded view ---
        expandedViews.setTextViewText(R.id.tv_hebrew_date_exp, dateInfo.hebrewDateString)
        expandedViews.setTextViewText(R.id.tv_holiday_exp, primaryHolidayText)
        if (showGregorian) {
            expandedViews.setTextViewText(R.id.tv_gregorian_exp, dateInfo.gregorianDateString)
            expandedViews.setViewVisibility(R.id.tv_gregorian_exp, android.view.View.VISIBLE)
        } else {
            expandedViews.setViewVisibility(R.id.tv_gregorian_exp, android.view.View.GONE)
        }

        if (showParsha && dateInfo.parshaName != null) {
            expandedViews.setTextViewText(R.id.tv_parsha_exp, dateInfo.parshaName)
            expandedViews.setViewVisibility(R.id.tv_parsha_exp, android.view.View.VISIBLE)
        } else {
            expandedViews.setViewVisibility(R.id.tv_parsha_exp, android.view.View.GONE)
        }

        if (omerText != null) {
            expandedViews.setTextViewText(R.id.tv_omer_exp, omerText)
            expandedViews.setViewVisibility(R.id.tv_omer_exp, android.view.View.VISIBLE)
        } else {
            expandedViews.setViewVisibility(R.id.tv_omer_exp, android.view.View.GONE)
        }

        // Personal dates: up to three lines in date order, then "+N more".
        expandedViews.removeAllViews(R.id.ll_personal_exp)
        if (personal.isNotEmpty()) {
            val shown = PersonalLines.list(personal, PersonalLines.NOTIFICATION_MAX)
            expandedViews.setInt(
                R.id.ll_personal_exp, "setLayoutDirection",
                if (isHeb) android.view.View.LAYOUT_DIRECTION_RTL else android.view.View.LAYOUT_DIRECTION_LTR
            )
            shown.items.forEach { expandedViews.addView(R.id.ll_personal_exp, personalLineView(context, PersonalAgenda.line(it, isHeb), it, isHeb)) }
            if (shown.more > 0) {
                expandedViews.addView(R.id.ll_personal_exp, personalLineView(context, PersonalLines.moreText(shown.more, isHeb), null, isHeb))
            }
            expandedViews.setViewVisibility(R.id.ll_personal_exp, android.view.View.VISIBLE)
        } else {
            expandedViews.setViewVisibility(R.id.ll_personal_exp, android.view.View.GONE)
        }

        // Zmanim list in expanded view
        if (showZmanim && zmanimData != null && zmanimData.entries.isNotEmpty()) {
            expandedViews.setViewVisibility(R.id.ll_zmanim_container, android.view.View.VISIBLE)
            expandedViews.removeAllViews(R.id.ll_zmanim_col0)
            expandedViews.removeAllViews(R.id.ll_zmanim_col1)
            zmanimData.entries.forEachIndexed { index, entry ->
                val rowView = RemoteViews(context.packageName, if (isHeb) R.layout.item_zman_row_rtl else R.layout.item_zman_row)
                val name = com.hebrewcal.data.ZmanimKeys.shortName(entry.key, isHeb)
                rowView.setTextViewText(R.id.tv_zman_name, name)
                rowView.setTextViewText(R.id.tv_zman_time, entry.timeString)

                // setAlpha via setFloat is blocked by OxygenOS RemoteViews policy;
                // use setTextColor with ARGB values to achieve the same dimming effect.
                val textColor = when {
                    entry.isNext -> 0xFFCCCCCC.toInt()
                    entry.isPast -> 0xFF525252.toInt()
                    else         -> 0xFF999999.toInt()
                }
                rowView.setInt(R.id.tv_zman_name, "setTextColor", textColor)
                rowView.setInt(R.id.tv_zman_time, "setTextColor", textColor)

                if (entry.isNext) {
                    rowView.setTextViewText(R.id.tv_zman_name, if (isHeb) "◀ $name" else "▶ $name")
                }
                // Hebrew reads right to left, so the first zman goes in the right-hand column.
                val firstCol = (index % 2 == 0) != isHeb
                expandedViews.addView(if (firstCol) R.id.ll_zmanim_col0 else R.id.ll_zmanim_col1, rowView)
            }
        } else {
            expandedViews.setViewVisibility(R.id.ll_zmanim_container, android.view.View.GONE)
        }

        // Learning items — glyph + today's reference, drawn inside the custom layout with our
        // own bright pills (system addAction pills are OEM-recolored and ignore setColor).
        val anyReaderButton = learningItems.isNotEmpty()
        val pendingFor = learningItems.associate { item ->
            val intent = Intent(context, TextReaderActivity::class.java).apply {
                putExtra(TextReaderActivity.EXTRA_MODE, "learning")
                putExtra(TextReaderActivity.EXTRA_SEGMENT, item.pick.name)
                putExtra(TextReaderActivity.EXTRA_DIASPORA, diaspora)
                putExtra(TextReaderActivity.EXTRA_LANG, languageName)
                putExtra(TextReaderActivity.EXTRA_NIKKUD, true)
                putExtra(TextReaderActivity.EXTRA_TEAMIM, false)
                putExtra(TextReaderActivity.EXTRA_ADVANCED_DATE, chitasAdvancedDate)
                data = android.net.Uri.parse("hebrewcal://reader/learning/${item.pick.name}")
            }
            item.pick to PendingIntent.getActivity(
                context, LEARNING_ACTION_REQUEST_CODE_BASE + item.pick.ordinal, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        // Hebrew reads right to left whatever the system locale: the row starts on the right.
        val rowDirection = if (isHeb) android.view.View.LAYOUT_DIRECTION_RTL else android.view.View.LAYOUT_DIRECTION_LTR
        if (anyReaderButton) {
            val collapsedItems = fitItems(
                context, learningItems, false,
                COLLAPSED_PILL_TEXT_SP, COLLAPSED_LAYOUT_PADDING_DP, COLLAPSED_PILL_PADDING_DP, COLLAPSED_PILL_GAP_DP
            )
            remoteViews.setInt(R.id.ll_learn_c, "setLayoutDirection", rowDirection)
            collapsedItems.forEach { remoteViews.addView(R.id.ll_learn_c, itemView(context, it, 4f, pendingFor.getValue(it.pick))) }
            val expandedItems = fitItems(
                context, learningItems, true,
                EXPANDED_PILL_TEXT_SP, EXPANDED_LAYOUT_PADDING_DP, EXPANDED_PILL_PADDING_DP, EXPANDED_PILL_GAP_DP
            )
            expandedViews.setInt(R.id.ll_learn_row1, "setLayoutDirection", rowDirection)
            expandedViews.setInt(R.id.ll_learn_row2, "setLayoutDirection", rowDirection)
            expandedItems.forEach {
                expandedViews.addView(
                    if (it.row == 0) R.id.ll_learn_row1 else R.id.ll_learn_row2,
                    itemView(context, it, 6f, pendingFor.getValue(it.pick))
                )
            }
            expandedViews.setViewVisibility(
                R.id.ll_learn_row2,
                if (expandedItems.any { it.row == 1 }) android.view.View.VISIBLE else android.view.View.GONE
            )
        }
        // Time-limited prayers (Havdalah, candle lighting, ...) are standard notification
        // actions below the content, so the reader pills stay as they are.
        val prayerNotificationActions = prayerActions.map { p ->
            val intent = Intent(context, TextReaderActivity::class.java).apply {
                putExtra(TextReaderActivity.EXTRA_MODE, "tefillah")
                putExtra(TextReaderActivity.EXTRA_REF, p.ref)
                putExtra(TextReaderActivity.EXTRA_TITLE, p.title)
                putExtra(TextReaderActivity.EXTRA_LANG, languageName)
                putExtra(TextReaderActivity.EXTRA_NIKKUD, true)
                putExtra(TextReaderActivity.EXTRA_TEAMIM, false)
                p.note?.let { putExtra(TextReaderActivity.EXTRA_NOTE, it) }
                data = android.net.Uri.parse("hebrewcal://reader/prayer/${p.key}")
            }
            val pi = PendingIntent.getActivity(
                context, p.requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            NotificationCompat.Action.Builder(0, p.label, pi).build()
        }
        expandedViews.setViewVisibility(
            R.id.ll_reader_buttons,
            if (anyReaderButton) android.view.View.VISIBLE else android.view.View.GONE
        )
        remoteViews.setViewVisibility(
            R.id.ll_learn_c,
            if (anyReaderButton) android.view.View.VISIBLE else android.view.View.GONE
        )
        if (anyReaderButton) {
            // Collapsed height budget fits ~2 content rows; keep date + pills (+ holiday)
            // and defer the Gregorian and zman lines to the expanded view.
            remoteViews.setViewVisibility(R.id.tv_gregorian, android.view.View.GONE)
            remoteViews.setViewVisibility(R.id.tv_next_zman, android.view.View.GONE)
        }

        // Build a sub-text for standard lockscreen fallback (shown when custom view isn't rendered)
        val subText = listOfNotNull(
            shabbatBannerText ?: dateInfo.holidayName,
            dateInfo.parshaName,
            PersonalAgenda.collapsedSummary(personal, isHeb)
        ).joinToString(" · ").ifEmpty { dateInfo.gregorianDateString }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_star_of_david)
            .setContentTitle(dateInfo.hebrewDateString.ifEmpty { "Hebrew Calendar" })
            .setContentText(subText)
            .setCustomContentView(remoteViews)
            .setCustomBigContentView(expandedViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            // Gold accent: OEM skins (incl. OxygenOS) tint action pills / small icon with
            // this color, giving the reader buttons real contrast against the shade.
            .setColor(0xFFD4AF37.toInt())
            .apply { prayerNotificationActions.forEach { addAction(it) } }
            .build()
    }
}
