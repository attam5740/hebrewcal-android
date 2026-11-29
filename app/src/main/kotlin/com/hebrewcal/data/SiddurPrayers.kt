package com.hebrewcal.data

/** The two subsections of the Siddur: the prayers of an ordinary day and those of a special occasion. */
enum class SiddurGroup(val labelEn: String, val labelHe: String) {
    DAILY("Daily prayers", "תפילות היום"),
    SPECIAL("Special occasions", "אירועים מיוחדים")
}

/**
 * Every prayer the app offers, with the one emoji that stands for it everywhere (notification button,
 * widget chip, day sheet row, Settings). The user ticks a prayer once in Settings → Siddur; that tick is
 * kept in the two older stores, so nothing is migrated: [button] is the notification/widget shortcut
 * (prayer_buttons_off) and [section] the day sheet's table text (siddur_sections_off). A prayer with only
 * a [section] has no time window, so it appears on the day sheet alone.
 */
enum class SiddurPrayer(
    val emoji: String,
    val labelHe: String,
    val labelEn: String,
    val hint: String,
    val group: SiddurGroup,
    val button: PrayerButton? = null,
    val section: SiddurSection? = null
) {
    BIRCHOT_HASHACHAR("🌅", "ברכות השחר", "Morning Blessings", "dawn – sof zman Shema", SiddurGroup.DAILY, PrayerButton.BIRCHOT_HASHACHAR),
    SHACHARIT("☀️", "שחרית", "Shacharit", "dawn – midday", SiddurGroup.DAILY, PrayerButton.SHACHARIT),
    MINCHA("🌇", "מנחה", "Mincha", "mincha gedola – nightfall", SiddurGroup.DAILY, PrayerButton.MINCHA),
    ARVIT("🌃", "ערבית", "Arvit", "plag – dawn", SiddurGroup.DAILY, PrayerButton.ARVIT),
    SHEMA_AL_HAMITA("🌙", "קריאת שמע על המיטה", "Bedtime Shema", "nightfall – dawn", SiddurGroup.DAILY, PrayerButton.SHEMA_AL_HAMITA),
    BIRKAT_HAMAZON("🍞", "ברכת המזון", "Birkat Hamazon", "day sheet only", SiddurGroup.DAILY, section = SiddurSection.BIRKAT_HAMAZON),
    AFTER_BLESSINGS("🍇", "ברכות אחרונות", "After-blessings", "day sheet only", SiddurGroup.DAILY, section = SiddurSection.AFTER_BLESSINGS),
    TEFILAT_HADERECH("🧳", "תפילת הדרך", "Tefilat HaDerech", "day sheet only", SiddurGroup.DAILY, section = SiddurSection.TEFILAT_HADERECH),
    CANDLE_LIGHTING("🕯️", "הדלקת נרות", "Candle Lighting", "1 h before – 1 h after", SiddurGroup.SPECIAL, PrayerButton.CANDLE_LIGHTING),
    KIDDUSH("🍷", "קידוש", "Kiddush", "Shabbat and Yom Tov, evening and day", SiddurGroup.SPECIAL, PrayerButton.KIDDUSH, SiddurSection.KIDDUSH),
    HAVDALAH("🔥", "הבדלה", "Havdalah", "3 h from Havdalah", SiddurGroup.SPECIAL, PrayerButton.HAVDALAH),
    SHEVA_BRACHOT("💍", "שבע ברכות", "Sheva Brachot", "day sheet only", SiddurGroup.SPECIAL, section = SiddurSection.SHEVA_BRACHOT);

    /** The prayer is ticked: its shortcut or its day sheet text is on (a Kiddush has both, set together). */
    fun isOn(buttons: Set<String>, sections: Set<String>): Boolean =
        (button != null && button.key in buttons) || (section != null && section.key in sections)

    fun label(hebrew: Boolean) = if (hebrew) labelHe else labelEn

    companion object {
        fun of(button: PrayerButton): SiddurPrayer = values().first { it.button == button }
        fun of(section: SiddurSection): SiddurPrayer = values().first { it.section == section }
    }
}
