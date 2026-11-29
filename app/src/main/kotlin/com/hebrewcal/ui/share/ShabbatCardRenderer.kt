package com.hebrewcal.ui.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import com.hebrewcal.data.Card
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The vertical budget of the 1080 × 1350 Shabbat card, in pixels. Pure: no Android drawing, so it can be
 * unit-tested. Every size is given at scale 1; [blocks] picks the largest of [SCALES] at which the card fits,
 * and the renderer draws with that same scale.
 */
internal object CardLayout {

    const val WIDTH = 1080
    const val HEIGHT = 1350
    /** Space above the first block and below the last one (the gold border sits inside these). */
    const val TOP = 64
    const val BOTTOM = 56
    /** Left and right padding of the content. */
    const val SIDE = 80
    const val CONTENT_WIDTH = WIDTH - 2 * SIDE
    const val BUDGET = HEIGHT - TOP - BOTTOM

    /** Density steps, roomiest first: row spacing and font sizes shrink together. */
    val SCALES = listOf(1f, 0.94f, 0.88f, 0.82f, 0.76f, 0.70f, 0.64f)

    /** Average glyph width as a share of the font size, for estimating where text wraps. */
    const val CHAR_WIDTH = 0.55f
    /** Serif bold is wider: the title's own estimate. */
    const val TITLE_CHAR_WIDTH = 0.6f
    /** Share of the width the footer's basis text takes when the credit sits beside it. */
    const val FOOTER_SHARE = 0.64f

    // Font sizes (px) at scale 1.
    const val FONT_CANDLES = 60f
    const val FONT_CAPTION = 28f
    const val FONT_TITLE = 76f
    const val FONT_DATES = 32f
    const val FONT_CITY = 30f
    const val FONT_TILE_LABEL = 32f
    const val FONT_TILE_SUB = 26f
    const val FONT_TILE_TIME = 84f
    const val FONT_SECTION = 26f
    const val FONT_ROW = 34f
    const val FONT_NOTE = 30f
    const val FONT_FOOTER = 24f
    const val MIN_FONT_FOOTER = 20f

    // Block heights (px) at scale 1.
    const val H_CANDLES = 84
    const val H_CAPTION = 44
    const val H_TITLE_LINE = 104
    const val H_DATES_LINE = 44
    /** Gap above the city pill, the pill, and the gap below it. */
    const val H_CITY = 78
    const val H_CITY_PILL = 56
    const val GAP_HEADER = 28
    const val H_TILES = 236
    const val GAP_TILES = 24
    const val H_SECTION = 58
    const val H_ROW = 56
    const val GAP_NOTES = 18
    const val H_NOTE_LINE = 42
    const val GAP_FOOTER = 24
    const val FOOTER_LINE_RATIO = 1.34f

    enum class Kind { SPACE, CANDLES, CAPTION, TITLE, DATES, CITY, TILES, SECTION, ROW, NOTE, FOOTER }

    /** One horizontal band of the card. [section]/[index] say which section, row or note it draws. */
    data class Block(
        val height: Int,
        val kind: Kind = Kind.SPACE,
        val section: Int = 0,
        val index: Int = 0,
        val lines: Int = 1
    )

    data class Section(val title: String, val rows: List<Pair<String, String>>)

    fun isHebrew(card: Card) = card.closing.any { it in '֐'..'׿' }

    /** The small caption over the title: the closing without its "!". */
    fun caption(card: Card): String {
        val c = card.closing.trimEnd('!', ' ')
        return if (isHebrew(card)) c else c.uppercase()
    }

    fun candleLabel(card: Card) = if (isHebrew(card)) "הדלקת נרות" else "Candle lighting"
    fun havdalahLabel(card: Card) = if (isHebrew(card)) "הבדלה" else "Havdalah"
    fun notBefore(card: Card) = if (isHebrew(card)) "לא לפני " else "not before "

    /** "Motzei Shabbat": the evening after the run's last day. */
    fun havdalahSub(card: Card): String {
        val last = card.dayName.substringAfterLast(" – ")
        return if (isHebrew(card)) "מוצאי $last" else "Motzei $last"
    }

