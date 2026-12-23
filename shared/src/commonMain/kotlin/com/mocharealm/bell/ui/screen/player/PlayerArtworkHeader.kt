// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player

import com.mocharealm.bell.ui.screen.player.composables.LocalMixVisual
import com.mocharealm.bell.ui.screen.player.composables.MixIncomingCover
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.ui.composables.ListeningAvatar
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicMenu
import com.mocharealm.bell.ui.composables.MusicMenuAction
import com.mocharealm.bell.ui.composables.MusicMenuStyle
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.screen.player.composables.MusicPlayerMetadata
import com.mocharealm.bell.ui.screen.player.composables.PlayerRoundIcon
import com.mocharealm.bell.ui.screen.player.composables.QueueCurrentHeaderKey
import com.mocharealm.bell.ui.screen.player.composables.queueHistoryHeaderOffset
import com.mocharealm.bell.ui.utils.musicBackground

@Composable
internal fun PlayerArtworkHeader(
    state: PlayerState,
    item: Item,
    viewModel: PlayerViewModel,
    panel: PlayerPanel,
    tabletLandscape: Boolean,
    queueList: LazyListState,
    coverTop: Dp,
    lyricsBottom: Dp,
    coverX: Dp,
    coverSide: Dp,
    pausedCoverScale: Float,
    compact: Float,
    artworkBreathingEnabled: Boolean,
    artworkBreathingAmount: Float,
    titleX: Dp,
    titleY: Dp,
    metadataHeight: Dp,
    width: Dp,
    leftPaneWidth: Dp,
    chromeAlpha: () -> Float,
    dragModifier: Modifier,
    favoriteSongsText: String,
    menu: List<MusicMenuAction>,
    artistMenu: (Item, () -> Unit) -> List<MusicMenuAction>,
    dismiss: () -> Unit,
    selectPanel: (PlayerPanel) -> Unit,
    revealControls: () -> Unit,
) {
    val breathing =
        rememberInfiniteTransition(label = "artwork breathing")
            .animateFloat(
                initialValue = 1f,
                targetValue = 1f + .04f * artworkBreathingAmount.coerceIn(0f, 1f),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 4_200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "artwork breathing scale",
            ).value
    val breathingScale =
        if (artworkBreathingEnabled && !state.audio.paused) breathing else 1f
    val followsQueueScroll = panel == PlayerPanel.Queue && !tabletLandscape
    Box(
        Modifier.fillMaxSize().drawWithContent {
            if (followsQueueScroll)
                clipRect(
                    top =
                        (coverTop +
                                with(density) {
                                    (queueHistoryHeaderOffset(
                                            queueList,
                                            state.history.size,
                                            40.dp.toPx(),
                                        ) + 40.dp.toPx())
                                        .toDp()
                                })
                            .toPx(),
                    bottom = lyricsBottom.toPx(),
                ) {
                    this@drawWithContent.drawContent()
                }
            else drawContent()
        }
    ) {
        val scrollOffset =
            if (followsQueueScroll) Modifier.offset {
                val layout = queueList.layoutInfo
                val header = layout.visibleItemsInfo.firstOrNull { it.key == QueueCurrentHeaderKey }
                val y = header?.offset ?: if (layout.totalItemsCount == 0) 0 else -10_000
                IntOffset(0, y)
            } else Modifier
        Box(Modifier.fillMaxSize().then(scrollOffset)) {
            val coverModifier =
                Modifier.offset(x = coverX, y = coverTop)
                    .size(coverSide)
                    .graphicsLayer {
                        val scale = (1f - (1f - pausedCoverScale) * (1f - compact)) * breathingScale
                        scaleX = scale
                        scaleY = scale
                    }
            val mix = LocalMixVisual.current
            MusicArtwork(
                state.artwork,
                mix?.outgoing ?: item,
                coverModifier
                    .then(
                        if (panel == PlayerPanel.Cover) dragModifier
                        else Modifier.clickable { selectPanel(PlayerPanel.Cover) }
                    ),
                viewModel::loadArtwork,
                9.dp,
                sharedKey = "playing:${item.id}",
                shadowElevation = 24.dp * (1f - compact),
            )
            if (mix != null) MixIncomingCover(state, mix, viewModel, coverModifier)
            Row(
                Modifier.offset(
                        x = titleX,
                        y = titleY - (metadataHeight - 52.dp) / 2 + 2.dp * compact,
                    )
                    .width(if (tabletLandscape) leftPaneWidth - 64.dp else width - titleX - 32.dp)
                    .height(metadataHeight)
                    .graphicsLayer {
                        alpha = chromeAlpha()
                        outsets = LayerOutsets(8.dp, 4.dp, 8.dp, 4.dp)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    state.listening.entries
                        .getOrNull(state.queueIndex)
                        ?.takeIf { state.listening.active && it.userName != null }
                        ?.let { entry ->
                            Row(
                                Modifier.clip(CircleShape)
                                    .musicBackground(Color.White.copy(alpha = .12f))
                                    .padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ListeningAvatar(
                                    entry.userName,
                                    viewModel.listeningAvatar(entry.userId),
                                    16.dp,
                                )
                                Spacer(Modifier.width(5.dp))
                                MusicText(
                                    entry.userName.orEmpty(),
                                    11,
                                    Color.White,
                                    modifier = Modifier.padding(end = 5.dp),
                                )
                            }
                        }
                    androidx.compose.animation.Crossfade(
                        item, animationSpec = androidx.compose.animation.core.tween(240), label = "Metadata"
                    ) { track ->
                        MusicPlayerMetadata(
                            track.name,
                            track.artist,
                            Modifier.fillMaxWidth(),
                            artistMenu(track, dismiss),
                            expanded = 1f - compact,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                PlayerRoundIcon(
                    if (item.userData.favorite) "star.fill" else "star",
                    favoriteSongsText,
                    {
                        viewModel.favorite(item)
                        revealControls()
                    },
                    active = item.userData.favorite,
                )
                Spacer(Modifier.width(16.dp - 8.dp * compact))
                MusicMenu(menu, Modifier.size(32.dp), MusicMenuStyle.Player)
            }
        }
    }
}
