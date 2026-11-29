package com.hebrewcal.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.work.WorkManager
import com.hebrewcal.data.CalendarLocation
import com.hebrewcal.data.ChitasSchedule
import com.hebrewcal.data.DafSequence
import com.hebrewcal.data.LearningPick
import com.hebrewcal.data.PrefetchNetwork
import com.hebrewcal.data.PrefetchPlanner
import com.hebrewcal.data.SefariaRepository
import com.hebrewcal.data.TikkunLayout
import com.hebrewcal.data.TikkunLayoutRepository
import com.hebrewcal.data.UserPreferencesRepository
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Downloads the texts the reader will want soon — the coming days of Tehillim
 * and the coming Shabbatot's parshiyot — so they open without a connection.
 *
 * Scheduled through the platform JobScheduler rather than WorkManager: the
 * Wi-Fi-only / any-network policy is then enforced by the system service, so
 * the app never needs ACCESS_NETWORK_STATE (WorkManager's in-process
 * constraint tracker requires it and crashes without it).
 */
object TextPrefetch {
    private const val TAG = "TextPrefetch"

    /** Runs one download pass. Returns false when anything failed and a retry is worthwhile. */
    suspend fun run(context: Context): Boolean {
        val prefs = UserPreferencesRepository(context).preferences.first()
        if (prefs.prefetchNetwork == PrefetchNetwork.OFF) return true

        val repo = SefariaRepository(context)
        val tikkun = TikkunLayoutRepository(context)
        var failures = 0

        // +1 day covers the halachic rollover at nightfall.
        val picks = prefs.orderedPicks()
        val tehillim = if (LearningPick.TEHILIM in picks)
            PrefetchPlanner.tehillimRefs(JewishDate(), prefs.prefetchTehillimDays + 1, prefs.showElulTehillim)
        else emptyList()
        for (ref in tehillim) if (!repo.prefetchText(ref)) failures++

        val diaspora = prefs.location == CalendarLocation.DIASPORA
        repo.currentParsha(diaspora) // keeps the reader's undated calendars cache fresh
        val parshaWeeks = if (LearningPick.PORTION in picks || LearningPick.HAFTARAH in picks) prefs.prefetchParshaWeeks else 0
        for (date in PrefetchPlanner.shabbatDates(LocalDate.now(), parshaWeeks)) {
            val parsha = repo.parshaFor(date, diaspora).getOrNull()
            if (parsha == null) { failures++; continue }
            if (!repo.prefetchText(parsha.sefariaRef)) failures++
            // Scroll-layout data for tikkun mode is best-effort.
            runCatching { TikkunLayout.parseTorahRef(parsha.sefariaRef)?.let { tikkun.linesFor(it) } }
        }

        // The prayer texts for the chosen custom, so the notification buttons work offline.
        var prayerRefs = 0
        suspend fun prefetchSpec(spec: String) {
            val refs = repo.expandRefs(spec).getOrNull()
            if (refs == null) { failures++; return }
            for (ref in refs) { prayerRefs++; if (!repo.prefetchText(ref)) failures++ }
        }
        if (prefs.prayerButtonsOn) for (spec in com.hebrewcal.data.Tefillot.allPrayerSpecs(prefs.nusach)) prefetchSpec(spec)
        // The siddur table texts (Birkat HaMazon, Kiddush...) open from the day sheet whatever the buttons.
        for (spec in com.hebrewcal.data.Tefillot.tableSpecs(prefs.nusach)) prefetchSpec(spec)

        // Today's and tomorrow's reader texts for each picked segment (tomorrow covers the nightfall
        // rollover). The reader fetches single-aliyah ranges and a Tanya leg range, which the
        // whole-parsha prefetch above does not cover, so those exact refs are fetched here.
        var learningRefs = 0
        suspend fun fetch(ref: String) {
            if (ref.isBlank()) return
            learningRefs++
            if (!repo.prefetchText(ref)) failures++
        }
        if (picks.any { it != LearningPick.TEHILIM }) for (offset in 0..1) {
            val day = LocalDate.now().plusDays(offset.toLong())
            val needsWeekly = LearningPick.PORTION in picks || LearningPick.HAFTARAH in picks
            val weekly = if (needsWeekly) repo.parshaFor(ChitasSchedule.parshaDateFor(day), diaspora).getOrNull() else null
            val daily = if (LearningPick.TANYA in picks || LearningPick.DAF in picks) repo.dayFor(day, diaspora).getOrNull() else null
            if (needsWeekly && weekly == null) failures++
            if (LearningPick.PORTION in picks) weekly?.aliyot?.take(7)?.forEach { fetch(it) }
            if (LearningPick.HAFTARAH in picks) weekly?.haftarot?.forEach { fetch(it.dottedRef) }
            if (LearningPick.TANYA in picks || LearningPick.DAF in picks) {
                if (daily == null) { failures++; continue }
                if (LearningPick.TANYA in picks && daily.tanyaRef.isNotBlank()) {
                    // The same range ref the reader requests (the cache key is the ref string).
                    val tomorrow = repo.dayFor(day.plusDays(1), diaspora).getOrNull()
                    val leg = ChitasSchedule.tanyaLegRef(daily, tomorrow)
                    fetch(leg.ref)
                    // The reader falls back to the start segment when the range is unavailable.
                    if (leg.ref != daily.tanyaRef) fetch(daily.tanyaRef)
                }
                if (LearningPick.DAF in picks) for (item in daily.dafItems) {
                    val range = DafSequence.indicesFor(item.ref) ?: continue
                    for (i in range) fetch(DafSequence.ref(i))
                }
            }
        }

        // The coming week's special-day readings and Megillot (the day sheet offers them whatever the
        // picks), each span as the reader fetches it.
        for (ref in PrefetchPlanner.specialRefs(LocalDate.now(), 7, !diaspora, prefs.nusach)) fetch(ref)

        Log.i(TAG, "done: ${tehillim.size} tehillim refs, ${prefs.prefetchParshaWeeks} weeks of parsha, $prayerRefs prayer refs, $learningRefs learning refs, $failures failures")
        return failures == 0
    }

