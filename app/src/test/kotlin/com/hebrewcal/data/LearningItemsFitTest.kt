package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningItemsFitTest {

    // 10px per char, glyph-only item 40px, text gap 0, item gap 10px.
    private val measure = { s: String -> s.length * 10f }
    private fun item(p: LearningPick, text: String?) = LearningItem(p, text?.let { PillSpec(it, null) })
    private fun detail(p: LearningPick, title: String, d: String) = LearningItem(p, PillSpec(title, d))

    private fun collapsed(items: List<LearningItem>, budget: Float) =
        LearningItemsFit.collapsed(items, budget, glyphPx = 40f, gapPx = 10f, measure = measure)
    private fun expanded(items: List<LearningItem>, budget: Float) =
        LearningItemsFit.expanded(items, budget, glyphPx = 40f, gapPx = 10f, measure = measure)

    private val five = listOf(
        item(LearningPick.TEHILIM, "aaaaaaaaaa"), item(LearningPick.PORTION, "bbbbbbbbbb"),
        item(LearningPick.HAFTARAH, "cccccccccc"), item(LearningPick.TANYA, "dddddddddd"),
        item(LearningPick.DAF, "eeeeeeeeee")
    )

    @Test fun threeItemsFitOneRow() {
        // each 40 + 100 = 140 wide: 3 * 140 + 2 * 10 = 440
        val out = expanded(five.take(3), 440f)
        assertEquals(listOf(0, 0, 0), out.map { it.row })
        assertEquals(listOf("aaaaaaaaaa", "bbbbbbbbbb", "cccccccccc"), out.map { it.text })
    }

    @Test fun fiveItemsWrapToSecondRowExpanded() {
        val out = expanded(five, 440f)
        assertEquals(listOf(0, 0, 0, 1, 1), out.map { it.row })
        assertTrue(out.all { it.text != null })
        assertEquals(five.map { it.pick }, out.map { it.pick })
    }

    @Test fun collapsedNeverDropsAnItem() {
        val out = collapsed(five, 5 * 40f + 4 * 10f + 15f) // room for the glyphs and little else
        assertEquals(5, out.size)
        assertTrue(out.all { it.row == 0 })
        assertNull(out.last().text)
    }

    @Test fun collapsedTrailingItemsGoGlyphOnlyFirst() {
        val out = collapsed(five, 340f)
        val firstNull = out.indexOfFirst { it.text == null }
        assertTrue(firstNull >= 0)
        assertTrue(out.drop(firstNull).all { it.text == null })
        assertNotNull(out.first().text)
    }

    @Test fun collapsedShortensBeforeGoingGlyphOnly() {
        val items = listOf(
            detail(LearningPick.TEHILIM, "Daily Tehillim", "49-54"), item(LearningPick.PORTION, "Bereshit")
        )
        // full: 22 chars (220px) + 8 chars (80px) + 2 glyphs + 1 gap = 390px
        val out = collapsed(items, 350f)
        assertNotNull(out[0].text)
        assertNotNull(out[1].text)
        assertTrue(out[0].text!!.contains("…"))
        assertTrue(out[0].text!!.endsWith("49-54"))
        assertEquals("Bereshit", out[1].text)
    }

    @Test fun unavailableReferenceIsGlyphOnly() {
        val items = listOf(item(LearningPick.TEHILIM, "aaaa"), LearningItem(LearningPick.HAFTARAH, null))
        val out = expanded(items, 400f)
        assertEquals("aaaa", out[0].text)
        assertNull(out[1].text)
        assertEquals(listOf(0, 0), out.map { it.row })
    }

    @Test fun neverMoreThanTwoRows() {
        val many = LearningPick.values().toList().flatMap { p -> listOf(item(p, "xxxxxxxxxxxx")) } +
            five.map { item(it.pick, "yyyyyyyyyyyy") }
        val out = expanded(many, 120f)
        assertEquals(many.size, out.size)
        assertTrue(out.all { it.row in 0..1 })
    }

    @Test fun portionReferenceJoinsNameAndAliyah() {
        val p = SegmentPortion.Text("parsha", "Genesis 1", "Bereshit", openAliyah = 0)
        assertEquals("Bereshit · First",
            LearningItems.referenceFor(LearningPick.PORTION, p, hebrew = false)?.full)
        assertNull(LearningItems.referenceFor(LearningPick.DAF, SegmentPortion.Unavailable, false))
        assertEquals("Berakhot 2a", LearningItems.referenceFor(LearningPick.DAF, SegmentPortion.Daf(1..1, "Berakhot 2a"), false)?.full)
    }

    @Test fun aSpecialReadingPillHasNoAliyahSuffix() {
        val p = SegmentPortion.Text("parsha", "Exodus.17.8-16", "Purim", foldAliyot = true)
        assertEquals("Purim", LearningItems.referenceFor(LearningPick.PORTION, p, hebrew = false)!!.full)
    }
}
