package com.hebrewcal.data

/** The card as plain text for WhatsApp and the like (`*bold*`, `_italic_`), in the ideas-log shape. */
object ShabbatCardText {

    /** Hebrew cards close in Hebrew; the closing is always the builder's own string. */
    private fun isHebrew(card: Card) = card.closing.any { it in '֐'..'׿' }

    fun format(card: Card): String {
        val he = isHebrew(card)
        val out = StringBuilder()
        fun line(s: String = "") { out.append(s).append('\n') }

        line("🕯️ *${card.title}*")
        line(card.dayDates)
        if (card.city.isNotBlank()) line("📍 ${card.city}")

        for (eve in card.eves) {
            line()
            line("*${eve.gregorian} · ${eve.name}*")
            val notBefore = if (eve.notBefore) (if (he) "לא לפני " else "not before ") else ""
            line("🕯️ ${if (he) "הדלקת נרות" else "Candle lighting"}: $notBefore*${eve.candleLighting}*")
            line("🌇 ${if (he) "שקיעה" else "Sunset"}: ${eve.sunset}")
        }

        line()
        line("*${card.dayName}*")
        for ((name, time) in card.morning) {
            val shema = name.contains("Shema") || name.contains("ק״ש")
            line("${if (shema) "📖" else "🙏"} $name: $time")
        }
        line("✨ ${if (he) "הבדלה" else "Havdalah"}: *${card.havdalah}*")

        if (card.shul.isNotEmpty()) {
            line()
            line(if (he) "*בבית הכנסת*" else "*At shul*")
            for ((label, time) in card.shul) line("$label: $time")
        }

        if (card.lessons.isNotEmpty()) {
            line()
            line(if (he) "*שיעורים*" else "*Lessons*")
            for ((topic, time) in card.lessons) line("$topic: $time")
        }

        if (card.notes.isNotEmpty()) {
            line()
            card.notes.forEach { line(it) }
        }

        line()
        // Plain, not _italic_: the shared text carries no underscores at all.
        line(listOfNotNull(card.footer, card.credit).joinToString(" · "))
        line(card.closing)
        return out.toString().trimEnd() + "\n"
    }
}
