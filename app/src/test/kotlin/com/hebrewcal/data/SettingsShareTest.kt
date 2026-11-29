package com.hebrewcal.data

import androidx.datastore.preferences.core.Preferences
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.MessageDigest

class SettingsShareTest {
    private val shul = ShulTimes.encode(listOf(
        ShulLine("1", "Mincha & Kabbalat Shabbat", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = -10),
        ShulLine("2", "Shacharit", ShulDay.DAY, time = "09:00"),
        ShulLine("3", "Parsha shiur", ShulDay.DAY, time = "17:30", lesson = true)
    ))

    /** A heavily customised phone: far more changed settings than most users have. */
    private val full: Map<String, Any> = mapOf(
        "language" to "HEBREW", "location" to "ISRAEL", "show_parsha_weekdays" to true, "show_zmanim" to true,
        "zmanim_time_format" to "TWENTY_FOUR_HOUR", "zmanim_location_source" to "MANUAL",
        "zmanim_manual_city" to "Jerusalem", "zmanim_manual_lat" to 31.7683, "zmanim_manual_lng" to 35.2137,
        "selected_zmanim" to setOf("alot_hashachar", "hanetz", "sof_zman_shema_gra", "sof_zman_tefilla_gra",
            "chatzot", "plag_hamincha", "shkiah", "tzet_hakochavim", "candle_lighting", "havdalah"),
        "reader_text_size" to 22.5f, "learning_picks" to "TEHILIM,PORTION,TANYA,DAF",
        "prefetch_network" to "ANY", "prefetch_tehillim_days" to 14, "widget_opacity" to 80, "opacity_linked" to false,
        "candle_lighting_offset" to 40, "havdalah_opinion" to "MINUTES_72_RT", "nusach" to "CHABAD",
        "prayer_buttons_off" to setOf("kiddush", "arvit"), "siddur_sections_off" to setOf("siddur_sheva_brachot"),
        "shul_times" to shul, "setup_done" to true,
        "personal_dates" to """[{"id":"a","name":"Sarah","occasion":"YAHRZEIT","hebrew":{"year":5780,"month":7,"day":9}}]""",
        "personal_silenced" to "x", "personal_alerted" to "y"
    )

    @Test fun base45RoundTripsEveryLength() {
        for (n in 0..40) {
            val bytes = ByteArray(n) { (it * 37 + n).toByte() }
            assertArrayEquals("length $n", bytes, Base45.decode(Base45.encode(bytes)))
        }
        assertEquals("QED8WEX0", Base45.encode("ietf!".toByteArray()))
        assertEquals("%69 VD92EX0", Base45.encode("Hello!!".toByteArray()))
    }

    @Test fun aCodeRoundTrips() {
        val shared = SettingsShare.select(full, setOf(SharePart.SETTINGS, SharePart.SHUL, SharePart.CITY))
        val back = SettingsShare.fromCode(SettingsShare.toCode(shared))
        assertEquals(shared.parts, back.parts)
        assertEquals(shared.values, back.values)
    }

    @Test fun aCodeIsPlainQrAlphanumericText() {
        val code = SettingsShare.toCode(SettingsShare.select(full, setOf(SharePart.SETTINGS)))
        assertTrue(code.startsWith("HC1:"))
        assertTrue(code, code.all { it in "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:" })
    }

    @Test fun aHeavilyCustomisedPhoneStaysWithinTheQrBudget() {
        val all = SettingsShare.toCode(SettingsShare.select(full, setOf(SharePart.SETTINGS, SharePart.SHUL, SharePart.CITY)))
        val settingsOnly = SettingsShare.toCode(SettingsShare.select(full, setOf(SharePart.SETTINGS)))
        println("code size: all=${all.length} settings only=${settingsOnly.length}")
        assertTrue("all=${all.length}", all.length <= SettingsShare.QR_LIMIT)
        assertTrue(settingsOnly.length < all.length)
    }

    @Test fun personalDatesNeverGoInACode() {
        try { SettingsShare.toCode(SettingsShare.select(full, setOf(SharePart.PERSONAL))); fail() } catch (e: IllegalArgumentException) {}
        val sel = SettingsShare.select(full, setOf(SharePart.SETTINGS, SharePart.SHUL, SharePart.CITY))
        assertFalse(sel.values.keys.any { it.startsWith("personal_") })
    }

