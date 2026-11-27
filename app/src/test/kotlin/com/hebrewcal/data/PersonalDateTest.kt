package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalDateTest {

    private val sample = listOf(
        PersonalDate(
            id = "a", name = "Abba", occasion = Occasion.YAHRZEIT,
            hebrew = HebrewDay(5780, 9, 25), gregorian = "2019-12-23",
            afterSunset = true, leadDays = 7, note = "Light a candle"
        ),
        PersonalDate(
            id = "b", name = "Dina", occasion = Occasion.BIRTHDAY, sex = Sex.FEMALE,
            hebrew = HebrewDay(5790, 13, 2)
        )
    )

    @Test
    fun encodeDecodeRoundTrip() {
        assertEquals(sample, PersonalDates.decode(PersonalDates.encode(sample)))
    }

    @Test
    fun malformedJsonGivesEmptyList() {
        assertEquals(emptyList<PersonalDate>(), PersonalDates.decode("{oops"))
        assertEquals(emptyList<PersonalDate>(), PersonalDates.decode(null))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val json = """[{"id":"x","name":"N","occasion":"WEDDING","hebrew":{"year":5785,"month":1,"day":1,"extra":1},"future":true}]"""
        val d = PersonalDates.decode(json).single()
        assertEquals("x", d.id)
        assertEquals(Occasion.WEDDING, d.occasion)
        assertEquals(HebrewDay(5785, 1, 1), d.hebrew)
    }

    @Test
    fun backupRoundTripKeepsEntriesAndSilences() {
        val encoded = PersonalDates.encode(sample)
        val values = mapOf<String, Any>("personal_dates" to encoded, "personal_silenced" to "a@5787")
        assertEquals(values, SettingsBackup.fromJson(SettingsBackup.toJson(values)))
    }

    private val badEntry = """{"id":"z","name":"Z","occasion":"FUTURE_KIND","hebrew":{"year":5785,"month":1,"day":1}}"""

    @Test
    fun oneBadEntryDoesNotHideTheOthers() {
        val stored = "[" + badEntry + "," + PersonalDates.encode(sample).trim('[', ']') + "]"
        assertEquals(sample, PersonalDates.decode(stored))
    }

    @Test
    fun savingKeepsUndecodableEntries() {
        val stored = "[" + badEntry + "]"
        val added = sample[0]
        val saved = PersonalDates.edit(stored) { it + added }!!
        assertEquals(listOf(added), PersonalDates.decode(saved))
        assertTrue(saved.contains("FUTURE_KIND"))
        val deleted = PersonalDates.edit(saved) { list -> list.filterNot { it.id == added.id } }!!
        assertTrue(deleted.contains("FUTURE_KIND"))
        assertEquals(emptyList<PersonalDate>(), PersonalDates.decode(deleted))
    }

    @Test
    fun nonArrayStoredValueIsNeverOverwritten() {
        assertEquals(null, PersonalDates.edit("{oops") { it + sample[0] })
    }
}