    /** The listed sections: further eves' candle lighting, zmanim, and the shul's times. */
    fun sections(card: Card): List<Section> {
        val he = isHebrew(card)
        val out = mutableListOf<Section>()
        if (card.eves.size > 1) {
            out += Section(
                if (he) "הדלקת נרות" else "CANDLE LIGHTING",
                card.eves.drop(1).map { eve ->
                    "${eve.name} · ${eve.gregorian}" to
                        (if (eve.notBefore) notBefore(card) + eve.candleLighting else eve.candleLighting)
                }
            )
        }
        val first = card.eves.firstOrNull()
        val zmanim = buildList {
            if (first != null) add("${if (he) "שקיעה" else "Sunset"} · ${first.gregorian}" to first.sunset)
            card.morning.forEach { (name, time) -> add((if (first != null) "$name · ${first.name}" else name) to time) }
        }
        if (zmanim.isNotEmpty()) out += Section(if (he) "זמני היום" else "ZMANIM", zmanim)
        if (card.shul.isNotEmpty()) out += Section(if (he) "בבית הכנסת" else "AT SHUL", card.shul)
        if (card.lessons.isNotEmpty()) out += Section(if (he) "שיעורים" else "LESSONS", card.lessons)
        return out
    }

    fun footerFont(scale: Float) = max(MIN_FONT_FOOTER, FONT_FOOTER * scale)

    fun footerWidth(card: Card) =
        if (card.credit == null) CONTENT_WIDTH else (CONTENT_WIDTH * FOOTER_SHARE).toInt()

    /** Estimated wrapped line count of [text] at [font] px in [width] px. */
    fun lines(text: String, font: Float, width: Int, max: Int, charWidth: Float = CHAR_WIDTH): Int =
        ceil(text.length * font * charWidth / width).toInt().coerceIn(1, max)

    /** The blocks at the largest scale that fits; at the smallest scale when nothing does. */
    fun blocks(card: Card): List<Block> = blocks(card, scaleFor(card))

    fun scaleFor(card: Card): Float = SCALES.firstOrNull { fits(blocks(card, it)) } ?: SCALES.last()

    fun blocks(card: Card, scale: Float): List<Block> {
        fun px(v: Int) = (v * scale).roundToInt()
        val out = mutableListOf<Block>()
        out += Block(px(H_CANDLES), Kind.CANDLES)
        out += Block(px(H_CAPTION), Kind.CAPTION)
        val titleLines = lines(card.title, FONT_TITLE * scale, CONTENT_WIDTH, 3, TITLE_CHAR_WIDTH)
        out += Block(px(H_TITLE_LINE) * titleLines, Kind.TITLE, lines = titleLines)
        val dateLines = lines(card.dayDates, FONT_DATES * scale, CONTENT_WIDTH, 2)
        out += Block(px(H_DATES_LINE) * dateLines, Kind.DATES, lines = dateLines)
        if (card.city.isNotBlank()) out += Block(px(H_CITY), Kind.CITY)
        out += Block(px(GAP_HEADER))
        out += Block(px(H_TILES), Kind.TILES)
        out += Block(px(GAP_TILES))
        sections(card).forEachIndexed { s, section ->
            out += Block(px(H_SECTION), Kind.SECTION, section = s)
            section.rows.indices.forEach { r -> out += Block(px(H_ROW), Kind.ROW, section = s, index = r) }
        }
        if (card.notes.isNotEmpty()) {
            out += Block(px(GAP_NOTES))
            card.notes.forEachIndexed { i, note ->
                val n = lines(note, FONT_NOTE * scale, CONTENT_WIDTH, 3)
                out += Block(px(H_NOTE_LINE) * n, Kind.NOTE, index = i, lines = n)
            }
        }
        out += Block(px(GAP_FOOTER))
        val font = footerFont(scale)
        val footerLines = lines(card.footer, font, footerWidth(card), 3)
        out += Block((font * FOOTER_LINE_RATIO * footerLines).roundToInt(), Kind.FOOTER, lines = footerLines)
        return out
    }

    fun fits(blocks: List<Block>): Boolean = blocks.sumOf { it.height } <= BUDGET
}

/** Draws a [Card] as a 1080 × 1350 image: night (dark) or print (white) look, Hebrew right-to-left. */
object ShabbatCardRenderer {

