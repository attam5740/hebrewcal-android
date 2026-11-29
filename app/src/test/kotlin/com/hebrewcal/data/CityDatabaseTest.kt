package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CityDatabaseTest {

    @Test
    fun everyCityHasAHebrewName() {
        for (c in CityDatabase.cities) {
            assertTrue("${c.name} has no Hebrew name", c.nameHe.any { it in 'א'..'ת' })
        }
    }

    @Test
    fun displayNameHeIsTheHebrewCityName() {
        val j = CityDatabase.cities.first { it.name == "Jerusalem" }
        assertEquals("ירושלים", j.displayNameHe)
        assertEquals("X", CityData("X", "Y", 0.0, 0.0).displayNameHe)
    }

    @Test
    fun hebrewNameForListedCities() {
        assertEquals("ירושלים", CityDatabase.hebrewNameFor("Jerusalem"))
        assertEquals("ירושלים", CityDatabase.hebrewNameFor("  jerusalem "))
        assertEquals("ניו יורק", CityDatabase.hebrewNameFor("New York City, USA"))
    }

    @Test
    fun hebrewNameForUnknownIsUnchanged() {
        assertEquals("Springfield", CityDatabase.hebrewNameFor("Springfield"))
    }
}
