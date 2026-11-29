package com.hebrewcal.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hebrewcal.data.LearningPick

/** Chooses how much of each segment of [LearningToggle] fits the available width. */
internal object LearningToggleLayout {
    /** FULL: glyph then label in one line; STACKED: a small label under the glyph; GLYPH_ONLY: no label. */
    enum class Mode { FULL, STACKED, GLYPH_ONLY }

    /**
     * Segments share the row equally, so the widest one decides. [labelWidthsPx] are the label
     * widths at 14sp and [smallLabelWidthsPx] the same labels at the stacked size (when omitted
     * there is no STACKED step). [paddingPx] is the total horizontal padding of the row, including
     * every segment's own padding and the glyph-to-label gaps. A single segment is always FULL.
     */
    fun mode(
        availablePx: Float,
        labelWidthsPx: List<Float>,
        glyphPx: Float,
        paddingPx: Float,
        smallLabelWidthsPx: List<Float>? = null
    ): Mode {
        if (labelWidthsPx.size <= 1) return Mode.FULL
        val n = labelWidthsPx.size
        return when {
            n * (glyphPx + labelWidthsPx.max()) + paddingPx <= availablePx -> Mode.FULL
            smallLabelWidthsPx != null && n * maxOf(glyphPx, smallLabelWidthsPx.max()) + paddingPx <= availablePx -> Mode.STACKED
            else -> Mode.GLYPH_ONLY
        }
    }
}

/**
 * Full-width switch under the reader bar with one segment per entry of [picks], each a glyph
 * followed by its label. The selected segment gets the gold wash and border of the navigator's
 * chips; the others are dimmed. When the labels do not fit beside the glyphs they move under them
 * in small text, and only when even that is too wide are they dropped. In Hebrew the row lays
 * out right to left, so the first pick sits at the right and each glyph precedes its label. Renders nothing for an empty list.
 */
@Composable
internal fun LearningToggle(
    picks: List<LearningPick>,
    selected: LearningPick?,
    hebrew: Boolean,
    onSelect: (LearningPick) -> Unit,
    modifier: Modifier = Modifier
) {
    if (picks.isEmpty()) return
    val direction = if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        val shape = RoundedCornerShape(50)
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val textStyle = LocalTextStyle.current
        BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            val labels = picks.map { if (hebrew) it.labelHe else it.labelEn }
            val mode = with(density) {
                // Measured in the style the labels are drawn in (font family, weight), only the size changed.
                fun widths(size: Float) = labels.map {
                    measurer.measure(it, textStyle.copy(fontSize = size.sp), maxLines = 1).size.width.toFloat()
                }
                // Row border + padding (2 * 3dp), spacing, and each segment's side padding and glyph gap.
                val padding = (6.dp + 2.dp * (picks.size - 1) + (SEGMENT_SIDE * 2 + GLYPH_GAP) * picks.size).toPx()
                LearningToggleLayout.mode(constraints.maxWidth.toFloat(), widths(14f), 24.dp.toPx(), padding, widths(STACKED_LABEL_SP))
            }
            Row(
                Modifier.fillMaxWidth()
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.3f), shape)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                picks.forEach { pick ->
                    val on = pick == selected
                    val label = if (hebrew) pick.labelHe else pick.labelEn
                    val ink = if (on) Color.White.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.5f)
                    val segment = RoundedCornerShape(50)
                    val segmentModifier = Modifier.weight(1f)
                        .clip(segment)
                        .background(if (on) ACTIVE_GOLD.copy(alpha = 0.2f) else Color.Transparent)
                        .then(if (on) Modifier.border(1.dp, ACTIVE_GOLD.copy(alpha = 0.6f), segment) else Modifier)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(pick) }
                        .semantics { role = Role.Tab; this.selected = on; contentDescription = pick.labelEn }
                    if (mode == LearningToggleLayout.Mode.STACKED) {
                        Column(
                            segmentModifier.padding(horizontal = SEGMENT_SIDE, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LearningGlyph(pick, ink, Modifier.size(22.dp))
                            Text(
                                label, color = if (on) Color.White else ink, fontSize = STACKED_LABEL_SP.sp,
                                lineHeight = (STACKED_LABEL_SP + 2).sp, maxLines = 1, overflow = TextOverflow.Clip
                            )
                        }
                    } else Row(
                        segmentModifier.padding(horizontal = SEGMENT_SIDE, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LearningGlyph(pick, ink, Modifier.size(24.dp))
                        if (mode == LearningToggleLayout.Mode.FULL) {
                            Spacer(Modifier.width(GLYPH_GAP))
                            Text(label, color = if (on) Color.White else ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Clip)
                        }
                    }
                }
            }
        }
    }
}

/** Each segment's inner side padding and its glyph-to-label gap; the layout counts both. */
private val SEGMENT_SIDE = 4.dp
private val GLYPH_GAP = 6.dp
/** The size of a label set under its glyph. */
private const val STACKED_LABEL_SP = 10f
