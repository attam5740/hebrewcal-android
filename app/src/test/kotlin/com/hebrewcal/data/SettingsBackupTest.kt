package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {

    @Test
    fun roundTripsEveryValueType() {
        val values = mapOf<String, Any>(
            "language" to "HEBREW",
            "show_zmanim" to true,
            "widget_opacity" to 60,
            "a_long" to 3_000_000_000L,
            "reader_text_size" to 18.5f,
            "zmanim_manual_lat" to 43.6532,
            "selected_zmanim" to setOf("alot_hashachar", "chatzot", "shkiah")
        )
        val restored = SettingsBackup.fromJson(SettingsBackup.toJson(values))
        assertEquals(values, restored)
        // The types must survive exactly: DataStore keys are typed.
        assertTrue(restored["widget_opacity"] is Int)
        assertTrue(restored["a_long"] is Long)
        assertTrue(restored["reader_text_size"] is Float)
        assertTrue(restored["zmanim_manual_lat"] is Double)
        assertTrue(restored["selected_zmanim"] is Set<*>)
    }

    @Test
    fun rejectsForeignFiles() {
        for (json in listOf("""{"settings":{}}""", """{"app":"other.app","settings":{}}""", """[1,2]""", "not json")) {
            try {
                SettingsBackup.fromJson(json)
                throw AssertionError("accepted: $json")
            } catch (e: Exception) {
                // expected
            }
        }
    }

    @Test
    fun emptySettingsAreValid() {
        assertEquals(emptyMap<String, Any>(), SettingsBackup.fromJson(SettingsBackup.toJson(emptyMap())))
    }

    @Test
    fun oldBackupKeepsExistingPersonalDates() {
        val existing = mapOf<String, Any>("personal_dates" to "x", "personal_silenced" to "a@1", "personal_alerted" to "b@2", "language" to "ENGLISH")
        val old = mapOf<String, Any>("language" to "HEBREW")
        assertEquals(
            mapOf<String, Any>("language" to "HEBREW", "personal_dates" to "x", "personal_silenced" to "a@1", "personal_alerted" to "b@2"),
            SettingsBackup.restoredValues(existing, old)
        )
    }

    @Test
    fun newBackupReplacesPersonalDates() {
        val existing = mapOf<String, Any>("personal_dates" to "x", "personal_alerted" to "b@2")
        val new = mapOf<String, Any>("personal_dates" to "y")
        assertEquals(new, SettingsBackup.restoredValues(existing, new))
    }

    @Test
    fun oldBackupKeepsExistingShulTimes() {
        // A file from before shul times existed, even one that has personal dates, must not wipe them.
        val existing = mapOf<String, Any>("shul_times" to "[shul]", "personal_dates" to "x", "language" to "ENGLISH")
        val old = mapOf<String, Any>("language" to "HEBREW", "personal_dates" to "y")
        assertEquals(
            mapOf<String, Any>("language" to "HEBREW", "personal_dates" to "y", "shul_times" to "[shul]"),
            SettingsBackup.restoredValues(existing, old)
        )
    }

    @Test
    fun aBackupWithShulTimesReplacesThem() {
        val existing = mapOf<String, Any>("shul_times" to "[old]", "personal_dates" to "x")
        val new = mapOf<String, Any>("shul_times" to "[new]", "personal_dates" to "y")
        assertEquals(new, SettingsBackup.restoredValues(existing, new))
    }

    @Test
    fun personalDatesSurviveSaveAndRestore() {
        // Names with Hebrew and quotes, silenced and alerted reminders: all of it comes back from the file.
        val dates = listOf(
            PersonalDate("a1", "אבי \"הלל\" כהן", Occasion.BIRTHDAY, Sex.MALE, HebrewDay(5773, 9, 18), "2012-12-02", afterSunset = true, leadDays = 7),
            PersonalDate("b2", "Mommy", Occasion.YAHRZEIT, hebrew = HebrewDay(5784, 8, 13), note = "light a candle")
        )
        val stored = mapOf<String, Any>(
            "personal_dates" to PersonalDates.encode(dates),
            "personal_silenced" to "a1@5787",
            "personal_alerted" to "a1@5787,b2@5787"
        )
        val restored = SettingsBackup.restoredValues(emptyMap(), SettingsBackup.fromJson(SettingsBackup.toJson(stored)))
        assertEquals(dates, PersonalDates.decode(restored["personal_dates"] as String))
        assertEquals("a1@5787", restored["personal_silenced"])
        assertEquals("a1@5787,b2@5787", restored["personal_alerted"])
    }

    @Test
    fun shulTimesSurviveSaveAndRestore() {
        val lines = listOf(
            ShulLine("m", "מנחה", ShulDay.EVE, anchor = Anchor.SUNSET, minutes = -10),
            ShulLine("s", "Shacharit \"early\"", ShulDay.DAY, time = "09:00")
        )
        val encoded = ShulTimes.encode(lines)
        val restored = SettingsBackup.restoredValues(
            emptyMap(),
            SettingsBackup.fromJson(SettingsBackup.toJson(mapOf<String, Any>("shul_times" to encoded)))
        )
        assertEquals(encoded, restored["shul_times"])
        assertEquals(lines, ShulTimes.decode(restored["shul_times"] as String))
    }
}
