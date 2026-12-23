package com.mocharealm.accompanist.lyrics.ui.internal.rendering

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

internal const val FocusedRowUnlitAlpha = 0.2f
internal const val GlowSteps = 64

/** Color-dependent paints are cached; playback selects a shadow without allocating one. */
internal class RowPaints(color: Color) {
    val shadows =
        Array(GlowSteps + 1) { index ->
            val strength = index / GlowSteps.toFloat()
            Shadow(color.copy(alpha = color.alpha * 0.58f * strength), Offset.Zero, 12f * strength)
        }
    val blurEffects =
        Array<RenderEffect?>(GlowSteps + 1) {
            if (it == 0) null else BlurEffect(12f * it / GlowSteps, 12f * it / GlowSteps, TileMode.Decal)
        }
    val phoneticColor = color
    val debugStroke = Stroke(1f)
}
