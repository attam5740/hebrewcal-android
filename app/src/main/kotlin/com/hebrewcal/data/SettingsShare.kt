package com.hebrewcal.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * The groups a user chooses between when sharing. Settings are the default; the others are shared only
 * when ticked: the shul's schedule, the user's city (a location), and personal dates (names; file only).
 */
enum class SharePart(val code: Char, val fileName: String) {
    SETTINGS('s', "settings"), SHUL('h', "shul"), CITY('c', "city"), PERSONAL('p', "personal")
}

/** What a share holds: which [parts] it carries, and the setting values of those parts, by preference name. */
data class Shared(val parts: Set<SharePart>, val values: Map<String, Any>)

/** How personal dates arriving from a share meet the ones already on the phone. */
enum class PersonalMode { ADD, REPLACE }

/** What an import writes: [set] the values, [remove] the keys that go back to their default. */
data class ShareChanges(val set: Map<String, Any>, val remove: Set<String>)

/**
 * Sharing settings between phones, across versions.
 *
 * Two carriers, one meaning. A **file** is the typed [SettingsBackup] document plus a "parts" list. A
 * **code** (for a QR code, or a link or text pasted into a message) is `HC1:` + Base45 of a raw-deflated
 * JSON `{"g":"sh","d":{name:value,...}}`: Base45 is exactly the QR "alphanumeric" alphabet (5.5 bits per
 * character against 8 in byte mode), and deflate is primed with a frozen [DICTIONARY] of the preference
 * names, so a typical set of changes is a few hundred characters.
 *
 * Compatibility rests on three rules. Values travel under their preference *names*, so a version that
 * does not know a name ignores it (and a name it knows that the sender lacks stays at the receiver's
 * default). Types come from the receiver's own [REGISTRY], not the file, so a wrong or new type is
 * skipped instead of corrupting the store. And the `HC1` wrapper and its [DICTIONARY] never change; a
 * different layout would get a different prefix, which older versions reject with "update the app".
 */
object SettingsShare {
    enum class Type { BOOL, INT, LONG, FLOAT, DOUBLE, STRING, SET }

    /** A known preference: the part it travels with (null: never shared, it is about this phone) and its type. */
    private data class Spec(val part: SharePart?, val type: Type)

