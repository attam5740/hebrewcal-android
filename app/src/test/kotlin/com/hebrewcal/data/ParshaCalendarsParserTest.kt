package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParshaCalendarsParserTest {
    private val json = """
      {"calendar_items":[
        {"title":{"en":"Parashat Hashavua","he":"פרשת השבוע"},
         "displayValue":{"en":"Ki Tavo","he":"כי תבוא"},
         "url":"Deuteronomy.26.1-29.8","ref":"Deuteronomy 26:1-29:8","heRef":"דברים כ״ו:א׳-כ״ט:ח׳",
         "extraDetails":{"aliyot":["Deuteronomy 26:1-26:11","Deuteronomy 26:12-26:15"]}},
        {"title":{"en":"Haftarah","he":"הפטרה"},"ref":"Isaiah 60:1-22"}
      ]}
    """.trimIndent()

    private val jsonWithTanya = json.replace(
        """{"title":{"en":"Haftarah","he":"הפטרה"},"ref":"Isaiah 60:1-22"}""",
        """{"title":{"en":"Haftarah","he":"הפטרה"},"ref":"Isaiah 60:1-22"},
        {"title":{"en":"Tanya Yomi","he":"תניא יומי"},"ref":"Tanya, Part V; Kuntres Acharon 4:35","displayValue":{"en":"8 Kislev","he":"ח כסלו"}}"""
    )

    @Test fun extractsTanyaYomi() {
        val p = ParshaCalendarsParser.parse(jsonWithTanya)!!
        assertEquals("Tanya, Part V; Kuntres Acharon 4:35", p.tanyaRef)
        assertEquals("8 Kislev", p.tanyaLabel)
        assertEquals("ח כסלו", p.tanyaLabelHe)
    }

    @Test fun missingTanyaYomiLeavesRefBlank() {
        assertEquals("", ParshaCalendarsParser.parse(json)!!.tanyaRef)
    }

    @Test fun extractsParshaRefAndNames() {
        val p = ParshaCalendarsParser.parse(json)!!
        assertEquals("Deuteronomy.26.1-29.8", p.sefariaRef)
        assertEquals("Ki Tavo", p.nameEn)
        assertEquals("כי תבוא", p.nameHe)
        assertEquals("דברים כ״ו:א׳-כ״ט:ח׳", p.heRef)
        assertEquals(2, p.aliyot.size)
        assertEquals("Deuteronomy 26:1-26:11", p.aliyot[0])
    }

    @Test fun convertsRefWhenUrlMissing() {
        val noUrl = json.replace("\"url\":\"Deuteronomy.26.1-29.8\",", "")
        assertEquals("Deuteronomy.26.1-29.8", ParshaCalendarsParser.parse(noUrl)!!.sefariaRef)
    }

    @Test fun returnsNullWhenNoParsha() {
        assertNull(ParshaCalendarsParser.parse("""{"calendar_items":[]}"""))
    }

    @Test fun parsesEveryHaftarahItem() {
        val json = """{"calendar_items":[
          {"title":{"en":"Parashat Hashavua"},"displayValue":{"en":"Ha'Azinu","he":"האזינו"},
           "ref":"Deuteronomy 32:1-52","url":"Deuteronomy.32.1-52","heRef":"דברים ל״ב"},
          {"title":{"en":"Haftarah"},"displayValue":{"en":"Hosea 14:2-10","he":"הושע י״ד:ב׳-י׳"},
           "ref":"Hosea 14:2-10","url":"Hosea.14.2-10"},
          {"title":{"en":"Haftarah (S)"},"displayValue":{"en":"Micah 7:18-20","he":"מיכה ז׳"},
           "ref":"Micah 7:18-20"},
          {"title":{"en":"Daf Yomi"},"displayValue":{"en":"x"},"ref":"Berakhot 2"}
        ]}"""
        val p = ParshaCalendarsParser.parse(json)!!
        assertEquals(2, p.haftarot.size)
        assertEquals("Hosea.14.2-10", p.haftarot[0].dottedRef)
        assertEquals("Micah.7.18-20", p.haftarot[1].dottedRef)   // dotted form derived when url is absent
        assertEquals("הושע י״ד:ב׳-י׳", p.haftarot[0].nameHe)
    }

    @Test fun dafItemsAreParsedInOrder() {
        val withDaf = json.replace(
            """{"title":{"en":"Haftarah","he":"הפטרה"},"ref":"Isaiah 60:1-22"}""",
            """{"title":{"en":"Daf Yomi"},"ref":"Meilah 22a","displayValue":{"en":"Meilah 22a","he":"מעילה כ״ב ע״א"},"url":"Meilah.22a"},
            {"title":{"en":"Daf Yomi"},"ref":"Mishnah Kinnim 1:1-4","displayValue":{"en":"Mishnah Kinnim 1:1-4","he":"משנה קינים א׳:א׳-ד׳"},"url":"Mishnah_Kinnim.1.1-4"}"""
        )
        val d = ParshaCalendarsParser.parse(withDaf)!!.dafItems
        assertEquals(listOf("Meilah 22a", "Mishnah Kinnim 1:1-4"), d.map { it.ref })
        assertEquals("מעילה כ״ב ע״א", d[0].nameHe)
        assertEquals(emptyList<Reading>(), ParshaCalendarsParser.parse(json)!!.dafItems)
    }

    private val noParsha = """
      {"calendar_items":[
        {"title":{"en":"Daf Yomi"},"ref":"Meilah 22a","displayValue":{"en":"Meilah 22a","he":"x"}},
        {"title":{"en":"Tanya Yomi"},"ref":"Tanya, Part I; Likkutei Amarim 1","displayValue":{"en":"1 Kislev","he":"א"}}
      ]}
    """.trimIndent()

    @Test fun parseDayWithoutParshaKeepsDafAndTanya() {
        assertNull(ParshaCalendarsParser.parse(noParsha))
        val d = ParshaCalendarsParser.parseDay(noParsha)!!
        assertEquals("", d.sefariaRef)
        assertEquals(listOf("Meilah 22a"), d.dafItems.map { it.ref })
        assertEquals("Tanya, Part I; Likkutei Amarim 1", d.tanyaRef)
    }

    @Test fun parseDayWithParshaMatchesParse() {
        assertEquals(ParshaCalendarsParser.parse(json), ParshaCalendarsParser.parseDay(json))
        assertNull(ParshaCalendarsParser.parseDay("{}"))
    }
}
