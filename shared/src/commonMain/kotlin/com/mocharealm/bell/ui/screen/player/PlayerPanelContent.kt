// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.ui.screen.player.composables.LyricsExcerpt
import com.mocharealm.bell.ui.screen.player.composables.MusicLyricsTypography
import com.mocharealm.bell.ui.screen.player.composables.MusicPlayerQueue

@Composable
internal fun PlayerPanelContent(
    panel: PlayerPanel,
    state: PlayerState,
    viewModel: PlayerViewModel,
    presentation: PlayerPresentation,
    width: Dp,
    coverTop: Dp,
    lyricsTop: Dp,
    lyricsX: Dp,
    lyricsWidth: Dp,
    lyricsViewportBottom: Dp,
    lyricsBottom: Dp,
    splitPlayerPanel: Boolean,
    panelPaneStart: Dp,
    panelPaneWidth: Dp,
    collapsedHeight: Dp,
    queueList: androidx.compose.foundation.lazy.LazyListState,
    queueDrag: com.mocharealm.bell.ui.screen.player.composables.QueueDragState,
    chromeAlpha: () -> Float,
    lyric: DisplayLyrics?,
    typography: MusicLyricsTypography,
    useLyricsBlur: Boolean,
    showTranslation: Boolean,
    showPronunciation: Boolean,
    noLyricsText: String,
    tabletLandscape: Boolean,
    pressedOnScreen: Offset?,
    currentPosition: () -> Int,
    onToggleControls: () -> Unit,
    onRevealControls: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenLyricsShare: (LyricsExcerpt, Rect?) -> Unit,
    onAddSongs: () -> Unit,
) {
    Crossfade(
        panel,
        animationSpec = tween(220),
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = chromeAlpha() },
    ) { mode ->
        when (mode) {
            PlayerPanel.Cover -> Unit
            PlayerPanel.Lyrics ->
                PlayerLyricsPanel(
                    modifier =
                        Modifier.offset(x = lyricsX, y = lyricsTop)
                            .width(lyricsWidth)
                            .height((lyricsViewportBottom - lyricsTop).coerceAtLeast(1.dp))
                            .padding(horizontal = 16.dp),
                    lyric = lyric,
                    typography = typography,
                    useLyricsBlur = useLyricsBlur,
                    showTranslation = showTranslation,
                    showPronunciation = showPronunciation,
                    noLyricsText = noLyricsText,
                    tabletLandscape = tabletLandscape,
                    pressedOnScreen = pressedOnScreen,
                    currentPosition = currentPosition,
                    onToggleControls = onToggleControls,
                    onRevealControls = onRevealControls,
                    onSeek = onSeek,
                    onOpenLyricsShare = onOpenLyricsShare,
                )
            PlayerPanel.Queue ->
                MusicPlayerQueue(
                    state,
                    viewModel,
                    presentation,
                    queueList,
                    Modifier.offset(
                            x = if (splitPlayerPanel) panelPaneStart else 0.dp,
                            y = coverTop,
                        )
                        .width(if (splitPlayerPanel) panelPaneWidth else width)
                        .height(
                            ((if (splitPlayerPanel) lyricsViewportBottom else lyricsBottom) -
                                    coverTop)
                                .coerceAtLeast(1.dp)
                        ),
                    collapsedHeight = collapsedHeight,
                    drag = queueDrag,
                    tabletLayout = splitPlayerPanel,
                    onAddSongs = onAddSongs,
                )
        }
    }
}
