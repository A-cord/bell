package com.mocharealm.accompanist.lyrics.ui.composable.lyrics

import com.mocharealm.accompanist.lyrics.ui.internal.effects.PreparedBreathingDots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeAlignment

data class KaraokeBreathingDotsDefaults(
    val number: Int = 3,
    val size: Dp = 11.dp,
    val margin: Dp = 8.dp,
    val enterDurationMs: Int = 3000,
    val preExitStillDuration: Int = 200,
    val preExitDipAndRiseDuration: Int = 3000,
    val exitDurationMs: Int = 200,
    val breathingDotsColor: Color = Color.White,
)

@Composable
fun KaraokeBreathingDots(
    alignment: KaraokeAlignment,
    startTimeMs: Int,
    endTimeMs: Int,
    currentTimeProvider: () -> Int,
    modifier: Modifier = Modifier,
    defaults: KaraokeBreathingDotsDefaults = KaraokeBreathingDotsDefaults(),
    trailingSpacing: Dp = 0.dp,
    lineHeight: Dp = 40.dp,
) {
    val currentTime by rememberUpdatedState(currentTimeProvider)
    val timeline =
        remember(startTimeMs, endTimeMs, defaults) {
            PreparedBreathingDots(startTimeMs, endTimeMs, defaults)
        }
    // Read the playback clock during composition, not only inside Canvas.draw. This shared
    // spring envelope drives both the dots and their measured slot, keeping the neighbouring
    // lyric rows on the same motion curve as backing-vocal (bg:) reveals.
    val time = timeline.elapsed(currentTime())
    val visibility = timeline.visibility(time)
    val visibleLineHeight = lineHeight.coerceAtLeast(0.dp) * visibility
    val visibleTrailingSpacing = trailingSpacing.coerceAtLeast(0.dp) * visibility
    val diameter = defaults.size.coerceAtLeast(1.dp)
    val margin = defaults.margin.coerceAtLeast(0.dp)
    val density = LocalDensity.current
    val diameterPx = with(density) { diameter.toPx() }
    val marginPx = with(density) { margin.toPx() }
    val totalWidth = diameterPx * timeline.number + marginPx * (timeline.number - 1)
    Canvas(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = visibleTrailingSpacing)
            .height(visibleLineHeight.coerceAtLeast(0.dp))
    ) {
        val scale = timeline.scale(time)
        // Pixel visibility and measured row height share the same envelope so the layout and
        // drawing never enter/exit on different frames.
        val alpha = timeline.alpha(time) * visibility
        if (scale > 0f && alpha > 0f) {
            val origin = if (alignment == KaraokeAlignment.End) size.width - totalWidth else 0f
            val center = origin + totalWidth * 0.5f
            val radius = diameterPx * 0.5f * scale
            for (index in 0 until timeline.number) {
                val baseX = origin + diameterPx * 0.5f + (diameterPx + marginPx) * index
                drawCircle(
                    color = defaults.breathingDotsColor,
                    radius = radius,
                    center = Offset(center + (baseX - center) * scale, size.height * 0.5f),
                    alpha = alpha * timeline.dotAlpha(index, time),
                )
            }
        }
    }
}
