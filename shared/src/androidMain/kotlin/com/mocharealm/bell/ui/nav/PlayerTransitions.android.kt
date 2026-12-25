// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.nav

import android.os.Build
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.UnevenRoundedRectangle
import com.mocharealm.bell.ui.composables.NativeMusicPlayerBackdrop

@Suppress("UNUSED_PARAMETER")
@Composable
internal actual fun MusicPlayerGlassLayer(
    modifier: Modifier,
    shape: Shape,
    halfResolution: Boolean,
) {
    val source = LocalMusicPlayerBackdropHost.current?.source as? NativeMusicPlayerBackdrop
    val dark = source?.dark ?: true
    // This layer is visible only while the player sheet is moving. Sampling and blurring the
    // full navigation backdrop on every drag frame was disproportionate work for a transient
    // surface. Keep the exact animated bounds/shape, but use a cached flat material so the GPU
    // only composites a rounded fill instead of running the live glass/backdrop pipeline.
    val fill = if (dark) Color(0xE61C1C1E) else Color(0xE6F4F4F7)
    val stroke = if (dark) Color.White.copy(alpha = .12f) else Color.Black.copy(alpha = .08f)
    Box(
        modifier
            .clip(shape)
            .background(fill)
            .border(.5.dp, stroke, shape)
    )
}

@Composable
internal actual fun playerWindowCorners(): PlayerWindowCorners {
    val view = androidx.compose.ui.platform.LocalView.current
    val density = LocalDensity.current
    fun radius(position: Int) =
        with(density) { (view.rootWindowInsets?.getRoundedCorner(position)?.radius ?: 0).toDp() }
    return PlayerWindowCorners(
        radius(android.view.RoundedCorner.POSITION_TOP_LEFT),
        radius(android.view.RoundedCorner.POSITION_TOP_RIGHT),
        radius(android.view.RoundedCorner.POSITION_BOTTOM_RIGHT),
        radius(android.view.RoundedCorner.POSITION_BOTTOM_LEFT),
    )
}

internal actual fun playerPanelShape(
    progress: Float,
    corners: PlayerWindowCorners,
    layoutDirection: LayoutDirection,
): Shape {
    fun corner(end: Dp) = 24.dp + (end - 24.dp) * progress
    val ltr = layoutDirection == LayoutDirection.Ltr
    return UnevenRoundedRectangle(
        topStart = corner(if (ltr) corners.topLeft else corners.topRight),
        topEnd = corner(if (ltr) corners.topRight else corners.topLeft),
        bottomEnd = corner(if (ltr) corners.bottomRight else corners.bottomLeft),
        bottomStart = corner(if (ltr) corners.bottomLeft else corners.bottomRight),
    )
}

// HWUI's native Outline bypasses Compose Canvas and its accelerated corner clipping.
internal actual val usePlayerCanvasClip: Boolean = Build.VERSION.SDK_INT >= 35

@OptIn(androidx.compose.animation.core.ExperimentalDeferredTransitionApi::class)
@Composable
actual fun musicSharedArtwork(key: String?): Modifier {
    if (key == null) return Modifier
    val shared = LocalMusicSharedScope.current ?: return Modifier
    val animated = LocalMusicAnimatedScope.current ?: return Modifier
    val config = remember {
        object : SharedTransitionScope.SharedContentConfig {
            override val permitTransformDuringDeferredTransition = true
        }
    }
    return with(shared) {
        Modifier.sharedElement(
            rememberSharedContentState(key, config),
            animated,
            boundsTransform = AlbumBoundsTransform,
            clipInOverlayDuringTransition = MusicArtworkOverlayClip,
            zIndexInOverlay = 2f,
        )
    }
}
