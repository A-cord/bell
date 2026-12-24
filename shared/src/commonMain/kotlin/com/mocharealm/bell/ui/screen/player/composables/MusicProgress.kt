// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player.composables

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.copy
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.playback_progress
import com.mocharealm.bell.ui.utils.drawWithMusicPlus
import com.mocharealm.bell.ui.utils.rememberMusicPlusPaint
import org.jetbrains.compose.resources.stringResource

@Composable
fun MusicProgress(
    value: Float,
    change: (Float) -> Unit,
    finished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = .7f),
    track: Color = Color.White.copy(alpha = .2f),
    label: String = stringResource(Res.string.playback_progress),
    indeterminate: Boolean = false,
    animateValueChanges: Boolean = false,
    seekEnabled: Boolean = true,
    mixGlow: androidx.compose.runtime.State<Float>? = null,
) {
    val onChange by rememberUpdatedState(change)
    val onFinished by rememberUpdatedState(finished)
    val animatedValue =
        if (animateValueChanges) remember { Animatable(value.coerceIn(0f, 1f)) } else null
    var touchValue by remember { mutableStateOf<Float?>(null) }
    var touching by remember { mutableStateOf(false) }
    var completedGestures by remember { mutableIntStateOf(0) }
    if (animatedValue != null) {
        val target = value.coerceIn(0f, 1f).takeUnless { touching }
        val gesture = completedGestures
        LaunchedEffect(target, gesture) {
            if (target == null) return@LaunchedEffect
            // Resume from the released position, even if a system update arrived mid-drag.
            touchValue?.let {
                animatedValue.snapTo(it)
                if (touching || completedGestures != gesture) return@LaunchedEffect
                touchValue = null
            }
            if (animatedValue.value != target)
                animatedValue.animateTo(target, tween(150, easing = LinearOutSlowInEasing))
        }
    }
    val sweep =
        if (indeterminate) {
            val transition = rememberInfiniteTransition(label = "buffering progress")
            transition.animateFloat(
                -.35f,
                1f,
                infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
                label = "buffering sweep",
            )
        } else remember { mutableFloatStateOf(0f) }
    val plusPaint = rememberMusicPlusPaint()
    Canvas(
        modifier
            .fillMaxWidth()
            .height(24.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo =
                    if (indeterminate) ProgressBarRangeInfo.Indeterminate
                    else ProgressBarRangeInfo(value.coerceIn(0f, 1f), 0f..1f)
                if (seekEnabled)
                    setProgress {
                        onChange(it)
                        onFinished(it.coerceIn(0f, 1f))
                        true
                    }
            }
            .pointerInput(animateValueChanges, seekEnabled) {
                if (!seekEnabled) return@pointerInput
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    first.consume()
                    var latestFraction = (first.position.x / size.width).coerceIn(0f, 1f)
                    fun update(x: Float) {
                        latestFraction = (x / size.width).coerceIn(0f, 1f)
                        // The timeline paints the finger position locally. Do not recompose the
                        // whole player (and enqueue a seek) for every pointer sample.
                        touchValue = latestFraction
                        if (animateValueChanges) onChange(latestFraction)
                    }
                    if (animateValueChanges) touching = true
                    try {
                        update(first.position.x)
                        var pressed = true
                        while (pressed) {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == first.id } ?: break
                            pointer.consume()
                            update(pointer.position.x)
                            pressed = pointer.pressed
                        }
                        if (!animateValueChanges) onChange(latestFraction)
                        onFinished(latestFraction)
                    } finally {
                        if (animateValueChanges) {
                            touching = false
                            completedGestures++
                        } else {
                            touchValue = null
                        }
                    }
                }
            }
    ) {
        val h = 7.dp.toPx()
        val y = (size.height - h) / 2
        drawWithMusicPlus(plusPaint) {
            drawRoundRect(track, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
        }
        val displayedValue = touchValue ?: animatedValue?.value ?: value
        val glow = mixGlow?.value ?: 0f
        if (glow > 0f && !indeterminate && displayedValue > 0f) {
            val width = size.width * displayedValue.coerceIn(0f, 1f)
            for (i in 1..6) {
                val r = i * 1.4.dp.toPx()
                drawRoundRect(
                    Color.White.copy(alpha = glow * (7 - i) * .018f),
                    Offset(-r, y - r), Size(width + 2 * r, h + 2 * r), CornerRadius(h / 2 + r),
                )
            }
        }
        val outline =
            Path().apply { addRoundRect(RoundRect(0f, y, size.width, y + h, CornerRadius(h / 2))) }
        clipPath(outline) {
            if (indeterminate)
                drawWithMusicPlus(plusPaint) {
                    drawRect(color, Offset(size.width * sweep.value, y), Size(size.width * .35f, h))
                }
            else if (displayedValue > 0)
                drawWithMusicPlus(plusPaint) {
                    drawRect(
                        if (glow > 0f) androidx.compose.ui.graphics.lerp(color, Color.White, glow) else color,
                        Offset(0f, y),
                        Size(size.width * displayedValue.coerceIn(0f, 1f), h),
                    )
                }
        }
    }
}
