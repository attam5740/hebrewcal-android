package com.hebrewcal.data

import kotlinx.serialization.json.*

object ParshaCalendarsParser {
    /** The weekly parsha with the day's other items; null without a "Parashat Hashavua" item. */
    fun parse(json: String): ParshaRef? = parseDay(json, requireParsha = true)

    /**
     * A day's calendar response for the daily items (Tanya, Daf) that must not depend on a parsha
     * item existing: the parsha fields are blank when it is missing. Null only without `calendar_items`.
     */
    fun parseDay(json: String): ParshaRef? = parseDay(json, requireParsha = false)

    private fun parseDay(json: String, requireParsha: Boolean): ParshaRef? {
        val items = (Json.parseToJsonElement(json) as? JsonObject)?.get("calendar_items") as? JsonArray
            ?: return null

        val item = items
            .mapNotNull { it as? JsonObject }
            .firstOrNull {
                (it["title"] as? JsonObject)?.get("en")?.let { titleEn ->
                    (titleEn as? JsonPrimitive)?.content
                } == "Parashat Hashavua"
            }
        if (item == null && requireParsha) return null

        val url = (item?.get("url") as? JsonPrimitive)?.content
        val ref = (item?.get("ref") as? JsonPrimitive)?.content
        if (ref == null && requireParsha) return null
        val dotted = url ?: ref?.replace(" ", ".")?.replace(":", ".") ?: ""
        val display = item?.get("displayValue") as? JsonObject

        val aliyot = ((item?.get("extraDetails") as? JsonObject)?.get("aliyot") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            ?: emptyList()

        fun str(o: JsonObject?, k: String) = (o?.get(k) as? JsonPrimitive)?.contentOrNull
        val haftarot = items.mapNotNull { it as? JsonObject }
            .filter { str(it["title"] as? JsonObject, "en")?.startsWith("Haftarah") == true }
            .mapNotNull { h ->
                val r = str(h, "ref") ?: return@mapNotNull null
                val dv = h["displayValue"] as? JsonObject
                Reading(
                    ref = r,
                    dottedRef = str(h, "url") ?: r.replace(" ", ".").replace(":", "."),
                    nameEn = str(dv, "en") ?: r,
                    nameHe = str(dv, "he") ?: r
                )
            }

        val dafItems = items.mapNotNull { it as? JsonObject }
            .filter { str(it["title"] as? JsonObject, "en") == "Daf Yomi" }
            .mapNotNull { d ->
                val r = str(d, "ref") ?: return@mapNotNull null
                val dv = d["displayValue"] as? JsonObject
                Reading(
                    ref = r,
                    dottedRef = str(d, "url") ?: r.replace(" ", ".").replace(":", "."),
                    nameEn = str(dv, "en") ?: r,
                    nameHe = str(dv, "he") ?: r
                )
            }

        val tanya = items.mapNotNull { it as? JsonObject }
            .firstOrNull { str(it["title"] as? JsonObject, "en") == "Tanya Yomi" }
        val tanyaRef = str(tanya, "ref") ?: ""
        val tanyaLabel = str(tanya?.get("displayValue") as? JsonObject, "en") ?: ""
        val tanyaLabelHe = str(tanya?.get("displayValue") as? JsonObject, "he") ?: ""

        return ParshaRef(
            sefariaRef = dotted,
            heRef = (item?.get("heRef") as? JsonPrimitive)?.content ?: "",
            nameEn = display?.get("en")?.let { (it as? JsonPrimitive)?.content } ?: "",
            nameHe = display?.get("he")?.let { (it as? JsonPrimitive)?.content } ?: "",
            aliyot = aliyot,
            haftarot = haftarot,
            tanyaRef = tanyaRef,
            tanyaLabel = tanyaLabel,
            tanyaLabelHe = tanyaLabelHe,
            dafItems = dafItems
        )
    }
}
