package com.mocharealm.accompanist.lyrics.ui.internal.effects

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import kotlin.math.exp
import kotlin.math.sqrt

// Shared timing/easing for the lyrics auto-follow motion and interlude row reflow.
internal const val LYRICS_AUTO_SCROLL_DURATION_MS = 650

internal fun lyricsAutoScrollProgress(elapsedMs: Float): Float =
    FastOutSlowInEasing.transform(
        (elapsedMs / LYRICS_AUTO_SCROLL_DURATION_MS.toFloat()).coerceIn(0f, 1f)
    )

// Shared physical parameters for the bg:/backing-vocal reveal.
internal const val LYRICS_REVEAL_SPRING_STIFFNESS = 180f
internal val LyricsRevealSpring =
    spring<Float>(
        dampingRatio = 1f,
        stiffness = LYRICS_REVEAL_SPRING_STIFFNESS,
        visibilityThreshold = 0.001f,
    )

/** Critically damped unit-step response matching [LyricsRevealSpring] (mass = 1). */
internal fun lyricsRevealSpringProgress(elapsedMs: Float): Float {
    if (elapsedMs <= 0f) return 0f
    val omega = sqrt(LYRICS_REVEAL_SPRING_STIFFNESS)
    val normalizedTime = elapsedMs / 1000f
    val remaining = (1f + omega * normalizedTime) * exp(-omega * normalizedTime)
    return (1f - remaining).coerceIn(0f, 1f)
}

internal fun revealScale(progress: Float) = 0.8f + 0.2f * progress.coerceIn(0f, 1f)

internal fun revealAlpha(progress: Float) = (progress / 0.65f).coerceIn(0f, 1f)

internal fun revealBlurIndex(progress: Float) = ((1f - progress.coerceIn(0f, 1f)) * 64f).toInt()

