package com.hebrewcal.ui.reader

import com.hebrewcal.data.SegmentPortion
import com.hebrewcal.data.SpecialReading
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderLinksTest {
    private val esther = SpecialReading("Esther", labelEn = "Megillat Esther", labelHe = "מגילת אסתר")
    private fun special(weeklyTitle: String) = ReaderViewModel.UiState(
        mode = "parsha", title = "Purim",
        weeklyAlternative = SegmentPortion.Text("parsha", "Genesis.47.28-50.26", weeklyTitle),
        megillah = esther, foldAliyot = true
    )

    @Test fun specialDayLinksToTheWeekAndTheMegillah() {
        assertEquals(listOf("This week: Vayechi", "Megillat Esther"), ReaderLinks.rows(special("Vayechi"), hebrew = false).map { it.first })
        assertEquals(listOf(ReaderLink.WEEKLY, ReaderLink.MEGILLAH), ReaderLinks.rows(special("Vayechi"), false).map { it.second })
    }

    @Test fun hebrewLinks() {
        assertEquals(listOf("השבוע: ויחי", "מגילת אסתר"), ReaderLinks.rows(special("ויחי"), hebrew = true).map { it.first })
    }

    @Test fun ordinaryReadingHasNoLinks() {
        assertEquals(emptyList<Pair<String, ReaderLink>>(), ReaderLinks.rows(ReaderViewModel.UiState(mode = "parsha", title = "Vayechi"), false))
    }

    @Test fun aLinkedTextLinksBackToTheDaysReading() {
        val back = ReaderViewModel.UiState(
            mode = "parsha", title = "Vayechi",
            specialReturn = SegmentPortion.Text("parsha", "Numbers.28.1-15", "Rosh Chodesh", foldAliyot = true)
        )
        assertEquals(listOf("Today's reading: Rosh Chodesh" to ReaderLink.RETURN), ReaderLinks.rows(back, false))
    }

    @Test fun hebrewLinkBack() {
        // The titles are in the intent's language, and the prefix follows it: never "קריאת היום: Rosh Chodesh".
        val back = ReaderViewModel.UiState(
            mode = "parsha", title = "ויחי",
            specialReturn = SegmentPortion.Text("parsha", "Numbers.28.1-15", "ראש חודש", foldAliyot = true)
        )
        assertEquals(listOf("קריאת היום: ראש חודש"), ReaderLinks.rows(back, true).map { it.first })
    }

    @Test fun aMegillahOpensAsTheWholeBook() {
        assertEquals("Esther.1-10", ReaderLinks.megillahRef("Esther"))
        assertEquals("Song of Songs.1-8", ReaderLinks.megillahRef("Song of Songs"))
        assertEquals("Ruth.1-4", ReaderLinks.megillahRef("Ruth"))
        assertEquals("Lamentations.1-5", ReaderLinks.megillahRef("Lamentations"))
        assertEquals("Ecclesiastes.1-12", ReaderLinks.megillahRef("Ecclesiastes"))
    }
}
