package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MaftirSectionsTest {
    private fun ch(n: Int, from: Int, to: Int) = Chapter(n, (from..to).map { Verse(it, "he$it", "en$it") })

    @Test fun oneSpanMaftirIsOneMaftirSection() {
        val s = MaftirSections.split(listOf(ch(28, 9, 15)), emptyList(), hebrew = false)
        assertEquals(listOf("Maftir"), s.map { it.title })
        assertEquals((9..15).map { 28 to it }, s.single().verses.map { it.chapter to it.verse.num })
        assertEquals(listOf("מפטיר"), MaftirSections.split(listOf(ch(28, 9, 15)), emptyList(), hebrew = true).map { it.title })
    }

    @Test fun roshChodeshChanukahIsRoshChodeshThenMaftir() {
        val chapters = listOf(ch(28, 9, 15), ch(7, 42, 47))
        val aliyot = listOf("Numbers 28:9-28:15", "Numbers 7:42-7:47")
        val s = MaftirSections.split(chapters, aliyot, hebrew = false)
        assertEquals(listOf("Rosh Chodesh", "Maftir"), s.map { it.title })
        assertEquals((9..15).map { 28 to it }, s[0].verses.map { it.chapter to it.verse.num })
        assertEquals((42..47).map { 7 to it }, s[1].verses.map { it.chapter to it.verse.num })
        assertEquals(listOf("ראש חודש", "מפטיר"), MaftirSections.split(chapters, aliyot, hebrew = true).map { it.title })
    }

    @Test fun nothingFetchedIsNoSection() {
        assertEquals(emptyList<MaftirSections.Section>(), MaftirSections.split(emptyList(), emptyList(), false))
    }
}
