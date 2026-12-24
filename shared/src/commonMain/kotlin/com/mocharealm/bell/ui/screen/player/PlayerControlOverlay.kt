// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.ui.composables.IconTouch
import com.mocharealm.bell.ui.composables.MusicIcon
import com.mocharealm.bell.ui.screen.player.composables.MusicPlayerTimeline
import com.mocharealm.bell.ui.screen.player.composables.MusicProgress
import com.mocharealm.bell.ui.screen.player.composables.PlayerBottomIcon
import com.mocharealm.bell.ui.utils.musicPlus

@Composable
internal fun PlayerControlOverlay(
    panel: PlayerPanel,
    tabletLandscape: Boolean,
    hidden: Float,
    chromeAlpha: () -> Float,
    width: Dp,
    height: Dp,
    bottomInset: Dp,
    timelineTop: Dp,
    transportTop: Dp,
    controlX: Dp,
    controlWidth: Dp,
    position: IntState,
    duration: Long,
    buffering: Boolean,
    paused: Boolean,
    seek: Float?,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit,
    seekEnabled: Boolean,
    remoteStatus: String?,
    singing: Boolean,
    mixing: Boolean,
    trackKey: Long?,
    volume: Float?,
    onVolumeChange: (Float) -> Unit,
    dragModifier: Modifier,
    textPreviousTrack: String,
    textPlay: String,
    textPause: String,
    textNextTrack: String,
    textVolume: String,
    textLyrics: String,
    textPlaybackQueue: String,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onRevealControls: () -> Unit,
    onSelectPanel: (PlayerPanel) -> Unit,
    outputMenu: @Composable (Modifier, Boolean) -> Unit,
) {
    if (hidden < .999f)
        Box(
            Modifier.offset(
                    x = controlX,
                    y =
                        timelineTop +
                            if (panel == PlayerPanel.Queue) 0.dp
                            else (height - timelineTop + 24.dp) * hidden,
                )
                .width(controlWidth)
                .height(height - timelineTop)
                .then(dragModifier)
                .musicPlus { (1f - hidden) * chromeAlpha() }
        ) {
            MusicPlayerTimeline(
                position,
                duration,
                buffering,
                seek,
                onSeekChange,
                onSeekFinished,
                seekEnabled,
                remoteStatus,
                singing,
                mixing,
                trackKey,
            )
            Row(
                Modifier.offset(y = transportTop - timelineTop)
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 42.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconTouch(
                    "backward",
                    textPreviousTrack,
                    onPrevious,
                    Color.White,
                    40.dp,
                    64.dp,
                )
                IconTouch(
                    if (paused) "play" else "pause",
                    if (paused) textPlay else textPause,
                    onToggle,
                    Color.White,
                    48.dp,
                    72.dp,
                )
                IconTouch(
                    "forward",
                    textNextTrack,
                    onNext,
                    Color.White,
                    40.dp,
                    64.dp,
                )
            }
            if (volume != null)
                Row(
                    Modifier.offset(y = height * .855f - timelineTop)
                        .fillMaxWidth()
                        .height(24.dp)
                        .padding(horizontal = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MusicIcon("speaker", Color.White.copy(alpha = .45f), 14.dp)
                    MusicProgress(
                        volume,
                        onVolumeChange,
                        { onRevealControls() },
                        Modifier.weight(1f),
                        color = Color.White.copy(alpha = .6f),
                        label = textVolume,
                        animateValueChanges = true,
                    )
                    MusicIcon("volume", Color.White.copy(alpha = .45f), 20.dp)
                }
            if (!tabletLandscape)
                Row(
                    Modifier.offset(y = height * .9f - timelineTop)
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 60.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerBottomIcon(
                        if (panel == PlayerPanel.Lyrics) "lyrics.fill" else "lyrics",
                        textLyrics,
                        panel == PlayerPanel.Lyrics,
                    ) {
                        onSelectPanel(PlayerPanel.Lyrics)
                    }
                    outputMenu(Modifier.size(40.dp), true)
                    PlayerBottomIcon(
                        "queue",
                        textPlaybackQueue,
                        panel == PlayerPanel.Queue,
                    ) {
                        onSelectPanel(PlayerPanel.Queue)
                    }
                }
        }
    if (tabletLandscape && hidden < .999f) {
        val rightActionsWidth = 40.dp * 2 + 12.dp
        Box(
            Modifier.offset(x = 32.dp, y = height - bottomInset - 56.dp).size(40.dp).musicPlus {
                (1f - hidden) * chromeAlpha()
            }
        ) {
            outputMenu(Modifier.size(40.dp), false)
        }
        Row(
            Modifier.offset(x = width - 32.dp - rightActionsWidth, y = height - bottomInset - 56.dp)
                .width(rightActionsWidth)
                .height(44.dp)
                .musicPlus { (1f - hidden) * chromeAlpha() },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerBottomIcon(
                if (panel == PlayerPanel.Lyrics) "lyrics.fill" else "lyrics",
                textLyrics,
                panel == PlayerPanel.Lyrics,
            ) {
                onSelectPanel(PlayerPanel.Lyrics)
            }
            PlayerBottomIcon("queue", textPlaybackQueue, panel == PlayerPanel.Queue) {
                onSelectPanel(PlayerPanel.Queue)
            }
        }
    }
}
