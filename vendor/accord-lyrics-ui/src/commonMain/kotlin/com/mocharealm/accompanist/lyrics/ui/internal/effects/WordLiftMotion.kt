package com.mocharealm.accompanist.lyrics.ui.internal.effects

/** A slower, restrained lift keeps the lyric motion soft and readable. */
internal const val WORD_LIFT_DURATION_MS: Int = 920
internal const val WORD_LIFT_DISTANCE_DP: Float = 1.7f

/** Smoothstep gives the lift a gentle start and a quiet settle instead of a sharp linear snap. */
internal fun smoothWordLiftProgress(value: Float): Float {
    val p = value.coerceIn(0f, 1f)
    return p * p * (3f - 2f * p)
}

/**
 * A small amount of the preceding glyph's progress is carried into the next glyph.
 * This makes adjacent Latin glyphs feel connected, like a soft elastic/slime follow-through,
 * without changing their source timestamps or the left-to-right reveal order.
 */
internal fun coupledWordLiftProgress(current: Float, previous: Float): Float {
    val own = current.coerceIn(0f, 1f)
    val trail = previous.coerceIn(0f, 1f)
    return (own * 0.82f + trail * 0.18f).coerceIn(0f, 1f)
}
