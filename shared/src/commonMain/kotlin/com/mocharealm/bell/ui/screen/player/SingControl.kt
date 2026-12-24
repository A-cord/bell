// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.playback.SingingController
import com.mocharealm.bell.domain.playback.SingingState
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.sing
import com.mocharealm.bell.ui.composables.LyricsControlBackgroundAlpha
import com.mocharealm.bell.ui.composables.LyricsControlFillAlpha
import com.mocharealm.bell.ui.composables.LyricsControlSize
import com.mocharealm.bell.ui.composables.musicShape
import kotlin.math.abs
import kotlin.math.sin
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SingControl(
    controller: SingingController,
    itemId: String,
    singingState: State<SingingState>,
    right: Dp,
    anchor: Dp,
    fromTop: Boolean,
    alpha: () -> Float,
    revealControls: () -> Unit,
) {
    val state by singingState
    val title = stringResource(Res.string.sing)
    var dragging by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val reveal by rememberUpdatedState(revealControls)
    val open by
        animateFloatAsState(
            if (state.enabled) 1f else 0f,
            if (state.enabled) spring(dampingRatio = .8f, stiffness = 245f) else tween(240),
            label = "sing expansion",
        )
    val tint = remember { Animatable(if (state.enabled) 1f else 0f) }
    val fillLevel = remember { Animatable(if (state.enabled) state.volume else 1f) }
    val level = fillLevel.value
    // A single cancellable sequence keeps the active tint until the track fills.
    LaunchedEffect(state.enabled) {
        if (state.enabled) {
            tint.animateTo(1f, tween(200))
        } else {
            if (fillLevel.value < 1f) fillLevel.animateTo(1f, tween(220))
            tint.animateTo(0f, tween(160))
        }
    }
    LaunchedEffect(state.volume, state.enabled, dragging) {
        if (state.enabled) {
            if (dragging) fillLevel.snapTo(state.volume)
            else if (fillLevel.value != state.volume)
                fillLevel.animateTo(state.volume, tween(740, delayMillis = 210))
        }
    }
    val large by
        animateFloatAsState(
            if (dragging) 1f else 0f,
            spring(dampingRatio = .75f, stiffness = 235f),
            label = "sing drag",
        )
    val press by
        animateFloatAsState(
            if (pressed && !dragging) .94f else 1f,
            spring(stiffness = 500f),
            label = "sing press",
        )
    val spark = remember { Animatable(0f) }
    LaunchedEffect(state.enabled, dragging) {
        if (state.enabled && !dragging) {
            spark.snapTo(0f)
            spark.animateTo(1f, tween(1100, easing = LinearEasing))
        }
    }
    val width = LyricsControlSize * (1f + large)
    val height = LyricsControlSize + (40f * open + 82f * large).dp
    val shape = musicShape(width / 2)
    val layout = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val handle = remember {
        Path().apply {
            moveTo(-2.25f, -5f)
            lineTo(-1.55f, 10.25f)
            lineTo(1.55f, 10.25f)
            lineTo(2.25f, -5f)
            close()
            moveTo(-.94f, -4.5f)
            lineTo(.94f, -4.5f)
            lineTo(.58f, 8.85f)
            lineTo(-.58f, 8.85f)
            close()
        }
    }
    val star = remember {
        Path().apply {
            moveTo(0f, -1f)
            cubicTo(.18f, -.18f, .18f, -.18f, 1f, 0f)
            cubicTo(.18f, .18f, .18f, .18f, 0f, 1f)
            cubicTo(-.18f, .18f, -.18f, .18f, -1f, 0f)
            cubicTo(-.18f, -.18f, -.18f, -.18f, 0f, -1f)
            close()
        }
    }
    if (state.enabled) {
        SingPitchControl(
            controller = controller,
            itemId = itemId,
            semitones = state.semitones,
            right = right - width - 3.dp * large - 10.dp,
            anchor = anchor,
            fromTop = fromTop,
            alpha = alpha,
            revealControls = revealControls,
        )
    }
    Canvas(
        Modifier.offset(
                x = right - width - 3.dp * large,
                y = if (fromTop) anchor else anchor - height,
            )
            .size(width, height)
            .graphicsLayer {
                this.alpha = alpha()
                scaleX = press
                scaleY = press
            }
            .singOuterShadow(shape) { large }
            .graphicsLayer {
                this.shape = shape
                clip = true
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .onGloballyPositioned { layout[0] = it }
            .semantics {
                contentDescription = title
                onClick {
                    controller.toggle()
                    reveal()
                    true
                }
                if (state.enabled) {
                    progressBarRangeInfo = ProgressBarRangeInfo(state.volume, 0f..1f)
                    setProgress {
                        controller.adjust(it)
                        reveal()
                        true
                    }
                }
            }
            .pointerInput(controller) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val coords = layout[0] ?: return@awaitEachGesture
                    val start = coords.localToRoot(down.position).y
                    val initial = controller.state.value
                    down.consume()
                    pressed = true
                    try {
                        while (true) {
                            val change =
                                awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                    ?: break
                            if (change.isConsumed || !coords.isAttached) break
                            val dy = start - coords.localToRoot(change.position).y
                            change.consume()
                            if (!change.pressed) {
                                if (dragging) controller.finishDrag(initial.volume)
                                else controller.toggle()
                                reveal()
                                break
                            }
                            if (
                                initial.enabled &&
                                    (dragging || abs(dy) > viewConfiguration.touchSlop)
                            ) {
                                dragging = true
                                controller.adjust(initial.volume + dy / 160.dp.toPx())
                            }
                        }
                    } finally {
                        pressed = false
                        dragging = false
                    }
                }
            }
    ) {
        val enabled = tint.value.coerceIn(0f, 1f)
        drawRect(Color.White.copy(alpha = LyricsControlBackgroundAlpha))
        val fill = size.height * level.coerceIn(.125f, 1f)
        drawRect(
            Color.White.copy(
                alpha =
                    enabled *
                        (LyricsControlFillAlpha + (1f - LyricsControlFillAlpha) * large).coerceIn(
                            0f,
                            1f,
                        )
            ),
            Offset(0f, size.height - fill),
            Size(size.width, fill),
        )
        val iconSize = size.width * .53f
        val pivot = Offset(size.width / 2, size.height - size.width / 2 - 5.dp.toPx() * large)
        translate(pivot.x, pivot.y) {
            scale(iconSize / 20f, iconSize / 20f, Offset.Zero) {
                if (enabled < 1f)
                    singGlyph(
                        handle,
                        star,
                        Color.White.copy(alpha = 1f - enabled),
                        BlendMode.SrcOver,
                        1f,
                    )
                if (enabled > 0f)
                    singGlyph(
                        handle,
                        star,
                        Color.Black.copy(alpha = enabled),
                        BlendMode.DstOut,
                        spark.value,
                    )
            }
        }
    }
}

