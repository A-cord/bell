// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.Layout
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.ui.composables.AmbientArtwork
import com.mocharealm.bell.ui.composables.MusicArtworkState
import com.mocharealm.bell.ui.composables.PlayerVisualSettings
import com.mocharealm.bell.ui.composables.MusicOutputMenu
import com.mocharealm.bell.ui.composables.playerArtistMenu
import com.mocharealm.bell.ui.composables.songMenu
import com.mocharealm.bell.ui.nav.LocalPlayerArtworkRole
import com.mocharealm.bell.ui.nav.PlayerArtworkRole
import com.mocharealm.bell.ui.nav.PlayerMotion
import com.mocharealm.bell.ui.nav.PlayerWindowCorners
import com.mocharealm.bell.ui.nav.bellUiTrace
import com.mocharealm.bell.ui.nav.playerDrag
import com.mocharealm.bell.ui.screen.library.LibraryMenuActions
import com.mocharealm.bell.ui.screen.library.LibraryMenuState
import com.mocharealm.bell.ui.screen.player.PlayerAudioUiState
import com.mocharealm.bell.ui.screen.player.PlayerScreen
import com.mocharealm.bell.ui.screen.player.PlayerScreenActions
import com.mocharealm.bell.ui.screen.player.PlayerViewModel
import com.mocharealm.bell.ui.screen.player.composables.MusicPlayerSurface
import com.mocharealm.bell.ui.screen.player.composables.MusicPlayingArtworkOverlay
import com.mocharealm.bell.ui.screen.player.composables.recordPlayerSurface
import com.mocharealm.bell.ui.utils.BellStrings

internal data class BellPlayerOverlayState(
    val current: Item?,
    val session: Session?,
    val sessionRevision: Long,
    val audio: PlayerAudioUiState,
    val artwork: MusicArtworkState,
    val menu: LibraryMenuState,
    val offlineOnly: Boolean,
)

internal data class BellPlayerOverlayActions(
    val libraryMenu: LibraryMenuActions,
    val share: (String) -> Unit,
    val addSongsToQueue: () -> Unit,
)

@Composable
internal fun BellPlayerOverlay(
    state: BellPlayerOverlayState,
    actions: BellPlayerOverlayActions,
    strings: BellStrings,
    viewModel: PlayerViewModel,
    motion: PlayerMotion,
    heightPx: Float,
    velocityThreshold: Float,
    miniContentLayer: GraphicsLayer,
    playerLayer: GraphicsLayer,
    windowCorners: PlayerWindowCorners,
    listeningSheetVisible: Boolean,
    onShowListeningSheet: () -> Unit,
) {
    var prepared by remember(motion) { mutableStateOf(false) }
    LaunchedEffect(motion) {
        withFrameNanos { }
        withFrameNanos { }
        prepared = true
    }
    if (!prepared && !motion.visible) return

    val screenActions =
        PlayerScreenActions(
            share = actions.share,
            songMenu = { item, shareLyrics, leave ->
                songMenu(
                    strings,
                    state.menu,
                    actions.libraryMenu,
                    item,
                    actions.share,
                    onShareLyrics = shareLyrics,
                    leavePlayer = leave,
                    offlineOnly = state.offlineOnly,
                )
            },
            artistMenu = { item, leave ->
                playerArtistMenu(
                    strings,
                    state.menu,
                    actions.libraryMenu,
                    item,
                    leave,
                    state.offlineOnly,
                )
            },
            addSongsToQueue = actions.addSongsToQueue,
            ambientArtwork = { item, dynamicBackground, audioReactive, showLyrics, visualSettings, modifier ->
                AmbientArtwork(
                    artworkState = state.artwork,
                    item = item,
                    offline = state.offlineOnly,
                    loadArtwork = viewModel::loadArtwork,
                    loadArtworkPixels = viewModel::loadArtworkPixels,
                    player = dynamicBackground,
                    audio = state.audio,
                    audioReactive = audioReactive,
                    showLyrics = showLyrics,
                    readVisualSpectrum = viewModel::readVisualSpectrum,
                    visualSettings = visualSettings,
                    modifier = modifier,
                )
            },
            outputMenu = { modifier, center ->
                MusicOutputMenu(
                    state.current,
                    state.artwork,
                    viewModel::loadArtwork,
                    modifier = modifier,
                    centerHorizontally = center,
                    onGroups = onShowListeningSheet,
                    remotePlayback = viewModel.remotePlayback,
                )
            },
        )

    CompositionLocalProvider(LocalPlayerArtworkRole provides PlayerArtworkRole.Expanded) {
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                Box(
                    Modifier.fillMaxSize()
                        .bellUiTrace("Player.Content")
                        .recordPlayerSurface(
                            playerLayer,
                            recordWhenHidden = { motion.inProgress },
                            drawOriginal = { motion.fullyExpanded },
                        )
                        .graphicsLayer()
                ) {
                    PlayerScreen(
                        dismiss = { motion.settle(false) },
                        viewModel = viewModel,
                        actions = screenActions,
                        listeningSheetVisible = listeningSheetVisible,
                        dragModifier = Modifier.playerDrag(motion, heightPx, velocityThreshold),
                    )
                }
            },
        ) { measurables, constraints ->
            val player = measurables.single().measure(constraints)
            // Unplaced content keeps its measurement but cannot draw or receive input.
            layout(player.width, player.height) { if (motion.visible) player.place(0, 0) }
        }
    }
    MusicPlayerSurface(motion, miniContentLayer, playerLayer, windowCorners)
    MusicPlayingArtworkOverlay(
        state.session,
        state.current?.id,
        state.sessionRevision,
        state.offlineOnly,
        motion,
    )
}