    @Test fun whatIsAboutThisPhoneIsNeverShared() {
        val all = SettingsShare.select(full, SharePart.values().toSet())
        assertFalse("setup_done" in all.values)
        assertFalse("personal_silenced" in all.values)
        assertFalse("personal_alerted" in all.values)
    }

    @Test fun theCityTravelsOnlyWhenChosen() {
        val noCity = SettingsShare.select(full, setOf(SharePart.SETTINGS))
        assertFalse(noCity.values.keys.any { it.startsWith("zmanim_manual") || it == "zmanim_location_source" })
        assertTrue("zmanim_manual_lat" in SettingsShare.select(full, setOf(SharePart.CITY)).values)
    }

    private fun codeOf(json: String): String {
        // Rebuild a code from raw JSON with the same codec, to test what a newer sender might write.
        val m = SettingsShare::class.java.getDeclaredMethod("deflate", ByteArray::class.java).apply { isAccessible = true }
        return SettingsShare.PREFIX + Base45.encode(m.invoke(SettingsShare, json.toByteArray()) as ByteArray)
    }

    @Test fun anOlderAppIgnoresNamesItDoesNotKnow() {
        val s = SettingsShare.fromCode(codeOf("""{"g":"sx","d":{"language":"HEBREW","future_setting":7,"another":["a"]}}"""))
        assertEquals(mapOf<String, Any>("language" to "HEBREW"), s.values)
        assertEquals(setOf(SharePart.SETTINGS), s.parts)
    }

    @Test fun aValueOfTheWrongTypeIsSkippedNotStored() {
        val s = SettingsShare.fromCode(codeOf("""{"g":"s","d":{"widget_opacity":"loud","show_zmanim":true,"selected_zmanim":[1,2]}}"""))
        assertEquals(mapOf<String, Any>("show_zmanim" to true), s.values)
    }

    @Test fun aValueOfAnotherPartIsNotTrusted() {
        val s = SettingsShare.fromCode(codeOf("""{"g":"s","d":{"language":"HEBREW","zmanim_manual_lat":1.5,"personal_dates":"[]"}}"""))
        assertEquals(setOf("language"), s.values.keys)
    }

    @Test fun aNewerWrapperIsRefusedWithAHelpfulMessage() {
        try { SettingsShare.fromCode("HC2:ABC"); fail() } catch (e: IllegalArgumentException) { assertTrue(e.message!!.contains("update")) }
    }

    @Test fun damagedCodesFailCleanly() {
        for (bad in listOf("", "hello", "HC1:", "HC1:!!!", "HC1:AAAAAAAAAAAAAAAAAA", "HC1:" + "0".repeat(3000))) {
            try { SettingsShare.fromCode(bad); if (bad == "HC1:") fail("empty body") } catch (e: IllegalArgumentException) {}
        }
    }

    @Test fun aFileRoundTripsAndDeclaresItsParts() {
        val shared = SettingsShare.select(full, setOf(SharePart.SETTINGS, SharePart.PERSONAL))
        val back = SettingsShare.fromFile(SettingsShare.toFile(shared))
        assertEquals(shared.parts, back.parts)
        assertEquals(shared.values, back.values)
    }

    @Test fun anOldFullBackupIsReadByWhatItHolds() {
        val old = SettingsBackup.toJson(full)
        val s = SettingsShare.fromFile(old)
        assertEquals(SharePart.values().toSet(), s.parts)
        assertFalse("setup_done" in s.values)
        val noPersonal = SettingsShare.fromFile(SettingsBackup.toJson(full - "personal_dates" - "shul_times"))
        assertEquals(setOf(SharePart.SETTINGS, SharePart.CITY), noPersonal.parts)
    }

