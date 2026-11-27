package com.hebrewcal.data

/**
 * The daily learning items a user can pick. Declaration order is the pick order
 * everywhere (reader tabs, notification, widget): Tehilim, Portion, Haftarah, Tanya, Daf.
 */
enum class LearningPick(val labelEn: String, val labelHe: String) {
    TEHILIM("Tehilim", "תהילים"),
    PORTION("Parsha", "פרשה"),
    HAFTARAH("Haftarah", "הפטרה"),
    TANYA("Tanya", "תניא"),
    DAF("Daf Yomi", "דף יומי")
}

object LearningPicks {
    /**
     * The picks to use given the stored value of the `learning_picks` key and the three
     * pre-picks switches (still read so upgrades and restored older backups migrate).
     * A non-null [stored] (comma-separated enum names, unknown names ignored) always wins.
     */
    fun migrate(showTehillim: Boolean?, showParsha: Boolean?, chitasOn: Boolean?, stored: String?): Set<LearningPick> {
        if (stored != null) {
            val names = stored.split(',').map { it.trim() }.toSet()
            return LearningPick.values().filter { it.name in names }.toSet()
        }
        val chitas = chitasOn ?: false
        return buildSet {
            if ((showTehillim ?: true) || chitas) add(LearningPick.TEHILIM)
            if ((showParsha ?: true) || chitas) add(LearningPick.PORTION)
            if (chitas) add(LearningPick.TANYA)
        }
    }

    /** Comma-separated enum names in pick order. */
    fun encode(picks: Set<LearningPick>): String =
        LearningPick.values().filter { it in picks }.joinToString(",") { it.name }
}
