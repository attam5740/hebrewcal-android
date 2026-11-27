package com.hebrewcal.data

import com.hebrewcal.data.LearningPick.*
import org.junit.Assert.assertEquals
import org.junit.Test

class LearningPickTest {
    @Test fun freshInstallDefaultsToTehilimAndPortion() {
        assertEquals(setOf(TEHILIM, PORTION), LearningPicks.migrate(null, null, null, null))
    }

    @Test fun oldChitasKeysMigrate() {
        assertEquals(setOf(TEHILIM, PORTION, TANYA), LearningPicks.migrate(false, false, true, null))
    }

    @Test fun oldButtonsOffMigrateToNothing() {
        assertEquals(emptySet<LearningPick>(), LearningPicks.migrate(false, false, false, null))
    }

    @Test fun storedValueWins() {
        assertEquals(setOf(DAF, HAFTARAH), LearningPicks.migrate(true, true, true, "DAF,HAFTARAH"))
        assertEquals(emptySet<LearningPick>(), LearningPicks.migrate(true, true, true, ""))
    }

    @Test fun unknownNamesAreIgnored() {
        assertEquals(setOf(DAF), LearningPicks.migrate(null, null, null, "DAF,BOGUS"))
    }

    @Test fun encodeRoundTripsInPickOrder() {
        assertEquals("TEHILIM,DAF", LearningPicks.encode(setOf(DAF, TEHILIM)))
    }

    @Test fun orderedPicksFollowDeclarationOrder() {
        val p = UserPreferences(learningPicks = setOf(DAF, TANYA, TEHILIM))
        assertEquals(listOf(TEHILIM, TANYA, DAF), p.orderedPicks())
    }

    @Test fun effectivePicksFromPreferencesMigrateOrReadStored() {
        val old = androidx.datastore.preferences.core.mutablePreferencesOf(PreferenceKeys.CHITAS_BUTTON_ON to true)
        assertEquals(setOf(TEHILIM, PORTION, TANYA), effectiveLearningPicks(old))
        val stored = androidx.datastore.preferences.core.mutablePreferencesOf(PreferenceKeys.LEARNING_PICKS to "DAF")
        assertEquals(setOf(DAF), effectiveLearningPicks(stored))
    }
}
