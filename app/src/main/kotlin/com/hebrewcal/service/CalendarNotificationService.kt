package com.hebrewcal.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.glance.appwidget.updateAll
import com.hebrewcal.data.*
import com.hebrewcal.receiver.ZmanAlarmReceiver
import com.hebrewcal.ui.notification.LockscreenNotificationBuilder
import com.hebrewcal.ui.widget.HebrewDateWidget
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.*

class CalendarNotificationService : Service() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> /* keep service alive */ }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob() + exceptionHandler)
    private val calRepo = HebrewCalendarRepository()
    private val zmanimRepo = ZmanimRepository()
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try {
            LockscreenNotificationBuilder.createNotificationChannel(this)
            val placeholder = LockscreenNotificationBuilder.build(
                this,
                HebrewDateInfo("", "", null, null, false, 0, "", 0),
                null, false, true, true
            )
            // Android 14+ requires the foreground service type passed explicitly to startForeground.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    LockscreenNotificationBuilder.NOTIFICATION_ID,
                    placeholder,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(LockscreenNotificationBuilder.NOTIFICATION_ID, placeholder)
            }
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed", e)
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        refreshAndSchedule()
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        scheduleRestartAlarm()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        scheduleRestartAlarm()
        super.onTaskRemoved(rootIntent)
    }

    /**
     * The notification's items: each picked segment with today's reference. Fetches are cached per
     * date; a segment whose data is unavailable (offline, no haftarah) shows its glyph only.
     */
    private suspend fun learningItemsFor(
        prefs: UserPreferences, dateInfo: HebrewDateInfo, advanced: java.time.LocalDate, hebrew: Boolean
    ): List<LearningItem> {
        val picks = prefs.orderedPicks()
        if (picks.isEmpty()) return emptyList()
        val repo = SefariaRepository(applicationContext)
        val diaspora = prefs.location == CalendarLocation.DIASPORA
        // The fetches get a time limit so a slow network never holds up the notification; on a timeout
        // the network-backed segments show their glyph only.
        val fetched = withTimeoutOrNull(FETCH_TIMEOUT_MS) {
            val weekly = if (LearningPick.PORTION in picks || LearningPick.HAFTARAH in picks)
                repo.parshaFor(ChitasSchedule.parshaDateFor(advanced), diaspora).getOrNull() else null
            val daily = if (LearningPick.TANYA in picks || LearningPick.DAF in picks)
                repo.dayFor(advanced, diaspora).getOrNull() else null
            val tomorrow = if (LearningPick.TANYA in picks && !daily?.tanyaRef.isNullOrBlank())
                repo.dayFor(advanced.plusDays(1), diaspora).getOrNull() else null
            Triple(weekly, daily, tomorrow)
        }
        val (weekly, daily, tomorrow) = fetched ?: Triple(null, null, null)
        return picks.map { pick ->
            val reference = try {
                if (pick == LearningPick.TEHILIM) {
                    ReaderButtons.tehillimSpec(
                        TehillimSchedule.portionFor(dateInfo.hebrewDayNumber, dateInfo.daysInMonth), hebrew
                    )
                } else {
                    val portion = SegmentPortions.portion(
                        pick, advanced, dateInfo.hebrewDayNumber, dateInfo.daysInMonth,
                        weekly, daily, tomorrow, "", hebrew,
                        israel = prefs.location == CalendarLocation.ISRAEL, nusach = prefs.nusach
                    )
                    LearningItems.referenceFor(pick, portion, hebrew)
                }
            } catch (e: Exception) { Log.w(TAG, "non-fatal", e); null }
            LearningItem(pick, reference)
        }
    }

    /**
     * Posts the one-time alert for each reminder that is due and not yet alerted, marking each alerted
     * right after posting. Without notification permission (Android 13+) nothing is posted or marked, so
     * the alert still comes once the permission is granted, while the reminder window lasts.
     */
    private suspend fun postPersonalAlerts(
        prefsRepo: UserPreferencesRepository, items: List<AgendaItem>, alerted: Set<String>, hebrew: Boolean
    ) {
        // Created (or renamed to the app language) on every refresh, beside the persistent channel's onCreate.
        LockscreenNotificationBuilder.createPersonalDatesChannel(applicationContext, hebrew)
        val due = PersonalAgenda.alertsDue(items, alerted)
        if (due.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val nm = NotificationManagerCompat.from(applicationContext)
        for (item in due) {
            // Post and mark as one step: a newer refresh cancels this job, and a cancel between the two
            // would post the same alert again next time.
            withContext(NonCancellable) {
                try {
                    nm.notify(PersonalLines.notificationId(item.key), LockscreenNotificationBuilder.buildPersonalAlert(applicationContext, item, hebrew))
                    prefsRepo.markAlerted(item.key)
                } catch (e: SecurityException) { Log.w(TAG, "alert not posted", e) }
            }
        }
    }

    private fun scheduleRestartAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(applicationContext, ZmanAlarmReceiver::class.java).apply {
            action = ZmanAlarmReceiver.ACTION_SERVICE_RESTART
        }
        val pi = PendingIntent.getBroadcast(
            applicationContext,
            RESTART_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + RESTART_DELAY_MS,
                pi
            )
        } catch (e: Exception) { Log.w(TAG, "non-fatal", e) }
    }

    private fun refreshAndSchedule() {
        // A newer refresh replaces an older one still running, so stale data never wins.
        job?.cancel()
        job = scope.launch {
            try {
                val prefsRepo = UserPreferencesRepository(applicationContext)
                val prefs = prefsRepo.preferences.first()

                val (lat, lng) = resolveLocation(prefs)
                val now = Date()
                val timeZone = TimeZone.getDefault()

                // Today's tzet hakochavim, used so the Hebrew date rolls at nightfall
                // (halachically correct) rather than at civil midnight. Null when no
                // location is available — falls back to civil-midnight rollover.
                val tzetToday = try {
                    zmanimRepo.getTzetHakochavim(lat, lng, timeZone, now)
                } catch (e: Exception) { Log.w(TAG, "non-fatal", e); null }

                val dateInfo = try {
                    calRepo.getDateInfo(
                        date                 = now,
                        language             = prefs.language,
                        location             = prefs.location,
                        showParshaOnWeekdays = prefs.showParshaOnWeekdays,
                        advanceAfter         = tzetToday,
                        fastTimes            = { kind, date ->
                            zmanimRepo.getFastTimes(kind, lat, lng, timeZone, date)?.let {
                                FastSchedule.label(zmanimRepo.formatTime(it.begin, prefs.zmanimTimeFormat),
                                                   zmanimRepo.formatTime(it.end, prefs.zmanimTimeFormat))
                            }
                        }
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "date info failed, blank notification content", e)
                    HebrewDateInfo("", "", null, null, false, 0, "", 0)
                }

                val isIsrael = prefs.location == CalendarLocation.ISRAEL
                val shabbatTimes = if (lat != 0.0 && lng != 0.0) {
                    try {
                        ShabbatTimes.calculate(
                            date                        = now,
                            latitude                    = lat,
                            longitude                   = lng,
                            timeZone                    = timeZone,
                            israel                      = isIsrael,
                            candleLightingOffsetMinutes = prefs.candleLightingOffsetMinutes,
                            havdalahOpinion             = prefs.havdalahOpinion
                        )
                    } catch (e: Exception) { Log.w(TAG, "non-fatal", e); null }
                } else null

                val zmanimData = if (prefs.showZmanim && lat != 0.0 && lng != 0.0) {
                    try {
                        zmanimRepo.getZmanim(
                            latitude                    = lat,
                            longitude                   = lng,
                            timeZone                    = timeZone,
                            date                        = now,
                            selectedZmanim              = prefs.selectedZmanim,
                            timeFormat                  = prefs.zmanimTimeFormat,
                            israel                      = isIsrael,
                            candleLightingOffsetMinutes = prefs.candleLightingOffsetMinutes,
                            havdalahOpinion             = prefs.havdalahOpinion
                        )
                    } catch (e: Exception) { Log.w(TAG, "non-fatal", e); null }
                } else null

                val hebrew = prefs.language == CalendarLanguage.HEBREW
                // Same nightfall rule as getDateInfo: from tzet onward the Hebrew day is tomorrow's.
                val chitasAdvancedDate = chitasAdvancedDate(now, timeZone, tzetToday)
                val learningItems = learningItemsFor(
                    prefs, dateInfo, java.time.LocalDate.parse(chitasAdvancedDate), hebrew
                )

                // Personal dates: civil today; a yahrzeit "begins tonight" once tzet has passed.
                val personal = try {
                    PersonalAgenda.items(
                        prefs.personalDates, java.time.LocalDate.now(),
                        tzetToday != null && !now.before(tzetToday), prefs.silenced
                    )
                } catch (e: Exception) { Log.w(TAG, "non-fatal", e); emptyList() }
                try { postPersonalAlerts(prefsRepo, personal, prefs.alerted, hebrew) } catch (e: Exception) { Log.w(TAG, "non-fatal", e) }

                val prayers = try {
                    PrayerWindows.status(
                        now, lat, lng, timeZone, isIsrael,
                        prefs.candleLightingOffsetMinutes, prefs.havdalahOpinion,
                        if (!prefs.prayerButtonsOn) emptySet()
                        else PrayerButton.values().filter { it.key in prefs.prayerButtons }.toSet()
                    )
                } catch (e: Exception) { Log.w(TAG, "non-fatal", e); null }
                val hebrewUi = prefs.language == CalendarLanguage.HEBREW
                val prayerActions = PrayerWindows.shown(prayers?.active.orEmpty()).map { w ->
                    val (he, en, icon) = when (w.button) {
                        PrayerButton.BIRCHOT_HASHACHAR -> Triple("ברכות השחר", "Morning Blessings", "🌅")
                        PrayerButton.SHACHARIT -> Triple("שחרית", "Shacharit", "☀️")
                        PrayerButton.MINCHA -> Triple("מנחה", "Mincha", "🌇")
                        PrayerButton.ARVIT -> Triple("ערבית", "Arvit", "🌃")
                        PrayerButton.CANDLE_LIGHTING -> Triple("הדלקת נרות", "Candle Lighting", "🕯️")
                        PrayerButton.HAVDALAH -> Triple("הבדלה", "Havdalah", "🍷")
                        PrayerButton.KIDDUSH -> Triple("קידוש", "Kiddush", "🍷")
                        PrayerButton.SHEMA_AL_HAMITA -> Triple("קריאת שמע על המיטה", "Bedtime Shema", "🌙")
                    }
                    val title = if (hebrewUi) he else en
                    LockscreenNotificationBuilder.PrayerAction(
                        key = w.button.key, label = "$icon $title", title = title,
                        ref = Tefillot.refsFor(w.button, prefs.nusach, w.candleKind, w.serviceDay, w.kiddushKind).joinToString(Tefillot.REF_SEPARATOR),
                        requestCode = LockscreenNotificationBuilder.PRAYER_ACTION_REQUEST_CODE_BASE + w.button.ordinal,
                        note = TableTexts.noteForPrayer(w.button, w.kiddushKind, prefs.nusach, hebrewUi)
                    )
                }

                val notification = LockscreenNotificationBuilder.build(
                    context             = applicationContext,
                    dateInfo            = dateInfo,
                    zmanimData          = zmanimData,
                    showZmanim          = prefs.showZmanim,
                    showGregorian       = prefs.showGregorianDate,
                    showParsha          = prefs.showParsha,
                    showOmer            = prefs.showOmer,
                    learningItems       = learningItems,
                    chitasAdvancedDate  = chitasAdvancedDate,
                    diaspora            = prefs.location == CalendarLocation.DIASPORA,
                    languageName        = prefs.language.name,
                    shabbatTimes        = shabbatTimes,
                    showShabbatBanner   = prefs.showShabbatBanner,
                    timeFormat          = prefs.zmanimTimeFormat,
                    prayerActions       = prayerActions,
                    personal            = personal
                )
                NotificationManagerCompat.from(applicationContext)
                    .notify(LockscreenNotificationBuilder.NOTIFICATION_ID, notification)

                // Redraw the home-screen widget. Glance's updateAll triggers
                // provideGlance() on every active instance, which re-reads Date()
                // and renders the (now halachically advanced) Hebrew date.
                try {
                    HebrewDateWidget().updateAll(applicationContext)
                    com.hebrewcal.ui.widget.CalendarMonthWidget().updateAll(applicationContext)
                } catch (e: Exception) { Log.w(TAG, "widget update skipped", e) }

                if (prefs.showZmanim && lat != 0.0 && lng != 0.0) {
                    try { scheduleZmanAlarms(lat, lng, prefs) } catch (e: Exception) { Log.w(TAG, "non-fatal", e) }
                } else {
                    try { cancelZmanAlarms(getSystemService(Context.ALARM_SERVICE) as AlarmManager) } catch (e: Exception) { Log.w(TAG, "non-fatal", e) }
                }
                try { scheduleMidnightAlarm() } catch (e: Exception) { Log.w(TAG, "non-fatal", e) }
                try { scheduleWidgetTzetAlarm(lat, lng, timeZone, now, tzetToday) } catch (e: Exception) { Log.w(TAG, "non-fatal", e) }
                // Show or hide prayer buttons exactly when a window opens or closes.
                prayers?.nextChange?.let { at ->
                    try { scheduleRefreshAt(at, PRAYER_ALARM_REQUEST_CODE) } catch (e: Exception) { Log.w(TAG, "non-fatal", e) }
                }
                // Flip the Shabbat banner at candle lighting and at Havdalah.
                listOfNotNull(shabbatTimes?.candleLighting, shabbatTimes?.havdalah)
                    .filter { it.after(now) }.minOrNull()?.let { at ->
                        try { scheduleRefreshAt(at, SHABBAT_ALARM_REQUEST_CODE) } catch (e: Exception) { Log.w(TAG, "non-fatal", e) }
                    }
            } catch (e: Exception) {
                // Outer guard — service stays alive even if everything above fails
                Log.e(TAG, "refresh failed; notification left stale", e)
            }
        }
    }

    private fun resolveLocation(prefs: UserPreferences): Pair<Double, Double> {
        // Always use the stored city coordinates. In GPS mode the user taps "Detect Nearest
        // City" in Settings which resolves GPS → nearest city and saves it to manual prefs.
        // Doing live GPS here in the background is unreliable on OEM ROMs (OPPO, etc.).
        return Pair(prefs.zmanimManualLat, prefs.zmanimManualLng)
    }

    private fun scheduleZmanAlarms(lat: Double, lng: Double, prefs: UserPreferences) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // Cancel any existing zman alarms
        cancelZmanAlarms(alarmManager)

        val futureTimes = zmanimRepo.getFutureZmanimTimes(
            latitude                    = lat,
            longitude                   = lng,
            timeZone                    = TimeZone.getDefault(),
            date                        = Date(),
            selectedZmanim              = prefs.selectedZmanim,
            israel                      = prefs.location == CalendarLocation.ISRAEL,
            candleLightingOffsetMinutes = prefs.candleLightingOffsetMinutes,
            havdalahOpinion             = prefs.havdalahOpinion
        )

        futureTimes.forEachIndexed { index, (key, time) ->
            val intent = Intent(applicationContext, ZmanAlarmReceiver::class.java).apply {
                action = ZmanAlarmReceiver.ACTION_ZMAN_TRANSITION
                putExtra(ZmanAlarmReceiver.EXTRA_ZMAN_KEY, key)
            }
            val pi = PendingIntent.getBroadcast(
                applicationContext,
                ZMAN_ALARM_BASE_REQUEST_CODE + index,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    time.time,
                    pi
                )
            } catch (e: SecurityException) {
                // SCHEDULE_EXACT_ALARM not granted — fall back to inexact
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.time, pi)
            }
        }
    }

    private fun cancelZmanAlarms(alarmManager: AlarmManager) {
        for (i in 0 until 20) {
            val intent = Intent(applicationContext, ZmanAlarmReceiver::class.java).apply {
                action = ZmanAlarmReceiver.ACTION_ZMAN_TRANSITION
            }
            val pi = PendingIntent.getBroadcast(
                applicationContext,
                ZMAN_ALARM_BASE_REQUEST_CODE + i,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            pi?.let { alarmManager.cancel(it) }
        }
    }

    private fun scheduleMidnightAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val midnight = Calendar.getInstance().apply {
            add(Calendar.DATE, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }
        val intent = Intent(applicationContext, ZmanAlarmReceiver::class.java).apply {
            action = ZmanAlarmReceiver.ACTION_MIDNIGHT_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            applicationContext,
            MIDNIGHT_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, midnight.timeInMillis, pi)
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, midnight.timeInMillis, pi)
        }
    }

    private fun scheduleRefreshAt(at: Date, requestCode: Int) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(applicationContext, ZmanAlarmReceiver::class.java).apply {
            action = ZmanAlarmReceiver.ACTION_WIDGET_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            applicationContext, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // Same fallback chain as the other refreshes: exact if allowed, else inexact.
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.time, pi)
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.time, pi)
        }
    }

    /**
     * Schedules the next widget refresh at tzet hakochavim (nightfall). Today's tzet
     * is used if still in the future; otherwise tomorrow's. When [tzetToday] is null
     * (no location set), the alarm is skipped — the scheduleMidnightAlarm() above
     * already provides a daily civil-midnight refresh as a fallback.
     */
    private fun scheduleWidgetTzetAlarm(
        lat: Double,
        lng: Double,
        timeZone: TimeZone,
        now: Date,
        tzetToday: Date?
    ) {
        val trigger: Date = when {
            tzetToday != null && tzetToday.after(now) -> tzetToday
            tzetToday != null -> {
                val tomorrow = Calendar.getInstance(timeZone).apply {
                    time = now
                    add(Calendar.DATE, 1)
                }.time
                zmanimRepo.getTzetHakochavim(lat, lng, timeZone, tomorrow) ?: return
            }
            else -> return  // No location → midnight alarm covers the daily refresh.
        }

        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(applicationContext, ZmanAlarmReceiver::class.java).apply {
            action = ZmanAlarmReceiver.ACTION_WIDGET_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            applicationContext,
            WIDGET_TZET_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.time, pi)
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.time, pi)
        }
    }

    companion object {
        private const val TAG = "HebrewCalService"
        private const val FETCH_TIMEOUT_MS = 3_000L
        const val ZMAN_ALARM_BASE_REQUEST_CODE = 2000
        const val MIDNIGHT_ALARM_REQUEST_CODE = 2100
        const val RESTART_REQUEST_CODE = 2200
        const val WIDGET_TZET_ALARM_REQUEST_CODE = 2300
        const val PRAYER_ALARM_REQUEST_CODE = 2400
        const val SHABBAT_ALARM_REQUEST_CODE = 2500
        const val RESTART_DELAY_MS = 5_000L

        fun refresh(context: Context) {
            val intent = Intent(context, CalendarNotificationService::class.java)
            context.startForegroundService(intent)
        }
    }
}