    @Test fun aSettingsFileLeavesMyPersonalDatesAlone() {
        val incoming = SettingsShare.select(full, setOf(SharePart.SETTINGS))
        val mine = mapOf<String, Any>("personal_dates" to "[mine]", "language" to "ENGLISH", "show_zmanim" to false, "widget_opacity" to 50)
        val c = SettingsShare.changes(mine, incoming, setOf(SharePart.SETTINGS), PersonalMode.ADD)
        assertFalse("personal_dates" in c.set || "personal_dates" in c.remove)
        assertEquals("HEBREW", c.set["language"])
    }

    @Test fun aSettingLeftAtDefaultBySenderResetsMine() {
        val incoming = Shared(setOf(SharePart.SETTINGS), mapOf("language" to "HEBREW"))
        val mine = mapOf<String, Any>("language" to "ENGLISH", "widget_opacity" to 50, "shul_times" to "[]", "zmanim_manual_lat" to 1.0)
        val c = SettingsShare.changes(mine, incoming, setOf(SharePart.SETTINGS), PersonalMode.ADD)
        assertEquals(setOf("widget_opacity"), c.remove)      // not shul or city: other parts are untouched
    }

    @Test fun aPartTheUserUntickedIsNotApplied() {
        val incoming = SettingsShare.select(full, setOf(SharePart.SETTINGS, SharePart.CITY))
        val c = SettingsShare.changes(emptyMap(), incoming, setOf(SharePart.SETTINGS), PersonalMode.ADD)
        assertFalse(c.set.keys.any { it.startsWith("zmanim_manual") })
    }

    @Test fun personalDatesAreAddedWithoutDuplicatesOrReplaced() {
        val mine = """[{"id":"a","name":"Mine","occasion":"YAHRZEIT","hebrew":{"year":1,"month":1,"day":1}}]"""
        val theirs = """[{"id":"a","name":"Theirs","occasion":"YAHRZEIT","hebrew":{"year":1,"month":1,"day":1}},""" +
            """{"id":"b","name":"New","occasion":"BIRTHDAY","hebrew":{"year":2,"month":2,"day":2}}]"""
        val incoming = Shared(setOf(SharePart.PERSONAL), mapOf("personal_dates" to theirs))
        val add = SettingsShare.changes(mapOf("personal_dates" to mine), incoming, setOf(SharePart.PERSONAL), PersonalMode.ADD)
        val names = PersonalDates.decode(add.set["personal_dates"] as String).map { it.name }
        assertEquals(listOf("Mine", "New"), names)
        val rep = SettingsShare.changes(mapOf("personal_dates" to mine), incoming, setOf(SharePart.PERSONAL), PersonalMode.REPLACE)
        assertEquals(theirs, rep.set["personal_dates"])
        assertEquals(setOf("personal_dates"), add.set.keys)
    }

    @Test fun everyStoredPreferenceIsInTheRegistry() {
        val missing = PreferenceKeys::class.java.declaredFields
            .filter { Preferences.Key::class.java.isAssignableFrom(it.type) }
            .map { f -> f.isAccessible = true; (f.get(PreferenceKeys) as Preferences.Key<*>).name }
            .filter { it !in SettingsShare.KNOWN_NAMES }
        assertTrue("add to SettingsShare.REGISTRY (decide its part): $missing", missing.isEmpty())
    }

    @Test fun theDictionaryIsFrozen() {
        val sha = MessageDigest.getInstance("SHA-256").digest(SettingsShare.DICTIONARY.toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertEquals("changing the HC1 dictionary breaks every code ever made; use a new prefix instead", "9b80de28f8c6b22dd79839389a90c727bbfeec3c5ac0ce1ece7a3ec1ffd477b3", sha)
    }

    @Test fun aCodePastedInsideAMessageIsFound() {
        val shared = SettingsShare.select(full, setOf(SharePart.SETTINGS, SharePart.SHUL))
        val code = SettingsShare.toCode(shared)
        for (text in listOf(code, "  $code\n", "Here are my settings: $code", "My settings:\n$code\nEnjoy!", "$code.", "$code ")) {
            assertEquals(text, shared.values, SettingsShare.parse(text).values)
        }
    }

    @Test fun aNewerCodeInAMessageSaysToUpdate() {
        try { SettingsShare.parse("try this HC2:ABCDEF"); fail() } catch (e: IllegalArgumentException) { assertTrue(e.message!!.contains("update the app")) }
    }
}
