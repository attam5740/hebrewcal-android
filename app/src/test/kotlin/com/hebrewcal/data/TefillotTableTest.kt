package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TefillotTableTest {

    @Test fun birkatHamazonExistsInEveryNusachWithoutFallback() {
        for (n in Nusach.values()) {
            val r = Tefillot.tableRefs(TableText.BIRKAT_HAMAZON, n)
            assertTrue(r.refs.isNotEmpty())
            assertNull(r.shownFrom)
        }
    }

    @Test fun ashkenazPathsMatchTheIndex() {
        assertEquals(listOf("Siddur Ashkenaz, Berachot, Birkat HaMazon"), Tefillot.tableRefs(TableText.BIRKAT_HAMAZON, Nusach.ASHKENAZ).refs)
        assertEquals(listOf("Siddur Ashkenaz, Shabbat, Shabbat Evening, Kiddush"), Tefillot.tableRefs(TableText.KIDDUSH_EVENING, Nusach.ASHKENAZ).refs)
        assertEquals(listOf("Siddur Ashkenaz, Berachot, Tefillat HaDerech"), Tefillot.tableRefs(TableText.TEFILAT_HADERECH, Nusach.ASHKENAZ).refs)
        assertEquals(
            listOf(SiddurIndex.ALL_UNDER + "Siddur Ashkenaz, Berachot, Birkat Hanehenin, Eating, Brachot Achronot"),
            Tefillot.tableRefs(TableText.AFTER_BLESSINGS, Nusach.ASHKENAZ).refs
        )
    }

    @Test fun aMissingTextFallsBackAndSaysSo() {
        // Siddur Ashkenaz on Sefaria has no Yom Tov Kiddush and no Sheva Brachot.
        val r = Tefillot.tableRefs(TableText.KIDDUSH_YOM_TOV_EVENING, Nusach.ASHKENAZ)
        assertEquals(Nusach.SEFARD, r.shownFrom)
        assertEquals(listOf("Siddur Sefard, Holidays, Yom Tov Eve Kiddush"), r.refs)
        assertEquals(Nusach.SEFARD, Tefillot.tableRefs(TableText.SHEVA_BRACHOT, Nusach.ASHKENAZ).shownFrom)
        // Edot HaMizrach has no Yom Tov Kiddush of its own; its Shabbat Kiddush is not a substitute.
        val e = Tefillot.tableRefs(TableText.KIDDUSH_YOM_TOV_DAY, Nusach.EDOT_HAMIZRACH)
        assertEquals(Nusach.SEFARD, e.shownFrom)
        assertEquals(listOf("Siddur Sefard, Holidays, Yom Tov Daytime Kiddush"), e.refs)
    }

    @Test fun chabadUsesItsOwnSiddurForBlessingsAndSefardForKiddush() {
        assertEquals(listOf("Weekday Siddur Chabad, Blessings, The Travelers' Prayer"), Tefillot.tableRefs(TableText.TEFILAT_HADERECH, Nusach.CHABAD).refs)
        assertNull(Tefillot.tableRefs(TableText.TEFILAT_HADERECH, Nusach.CHABAD).shownFrom)
        assertEquals(listOf("Weekday Siddur Chabad, Blessings, Berakha Acharona"), Tefillot.tableRefs(TableText.AFTER_BLESSINGS, Nusach.CHABAD).refs)
        val k = Tefillot.tableRefs(TableText.KIDDUSH_EVENING, Nusach.CHABAD)
        assertEquals(listOf("Siddur Sefard, Shabbat Evening Meal, Shabbat Eve Kiddush"), k.refs)
        assertEquals(Nusach.SEFARD, k.shownFrom)
    }

    @Test fun sefardNeedsNoFallback() {
        for (t in TableText.values()) assertNull(t.name, Tefillot.tableRefs(t, Nusach.SEFARD).shownFrom)
        assertEquals(
            listOf("Siddur Sefard, Blessings, Me'ein Shalosh", "Siddur Sefard, Blessings, Borei Nefashot"),
            Tefillot.tableRefs(TableText.AFTER_BLESSINGS, Nusach.SEFARD).refs
        )
    }

    @Test fun shownFromIsNeverTheAskedNusach() {
        for (n in Nusach.values()) for (t in TableText.values()) {
            val r = Tefillot.tableRefs(t, n)
            assertTrue("$t/$n", r.shownFrom != n)
            val book = r.refs.first().removePrefix(SiddurIndex.ALL_UNDER)
            if (r.shownFrom == null) assertTrue("$t/$n: $book",
                book.startsWith(OWN_BOOK.getValue(n)) || book.startsWith(OWN_MACHZOR.getValue(n)))
        }
    }

    @Test fun tableSpecsCoverEveryKind() {
        assertEquals(TableText.values().size, TableText.values().count { Tefillot.tableRefs(it, Nusach.SEFARD).refs.isNotEmpty() })
        for (n in Nusach.values()) {
            val specs = Tefillot.tableSpecs(n)
            for (t in TableText.values()) assertTrue("$t/$n", specs.containsAll(Tefillot.tableRefs(t, n).refs))
            assertEquals(specs.distinct(), specs)
        }
    }

    @Test fun tableSpecsHaveNoDuplicates() {
        val specs = Tefillot.tableSpecs(Nusach.ASHKENAZ)
        assertEquals(specs.distinct(), specs)
        assertTrue(specs.contains("Siddur Ashkenaz, Berachot, Birkat HaMazon"))
    }

    @Test fun roshHashanahNightUsesTheMachzorim() {
        val k = TableText.KIDDUSH_ROSH_HASHANAH_EVENING
        assertEquals(TableRefs(listOf("Machzor Rosh Hashanah Ashkenaz, Kiddush"), null), Tefillot.tableRefs(k, Nusach.ASHKENAZ))
        assertEquals(TableRefs(listOf("Machzor Rosh Hashanah Sefard, Kiddush"), null), Tefillot.tableRefs(k, Nusach.SEFARD))
        assertEquals(TableRefs(listOf("Machzor Rosh Hashanah Edot HaMizrach, Nighttime Kiddush"), null),
            Tefillot.tableRefs(k, Nusach.EDOT_HAMIZRACH))
        assertEquals(TableRefs(listOf("Machzor Rosh Hashanah Sefard, Kiddush"), Nusach.SEFARD), Tefillot.tableRefs(k, Nusach.CHABAD))
        for (n in Nusach.values()) {
            assertTrue(Tefillot.tableRefs(k, n).refs.isNotEmpty())
            assertTrue(Tefillot.tableSpecs(n).containsAll(Tefillot.tableRefs(k, n).refs))
        }
    }

    private companion object {
        val OWN_BOOK = mapOf(
            Nusach.ASHKENAZ to "Siddur Ashkenaz,", Nusach.SEFARD to "Siddur Sefard,",
            Nusach.EDOT_HAMIZRACH to "Siddur Edot HaMizrach,", Nusach.CHABAD to "Weekday Siddur Chabad,"
        )
        val OWN_MACHZOR = Nusach.values().associateWith { "Machzor Rosh Hashanah " + when (it) {
            Nusach.ASHKENAZ -> "Ashkenaz,"; Nusach.SEFARD -> "Sefard,"
            Nusach.EDOT_HAMIZRACH -> "Edot HaMizrach,"; Nusach.CHABAD -> "Chabad,"
        } }
    }
}
