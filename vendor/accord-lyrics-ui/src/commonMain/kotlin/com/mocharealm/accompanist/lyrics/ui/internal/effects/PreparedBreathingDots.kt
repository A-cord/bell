package com.mocharealm.accompanist.lyrics.ui.internal.effects

import com.mocharealm.accompanist.lyrics.ui.composable.lyrics.KaraokeBreathingDotsDefaults
import kotlin.math.PI
import kotlin.math.cos

/** Static phase boundaries ported from feature-text-engine renderer/draw.rs. */
internal class PreparedBreathingDots(
    startMs: Int,
    endMs: Int,
    defaults: KaraokeBreathingDotsDefaults,
) {
    val number = defaults.number.coerceIn(1, 8)
    val duration = (endMs.toLong() - startMs).coerceAtLeast(1).toFloat()
    private val start = startMs
    private val valid = endMs > startMs
    private val enter = defaults.enterDurationMs.coerceAtLeast(1).toFloat()
    private val dip = defaults.preExitDipAndRiseDuration.coerceAtLeast(1).toFloat()
    private val still = defaults.preExitStillDuration.coerceAtLeast(0).toFloat()
    private val exit = defaults.exitDurationMs.coerceAtLeast(1).toFloat()
    private val factor = (duration / (enter + dip + still + exit)).coerceAtMost(1f)
    val enterEnd = enter * factor
    val exitStart = duration - exit * factor
    val stillStart = exitStart - still * factor
    val dipStart = stillStart - dip * factor
    private val breathingDuration = (dipStart - enterEnd).coerceAtLeast(0f)
    private val hasBreathing = breathingDuration > 16f
    // Keep a stable cadence regardless of the duration of the current interlude. Ease the
    // final partial cycle back to full size before the pre-exit dip so that the phase boundary
    // stays continuous without stretching or compressing every breath to fit the pause.
    private val breathingPeriodMs = 2600f
    private val breathingSettleDuration = minOf(400f, breathingDuration * 0.35f)
    private val breathingSettleStart = dipStart - breathingSettleDuration
    private val dotSpan = (exitStart - enterEnd).coerceAtLeast(1f) / number

    fun elapsed(timeMs: Int) = (timeMs.toLong() - start).toFloat()

    fun scale(time: Float): Float =
        when {
            !valid -> 0f
            time < enterEnd -> if (hasBreathing) 0.8f else 1f
            hasBreathing && time < breathingSettleStart -> pulseScale(time)
            hasBreathing && time < dipStart -> {
                val pulse = pulseScale(time)
                val settle =
                    smooth(
                        (time - breathingSettleStart) /
                            breathingSettleDuration.coerceAtLeast(0.000001f)
                    )
                lerp(pulse, 1f, settle)
            }
            time < dipStart -> 1f
            time < stillStart ->
                0.8f +
                    0.2f *
                        cos(
                            ((time - dipStart) / (stillStart - dipStart).coerceAtLeast(0.000001f))
                                .coerceIn(0f, 1f) * 2f * PI.toFloat()
                        )
            time < exitStart -> 1f
            else -> 1f
        }

    fun alpha(time: Float): Float =
        when {
            !valid -> 0f
            time < enterEnd -> smooth(time / enterEnd)
            time < exitStart -> 1f
            else -> smooth((duration - time) / (duration - exitStart).coerceAtLeast(0.000001f))
        }

    fun dotAlpha(index: Int, time: Float) =
        0.2f + 0.8f * ((time - enterEnd - dotSpan * index) / dotSpan).coerceIn(0f, 1f)

    /**
     * Drive the measured interlude row with the exact easing and duration used by the
     * lyrics auto-scroll. The row opens over the same 650 ms motion as the list follows
     * into the pause, then closes over the final 650 ms as auto-follow hands off to the
     * next lyric. No independent spring is allowed to compete with the scroll animation.
     */
    fun visibility(time: Float): Float =
        if (!valid || time < 0f || time >= duration) 0f
        else minOf(
            lyricsAutoScrollProgress(time),
            lyricsAutoScrollProgress(duration - time),
        )

    private fun pulseScale(time: Float): Float =
        0.9f - 0.1f * cos((time - enterEnd) / breathingPeriodMs * 2f * PI.toFloat())

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction.coerceIn(0f, 1f)

    private fun smooth(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
