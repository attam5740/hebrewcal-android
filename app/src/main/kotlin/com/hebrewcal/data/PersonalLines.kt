package com.hebrewcal.data

/** Which personal-date lines the notification and the date widget show, and the alerts' notification ids. */
object PersonalLines {
    /** Lines in the expanded notification before the rest collapse to "+N more". */
    const val NOTIFICATION_MAX = 3
    /** Lines on a LARGE date widget before the rest collapse to "+N more". */
    const val WIDGET_MAX = 2

    /**
     * Alert notification ids (also their PendingIntent request codes): 0x10000000..0x1FFFFFFF, far above
     * the persistent notification (1001) and every request code in use (0, 2000s, 3000s).
     */
    val ALERT_ID_RANGE = 0x10000000..0x1FFFFFFF

    /** The first [max] of [items] and how many more there are. */
    data class Shown(val items: List<AgendaItem>, val more: Int)

    fun list(items: List<AgendaItem>, max: Int): Shown = Shown(items.take(max), (items.size - max).coerceAtLeast(0))

    fun moreText(n: Int, hebrew: Boolean): String = if (hebrew) "+$n נוספים" else "+$n more"

    /**
     * The collapsed notification's one holiday/omer slot ([primary]: Shabbat banner, holiday, Shabbat or omer)
     * with the personal summary folded in, so it never adds a row under the learning items: the summary
     * alone when [primary] is blank; "<personal> · <holiday>" when today's or tonight's date leads the
     * summary; otherwise "<holiday> · <personal>"; [primary] alone when there are no items.
     */
    fun collapsedLine(primary: String, items: List<AgendaItem>, hebrew: Boolean): String {
        val summary = PersonalAgenda.collapsedSummary(items, hebrew) ?: return primary
        if (primary.isBlank()) return summary
        val dayOf = items.any { it.kind != AgendaItem.Kind.UPCOMING }
        return if (dayOf) "$summary · $primary" else "$primary · $summary"
    }

    /** Only an advance reminder can be silenced; the on-the-day and begins-tonight lines always show. */
    fun silenceable(item: AgendaItem): Boolean = item.kind == AgendaItem.Kind.UPCOMING

    sealed class Widget {
        data class Summary(val text: String) : Widget()
        data class Lines(val shown: Shown) : Widget()
    }

    /** The date widget: SMALL shows the one-line summary, LARGE up to [WIDGET_MAX] lines; null when nothing is due. */
    fun widget(items: List<AgendaItem>, large: Boolean, hebrew: Boolean): Widget? = when {
        items.isEmpty() -> null
        large -> Widget.Lines(list(items, WIDGET_MAX))
        else -> PersonalAgenda.collapsedSummary(items, hebrew)?.let { Widget.Summary(it) }
    }

    /** A stable id for the occurrence [key]'s alert, inside [ALERT_ID_RANGE]. */
    fun notificationId(key: String): Int = ALERT_ID_RANGE.first or (key.hashCode() and 0x0FFFFFFF)
}