    private val REGISTRY: Map<String, Spec> = mapOf(
        "language" to Spec(SharePart.SETTINGS, Type.STRING),
        "location" to Spec(SharePart.SETTINGS, Type.STRING),
        "show_parsha" to Spec(SharePart.SETTINGS, Type.BOOL),
        "show_parsha_weekdays" to Spec(SharePart.SETTINGS, Type.BOOL),
        "show_omer" to Spec(SharePart.SETTINGS, Type.BOOL),
        "show_gregorian" to Spec(SharePart.SETTINGS, Type.BOOL),
        "show_zmanim" to Spec(SharePart.SETTINGS, Type.BOOL),
        "zmanim_time_format" to Spec(SharePart.SETTINGS, Type.STRING),
        "zmanim_location_source" to Spec(SharePart.CITY, Type.STRING),
        "zmanim_manual_city" to Spec(SharePart.CITY, Type.STRING),
        "zmanim_manual_lat" to Spec(SharePart.CITY, Type.DOUBLE),
        "zmanim_manual_lng" to Spec(SharePart.CITY, Type.DOUBLE),
        "selected_zmanim" to Spec(SharePart.SETTINGS, Type.SET),
        "reader_text_size" to Spec(SharePart.SETTINGS, Type.FLOAT),
        "show_tehillim_button" to Spec(SharePart.SETTINGS, Type.BOOL),
        "show_parsha_button" to Spec(SharePart.SETTINGS, Type.BOOL),
        "chitas_button_on" to Spec(SharePart.SETTINGS, Type.BOOL),
        "learning_picks" to Spec(SharePart.SETTINGS, Type.STRING),
        "show_elul_tehillim" to Spec(SharePart.SETTINGS, Type.BOOL),
        "prefetch_network" to Spec(SharePart.SETTINGS, Type.STRING),
        "prefetch_tehillim_days" to Spec(SharePart.SETTINGS, Type.INT),
        "prefetch_parsha_weeks" to Spec(SharePart.SETTINGS, Type.INT),
        "widget_opacity" to Spec(SharePart.SETTINGS, Type.INT),
        "reader_opacity" to Spec(SharePart.SETTINGS, Type.INT),
        "opacity_linked" to Spec(SharePart.SETTINGS, Type.BOOL),
        "candle_lighting_offset" to Spec(SharePart.SETTINGS, Type.INT),
        "havdalah_opinion" to Spec(SharePart.SETTINGS, Type.STRING),
        "show_shabbat_banner" to Spec(SharePart.SETTINGS, Type.BOOL),
        "show_celestial_arc" to Spec(SharePart.SETTINGS, Type.BOOL),
        "setup_done" to Spec(null, Type.BOOL),
        "nusach" to Spec(SharePart.SETTINGS, Type.STRING),
        "prayer_buttons_off" to Spec(SharePart.SETTINGS, Type.SET),
        "prayer_buttons_on" to Spec(SharePart.SETTINGS, Type.BOOL),
        "siddur_sections_off" to Spec(SharePart.SETTINGS, Type.SET),
        "personal_dates" to Spec(SharePart.PERSONAL, Type.STRING),
        "personal_silenced" to Spec(null, Type.STRING),
        "personal_alerted" to Spec(null, Type.STRING),
        "shul_times" to Spec(SharePart.SHUL, Type.STRING)
    )

    /** Every preference name the app knows; a test checks that none of its stored keys is missing from here. */
    val KNOWN_NAMES: Set<String> get() = REGISTRY.keys

    fun partOf(name: String): SharePart? = REGISTRY[name]?.part

    /** Marks a code made by this layout; a later layout would take another prefix. */
    const val PREFIX = "HC1:"

    /** A code longer than this is too dense to scan reliably (about QR version 25 at level M); share a file instead. */
    const val QR_LIMIT = 1_250

    // ---- choosing what to share -------------------------------------------------------------

    /** The [parts] of [all] (the stored preferences by name), as a [Shared]. Never includes what is about this phone. */
    fun select(all: Map<String, Any>, parts: Set<SharePart>): Shared =
        Shared(parts, all.filter { (name, _) -> partOf(name) in parts })

    // ---- the code (QR, link, pasted text) ---------------------------------------------------

    /** The code for [shared]; throws if it carries personal dates, which travel by file only. */
    fun toCode(shared: Shared): String {
        require(SharePart.PERSONAL !in shared.parts) { "personal dates are shared by file only" }
        val data = buildJsonObject {
            shared.values.toSortedMap().forEach { (name, v) -> put(name, jsonOf(v)) }
        }
        val json = buildJsonObject {
            put("g", shared.parts.sortedBy { it.ordinal }.joinToString("") { it.code.toString() })
            put("d", data)
        }.toString()
        return PREFIX + Base45.encode(deflate(json.toByteArray(Charsets.UTF_8)))
    }

    /** Throws [IllegalArgumentException] on anything that is not a code this version can read. */
    fun fromCode(code: String): Shared {
        val text = code.trim()
        require(text.startsWith(PREFIX)) { "not a Hebrew Calendar code (or made by a newer version: update the app)" }
        val json = inflate(Base45.decode(text.removePrefix(PREFIX))).toString(Charsets.UTF_8)
        val root = Json.parseToJsonElement(json).jsonObject
        val parts = (root["g"] as? JsonPrimitive)?.content.orEmpty()
            .mapNotNull { c -> SharePart.values().firstOrNull { it.code == c } }.toSet()
        val values = LinkedHashMap<String, Any>()
        (root["d"] as? JsonObject)?.forEach { (name, e) -> coerce(name, e)?.let { values[name] = it } }
        return Shared(parts, values.filter { (name, _) -> partOf(name) in parts })
    }

