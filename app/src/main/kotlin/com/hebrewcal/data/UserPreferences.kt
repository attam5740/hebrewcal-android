package com.hebrewcal.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hebrew_cal_prefs")

data class UserPreferences(
    val language: CalendarLanguage = CalendarLanguage.ENGLISH,
    val location: CalendarLocation = CalendarLocation.DIASPORA,
    val showParsha: Boolean = true,
    val showParshaOnWeekdays: Boolean = false,
    val showOmer: Boolean = true,
    val showGregorianDate: Boolean = true,
    val showZmanim: Boolean = false,
    val zmanimTimeFormat: ZmanimTimeFormat = ZmanimTimeFormat.TWELVE_HOUR,
    val zmanimLocationSource: ZmanimLocationSource = ZmanimLocationSource.GPS,
    val zmanimManualCity: String = "",
    val zmanimManualLat: Double = 0.0,
    val zmanimManualLng: Double = 0.0,
    val selectedZmanim: Set<String> = DEFAULT_SELECTED_ZMANIM,
    val readerTextSizeSp: Float = 18f,
    /** The daily learning items the user chose; see [orderedPicks]. */
    val learningPicks: Set<LearningPick> = setOf(LearningPick.TEHILIM, LearningPick.PORTION),
    val showElulTehillim: Boolean = true,
    val prefetchNetwork: PrefetchNetwork = PrefetchNetwork.WIFI,
    val prefetchTehillimDays: Int = 7,
    val prefetchParshaWeeks: Int = 3,
    /** Home-screen widget background opacity, 10..100 percent. */
    val widgetOpacity: Int = 60,
    /** Reader background opacity, 10..100 percent. */
    val readerOpacity: Int = 50,
    /** One opacity for both widget and reader; the slider then sets both values. */
    val opacityLinked: Boolean = false,
    val candleLightingOffsetMinutes: Int = 18,
    val havdalahOpinion: HavdalahOpinion = HavdalahOpinion.STANDARD_8_5,
    val showShabbatBanner: Boolean = true,
    val showCelestialArc: Boolean = true,
    /** The first-run permissions checklist has been seen and closed. */
    val setupDone: Boolean = false,
    val nusach: Nusach = Nusach.ASHKENAZ,
    /** Master switch for prayer buttons; the checklist below applies only when on. */
    val prayerButtonsOn: Boolean = true,
    /** Keys of the [PrayerButton]s to offer in the notification (all by default). */
    val prayerButtons: Set<String> = PrayerButton.ALL_KEYS,
    /** The [SiddurSection]s the day sheet's Siddur list shows (all by default). */
    val siddurSections: Set<String> = SiddurSection.ALL_KEYS,
    /** The yahrzeits, birthdays and anniversaries the user keeps. */
    val personalDates: List<PersonalDate> = emptyList(),
    /** `"<id>@<hebrewYear>"` occurrences whose reminders the user silenced. */
    val silenced: Set<String> = emptySet(),
    /** `"<id>@<hebrewYear>"` occurrences already alerted. */
    val alerted: Set<String> = emptySet(),
    /** The user's shul schedule for the Shabbat card. */
    val shulTimes: List<ShulLine> = emptyList()
) {
    /** The chosen picks in pick order (Tehilim, Portion, Haftarah, Tanya, Daf). */
    fun orderedPicks(): List<LearningPick> = LearningPick.values().filter { it in learningPicks }
}

enum class CalendarLanguage { HEBREW, ENGLISH }
enum class CalendarLocation { ISRAEL, DIASPORA }
enum class ZmanimTimeFormat { TWELVE_HOUR, TWENTY_FOUR_HOUR }
enum class ZmanimLocationSource { GPS, MANUAL }

/** Which siddur the app's prayer texts follow (e.g. Birkat HaLevana and its Aleinu). */
enum class Nusach { ASHKENAZ, SEFARD, EDOT_HAMIZRACH, CHABAD }

/** Background download policy for upcoming reader texts. */
enum class PrefetchNetwork { OFF, WIFI, ANY }

