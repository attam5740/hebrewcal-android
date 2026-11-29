package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiddurPrayersTest {
    @Test fun everyButtonAndSectionBelongsToOnePrayer() {
        PrayerButton.values().forEach { b -> assertEquals(b.name, 1, SiddurPrayer.values().count { it.button == b }) }
        SiddurSection.values().forEach { s -> assertEquals(s.name, 1, SiddurPrayer.values().count { it.section == s }) }
    }

    @Test fun everyPrayerHasItsOwnEmoji() {
        assertEquals(SiddurPrayer.values().size, SiddurPrayer.values().map { it.emoji }.toSet().size)
    }

    @Test fun existingEmojisAreKept() {
        assertEquals("🌅", SiddurPrayer.BIRCHOT_HASHACHAR.emoji)
        assertEquals("☀️", SiddurPrayer.SHACHARIT.emoji)
        assertEquals("🌇", SiddurPrayer.MINCHA.emoji)
        assertEquals("🌃", SiddurPrayer.ARVIT.emoji)
        assertEquals("🌙", SiddurPrayer.SHEMA_AL_HAMITA.emoji)
        assertEquals("🕯️", SiddurPrayer.CANDLE_LIGHTING.emoji)
        assertEquals("🍷", SiddurPrayer.KIDDUSH.emoji)
    }

    @Test fun aTickCountsFromEitherStore() {
        val none = emptySet<String>()
        assertTrue(SiddurPrayer.KIDDUSH.isOn(setOf(PrayerButton.KIDDUSH.key), none))
        assertTrue(SiddurPrayer.KIDDUSH.isOn(none, setOf(SiddurSection.KIDDUSH.key)))
        assertFalse(SiddurPrayer.KIDDUSH.isOn(none, none))
        assertTrue(SiddurPrayer.SHACHARIT.isOn(setOf(PrayerButton.SHACHARIT.key), none))
        assertTrue(SiddurPrayer.BIRKAT_HAMAZON.isOn(none, setOf(SiddurSection.BIRKAT_HAMAZON.key)))
    }

    @Test fun theGroupsSplitDailyFromSpecial() {
        assertEquals(
            listOf(SiddurPrayer.CANDLE_LIGHTING, SiddurPrayer.KIDDUSH, SiddurPrayer.HAVDALAH, SiddurPrayer.SHEVA_BRACHOT),
            SiddurPrayer.values().filter { it.group == SiddurGroup.SPECIAL }
        )
    }
}