    /** What a scan, a pasted text or a file holds: a code (`HC1:...`) or a share/backup file's JSON. */
    fun parse(text: String): Shared {
        val tagged = Regex("HC\\d:").find(text)
        if (tagged == null) return fromFile(text)
        require(tagged.value == PREFIX) { "made by a newer version: update the app" }
        // A code pasted from a message: take it from its prefix to the first character a code cannot hold,
        // then forgive a sentence's trailing space or full stop (both are valid code characters).
        val body = text.substring(tagged.range.first).takeWhile { Base45.isAlphabet(it) }
        var failure: IllegalArgumentException? = null
        for (cut in 0..2) {
            try { return fromCode(body.dropLast(cut)) } catch (e: IllegalArgumentException) { failure = failure ?: e }
        }
        throw failure!!
    }

    // ---- the file ---------------------------------------------------------------------------

    fun toFile(shared: Shared): String = SettingsBackup.toJson(shared.values, shared.parts.map { it.fileName })

    /**
     * A file's contents as a [Shared]: a share file, or an older full backup (no "parts"), whose parts are
     * those it has anything for. Names this version does not know are ignored.
     */
    fun fromFile(json: String): Shared {
        val all = SettingsBackup.fromJson(json)
        val values = all.filter { (name, v) -> REGISTRY[name]?.let { fits(it.type, v) } == true }
        val declared = SettingsBackup.partsOf(json)
        val parts = if (declared != null) {
            declared.mapNotNull { n -> SharePart.values().firstOrNull { it.fileName == n } }.toSet()
        } else buildSet {
            add(SharePart.SETTINGS)
            if ("shul_times" in values) add(SharePart.SHUL)
            if ("zmanim_manual_lat" in values) add(SharePart.CITY)
            if ("personal_dates" in values) add(SharePart.PERSONAL)
        }
        return Shared(parts, values.filter { (name, _) -> partOf(name) in parts })
    }

    // ---- applying ---------------------------------------------------------------------------

    /**
     * The edits that make the phone match [shared] for the [chosen] parts, given its [existing] preferences.
     * A chosen part is a snapshot: its stored names the sender does not have go back to their default
     * (the sender's own store lacks every setting left at its default). Personal dates follow [mode].
     */
    fun changes(existing: Map<String, Any>, shared: Shared, chosen: Set<SharePart>, mode: PersonalMode): ShareChanges {
        val set = LinkedHashMap<String, Any>()
        val remove = LinkedHashSet<String>()
        for (part in chosen.intersect(shared.parts)) {
            val incoming = shared.values.filter { partOf(it.key) == part }
            if (part == SharePart.PERSONAL) {
                val theirs = incoming["personal_dates"] as? String ?: continue
                set["personal_dates"] = if (mode == PersonalMode.REPLACE) theirs else mergePersonal(existing["personal_dates"] as? String, theirs)
                continue
            }
            REGISTRY.filter { it.value.part == part }.keys.filter { it !in incoming }.forEach { if (it in existing) remove += it }
            set += incoming
        }
        return ShareChanges(set, remove)
    }

    /** [mine] with the entries of [theirs] whose id it lacks added (an entry both have stays as mine). */
    fun mergePersonal(mine: String?, theirs: String): String {
        val extra = PersonalDates.decode(theirs)
        return PersonalDates.edit(mine) { current ->
            val have = current.map { it.id }.toSet()
            current + extra.filter { it.id !in have }
        } ?: theirs
    }

    // ---- coding -----------------------------------------------------------------------------

