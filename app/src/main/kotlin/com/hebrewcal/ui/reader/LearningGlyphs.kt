package com.hebrewcal.ui.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.hebrewcal.R
import com.hebrewcal.data.LearningPick
import kotlin.math.cos
import kotlin.math.sin

/** The vector drawable for [this] pick's glyph (widget pills and notification). */
fun LearningPick.glyphRes(): Int = when (this) {
    LearningPick.TEHILIM -> R.drawable.ic_glyph_harp
    LearningPick.PORTION -> R.drawable.ic_glyph_scroll
    LearningPick.HAFTARAH -> R.drawable.ic_glyph_haftarah
    LearningPick.TANYA -> R.drawable.ic_glyph_menorah
    LearningPick.DAF -> R.drawable.ic_glyph_daf
}

/** The pick's glyph drawn in [color], centred in a square [modifier] (24dp by default). */
@Composable
fun LearningGlyph(pick: LearningPick, color: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        when (pick) {
            LearningPick.TEHILIM -> drawHarp(c, color)
            LearningPick.PORTION -> drawScroll(c, color)
            LearningPick.HAFTARAH -> drawHaftarah(c, color)
            LearningPick.TANYA -> drawMenorah(c, color)
            LearningPick.DAF -> drawDaf(c, color)
        }
    }
}

// Glyphs, in the line style of ModeToggle's harp and scroll: dp units around a centre point.

internal fun DrawScope.drawHarp(c: Offset, color: Color) {
    drawArc(color, 200f, 200f, false, Offset(c.x - 5.dp.toPx(), c.y - 5.dp.toPx()), Size(10.dp.toPx(), 10.dp.toPx()), style = Stroke(1.2.dp.toPx()))
    for (i in -1..1) drawLine(color, Offset(c.x + i * 2.5f.dp.toPx(), c.y - 3.dp.toPx()), Offset(c.x + i * 2.5f.dp.toPx(), c.y + 4.dp.toPx()), 1.dp.toPx())
}

internal fun DrawScope.drawScroll(c: Offset, color: Color) {
    drawRoundRect(color, Offset(c.x - 5.dp.toPx(), c.y - 3.dp.toPx()), Size(10.dp.toPx(), 6.dp.toPx()), CornerRadius(1.dp.toPx()), style = Stroke(1.dp.toPx()))
    for (dx in listOf(-5f, 5f)) {
        drawLine(color, Offset(c.x + dx.dp.toPx(), c.y - 4.dp.toPx()), Offset(c.x + dx.dp.toPx(), c.y + 4.dp.toPx()), 1.6f.dp.toPx())
        for (dir in listOf(-1f, 1f)) drawLine(
            color, Offset(c.x + dx.dp.toPx(), c.y + dir * 4.dp.toPx()), Offset(c.x + dx.dp.toPx(), c.y + dir * 6.2f.dp.toPx()),
            0.9f.dp.toPx(), cap = StrokeCap.Round
        )
    }
}

/** Three nested chevrons (the Chabad menorah) under a single flame, set close above them. */
internal fun DrawScope.drawMenorah(c: Offset, color: Color) {
    val top = c.y - 1.0.dp.toPx()
    for (hw in listOf(7.2f, 4.8f, 2.4f)) {
        val p = Path().apply {
            moveTo(c.x - hw.dp.toPx(), top)
            lineTo(c.x, top + hw.dp.toPx())
            lineTo(c.x + hw.dp.toPx(), top)
        }
        drawPath(p, color, style = Stroke(1.25f.dp.toPx(), cap = StrokeCap.Butt, join = StrokeJoin.Round))
    }
    val fy = c.y - 3.8.dp.toPx()
    val flame = Path()
    for (deg in 0 until 360 step 12) {
        val a = Math.toRadians(deg.toDouble())
        val sn = sin(a).toFloat(); val cs = cos(a).toFloat()
        val x = c.x + 1.5f.dp.toPx() * sn * (0.35f + 0.65f * (1 - cs) / 2f) * 1.3f
        val y = fy - 2.2f.dp.toPx() * cs * (if (cs > 0) 1f else 0.7f)
        if (deg == 0) flame.moveTo(x, y) else flame.lineTo(x, y)
    }
    flame.close()
    drawPath(flame, color)
}

/** One-roller scroll: roller with handles on the left, a sheet with text lines, and a small curl at its right edge. */
internal fun DrawScope.drawHaftarah(c: Offset, color: Color) {
    fun d(v: Float) = v.dp.toPx()
    drawLine(color, Offset(c.x + d(-5f), c.y + d(-4.2f)), Offset(c.x + d(-5f), c.y + d(4.2f)), d(1.7f))
    for (dir in listOf(-1f, 1f)) drawLine(
        color, Offset(c.x + d(-5f), c.y + dir * d(4.2f)), Offset(c.x + d(-5f), c.y + dir * d(6.3f)), d(0.9f), cap = StrokeCap.Round
    )
    drawRoundRect(color, Offset(c.x + d(-4.6f), c.y + d(-3.3f)), Size(d(9.8f), d(6.6f)), CornerRadius(d(0.6f)), style = Stroke(d(1.0f)))
    drawArc(color, 270f, 180f, false, Offset(c.x + d(4.0f), c.y + d(1.6f)), Size(d(2.4f), d(2.4f)), style = Stroke(d(0.9f)))
    for (y in listOf(-1.4f, 0.2f, 1.8f)) drawLine(color, Offset(c.x + d(-2.8f), c.y + d(y)), Offset(c.x + d(2.8f), c.y + d(y)), d(0.6f))
}

/** A Talmud page: filled opening word, three Gemara lines, commentary margins either side, lines beneath. */
internal fun DrawScope.drawDaf(c: Offset, color: Color) {
    fun d(v: Float) = v.dp.toPx()
    drawRoundRect(color, Offset(c.x + d(-2.3f), c.y + d(-6.8f)), Size(d(4.6f), d(2.2f)), CornerRadius(d(0.35f)))
    for (y in listOf(-2.9f, -0.6f, 1.7f)) drawLine(color, Offset(c.x + d(-2.3f), c.y + d(y)), Offset(c.x + d(2.3f), c.y + d(y)), d(1.15f))
    for (k in 0..7) {
        val y = c.y + d(-6.6f + 1.2f * k)
        for (side in listOf(-1f, 1f)) drawLine(color, Offset(c.x + side * d(3.5f), y), Offset(c.x + side * d(6.6f), y), d(0.5f))
    }
    for (y in listOf(3.8f, 5.0f, 6.2f)) {
        drawLine(color, Offset(c.x + d(-6.6f), c.y + d(y)), Offset(c.x + d(-0.5f), c.y + d(y)), d(0.5f))
        drawLine(color, Offset(c.x + d(0.5f), c.y + d(y)), Offset(c.x + d(6.6f), c.y + d(y)), d(0.5f))
    }
}