    private class Palette(print: Boolean) {
        val background = if (print) 0xFFFFFFFF.toInt() else 0xFF1A1A2E.toInt()
        val backgroundDeep = if (print) 0xFFFFFFFF.toInt() else 0xFF0D0D1A.toInt()
        val text = if (print) 0xFF111111.toInt() else 0xFFE8D5B7.toInt()
        val secondary = if (print) 0xFF555555.toInt() else 0xFFB0A898.toInt()
        val rowName = if (print) 0xFF222222.toInt() else 0xFFDDD6C6.toInt()
        val rowTime = if (print) 0xFF111111.toInt() else 0xFFF4F1EA.toInt()
        val gold = 0xFFD4AF37.toInt()
        /** Gold text is too faint on white: dark gold for the caption and section headers in print. */
        val accentText = if (print) 0xFF7A5C00.toInt() else gold
        val tileTime = if (print) 0xFF111111.toInt() else 0xFFFFD255.toInt()
        val tileFill = if (print) 0x14D4AF37 else 0x14FFD255
        val tileStroke = if (print) 0xAAD4AF37.toInt() else 0x47FFD255
        val border = if (print) 0xB3D4AF37.toInt() else 0x59D4AF37
        val pill = if (print) 0x40000000 else 0x29FFFFFF
        val separator = if (print) 0x26000000 else 0x17FFFFFF
        val credit = if (print) 0xFF777777.toInt() else 0x8CFFFFFF.toInt()
        val stars = !print
    }

    fun render(card: Card, print: Boolean, rtl: Boolean, typeface: Typeface? = null): Bitmap {
        val w = CardLayout.WIDTH
        val h = CardLayout.HEIGHT
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val p = Palette(print)
        background(canvas, p)

        val scale = CardLayout.scaleFor(card)
        val blocks = CardLayout.blocks(card, scale)
        val sections = CardLayout.sections(card)
        val d = Drawer(canvas, card, p, rtl, scale, typeface ?: Typeface.DEFAULT, Typeface.create(typeface ?: Typeface.SERIF, Typeface.BOLD), sections)

        canvas.save()
        // Even the tightest scale is too tall: shrink the whole content rather than crop it.
        val total = blocks.sumOf { it.height }
        if (total > CardLayout.BUDGET) {
            val f = CardLayout.BUDGET.toFloat() / total
            canvas.scale(f, f, w / 2f, CardLayout.TOP.toFloat())
        }
        var y = CardLayout.TOP.toFloat()
        var firstSection = true
        for (b in blocks) {
            if (b.kind == CardLayout.Kind.SECTION && firstSection) {
                d.goldRule(y)
                firstSection = false
            }
            if (b.kind == CardLayout.Kind.FOOTER) d.goldRule(y - 12f * scale)
            d.draw(b, y)
            y += b.height
        }
        canvas.restore()
        return bitmap
    }

    private fun background(c: Canvas, p: Palette) {
        val w = CardLayout.WIDTH.toFloat()
        val h = CardLayout.HEIGHT.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, h, p.background, p.backgroundDeep, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, paint)
        if (p.stars) {
            paint.shader = RadialGradient(w / 2, -0.1f * h, 0.62f * w, 0x2EFFD255, 0x00FFD255, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
            paint.color = 0xFFFFFFFF.toInt()
            listOf(
                Triple(100f, 75f, 0.55f), Triple(300f, 145f, 0.3f), Triple(950f, 100f, 0.55f),
                Triple(825f, 210f, 0.3f), Triple(150f, 275f, 0.35f), Triple(1000f, 300f, 0.25f)
            ).forEach { (x, y, a) ->
                paint.alpha = (a * 255).toInt()
                c.drawCircle(x, y, 2.5f, paint)
            }
        }
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = p.border
        val inset = 20f
        c.drawRoundRect(RectF(inset, inset, w - inset, h - inset), 32f, 32f, paint)
    }

    private class Drawer(
        val c: Canvas,
        val card: Card,
        val p: Palette,
        val rtl: Boolean,
        val s: Float,
        val body: Typeface,
        val serif: Typeface,
        val sections: List<CardLayout.Section>
    ) {
        val side = CardLayout.SIDE.toFloat()
        val cw = CardLayout.CONTENT_WIDTH
        val he = CardLayout.isHebrew(card)

        fun paint(size: Float, color: Int, face: Typeface = body) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = face
        }

