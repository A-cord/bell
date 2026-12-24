// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player.composables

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
    finished: (Float) -> Unit,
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