internal fun Modifier.singOuterShadow(shape: Shape, elevation: () -> Float): Modifier =
    drawWithCache {
        val lift = elevation().coerceIn(0f, 1f)
        if (lift == 0f) return@drawWithCache onDrawBehind {}
        val outline =
            Path().apply {
                addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
            }
        val shadow =
            DropShadowPainter(
                shape,
                Shadow(
                    radius = 14.dp,
                    color = Color.Black,
                    offset = DpOffset(0.dp, 7.dp * lift),
                    alpha = .23f * lift,
                ),
            )
        onDrawBehind {
            // Keep the translucent track and microphone cutout free of shadow.
            clipPath(outline, ClipOp.Difference) { with(shadow) { draw(size) } }
        }
    }

private fun DrawScope.singGlyph(
    handle: Path,
    star: Path,
    color: Color,
    mode: BlendMode,
    phase: Float,
) {
    rotate(44f, Offset.Zero) {
        clipRect(left = -4f, top = -12f, right = 4f, bottom = -5.7f) {
            drawCircle(color, 3.65f, Offset(0f, -8.1f), blendMode = mode)
        }
        drawPath(handle, color, blendMode = mode)
        drawLine(
            color,
            Offset(0f, 9.5f),
            Offset(0f, 11.3f),
            1.55f,
            StrokeCap.Round,
            blendMode = mode,
        )
    }
    fun sparkle(x: Float, y: Float, delay: Float, radius: Float) {
        val progress = ((phase - delay) * 1.6f).coerceIn(0f, 1f)
        if (progress == 0f) return
        val r = radius * (progress + .6f * sin(progress * 3.14159f))
        translate(x, y) {
            scale(r, r, Offset.Zero) {
                drawPath(star, color.copy(alpha = color.alpha * progress), blendMode = mode)
            }
        }
    }
    sparkle(-6.5f, -5f, 0f, 3f)
    sparkle(-.4f, 8.5f, .32f, 2.6f)
    sparkle(6.2f, 4.4f, .16f, 3.8f)
}