        fun layout(
            text: CharSequence, paint: TextPaint, width: Int, align: Layout.Alignment,
            oneLine: Boolean = false
        ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, max(1, width))
            .setAlignment(align)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setIncludePad(false)
            .apply { if (oneLine) { setMaxLines(1); setEllipsize(TextUtils.TruncateAt.END) } }
            .build()

        /** Lays [text] out, shrinking the font until it fits [maxHeight]: text is never cut off. */
        fun fitted(text: CharSequence, paint: TextPaint, width: Int, maxHeight: Float, align: Layout.Alignment): StaticLayout {
            var l = layout(text, paint, width, align)
            while (l.height > maxHeight && paint.textSize > 12f) {
                paint.textSize *= 0.94f
                l = layout(text, paint, width, align)
            }
            return l
        }

        /** Shrinks [paint] until [text] is one line no wider than [width]. */
        fun fitWidth(text: String, paint: TextPaint, width: Float) {
            while (paint.measureText(text) > width && paint.textSize > 12f) paint.textSize *= 0.95f
        }

        fun at(l: Layout, x: Float, y: Float) {
            c.save()
            c.translate(x, y)
            l.draw(c)
            c.restore()
        }

        /** Draws [l] (laid out at full content width) centred vertically in a band of [height]. */
        fun band(l: Layout, y: Float, height: Int) = at(l, side, y + (height - l.height) / 2f)

        val start = Layout.Alignment.ALIGN_NORMAL
        val center = Layout.Alignment.ALIGN_CENTER

