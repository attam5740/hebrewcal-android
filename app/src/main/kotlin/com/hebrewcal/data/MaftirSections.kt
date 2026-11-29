package com.hebrewcal.data

/**
 * A Shabbat maftir fetched apart from the weekly parsha (Shabbat Rosh Chodesh, Shabbat Chanukah), split
 * into its headed sections: one per maftir aliyah, the last named Maftir and one before it Rosh Chodesh
 * (Shabbat Rosh Chodesh Chanukah). A maftir without aliyot is one Maftir section.
 */
object MaftirSections {
    data class Section(val title: String, val verses: List<AliyotPartitioner.TaggedVerse>)

    fun split(chapters: List<Chapter>, aliyot: List<String>, hebrew: Boolean): List<Section> {
        val parts = if (aliyot.isEmpty()) emptyList() else AliyotPartitioner.partition(chapters, aliyot)
        if (parts.isEmpty()) {
            val all = chapters.flatMap { ch -> ch.verses.map { AliyotPartitioner.TaggedVerse(ch.number, it) } }
            return if (all.isEmpty()) emptyList() else listOf(Section(name(true, hebrew), all))
        }
        return parts.map { Section(name(it.index == aliyot.lastIndex, hebrew), it.verses) }
    }

    private fun name(last: Boolean, hebrew: Boolean) = when {
        last -> if (hebrew) "מפטיר" else "Maftir"
        else -> if (hebrew) "ראש חודש" else "Rosh Chodesh"
    }
}
