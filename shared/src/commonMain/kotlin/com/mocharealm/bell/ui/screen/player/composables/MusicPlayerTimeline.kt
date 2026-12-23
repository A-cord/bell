// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player.composables

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import com.mocharealm.bell.resources.playback_progress
import com.mocharealm.bell.ui.utils.drawWithMusicPlus
import com.mocharealm.bell.ui.utils.rememberMusicPlusPaint
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.copy
import com.mocharealm.bell.resources.mixing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.buffering
import com.mocharealm.bell.resources.original_audio
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.musicShape
import com.mocharealm.bell.ui.composables.musicTime
import com.mocharealm.bell.ui.utils.musicPlus
import org.jetbrains.compose.resources.stringResource

private enum class TimelineLabel { Buffering, Remote, Mixing, Sing, Quality }

private class TimelineFrame(var current: Int, var duration: Long)

@Composable
internal fun MusicPlayerTimeline(
    position: IntState,
    duration: Long,
    buffering: Boolean,
    seek: Float?,
    change: (Float) -> Unit,
    finished: () -> Unit,
    seekEnabled: Boolean,
    remoteStatus: String?,
    singing: Boolean,
    mixing: Boolean,
    trackKey: Long?,
) {
    val text_buffering = stringResource(Res.string.buffering)
    val text_original_audio = stringResource(Res.string.original_audio)

    val current = position.intValue
    val showMix = mixing && !buffering && remoteStatus == null && seek == null
    val glow = animateFloatAsState(if (showMix) 1f else 0f, tween(320), label = "mix glow")
    val label = when {
        buffering -> TimelineLabel.Buffering
        remoteStatus != null -> TimelineLabel.Remote
        showMix -> TimelineLabel.Mixing
        singing -> TimelineLabel.Sing
        else -> TimelineLabel.Quality
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 32.dp)) {
        Crossfade(trackKey, animationSpec = tween(240), label = "Track progress") { key ->
            val frame = remember { TimelineFrame(current, duration) }
            val active = key == trackKey
            if (active) SideEffect {
                frame.current = current
                frame.duration = duration
            }
            val elapsed = if (active) current else frame.current
            val total = if (active) duration else frame.duration
            Column {
                MusicProgress(
                    seek?.takeIf { active } ?: (elapsed.toFloat() / total).coerceIn(0f, 1f),
                    change,
                    finished,
                    indeterminate = active && buffering && seek == null,
                    seekEnabled = active && seekEnabled,
                    mixGlow = glow,
                )
                Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                    MusicText(
                        musicTime(elapsed.toLong()), 12, Color.White.copy(alpha = .45f),
                        FontWeight.Medium, Modifier.weight(1f), tabularNumbers = true,
                    )
                    MusicText(
                        "\u2212${musicTime(total - elapsed)}", 12, Color.White.copy(alpha = .45f),
                        FontWeight.Medium, Modifier.weight(1f),
                        align = androidx.compose.ui.text.style.TextAlign.End, tabularNumbers = true,
                    )
                }
            }
        }
        Crossfade(
            label, Modifier.align(Alignment.BottomCenter), tween(120), label = "Timeline label"
        ) { mode ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (mode) {
                    TimelineLabel.Mixing -> MixingLabel(stringResource(Res.string.mixing))
                    TimelineLabel.Sing -> SingLabel()
                    else -> Box(
                        Modifier.musicPlus()
                            .clip(musicShape(5.dp))
                            .background(Color.White.copy(alpha = .1f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        MusicText(
                            when (mode) {
                                TimelineLabel.Buffering -> text_buffering
                                TimelineLabel.Remote -> remember { remoteStatus.orEmpty() }
                                else -> text_original_audio
                            },
                            11, Color.White.copy(alpha = .5f), FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

// Kept in this source file so all shared player call sites compile
// against the same commonMain compilation unit.
@Composable
fun MusicProgress(
    value: Float,
    change: (Float) -> Unit,
    finished: () -> Unit,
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
                        onFinished()
                        true
                    }
            }
            .pointerInput(animateValueChanges, seekEnabled) {
                if (!seekEnabled) return@pointerInput
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = true)
                    first.consume()
                    fun update(x: Float) {
                        val fraction = (x / size.width).coerceIn(0f, 1f)
                        if (animateValueChanges) touchValue = fraction
                        onChange(fraction)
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
                        onFinished()
                    } finally {
                        if (animateValueChanges) {
                            touching = false
                            completedGestures++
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