        fun goldRule(y: Float) {
            val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.gold; alpha = 0x66; strokeWidth = 1.5f }
            c.drawLine(side, y, side + cw, y, rule)
        }

        fun draw(b: CardLayout.Block, y: Float) {
            when (b.kind) {
                CardLayout.Kind.SPACE -> Unit
                CardLayout.Kind.CANDLES -> {
                    val pt = paint(CardLayout.FONT_CANDLES * s, p.text, Typeface.DEFAULT)
                    band(layout("🕯️🕯️", pt, cw, center), y, b.height)
                }
                CardLayout.Kind.CAPTION -> {
                    val pt = paint(CardLayout.FONT_CAPTION * s, p.accentText).apply { letterSpacing = if (he) 0.05f else 0.3f }
                    band(fitted(CardLayout.caption(card), pt, cw, b.height.toFloat(), center), y, b.height)
                }
                CardLayout.Kind.TITLE -> {
                    val pt = paint(CardLayout.FONT_TITLE * s, p.text, serif)
                    band(fitted(card.title, pt, cw, b.height.toFloat(), center), y, b.height)
                }
                CardLayout.Kind.DATES -> {
                    val pt = paint(CardLayout.FONT_DATES * s, p.secondary)
                    band(fitted(card.dayDates, pt, cw, b.height.toFloat(), center), y, b.height)
                }
                CardLayout.Kind.CITY -> city(y)
                CardLayout.Kind.TILES -> tiles(y, b.height)
                CardLayout.Kind.SECTION -> {
                    val pt = paint(CardLayout.FONT_SECTION * s, p.accentText, Typeface.create(body, Typeface.BOLD))
                        .apply { letterSpacing = if (he) 0.03f else 0.18f }
                    val l = layout(sections[b.section].title, pt, cw, start, oneLine = true)
                    at(l, side, y + b.height - l.height - 8f * s)
                }
                CardLayout.Kind.ROW -> row(b, y)
                CardLayout.Kind.NOTE -> {
                    val pt = paint(CardLayout.FONT_NOTE * s, p.text)
                    band(fitted(card.notes[b.index], pt, cw, b.height.toFloat(), start), y, b.height)
                }
                CardLayout.Kind.FOOTER -> footer(y, b.height)
            }
        }

        fun city(y: Float) {
            val pt = paint(CardLayout.FONT_CITY * s, p.text)
            val text = "📍 ${card.city}"
            val pad = 24f * s
            fitWidth(text, pt, cw - 2 * pad)
            val tw = ceil(pt.measureText(text)).toInt() + 2
            val pillH = CardLayout.H_CITY_PILL * s
            val top = y + 12f * s
            val left = side + (cw - tw) / 2f - pad
            val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = p.pill }
            c.drawRoundRect(RectF(left, top, left + tw + 2 * pad, top + pillH), pillH / 2, pillH / 2, frame)
            val l = layout(text, pt, tw, center, oneLine = true)
            at(l, left + pad, top + (pillH - l.height) / 2f)
        }

        fun tiles(y: Float, height: Int) {
            val eve = card.eves.firstOrNull()
            val gap = 24f * s
            val tw = (cw - gap) / 2f
            val candleSub = eve?.let { if (it.notBefore) "${it.gregorian} · ${CardLayout.notBefore(card).trim()}" else it.gregorian } ?: ""
            val tilesContent = listOf(
                Triple(CardLayout.candleLabel(card), candleSub, eve?.candleLighting ?: ""),
                Triple(CardLayout.havdalahLabel(card), CardLayout.havdalahSub(card), card.havdalah)
            )
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.tileFill }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = p.tileStroke }
            val tileTop = y + 4f * s
            val tileH = height - 8f * s
            tilesContent.forEachIndexed { i, (label, sub, time) ->
                // The first tile sits at the start side: left in English, right in Hebrew.
                val slot = if (rtl) 1 - i else i
                val left = side + slot * (tw + gap)
                val rect = RectF(left, tileTop, left + tw, tileTop + tileH)
                c.drawRoundRect(rect, 28f * s, 28f * s, fill)
                c.drawRoundRect(rect, 28f * s, 28f * s, stroke)
                val inner = (tw - 32f * s).toInt()
                val lp = paint(CardLayout.FONT_TILE_LABEL * s, p.text).also { fitWidth(label, it, inner.toFloat()) }
                val sp = paint(CardLayout.FONT_TILE_SUB * s, p.secondary).also { fitWidth(sub, it, inner.toFloat()) }
                val vp = paint(CardLayout.FONT_TILE_TIME * s, p.tileTime, Typeface.create(body, Typeface.BOLD))
                    .apply { fontFeatureSettings = "tnum" }
                    .also { fitWidth(time, it, inner.toFloat()) }
                val ls = listOf(
                    layout(label, lp, inner, center, oneLine = true),
                    layout(sub, sp, inner, center, oneLine = true),
                    layout(time, vp, inner, center, oneLine = true)
                )
                val spacing = listOf(0f, 4f * s, 10f * s)
                val total = ls.sumOf { it.height } + spacing.sum()
                var ty = tileTop + (tileH - total) / 2f
                ls.forEachIndexed { k, l ->
                    ty += spacing[k]
                    at(l, left + 16f * s, ty)
                    ty += l.height
                }
            }
        }

        fun row(b: CardLayout.Block, y: Float) {
            val section = sections[b.section]
            val (name, time) = section.rows[b.index]
            val np = paint(CardLayout.FONT_ROW * s, p.rowName)
            val tp = paint(CardLayout.FONT_ROW * s, p.rowTime).apply { fontFeatureSettings = "tnum" }
            fitWidth(time, tp, cw * 0.5f)
            val timeW = ceil(tp.measureText(time)).toInt() + 2
            val gutter = 24f * s
            val nameW = (cw - timeW - gutter).toInt()
            val nl = layout(name, np, nameW, start, oneLine = true)
            val tl = layout(time, tp, timeW, start, oneLine = true)
            // Mirrored in Hebrew: the name on the right, the time on the left.
            val nameX = if (rtl) side + timeW + gutter else side
            val timeX = if (rtl) side else side + cw - timeW
            at(nl, nameX, y + (b.height - nl.height) / 2f)
            at(tl, timeX, y + (b.height - tl.height) / 2f)
            if (b.index < section.rows.size - 1) {
                val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = p.separator
                    strokeWidth = 1.5f
                    pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
                }
                c.drawLine(side, y + b.height, side + cw, y + b.height, dash)
            }
        }

        fun footer(y: Float, height: Int) {
            val font = CardLayout.footerFont(s)
            val basisW = CardLayout.footerWidth(card)
            val bp = paint(font, p.secondary)
            val bl = fitted(card.footer, bp, basisW, height.toFloat(), start)
            at(bl, if (rtl) side + cw - basisW else side, y + height - bl.height)
            val credit = card.credit ?: return
            val creditW = cw - basisW
            val cp = paint(font, p.credit).also { fitWidth(credit, it, creditW - 8f) }
            val cl = layout(credit, cp, creditW, Layout.Alignment.ALIGN_OPPOSITE, oneLine = true)
            at(cl, if (rtl) side else side + basisW, y + height - cl.height)
        }
    }
}