// All supported zmanim keys
object ZmanimKeys {
    const val ALOT_HASHACHAR = "alot_hashachar"
    const val MISHEYAKIR = "misheyakir"
    const val HANETZ = "hanetz"
    const val SOF_ZMAN_SHEMA_GRA = "sof_zman_shema_gra"
    const val SOF_ZMAN_SHEMA_MGA = "sof_zman_shema_mga"
    const val SOF_ZMAN_TEFILLA_GRA = "sof_zman_tefilla_gra"
    const val SOF_ZMAN_TEFILLA_MGA = "sof_zman_tefilla_mga"
    const val CHATZOT = "chatzot"
    const val MINCHA_GEDOLA = "mincha_gedola"
    const val MINCHA_KETANA = "mincha_ketana"
    const val PLAG_HAMINCHA = "plag_hamincha"
    const val SHKIAH = "shkiah"
    const val TZET_HAKOCHAVIM = "tzet_hakochavim"
    const val TZET_RABBEINU_TAM = "tzet_rabbeinu_tam"
    const val CANDLE_LIGHTING = "candle_lighting"
    const val HAVDALAH = "havdalah"
    const val HAVDALAH_RT = "havdalah_rt"

    val ALL = listOf(
        ALOT_HASHACHAR, MISHEYAKIR, HANETZ,
        SOF_ZMAN_SHEMA_GRA, SOF_ZMAN_SHEMA_MGA,
        SOF_ZMAN_TEFILLA_GRA, SOF_ZMAN_TEFILLA_MGA,
        CHATZOT, MINCHA_GEDOLA, MINCHA_KETANA,
        PLAG_HAMINCHA, SHKIAH, TZET_HAKOCHAVIM, TZET_RABBEINU_TAM,
        CANDLE_LIGHTING, HAVDALAH, HAVDALAH_RT
    )

    /** Short names for the notification's narrow two-column list, so each zman fits one line. */
    fun shortName(key: String, hebrew: Boolean = false): String = if (hebrew) hebrewName(key) else when (key) {
        ALOT_HASHACHAR    -> "Alot HaShachar"
        MISHEYAKIR        -> "Misheyakir"
        HANETZ            -> "HaNetz"
        SOF_ZMAN_SHEMA_GRA -> "Shema · GRA"
        SOF_ZMAN_SHEMA_MGA -> "Shema · MGA"
        SOF_ZMAN_TEFILLA_GRA -> "Tefilla · GRA"
        SOF_ZMAN_TEFILLA_MGA -> "Tefilla · MGA"
        CHATZOT           -> "Chatzot"
        MINCHA_GEDOLA     -> "Mincha Gedola"
        MINCHA_KETANA     -> "Mincha Ketana"
        PLAG_HAMINCHA     -> "Plag HaMincha"
        SHKIAH            -> "Shkiah"
        TZET_HAKOCHAVIM   -> "Tzet HaKochavim"
        TZET_RABBEINU_TAM -> "Tzet · R. Tam"
        CANDLE_LIGHTING   -> "Candle Lighting"
        HAVDALAH          -> "Havdalah"
        HAVDALAH_RT       -> "Havdalah · R. Tam"
        else              -> key
    }

    fun hebrewName(key: String): String = when (key) {
        ALOT_HASHACHAR    -> "עלות השחר"
        MISHEYAKIR        -> "משיכיר"
        HANETZ            -> "הנץ החמה"
        SOF_ZMAN_SHEMA_GRA -> "סוף ק״ש · גר״א"
        SOF_ZMAN_SHEMA_MGA -> "סוף ק״ש · מג״א"
        SOF_ZMAN_TEFILLA_GRA -> "סוף תפילה · גר״א"
        SOF_ZMAN_TEFILLA_MGA -> "סוף תפילה · מג״א"
        CHATZOT           -> "חצות"
        MINCHA_GEDOLA     -> "מנחה גדולה"
        MINCHA_KETANA     -> "מנחה קטנה"
        PLAG_HAMINCHA     -> "פלג המנחה"
        SHKIAH            -> "שקיעה"
        TZET_HAKOCHAVIM   -> "צאת הכוכבים"
        TZET_RABBEINU_TAM -> "צאת · ר״ת"
        CANDLE_LIGHTING   -> "הדלקת נרות"
        HAVDALAH          -> "הבדלה"
        HAVDALAH_RT       -> "הבדלה · ר״ת"
        else              -> key
    }