    private fun jsonOf(v: Any): JsonElement = when (v) {
        is Boolean -> JsonPrimitive(v)
        is Int -> JsonPrimitive(v)
        is Long -> JsonPrimitive(v)
        is Float -> JsonPrimitive(v)
        is Double -> JsonPrimitive(v)
        is String -> JsonPrimitive(v)
        is Set<*> -> JsonArray(v.map { JsonPrimitive(it as String) }.sortedBy { it.content })
        else -> throw IllegalArgumentException("unsupported setting type")
    }

    /** [e] as the type the registry gives [name], or null if the name is unknown or the value is the wrong shape. */
    private fun coerce(name: String, e: JsonElement): Any? {
        val spec = REGISTRY[name] ?: return null
        val p = e as? JsonPrimitive
        return when (spec.type) {
            Type.BOOL -> p?.booleanOrNull
            Type.INT -> p?.intOrNull
            Type.LONG -> p?.longOrNull
            Type.FLOAT -> p?.floatOrNull
            Type.DOUBLE -> p?.doubleOrNull
            Type.STRING -> p?.takeIf { it.isString }?.content
            Type.SET -> (e as? JsonArray)?.let { a ->
                if (a.all { (it as? JsonPrimitive)?.isString == true }) a.map { (it as JsonPrimitive).content }.toSet() else null
            }
        }
    }

    private fun fits(type: Type, v: Any) = when (type) {
        Type.BOOL -> v is Boolean
        Type.INT -> v is Int
        Type.LONG -> v is Long
        Type.FLOAT -> v is Float
        Type.DOUBLE -> v is Double
        Type.STRING -> v is String
        Type.SET -> v is Set<*>
    }

    private const val MAX_JSON = 64 * 1024

    private fun deflate(bytes: ByteArray): ByteArray {
        val d = Deflater(Deflater.BEST_COMPRESSION, true)
        d.setDictionary(DICTIONARY.toByteArray(Charsets.UTF_8))
        d.setInput(bytes); d.finish()
        val out = ByteArrayOutputStream(); val buf = ByteArray(512)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return out.toByteArray()
    }

    private fun inflate(bytes: ByteArray): ByteArray {
        val i = Inflater(true)
        i.setDictionary(DICTIONARY.toByteArray(Charsets.UTF_8))
        i.setInput(bytes)
        val out = ByteArrayOutputStream(); val buf = ByteArray(512)
        try {
            while (!i.finished()) {
                val n = i.inflate(buf)
                if (n == 0 && (i.needsInput() || i.needsDictionary())) break
                out.write(buf, 0, n)
                require(out.size() <= MAX_JSON) { "code too large" }
            }
        } catch (e: java.util.zip.DataFormatException) {
            throw IllegalArgumentException("damaged code", e)
        } finally { i.end() }
        require(i.finished() || out.size() > 0) { "damaged code" }
        return out.toByteArray()
    }