    internal const val JOB_PERIODIC = 7101
    private const val JOB_NOW = 7102

    private fun networkType(network: PrefetchNetwork) =
        if (network == PrefetchNetwork.ANY) JobInfo.NETWORK_TYPE_ANY else JobInfo.NETWORK_TYPE_UNMETERED

    private fun builder(context: Context, id: Int, network: PrefetchNetwork) =
        JobInfo.Builder(id, ComponentName(context, TextPrefetchJobService::class.java))
            .setRequiredNetworkType(networkType(network))
            .setRequiresBatteryNotLow(true)

    /** (Re)schedules the periodic job for [network]; cancels everything when OFF. */
    fun schedule(context: Context, network: PrefetchNetwork, runNow: Boolean) {
        val js = context.getSystemService(JobScheduler::class.java) ?: return
        if (network == PrefetchNetwork.OFF) {
            js.cancel(JOB_PERIODIC)
            js.cancel(JOB_NOW)
            return
        }
        val pending = js.getPendingJob(JOB_PERIODIC)
        // Re-scheduling an unchanged job would stop it if it is running right now.
        if (pending == null || pending.networkType != networkType(network)) js.schedule(
            builder(context, JOB_PERIODIC, network)
                .setPeriodic(TimeUnit.HOURS.toMillis(12))
                .setPersisted(true)
                .build()
        )
        if (runNow) js.schedule(
            builder(context, JOB_NOW, network)
                .setBackoffCriteria(TimeUnit.MINUTES.toMillis(10), JobInfo.BACKOFF_POLICY_LINEAR)
                .build()
        )
    }

    /** Reads the saved policy and schedules accordingly (app start). */
    fun scheduleFromPrefs(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                // An earlier build enqueued this through WorkManager; make sure no
                // persisted copy of that (crashing) work survives an upgrade.
                WorkManager.getInstance(context).apply {
                    cancelUniqueWork("text_prefetch_periodic")
                    cancelUniqueWork("text_prefetch_now")
                    cancelUniqueWork("midnight_hebrew_cal_update")
                }
                val prefs = UserPreferencesRepository(context).preferences.first()
                schedule(context, prefs.prefetchNetwork, runNow = false)
            }.onFailure { Log.w(TAG, "scheduling failed", it) }
        }
    }
}

class TextPrefetchJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            val ok = runCatching { TextPrefetch.run(applicationContext) }
                .onFailure { Log.w("TextPrefetch", "run failed", it) }
                .getOrDefault(false)
            // Periodic jobs come back on their own; only the one-shot asks for a retry.
            jobFinished(params, !ok && !params.isPeriodic())
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        scope.coroutineContext.cancelChildren()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun JobParameters.isPeriodic() = jobId == TextPrefetch.JOB_PERIODIC
}