    fun displayName(key: String): String = when (key) {
        ALOT_HASHACHAR    -> "Alot HaShachar (Dawn)"
        MISHEYAKIR        -> "Misheyakir (Earliest Tallit)"
        HANETZ            -> "HaNetz (Sunrise)"
        SOF_ZMAN_SHEMA_GRA -> "Sof Zman Shema — GRA"
        SOF_ZMAN_SHEMA_MGA -> "Sof Zman Shema — MGA"
        SOF_ZMAN_TEFILLA_GRA -> "Sof Zman Tefilla — GRA"
        SOF_ZMAN_TEFILLA_MGA -> "Sof Zman Tefilla — MGA"
        CHATZOT           -> "Chatzot (Halachic Midday)"
        MINCHA_GEDOLA     -> "Mincha Gedola"
        MINCHA_KETANA     -> "Mincha Ketana"
        PLAG_HAMINCHA     -> "Plag HaMincha"
        SHKIAH            -> "Shkiah (Sunset)"
        TZET_HAKOCHAVIM   -> "Tzet HaKochavim (Nightfall)"
        TZET_RABBEINU_TAM -> "Tzet HaKochavim (Rabbeinu Tam)"
        CANDLE_LIGHTING   -> "Candle Lighting (Erev Shabbat/Chag)"
        HAVDALAH          -> "Havdalah (Motzei Shabbat/Chag)"
        HAVDALAH_RT       -> "Havdalah (Rabbeinu Tam 72m)"
        else              -> key
    }
}

val DEFAULT_SELECTED_ZMANIM = setOf(
    ZmanimKeys.ALOT_HASHACHAR,
    ZmanimKeys.HANETZ,
    ZmanimKeys.SOF_ZMAN_SHEMA_GRA,
    ZmanimKeys.SOF_ZMAN_TEFILLA_GRA,
    ZmanimKeys.CHATZOT,
    ZmanimKeys.PLAG_HAMINCHA,
    ZmanimKeys.SHKIAH,
    ZmanimKeys.TZET_HAKOCHAVIM
)

object PreferenceKeys {
    val LANGUAGE = stringPreferencesKey("language")
    val LOCATION = stringPreferencesKey("location")
    val SHOW_PARSHA = booleanPreferencesKey("show_parsha")
    val SHOW_PARSHA_WEEKDAYS = booleanPreferencesKey("show_parsha_weekdays")
    val SHOW_OMER = booleanPreferencesKey("show_omer")
    val SHOW_GREGORIAN = booleanPreferencesKey("show_gregorian")
    val SHOW_ZMANIM = booleanPreferencesKey("show_zmanim")
    val ZMANIM_TIME_FORMAT = stringPreferencesKey("zmanim_time_format")
    val ZMANIM_LOCATION_SOURCE = stringPreferencesKey("zmanim_location_source")
    val ZMANIM_MANUAL_CITY = stringPreferencesKey("zmanim_manual_city")
    val ZMANIM_MANUAL_LAT = doublePreferencesKey("zmanim_manual_lat")
    val ZMANIM_MANUAL_LNG = doublePreferencesKey("zmanim_manual_lng")
    val SELECTED_ZMANIM = stringSetPreferencesKey("selected_zmanim")
    val READER_TEXT_SIZE = floatPreferencesKey("reader_text_size")
    val SHOW_TEHILLIM_BUTTON = booleanPreferencesKey("show_tehillim_button")
    val SHOW_PARSHA_BUTTON = booleanPreferencesKey("show_parsha_button")
    val CHITAS_BUTTON_ON = booleanPreferencesKey("chitas_button_on")
    val LEARNING_PICKS = stringPreferencesKey("learning_picks")
    val SHOW_ELUL_TEHILLIM = booleanPreferencesKey("show_elul_tehillim")
    val PREFETCH_NETWORK = stringPreferencesKey("prefetch_network")
    val PREFETCH_TEHILLIM_DAYS = intPreferencesKey("prefetch_tehillim_days")
    val PREFETCH_PARSHA_WEEKS = intPreferencesKey("prefetch_parsha_weeks")
    val WIDGET_OPACITY = intPreferencesKey("widget_opacity")
    val READER_OPACITY = intPreferencesKey("reader_opacity")
    val OPACITY_LINKED = booleanPreferencesKey("opacity_linked")
    val CANDLE_LIGHTING_OFFSET = intPreferencesKey("candle_lighting_offset")
    val HAVDALAH_OPINION = stringPreferencesKey("havdalah_opinion")
    val SHOW_SHABBAT_BANNER = booleanPreferencesKey("show_shabbat_banner")
    val SHOW_CELESTIAL_ARC = booleanPreferencesKey("show_celestial_arc")
    val SETUP_DONE = booleanPreferencesKey("setup_done")
    val NUSACH = stringPreferencesKey("nusach")
    // The buttons turned off, so buttons added later start on.
    val PRAYER_BUTTONS_OFF = stringSetPreferencesKey("prayer_buttons_off")
    val PRAYER_BUTTONS_ON = booleanPreferencesKey("prayer_buttons_on")
    // The Siddur prayers turned off, so prayers added later start on.
    val SIDDUR_SECTIONS_OFF = stringSetPreferencesKey("siddur_sections_off")
    val PERSONAL_DATES = stringPreferencesKey("personal_dates")
    val PERSONAL_SILENCED = stringPreferencesKey("personal_silenced")
    val PERSONAL_ALERTED = stringPreferencesKey("personal_alerted")
    val SHUL_TIMES = stringPreferencesKey("shul_times")
}

