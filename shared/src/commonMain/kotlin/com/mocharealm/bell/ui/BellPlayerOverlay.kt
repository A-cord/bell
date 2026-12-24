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
import androidx.compose.ui.layout.onGloballyPositioned
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.ui.composables.AmbientArtwork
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
import com.mocharealm.bell.ui.screen.player.PlayerScreen
import com.mocharealm.bell.ui.screen.player.PlayerScreenActions
import com.mocharealm.bell.ui.screen.player.PlayerViewModel
import com.mocharealm.bell.ui.screen.player.collectAsStateWhile
import com.mocharealm.bell.ui.screen.player.composables.MusicPlayerSurface
import com.mocharealm.bell.ui.screen.player.composables.MusicPlayingArtworkOverlay
import com.mocharealm.bell.ui.screen.player.composables.recordPlayerSurface
import com.mocharealm.bell.ui.utils.BellStrings

internal data class BellPlayerOverlayState(
    val session: Session?,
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
    var playerPremeasured by remember(motion) { mutableStateOf(false) }
    LaunchedEffect(motion) {
        withFrameNanos { }
        withFrameNanos { }
        prepared = true
    }
    if (!prepared && !motion.visible) return

    // Do not let engine status/queue emissions recompose and remeasure the hidden full player.
    // The active-keyed snapshot is refreshed synchronously from StateFlow.value on opening.
    // Snapshot the newest player state as soon as the sheet begins opening, but do not subscribe
    // to high-frequency engine reports until the spring settles at full expansion. During drag
    // and transition the motion layer owns every frame; player metadata does not need to recompose
    // that layer concurrently.
    val livePlayerState by
        viewModel.state.collectAsStateWhile(
            active = motion.fullyExpanded,
            snapshotKey = motion.visible,
        )
    val livePresentation by viewModel.presentation.collectAsStateWhile(motion.visible)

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
            ambientArtwork = { item, dynamicBackground, audioReactive, showLyrics, modifier ->
                AmbientArtwork(
                    artworkState = livePlayerState.artwork,
                    item = item,
                    offline = state.offlineOnly,
                    loadArtwork = viewModel::loadArtwork,
                    loadArtworkPixels = viewModel::loadArtworkPixels,
                    player = dynamicBackground,
                    audio = livePlayerState.audio,
                    audioReactive = audioReactive,
                    showLyrics = showLyrics,
                    readVisualSpectrum = viewModel::readVisualSpectrum,
                    modifier = modifier,
                )
            },
            outputMenu = { modifier, center ->
                MusicOutputMenu(
                    livePlayerState.current,
                    livePlayerState.artwork,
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
            modifier =
                Modifier.fillMaxSize().onGloballyPositioned {
                    // Prime BoxWithConstraints/subcomposition once before the first open. After
                    // this initial offscreen measure, hidden player layout is skipped entirely.
                    if (!playerPremeasured) playerPremeasured = true
                },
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
                        playerState = livePlayerState,
                        presentation = livePresentation,
                        actions = screenActions,
                        listeningSheetVisible = listeningSheetVisible,
                        dragModifier = Modifier.playerDrag(motion, heightPx, velocityThreshold),
                    )
                }
            },
        ) { measurables, constraints ->
            if (!motion.visible && playerPremeasured) {
                // Keep the subtree composed for a low-latency opening, but avoid measuring the
                // complete player hierarchy during ordinary library/search scrolling.
                layout(constraints.maxWidth, constraints.maxHeight) {}
            } else {
                val player = measurables.single().measure(constraints)
                layout(constraints.maxWidth, constraints.maxHeight) {
                    if (motion.visible) player.place(0, 0)
                }
            }
        }
    }
    MusicPlayerSurface(motion, miniContentLayer, playerLayer, windowCorners)
    MusicPlayingArtworkOverlay(
        state.session,
        livePlayerState.current?.id,
        livePlayerState.artwork.sessionRevision,
        state.offlineOnly,
        motion,
    )
}
