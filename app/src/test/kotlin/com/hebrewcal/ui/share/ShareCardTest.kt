package com.hebrewcal.ui.share

import com.hebrewcal.data.CardOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShareCardTest {

    private val date = LocalDate.of(2026, 10, 16)

    @Test
    fun `file name carries the date, look and language`() {
        assertEquals("shabbat-2026-10-16-night-en.png", ShareCard.fileName(date, print = false, hebrew = false))
        assertEquals("shabbat-2026-10-16-print-he.png", ShareCard.fileName(date, print = true, hebrew = true))
    }

    @Test
    fun `changing the look changes the file name`() {
        assertTrue(ShareCard.fileName(date, false, false) != ShareCard.fileName(date, true, false))
    }

    @Test
    fun `options survive a save and restore`() {
        val o = ShareOptions(
            hebrew = true, sendAs = ShareOptions.SendAs.TEXT, print = true, morningZmanim = false,
            shulTimes = false, credit = false
        )
        assertEquals(o, ShareOptions.fromSaveList(o.toSaveList()))
        assertEquals(ShareOptions(hebrew = false), ShareOptions.fromSaveList(ShareOptions(hebrew = false).toSaveList()))
    }

    @Test
    fun `defaults send image and text with everything included`() {
        val o = ShareOptions(hebrew = false)
        assertEquals(ShareOptions.SendAs.BOTH, o.sendAs)
        assertFalse(o.print)
        assertTrue(o.includesImage && o.includesText)
        assertEquals(CardOptions(hebrew = false, print = false), o.toCardOptions())
        assertFalse(o.morningZmanim)
    }

    @Test
    fun `options map onto card options`() {
        val o = ShareOptions(
            hebrew = true, print = true, morningZmanim = true,
            shulTimes = false, credit = false
        )
        assertEquals(
            CardOptions(hebrew = true, print = true, morningZmanim = true, shulTimes = false, credit = false),
            o.toCardOptions()
        )
    }

    @Test
    fun `send as picks image, text or both`() {
        val img = ShareOptions(hebrew = false, sendAs = ShareOptions.SendAs.IMAGE)
        assertTrue(img.includesImage); assertFalse(img.includesText)
        val txt = ShareOptions(hebrew = false, sendAs = ShareOptions.SendAs.TEXT)
        assertFalse(txt.includesImage); assertTrue(txt.includesText)
    }
}