/** The enum constant named [name], or [default] if it is missing or unknown (e.g. a garbled backup). */
inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    enumValues<E>().firstOrNull { it.name == name } ?: default

/** The picks a [Preferences] snapshot means: the stored set, or the one migrated from the older switches. */
internal fun effectiveLearningPicks(prefs: Preferences): Set<LearningPick> = LearningPicks.migrate(
    prefs[PreferenceKeys.SHOW_TEHILLIM_BUTTON],
    prefs[PreferenceKeys.SHOW_PARSHA_BUTTON],
    prefs[PreferenceKeys.CHITAS_BUTTON_ON],
    prefs[PreferenceKeys.LEARNING_PICKS]
)

class UserPreferencesRepository(private val context: Context) {

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            language = enumOr(prefs[PreferenceKeys.LANGUAGE], CalendarLanguage.ENGLISH),
            location = enumOr(prefs[PreferenceKeys.LOCATION], CalendarLocation.DIASPORA),
            showParsha = prefs[PreferenceKeys.SHOW_PARSHA] ?: true,
            showParshaOnWeekdays = prefs[PreferenceKeys.SHOW_PARSHA_WEEKDAYS] ?: false,
            showOmer = prefs[PreferenceKeys.SHOW_OMER] ?: true,
            showGregorianDate = prefs[PreferenceKeys.SHOW_GREGORIAN] ?: true,
            showZmanim = prefs[PreferenceKeys.SHOW_ZMANIM] ?: false,
            zmanimTimeFormat = enumOr(prefs[PreferenceKeys.ZMANIM_TIME_FORMAT], ZmanimTimeFormat.TWELVE_HOUR),
            zmanimLocationSource = enumOr(prefs[PreferenceKeys.ZMANIM_LOCATION_SOURCE], ZmanimLocationSource.GPS),
            zmanimManualCity = prefs[PreferenceKeys.ZMANIM_MANUAL_CITY] ?: "",
            zmanimManualLat = prefs[PreferenceKeys.ZMANIM_MANUAL_LAT] ?: 0.0,
            zmanimManualLng = prefs[PreferenceKeys.ZMANIM_MANUAL_LNG] ?: 0.0,
            selectedZmanim = prefs[PreferenceKeys.SELECTED_ZMANIM] ?: DEFAULT_SELECTED_ZMANIM,
            readerTextSizeSp = prefs[PreferenceKeys.READER_TEXT_SIZE] ?: 18f,
            learningPicks = effectiveLearningPicks(prefs),
            showElulTehillim = prefs[PreferenceKeys.SHOW_ELUL_TEHILLIM] ?: true,
            prefetchNetwork = enumOr(prefs[PreferenceKeys.PREFETCH_NETWORK], PrefetchNetwork.WIFI),
            prefetchTehillimDays = prefs[PreferenceKeys.PREFETCH_TEHILLIM_DAYS] ?: 7,
            prefetchParshaWeeks = prefs[PreferenceKeys.PREFETCH_PARSHA_WEEKS] ?: 3,
            widgetOpacity = prefs[PreferenceKeys.WIDGET_OPACITY] ?: 60,
            readerOpacity = prefs[PreferenceKeys.READER_OPACITY] ?: 50,
            opacityLinked = prefs[PreferenceKeys.OPACITY_LINKED] ?: false,
            candleLightingOffsetMinutes = prefs[PreferenceKeys.CANDLE_LIGHTING_OFFSET] ?: 18,
            havdalahOpinion = enumOr(prefs[PreferenceKeys.HAVDALAH_OPINION], HavdalahOpinion.STANDARD_8_5),
            showShabbatBanner = prefs[PreferenceKeys.SHOW_SHABBAT_BANNER] ?: true,
            showCelestialArc = prefs[PreferenceKeys.SHOW_CELESTIAL_ARC] ?: true,
            setupDone = prefs[PreferenceKeys.SETUP_DONE] ?: false,
            nusach = enumOr(prefs[PreferenceKeys.NUSACH], Nusach.ASHKENAZ),
            prayerButtonsOn = prefs[PreferenceKeys.PRAYER_BUTTONS_ON] ?: true,
            prayerButtons = PrayerButton.ALL_KEYS - (prefs[PreferenceKeys.PRAYER_BUTTONS_OFF] ?: emptySet()),
            siddurSections = SiddurSection.ALL_KEYS - (prefs[PreferenceKeys.SIDDUR_SECTIONS_OFF] ?: emptySet()),
            personalDates = PersonalDates.decode(prefs[PreferenceKeys.PERSONAL_DATES]),
            silenced = decodeOccurrenceKeys(prefs[PreferenceKeys.PERSONAL_SILENCED]),
            alerted = decodeOccurrenceKeys(prefs[PreferenceKeys.PERSONAL_ALERTED]),
            shulTimes = ShulTimes.decode(prefs[PreferenceKeys.SHUL_TIMES])
        )
    }

    suspend fun updateLanguage(language: CalendarLanguage) {
        context.dataStore.edit { it[PreferenceKeys.LANGUAGE] = language.name }
    }

    suspend fun updateLocation(location: CalendarLocation) {
        context.dataStore.edit { it[PreferenceKeys.LOCATION] = location.name }
    }

    suspend fun updateShowParsha(show: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SHOW_PARSHA] = show }
    }

    suspend fun updateShowParshaOnWeekdays(show: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SHOW_PARSHA_WEEKDAYS] = show }
    }

    suspend fun updateShowOmer(show: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SHOW_OMER] = show }
    }

    suspend fun updateShowGregorianDate(show: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SHOW_GREGORIAN] = show }
    }

    suspend fun updateShowZmanim(show: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SHOW_ZMANIM] = show }
    }

    suspend fun updateZmanimTimeFormat(format: ZmanimTimeFormat) {
        context.dataStore.edit { it[PreferenceKeys.ZMANIM_TIME_FORMAT] = format.name }
    }

    suspend fun updateZmanimLocationSource(source: ZmanimLocationSource) {
        context.dataStore.edit { it[PreferenceKeys.ZMANIM_LOCATION_SOURCE] = source.name }
    }

    suspend fun updateZmanimManualLocation(city: String, lat: Double, lng: Double) {
        context.dataStore.edit {
            it[PreferenceKeys.ZMANIM_MANUAL_CITY] = city
            it[PreferenceKeys.ZMANIM_MANUAL_LAT] = lat
            it[PreferenceKeys.ZMANIM_MANUAL_LNG] = lng
        }
    }

    suspend fun updateSelectedZmanim(selected: Set<String>) {
        context.dataStore.edit { it[PreferenceKeys.SELECTED_ZMANIM] = selected }
    }

    suspend fun updateReaderTextSize(sp: Float) {
        context.dataStore.edit { it[PreferenceKeys.READER_TEXT_SIZE] = sp }
    }

    suspend fun updateLearningPicks(picks: Set<LearningPick>) {
        context.dataStore.edit { it[PreferenceKeys.LEARNING_PICKS] = LearningPicks.encode(picks) }
    }

    /** Flips [pick], starting from the effective (possibly migrated) set, read inside the same edit. */
    suspend fun toggleLearningPick(pick: LearningPick) {
        context.dataStore.edit { prefs ->
            val current = effectiveLearningPicks(prefs)
            prefs[PreferenceKeys.LEARNING_PICKS] = LearningPicks.encode(if (pick in current) current - pick else current + pick)
        }
    }

    /**
     * [toggleLearningPick], then the follow-through every toggle needs (Settings and the reader alike):
     * the notification and widget redraw, and the text prefetch is rescheduled for the new picks.
     */
    suspend fun toggleLearningPickAndRefresh(pick: LearningPick) {
        toggleLearningPick(pick)
        com.hebrewcal.service.CalendarNotificationService.refresh(context)
        val network = preferences.first().prefetchNetwork
        com.hebrewcal.service.TextPrefetch.schedule(context, network, runNow = true)
    }

    /** Adds [d], or replaces the entry with the same id. */
    suspend fun savePersonalDate(d: PersonalDate) {
        context.dataStore.edit { prefs ->
            val next = PersonalDates.edit(prefs[PreferenceKeys.PERSONAL_DATES]) { current ->
                if (current.any { it.id == d.id }) current.map { if (it.id == d.id) d else it } else current + d
            } ?: return@edit // unreadable stored value: never overwrite it
            prefs[PreferenceKeys.PERSONAL_DATES] = next
        }
    }

    /** Removes the entry [id] along with its silenced and alerted occurrences. */
    suspend fun deletePersonalDate(id: String) {
        context.dataStore.edit { prefs ->
            val next = PersonalDates.edit(prefs[PreferenceKeys.PERSONAL_DATES]) { current -> current.filterNot { it.id == id } }
                ?: return@edit // unreadable stored value: never overwrite it
            prefs[PreferenceKeys.PERSONAL_DATES] = next
            for (key in listOf(PreferenceKeys.PERSONAL_SILENCED, PreferenceKeys.PERSONAL_ALERTED)) {
                val kept = decodeOccurrenceKeys(prefs[key]).filterNot { it.startsWith("$id@") }.toSet()
                prefs[key] = encodeOccurrenceKeys(kept)
            }
        }
    }

    /** Silences the occurrence [key] (`"<id>@<hebrewYear>"`). */
    suspend fun silence(key: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferenceKeys.PERSONAL_SILENCED] = encodeOccurrenceKeys(decodeOccurrenceKeys(prefs[PreferenceKeys.PERSONAL_SILENCED]) + key)
        }
    }

    /** Records that the occurrence [key] (`"<id>@<hebrewYear>"`) has been alerted. */
    suspend fun markAlerted(key: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferenceKeys.PERSONAL_ALERTED] = encodeOccurrenceKeys(decodeOccurrenceKeys(prefs[PreferenceKeys.PERSONAL_ALERTED]) + key)
        }
    }

    suspend fun updateShowElulTehillim(show: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SHOW_ELUL_TEHILLIM] = show }
    }

    suspend fun updatePrefetchNetwork(network: PrefetchNetwork) {
        context.dataStore.edit { it[PreferenceKeys.PREFETCH_NETWORK] = network.name }
    }

    suspend fun updatePrefetchTehillimDays(days: Int) {
        context.dataStore.edit { it[PreferenceKeys.PREFETCH_TEHILLIM_DAYS] = days }
    }

    suspend fun updatePrefetchParshaWeeks(weeks: Int) {
        context.dataStore.edit { it[PreferenceKeys.PREFETCH_PARSHA_WEEKS] = weeks }
    }

    suspend fun updateWidgetOpacity(percent: Int) {
        context.dataStore.edit { it[PreferenceKeys.WIDGET_OPACITY] = percent.coerceIn(10, 100) }
    }

    suspend fun updateReaderOpacity(percent: Int) {
        context.dataStore.edit { it[PreferenceKeys.READER_OPACITY] = percent.coerceIn(10, 100) }
    }

    /** Linking copies the widget's opacity to the reader so both start out equal. */
    suspend fun updateOpacityLinked(linked: Boolean) {
        context.dataStore.edit {
            it[PreferenceKeys.OPACITY_LINKED] = linked
            if (linked) it[PreferenceKeys.READER_OPACITY] = it[PreferenceKeys.WIDGET_OPACITY] ?: 60
        }
    }

    suspend fun updateCandleLightingOffset(offsetMinutes: Int) {
        context.dataStore.edit { it[PreferenceKeys.CANDLE_LIGHTING_OFFSET] = offsetMinutes }
    }

    suspend fun updateHavdalahOpinion(opinion: HavdalahOpinion) {
        context.dataStore.edit { it[PreferenceKeys.HAVDALAH_OPINION] = opinion.name }
    }

    suspend fun updateShowShabbatBanner(show: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SHOW_SHABBAT_BANNER] = show }
    }

    suspend fun updateShowCelestialArc(show: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SHOW_CELESTIAL_ARC] = show }
    }

    suspend fun updateSetupDone(done: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.SETUP_DONE] = done }
    }

    suspend fun updatePrayerButtonsOn(on: Boolean) {
        context.dataStore.edit { it[PreferenceKeys.PRAYER_BUTTONS_ON] = on }
    }

    suspend fun updatePrayerButton(key: String, on: Boolean) {
        context.dataStore.edit {
            val off = it[PreferenceKeys.PRAYER_BUTTONS_OFF] ?: emptySet()
            it[PreferenceKeys.PRAYER_BUTTONS_OFF] = if (on) off - key else off + key
        }
    }

    suspend fun updateSiddurSection(key: String, on: Boolean) {
        context.dataStore.edit {
            val off = it[PreferenceKeys.SIDDUR_SECTIONS_OFF] ?: emptySet()
            it[PreferenceKeys.SIDDUR_SECTIONS_OFF] = if (on) off - key else off + key
        }
    }

    suspend fun updateNusach(nusach: Nusach) {
        context.dataStore.edit { it[PreferenceKeys.NUSACH] = nusach.name }
    }

    suspend fun updateShulTimes(lines: List<ShulLine>) {
        context.dataStore.edit { it[PreferenceKeys.SHUL_TIMES] = ShulTimes.encode(lines) }
    }

    /** All settings as a [SettingsBackup] JSON document. */
    suspend fun exportSettingsJson(): String =
        SettingsBackup.toJson(context.dataStore.data.first().asMap().mapKeys { it.key.name })

    /** The stored preferences, by name. */
    suspend fun currentValues(): Map<String, Any> = context.dataStore.data.first().asMap().mapKeys { it.key.name }

    /** Makes the phone match [shared] for the [chosen] parts (see [SettingsShare.changes]); returns how many values were written or reset. */
    suspend fun applyShared(shared: Shared, chosen: Set<SharePart>, mode: PersonalMode): Int {
        var n = 0
        context.dataStore.edit { prefs ->
            val changes = SettingsShare.changes(prefs.asMap().mapKeys { it.key.name }, shared, chosen, mode)
            prefs.asMap().keys.filter { it.name in changes.remove }.forEach { prefs.remove(it) }
            changes.set.forEach { (name, v) -> prefs.put(name, v) }
            n = changes.set.size + changes.remove.size
        }
        return n
    }

    /** Replaces all settings with the file's contents (keeping personal dates an older file lacks). Returns how many were restored. */
    suspend fun importSettingsJson(json: String): Int {
        val imported = SettingsBackup.fromJson(json)
        var values = imported
        context.dataStore.edit { prefs ->
            values = SettingsBackup.restoredValues(prefs.asMap().mapKeys { it.key.name }, imported)
            prefs.clear()
            values.forEach { (name, v) -> prefs.put(name, v) }
        }
        return values.size
    }

    private fun MutablePreferences.put(name: String, v: Any) {
        when (v) {
            is Boolean -> this[booleanPreferencesKey(name)] = v
            is Int -> this[intPreferencesKey(name)] = v
            is Long -> this[longPreferencesKey(name)] = v
            is Float -> this[floatPreferencesKey(name)] = v
            is Double -> this[doublePreferencesKey(name)] = v
            is String -> this[stringPreferencesKey(name)] = v
            is Set<*> -> this[stringSetPreferencesKey(name)] = v.map { it as String }.toSet()
        }
    }
}