    /**
     * Primes deflate with the names and values a share repeats. FROZEN with the `HC1` prefix: changing a
     * byte would make every code made by an earlier version unreadable (a test pins its checksum).
     */
    const val DICTIONARY =
        "true,false,{\"g\":\"sh\",\"d\":{\"language\":\"HEBREW\",\"ENGLISH\",\"location\":\"ISRAEL\",\"DIASPORA\"," +
        "\"show_parsha\":\"show_parsha_weekdays\":\"show_omer\":\"show_gregorian\":\"show_zmanim\":" +
        "\"zmanim_time_format\":\"TWELVE_HOUR\",\"TWENTY_FOUR_HOUR\",\"zmanim_location_source\":\"GPS\",\"MANUAL\"," +
        "\"zmanim_manual_city\":\"zmanim_manual_lat\":\"zmanim_manual_lng\":\"selected_zmanim\":[" +
        "\"alot_hashachar\",\"misheyakir\",\"hanetz\",\"sof_zman_shema_gra\",\"sof_zman_shema_mga\"," +
        "\"sof_zman_tefilla_gra\",\"sof_zman_tefilla_mga\",\"chatzot\",\"mincha_gedola\",\"mincha_ketana\"," +
        "\"plag_hamincha\",\"shkiah\",\"tzet_hakochavim\",\"tzet_rabbeinu_tam\",\"candle_lighting\"," +
        "\"havdalah\",\"havdalah_rt\"],\"reader_text_size\":\"show_tehillim_button\":\"show_parsha_button\":" +
        "\"chitas_button_on\":\"learning_picks\":\"TEHILIM\",\"PORTION\",\"HAFTARAH\",\"TANYA\",\"DAF\"," +
        "\"show_elul_tehillim\":\"prefetch_network\":\"OFF\",\"WIFI\",\"ANY\",\"prefetch_tehillim_days\":" +
        "\"prefetch_parsha_weeks\":\"widget_opacity\":\"reader_opacity\":\"opacity_linked\":" +
        "\"candle_lighting_offset\":\"havdalah_opinion\":\"STANDARD_8_5\",\"MINUTES_42\",\"MINUTES_50\"," +
        "\"MINUTES_72_RT\",\"show_shabbat_banner\":\"show_celestial_arc\":\"nusach\":\"ASHKENAZ\",\"SEFARD\"," +
        "\"EDOT_HAMIZRACH\",\"CHABAD\",\"prayer_buttons_off\":[\"birchot_hashachar\",\"shacharit\",\"mincha\"," +
        "\"candle_lighting\",\"havdalah\",\"kiddush\",\"arvit\",\"shema_al_hamita\"],\"prayer_buttons_on\":" +
        "\"siddur_sections_off\":[\"siddur_kiddush\",\"siddur_birkat_hamazon\",\"siddur_after_blessings\"," +
        "\"siddur_tefilat_haderech\",\"siddur_sheva_brachot\"],\"shul_times\":\"[{\\\"id\\\":\\\"\\\"," +
        "\\\"label\\\":\\\"\\\",\\\"day\\\":\\\"EVE\\\",\\\"DAY\\\",\\\"time\\\":\\\"anchor\\\":\\\"SUNSET\\\"," +
        "\\\"CANDLE_LIGHTING\\\",\\\"HAVDALAH\\\",\\\"SUNRISE\\\",\\\"minutes\\\":\\\"lesson\\\":true}]\"}}"
}

/** RFC 9285 Base45: two bytes become three characters of the QR alphanumeric alphabet. */
object Base45 {
    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"

    fun isAlphabet(c: Char) = ALPHABET.indexOf(c) >= 0

    fun encode(bytes: ByteArray): String {
        val sb = StringBuilder()
        var i = 0
        while (i + 1 < bytes.size) {
            val n = (bytes[i].toInt() and 0xFF) * 256 + (bytes[i + 1].toInt() and 0xFF)
            sb.append(ALPHABET[n % 45]).append(ALPHABET[n / 45 % 45]).append(ALPHABET[n / 2025])
            i += 2
        }
        if (i < bytes.size) {
            val n = bytes[i].toInt() and 0xFF
            sb.append(ALPHABET[n % 45]).append(ALPHABET[n / 45])
        }
        return sb.toString()
    }

    fun decode(text: String): ByteArray {
        val v = text.map { c -> ALPHABET.indexOf(c).also { require(it >= 0) { "damaged code" } } }
        require(v.size % 3 != 1) { "damaged code" }
        val out = ByteArrayOutputStream()
        var i = 0
        while (i + 2 < v.size) {
            val n = v[i] + v[i + 1] * 45 + v[i + 2] * 2025
            require(n <= 0xFFFF) { "damaged code" }
            out.write(n / 256); out.write(n % 256)
            i += 3
        }
        if (i < v.size) {
            val n = v[i] + v[i + 1] * 45
            require(n <= 0xFF) { "damaged code" }
            out.write(n)
        }
        return out.toByteArray()
    }
}
