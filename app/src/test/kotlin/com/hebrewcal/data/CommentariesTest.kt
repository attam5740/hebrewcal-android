package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentariesTest {
    private fun link(category: String, en: String, he: String, ref: String) =
        """{"category":"$category","collectiveTitle":{"en":"$en","he":"$he"},"ref":"$ref"}"""

    private val links = "[" + listOf(
        link("Commentary", "Steinsaltz", "ביאור שטיינזלץ", "Steinsaltz on Arakhin 12a:3"),
        link("Essay", "Introductions", "הקדמות", "Introductions, Arakhin"),
        link("Commentary", "Rashi", "רש\\\"י", "Rashi on Arakhin 12a:3:10"),
        link("Quoting Commentary", "Gevurat Ari", "גבורת ארי", "Gevurat Ari on Taanit 29a:5"),
        link("Commentary", "Rashi", "רש\\\"י", "Rashi on Arakhin 12a:3:2"),
        link("Commentary", "Abarbanel", "אברבנאל", "Abarbanel on Arakhin 12a:3"),
        link("Commentary", "Tosafot", "תוספות", "Tosafot on Arakhin 12a:3:1")
    ).joinToString(",") + "]"

    @Test fun keepsOnlyCommentaryInTraditionalThenAlphabeticalOrder() {
        val c = Commentaries.parseLinks(links)
        assertEquals(listOf("Rashi", "Tosafot", "Steinsaltz", "Abarbanel"), c.map { it.titleEn })
        assertEquals("רש\"י", c[0].titleHe)
    }

    @Test fun aCommentatorsRefsFollowTheirNumbers() {
        assertEquals(listOf("Rashi on Arakhin 12a:3:2", "Rashi on Arakhin 12a:3:10"), Commentaries.parseLinks(links)[0].refs)
    }

    @Test fun brokenListsGiveNothing() {
        assertTrue(Commentaries.parseLinks("[]").isEmpty())
        assertTrue(Commentaries.parseLinks("{\"error\":\"x\"}").isEmpty())
    }

    @Test fun aCommentTextIsFlattenedAndStripped() {
        val e = Commentaries.parseText("Rashi on X", """{"he":["<b>והא תני</b> - ראשון","<br>המשך"],"text":"First &amp; second"}""")
        assertEquals("והא תני - ראשון המשך", e.he)
        assertEquals("First & second", e.en)
    }

    @Test fun nestedTextsAreFlattenedToo() {
        val e = Commentaries.parseText("Ramban on Y", """{"he":[["א","ב"],["ג"]],"text":[]}""")
        assertEquals("א ב ג", e.he)
        assertEquals("", e.en)
    }

    @Test fun aVersesRefByBook() {
        assertEquals("Arakhin 12a:3", Commentaries.verseRef(DafSequence.BOOK, DafSequence.indicesFor("Arakhin 12")!!.first, 3))
        assertEquals("Genesis 37:3", Commentaries.verseRef("Genesis", 37, 3))
        assertEquals("I Samuel 5:2", Commentaries.verseRef("I_Samuel", 5, 2))
        assertEquals("Psalms 90:1", Commentaries.verseRef("Psalms", 90, 1))
    }

    @Test fun theMegillotHaveCommentaries() {
        assertEquals("Esther 3:1", Commentaries.verseRef("Esther", 3, 1))
        assertEquals("Lamentations 1:1", Commentaries.verseRef("Lamentations", 1, 1))
        assertEquals("Song of Songs 2:4", Commentaries.verseRef("Song_of_Songs", 2, 4))
        assertEquals("Ruth 1:16", Commentaries.verseRef("Ruth", 1, 16))
        assertEquals("Ecclesiastes 1:2", Commentaries.verseRef("Ecclesiastes", 1, 2))
    }

    @Test fun tanyaHasNoCommentaries() {
        assertNull(Commentaries.verseRef("Tanya, Part I; Likkutei Amarim", 12, 3))
    }

    @Test fun smallListsOpenEveryCommentatorLongOnesTheFirstTwo() {
        val few = Commentaries.parseLinks(links)
        assertEquals(few.map { it.titleEn }.toSet(), Commentaries.initiallyOpen(few))
        val many = (1..10).map { Commentaries.Commentator("C$it", "C$it", listOf("C$it on X")) }
        assertEquals(setOf("C1", "C2"), Commentaries.initiallyOpen(many))
    }
}
