// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player.composables

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.ui.composables.MusicIcon
import com.mocharealm.bell.ui.composables.musicShape
import com.mocharealm.bell.ui.nav.MusicPlayerGlassLayer
import com.mocharealm.bell.ui.nav.PlayerMotion
import com.mocharealm.bell.ui.nav.PlayerWindowCorners
import com.mocharealm.bell.ui.nav.bellUiTrace
import com.mocharealm.bell.ui.nav.coverBounds
import com.mocharealm.bell.ui.nav.panelBounds
import com.mocharealm.bell.ui.nav.playerPanelShape
import com.mocharealm.bell.ui.nav.usePlayerCanvasClip
import kotlin.math.roundToInt

internal fun Modifier.recordPlayerSurface(
    layer: GraphicsLayer,
    recordWhenHidden: () -> Boolean = { true },
    drawOriginal: () -> Boolean,
) = drawWithContent {
    if (drawOriginal()) drawContent()
    else if (recordWhenHidden()) {
        layer.record { this@drawWithContent.drawContent() }
    }
}

internal fun Modifier.recordMiniPlayerContent(
    layer: GraphicsLayer,
    capture: () -> Boolean,
) = drawWithContent {
    if (capture()) layer.record { this@drawWithContent.drawContent() } else drawContent()
}

internal fun Modifier.clipPlayerPanel(
    enabled: () -> Boolean = { true },
    shape: () -> Shape,
): Modifier {
    if (!usePlayerCanvasClip) return this
    return drawWithCache {
        when (val outline = if (enabled()) shape().createOutline(size, layoutDirection, this) else null) {
            null -> onDrawWithContent { drawContent() }
            is Outline.Rectangle -> onDrawWithContent {
                val (left, top, right, bottom) = outline.rect
                clipRect(left, top, right, bottom) { this@onDrawWithContent.drawContent() }
            }
            else -> {
                val path = Path().apply { addOutline(outline) }
                onDrawWithContent { clipPath(path) { this@onDrawWithContent.drawContent() } }
            }
        }
    }
}

/** The sheet keeps its content aspect ratio while its terminal dock bounds change. */
@Composable
private fun Modifier.playerRectangle(bounds: () -> Rect, root: () -> Rect): Modifier {
    val panelSize by
        remember(bounds) {
            derivedStateOf(structuralEqualityPolicy()) {
                val rect = bounds()
                IntSize(
                    rect.width.roundToInt().coerceAtLeast(1),
                    rect.height.roundToInt().coerceAtLeast(1),
                )
            }
        }
    return layout { measurable, constraints ->
        val size = panelSize
        val placeable = measurable.measure(Constraints.fixed(size.width, size.height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val rect = bounds()
            val origin = root().topLeft
            placeable.place((rect.left - origin.x).roundToInt(), (rect.top - origin.y).roundToInt())
        }
    }
}

private fun liveShape(current: () -> Shape): Shape =
    object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
            current().createOutline(size, layoutDirection, density)
    }

@Composable
internal fun MusicPlayerSurface(
    motion: PlayerMotion,
    miniContent: GraphicsLayer,
    full: GraphicsLayer,
    corners: PlayerWindowCorners,
) {
    if (!motion.inProgress) return
    val layoutDirection = LocalLayoutDirection.current
    Box(
        Modifier.playerRectangle(motion::panelBounds, { motion.screenBounds })
            .bellUiTrace("Player.Transition")
            .graphicsLayer {
                val progress = motion.progress
                val amount = (progress / .18f).coerceIn(0f, 1f)
                val shadowFade = amount * amount * (3f - 2f * amount)
                shadowElevation = 16.dp.toPx() * (1f - progress) * shadowFade
                shape = playerPanelShape(progress, corners, layoutDirection)
                clip = !usePlayerCanvasClip
            }
            .clipPlayerPanel { playerPanelShape(motion.progress, corners, layoutDirection) }
            .drawWithContent {
                val p = motion.progress
                // Live glass samples the navigation content at these current bounds.
                // The opaque player background is above it and fades in with expansion.
                drawContent()
                if (full.size.width > 0 && full.size.height > 0) {
                    val scale = size.width / full.size.width
                    withTransform({ scale(scale, scale, Offset.Zero) }) { drawLayer(full) }
                }
                // Never replay the complete mini-player over the expanding sheet: its
                // glass header and nested content produced the detached white bar/ghosts.
                if (miniContent.size.width > 0 && miniContent.size.height > 0 && p < .18f) {
                    val scale = size.width / miniContent.size.width
                    miniContent.alpha = 1f - p / .18f
                    withTransform({ scale(scale, scale, Offset.Zero) }) {
                        drawLayer(miniContent)
                    }
                }
            }
    ) {
        PlayerTransitionGlass(motion, corners)
    }
}

@Composable
private fun PlayerTransitionGlass(motion: PlayerMotion, corners: PlayerWindowCorners) {
    val layoutDirection = LocalLayoutDirection.current
    // Keep the Shape instance stable. Its outline reads the live motion value during drawing,
    // rather than reading Animatable.value in composition and recomposing GlassSurface every frame.
    val transitionShape =
        remember(motion, corners, layoutDirection) {
            liveShape { playerPanelShape(motion.progress, corners, layoutDirection) }
        }
    // This surface exists only while the mini/full player is transitioning. Rendering its
    // backdrop at half resolution avoids full-screen, full-resolution glass work on every drag
    // sample while retaining the same live bounds, corner morph and animation timing.
    MusicPlayerGlassLayer(
        Modifier.fillMaxSize().bellUiTrace("Player.Glass"),
        transitionShape,
        halfResolution = true,
    )
}

@Composable
internal fun MusicPlayingArtworkOverlay(
    session: Session?,
    itemId: String?,
    sessionRevision: Long,
    offline: Boolean,
    motion: PlayerMotion,
) {
    if (!motion.inProgress || motion.thumbnailInMini == null || motion.miniBounds == null) return
    val image = motion.artwork(session, itemId, sessionRevision, offline)
    val context = LocalPlatformContext.current
    val painter = remember(image, context) { image?.asPainter(context) }
    val borderColor = Color.White.copy(alpha = .12f)
    val outline =
        remember(motion) {
            liveShape {
                val radius =
                    motion.miniRadius +
                        (motion.albumArtRadius - motion.miniRadius) * motion.progress
                musicShape(radius)
            }
        }
    Box(
        Modifier.playerRectangle({ motion.coverBounds() ?: Rect.Zero }, { motion.screenBounds })
            .graphicsLayer {
                val p = motion.progress
                shape =
                    musicShape(motion.miniRadius + (motion.albumArtRadius - motion.miniRadius) * p)
                shadowElevation = 24.dp.toPx() * p
                clip = true
            }
            .background(borderColor)
            .border(.5.dp, borderColor, outline),
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            Canvas(Modifier.matchParentSize()) {
                with(painter) { draw(size) }
            }
        } else {
            BoxWithConstraints(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                MusicIcon("note", Color.White.copy(alpha = .55f), minOf(maxWidth, maxHeight) * .38f)
            }
        }
    }
}
