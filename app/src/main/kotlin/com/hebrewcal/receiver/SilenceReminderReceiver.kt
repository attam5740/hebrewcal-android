package com.hebrewcal.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.glance.appwidget.updateAll
import com.hebrewcal.data.PersonalLines
import com.hebrewcal.data.UserPreferencesRepository
import com.hebrewcal.service.CalendarNotificationService
import com.hebrewcal.ui.widget.CalendarMonthWidget
import com.hebrewcal.ui.widget.HebrewDateWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The 🔕 on a reminder line in the persistent notification and on a reminder alert: silences that occurrence. */
class SilenceReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { silenceReminder(context.applicationContext, key) } finally { pending.finish() }
        }
    }

    companion object {
        const val ACTION_SILENCE = "com.hebrewcal.SILENCE_REMINDER"
        const val EXTRA_KEY = "key"
    }
}

/**
 * Silences the occurrence [key] (`"<id>@<hebrewYear>"`), clears its alert, and redraws the persistent
 * notification and both widgets. Shared by [SilenceReminderReceiver] and the date widget's silence tap.
 */
suspend fun silenceReminder(context: Context, key: String) {
    try {
        UserPreferencesRepository(context).silence(key)
    } catch (e: Exception) {
        Log.e("HebrewCalSilence", "silence failed", e)
        return
    }
    NotificationManagerCompat.from(context).cancel(PersonalLines.notificationId(key))
    // The service redraws the notification and both widgets; the direct widget update covers a refused start.
    try { CalendarNotificationService.refresh(context) } catch (e: Exception) { Log.w("HebrewCalSilence", "refresh not started", e) }
    try {
        HebrewDateWidget().updateAll(context)
        CalendarMonthWidget().updateAll(context)
    } catch (e: Exception) { Log.w("HebrewCalSilence", "widget update skipped", e) }
}
