// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player

import com.mocharealm.bell.ui.screen.player.composables.LocalMixVisual
import com.mocharealm.bell.ui.screen.player.composables.rememberMixVisual
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.copy
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.visible
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.LyricDocument
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.audio_output
import com.mocharealm.bell.resources.collapse_player
import com.mocharealm.bell.resources.favorite_songs
import com.mocharealm.bell.resources.hide_pronunciation
import com.mocharealm.bell.resources.hide_translation
import com.mocharealm.bell.resources.lyrics
import com.mocharealm.bell.resources.next_track
import com.mocharealm.bell.resources.no_lyrics
import com.mocharealm.bell.resources.nothing_playing
import com.mocharealm.bell.resources.pause
import com.mocharealm.bell.resources.play
import com.mocharealm.bell.resources.playback_queue
import com.mocharealm.bell.resources.playing_on_device
import com.mocharealm.bell.resources.previous_track
import com.mocharealm.bell.resources.show_pronunciation
import com.mocharealm.bell.resources.show_translation
import com.mocharealm.bell.resources.translation_and_pronunciation
import com.mocharealm.bell.resources.volume
import com.mocharealm.bell.ui.composables.DefaultMusicArtworkColor
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.LyricsControlSize
import com.mocharealm.bell.ui.composables.MusicMenu
import com.mocharealm.bell.ui.composables.MusicMenuAction
import com.mocharealm.bell.ui.composables.MusicMenuSource
import com.mocharealm.bell.ui.composables.MusicMenuStyle
import com.mocharealm.bell.ui.composables.PlayerVisualSettings
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.rememberDeviceVolume
import com.mocharealm.bell.ui.nav.LocalPlayerMotion
import com.mocharealm.bell.ui.screen.player.composables.LyricsExcerpt
import com.mocharealm.bell.ui.screen.player.composables.LyricsShareSheet
import com.mocharealm.bell.ui.screen.player.composables.QueueDragOverlay
import com.mocharealm.bell.ui.screen.player.composables.QueueDragState
import com.mocharealm.bell.ui.screen.player.composables.QueueGlassHost
import com.mocharealm.bell.ui.screen.player.composables.shareExcerpt
import com.mocharealm.bell.ui.screen.player.composables.queueCurrentIndex
import com.mocharealm.bell.ui.screen.player.composables.rememberMusicLyricsTypography
import com.mocharealm.bell.ui.utils.LocalMusicPlayerPlus
import com.mocharealm.bell.ui.utils.musicPlus
import com.mocharealm.bell.ui.utils.rememberPlaybackPosition
import com.mocharealm.bell.ui.utils.rememberRemotePlaybackPosition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

internal data class PlayerScreenActions(
    val share: (String) -> Unit,
    val songMenu: (Item, (() -> Unit)?, () -> Unit) -> List<MusicMenuAction>,
    val artistMenu: (Item, () -> Unit) -> List<MusicMenuAction>,
    val addSongsToQueue: () -> Unit,
    val ambientArtwork: @Composable (Item, Boolean, Boolean, Boolean, PlayerVisualSettings, Modifier) -> Unit,
    val outputMenu: @Composable (Modifier, Boolean) -> Unit,
)

@Composable
internal fun PlayerScreen(
    dismiss: () -> Unit,
    viewModel: PlayerViewModel,
    actions: PlayerScreenActions,
    listeningSheetVisible: Boolean,
    dragModifier: Modifier = Modifier,
) {
    val playerState by viewModel.state.collectAsState()
    val motion = LocalPlayerMotion.current
    val active = motion?.visible != false
    val item = playerState.current
    if (item == null) {
        val collapseLabel = stringResource(Res.string.collapse_player)
        CompositionLocalProvider(LocalMusicDark provides true) {
            MusicMenuSource {
                Box(
                    Modifier.fillMaxSize()
                        .background(DefaultMusicArtworkColor)
                        .safeDrawingPadding()
                        .then(dragModifier)
                ) {
                    Box(
                        Modifier.align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(60.dp)
                            .semantics { contentDescription = collapseLabel }
                            .clickable(onClick = dismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(60.dp, 5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = .4f))
                        )
                    }
                    MusicText(
                        stringResource(Res.string.nothing_playing),
                        17,
                        Color.White.copy(alpha = .65f),
                        modifier = Modifier.align(Alignment.Center),
                    )
                    actions.outputMenu(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp).size(40.dp),
                        true,
                    )
                }
            }
        }
        return
    }
    val remote = playerState.remote
    val singing = viewModel.singing?.takeIf { remote == null }
    val singState = singing?.state?.collectAsState()
    val singingEnabled by remember(singState) { derivedStateOf { singState?.value?.enabled == true } }
    val presentation by viewModel.presentation.collectAsState()
    val panel = presentation.panel
    val remoteLyrics by
        produceState(
            LyricDocument(),
            remote?.id,
            remote?.showSourceTrack,
            item.id,
            playerState.artwork.sessionRevision,
            panel == PlayerPanel.Lyrics,
            active,
        ) {
            value = LyricDocument()
            if (active && remote != null && !remote.showSourceTrack && panel == PlayerPanel.Lyrics) {
                try {
                    value = viewModel.loadRemoteLyrics(item)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // Lyrics are optional for remote playback.
                }
            }
        }
    val screenState =
        if (remote == null || remote.showSourceTrack) playerState
        else playerState.copy(lyrics = remoteLyrics)
    val clientPreferences = screenState.clientPreferences
    val plusEffectEnabled = true
    val showTranslation = clientPreferences["lyrics.showTranslation"] != "false"
    val showPronunciationPreference = clientPreferences["lyrics.showPronunciation"] != "false"
    val dynamicBackgroundEnabled = clientPreferences["player.dynamicBackground"] != "false"
    val audioReactiveBackground =
        remote == null && clientPreferences["player.audioReactiveBackground"] != "false"
    val playerVisualSettings = PlayerVisualSettings(
        musicReaction = clientPreferences["player.musicReaction"] != "false",
        particles = clientPreferences["player.particles"] != "false",
        backgroundIntensity =
            (clientPreferences["player.backgroundIntensity"]?.toFloatOrNull() ?: 100f)
                .coerceIn(0f, 200f) / 100f,
        reactionSensitivity =
            (clientPreferences["player.reactionSensitivity"]?.toFloatOrNull() ?: 100f)
                .coerceIn(0f, 200f) / 100f,
        particleSpeed =
            (clientPreferences["player.particleSpeed"]?.toFloatOrNull() ?: 100f)
                .coerceIn(0f, 300f) / 100f,
    )

    val text_favorite_songs = stringResource(Res.string.favorite_songs)
    val text_lyrics = stringResource(Res.string.lyrics)
    val text_volume = stringResource(Res.string.volume)
    val text_show_translation = stringResource(Res.string.show_translation)
    val text_hide_pronunciation = stringResource(Res.string.hide_pronunciation)
    val text_translation_and_pronunciation =
        stringResource(Res.string.translation_and_pronunciation)
    val text_audio_output = stringResource(Res.string.audio_output)
    val text_hide_translation = stringResource(Res.string.hide_translation)
    val text_no_lyrics = stringResource(Res.string.no_lyrics)
    val text_collapse_player = stringResource(Res.string.collapse_player)
    val text_show_pronunciation = stringResource(Res.string.show_pronunciation)
    val text_playback_queue = stringResource(Res.string.playback_queue)
    val text_next_track = stringResource(Res.string.next_track)
    val text_pause = stringResource(Res.string.pause)
    val text_play = stringResource(Res.string.play)
    val text_previous_track = stringResource(Res.string.previous_track)

    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val windowWidth = with(density) { windowInfo.containerSize.width.toDp() }
    val windowHeight = with(density) { windowInfo.containerSize.height.toDp() }
    val tabletLandscape = windowWidth >= 600.dp && windowWidth > windowHeight
    val controlsVisible = presentation.controlsVisible
    var interaction by remember { mutableIntStateOf(0) }
    var touching by remember { mutableStateOf(false) }
    val chromeAlpha = { (((motion?.progress ?: 1f) - .18f) / .32f).coerceIn(0f, 1f) }
    val queueList =
        rememberLazyListState(
            initialFirstVisibleItemIndex =
                queueCurrentIndex(screenState.history.size) + if (tabletLandscape) 1 else 0
        )
    val queueScope = rememberCoroutineScope()
    val queueDrag = remember(queueList, queueScope) { QueueDragState(queueList, queueScope) }
    val latestPanel by rememberUpdatedState(panel)
    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    fun revealControls() {
        viewModel.accept(PlayerIntent.RevealControls)
        interaction++
    }
    fun selectPanel(next: PlayerPanel) {
        viewModel.accept(PlayerIntent.SelectPanel(next))
        revealControls()
    }
    LaunchedEffect(active, panel, item.id) {
        if (!active) return@LaunchedEffect
        revealControls()
        if (panel == PlayerPanel.Queue) {
            queueList.scrollToItem(
                queueCurrentIndex(screenState.history.size) + if (tabletLandscape) 1 else 0
            )
        }
    }
    LaunchedEffect(
        panel,
        interaction,
        touching,
        screenState.audio.paused,
        motion?.dragging,
        motion?.expanded,
        screenState.lyrics,
    ) {
        if (
            !tabletLandscape &&
                panel == PlayerPanel.Lyrics &&
                !touching &&
                !screenState.audio.paused &&
                motion?.dragging != true &&
                motion?.expanded != false &&
                screenState.lyrics.tracks.isNotEmpty()
        ) {
            delay(3500)
            viewModel.accept(PlayerIntent.HideControls)
        }
    }
    val hidden by
        animateFloatAsState(
            if (
                !tabletLandscape &&
                    ((panel == PlayerPanel.Lyrics && !controlsVisible) ||
                        (panel == PlayerPanel.Queue && presentation.queueDragging))
            )
                1f
            else 0f,
            tween(300, easing = FastOutSlowInEasing),
            label = "lyrics controls",
        )
    val lyricPresentation =
        rememberPlayerLyricsPresentation(
            screenState,
            item,
            viewModel,
            showTranslation,
            showPronunciationPreference,
        )
    val lyric = lyricPresentation.lyric
    val lyricsTypography = rememberMusicLyricsTypography(clientPreferences)
    val remoteState = viewModel.remotePlayback?.state
    val position =
        when {
            remote?.awaitingTrack == true -> remember { mutableIntStateOf(0) }
            remote != null && !remote.showSourceTrack && remoteState != null ->
                key(remote.playingEntryId) {
                    rememberRemotePlaybackPosition(
                        remoteState, remote.id, item.id, item.durationMs, active,
                    )
                }
            else -> rememberPlaybackPosition(viewModel.playback, active)
        }
    val seekEnabled = remote == null || remote.canSeek && item.durationMs > 0
    val remoteStatus = remote?.let { stringResource(Res.string.playing_on_device, it.label) }
    var seek by remember(item.id, remote?.id, seekEnabled) { mutableStateOf<Float?>(null) }
    val duration =
        (screenState.audio.durationMs.takeIf { it > 0 } ?: item.durationMs).coerceAtLeast(1)
    val mix = rememberMixVisual(screenState, item, position)
    val lyricsMesh = rememberGraphicsLayer()
    var pressedOnScreen by remember { mutableStateOf<Offset?>(null) }
    var playerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var lyricsShareSource by remember(item.id) { mutableStateOf<Rect?>(null) }
    var lyricsExcerpt by remember(item.id) { mutableStateOf<LyricsExcerpt?>(null) }
    var lyricsShareVisible by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (!active) {
            lyricsShareVisible = false
            lyricsExcerpt = null
            lyricsShareSource = null
        }
    }
    val chromeVisible by
        remember(motion) {
            derivedStateOf { (motion?.progress ?: 1f) > .18f }
        }
    val deviceVolume =
        if (remote != null) null
        else
            rememberDeviceVolume(
                interceptVolumeKeys =
                    active &&
                        chromeVisible &&
                        hidden < .999f &&
                        !lyricsShareVisible &&
                        !listeningSheetVisible,
                onVolumeKey = ::revealControls,
                observe = active,
            )
    fun openLyricsShare(excerpt: LyricsExcerpt, source: Rect?) {
        lyricsShareSource = source
        lyricsExcerpt = excerpt
        lyricsShareVisible = true
    }
    val menu =
        actions.songMenu(
            item,
            lyric
                ?.takeIf { it.lines.any { row -> row.first.isNotBlank() } }
                ?.let { display ->
                    {
                        display.shareExcerpt(position.intValue)?.let { openLyricsShare(it, null) }
                    }
                },
            dismiss,
        )
    val hasPronunciation = lyricPresentation.hasPronunciation
    val showPronunciation = lyricPresentation.showPronunciation
    val languageMenu = lyricPresentation.languageMenu
    CompositionLocalProvider(
        LocalMixVisual provides mix,
        LocalMusicDark provides true,
        LocalMusicPlayerPlus provides plusEffectEnabled,
    ) {
        MusicMenuSource {
            lyricsExcerpt?.let { excerpt ->
                key(excerpt) {
                    LyricsShareSheet(
                        screenState.artwork,
                        viewModel::loadArtwork,
                        item,
                        excerpt,
                        visible = lyricsShareVisible,
                        source = lyricsShareSource,
                        sourceFontSize = lyricsTypography.normal.fontSize,
                        mesh = lyricsMesh,
                        dismiss = { lyricsShareVisible = false },
                        share = actions.share,
                    )
                }
            }
            BoxWithConstraints(
                Modifier.fillMaxSize()
                    .clipToBounds()
                    .onGloballyPositioned { playerCoordinates = it }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val first =
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial,
                                )
                            touching = true
                            pressedOnScreen =
                                playerCoordinates
                                    ?.takeIf { it.isAttached }
                                    ?.localToScreen(first.position)
                                    ?.takeIf { it.isFinite }
                            interaction++
                            val lyricsHidden =
                                latestPanel == PlayerPanel.Lyrics && !latestControlsVisible
                            val lyricsStart = size.height * .108f + 72.dp.toPx()
                            val watchPull = lyricsHidden && first.position.y >= lyricsStart
                            var intercept = lyricsHidden && first.position.y >= size.height * .5f
                            if (intercept) {
                                first.consume()
                                revealControls()
                            }
                            try {
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val pointer = event.changes.firstOrNull { it.id == first.id }
                                    if (!intercept && watchPull && pointer != null) {
                                        val delta = pointer.position - first.position
                                        if (
                                            delta.y > viewConfiguration.touchSlop &&
                                                delta.y > kotlin.math.abs(delta.x)
                                        ) {
                                            intercept = true
                                            revealControls()
                                        }
                                    }
                                    // The wake-up gesture belongs to the player, including its UP.
                                    // A newly revealed slider/button must not act on that same
                                    // touch.
                                    if (intercept) event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                touching = false
                            }
                        }
                    }
            ) {
                val width = maxWidth
                val height = maxHeight
                val tabletLandscape = width >= 600.dp && width > height
                val splitPlayerPanel =
                    tabletLandscape && (panel == PlayerPanel.Lyrics || panel == PlayerPanel.Queue)
                val leftPaneStart = width * .04f
                val leftPaneWidth = width * .42f
                val tabletCenteredPaneStart = (width - leftPaneWidth) / 2
                val lyricsPaneStart = width * .48f
                val lyricsPaneWidth = (width - lyricsPaneStart - 24.dp).coerceAtLeast(1.dp)
                val tabletPaneStart by
                    animateDpAsState(
                        if (splitPlayerPanel) leftPaneStart else tabletCenteredPaneStart,
                        spring(dampingRatio = 1f, stiffness = 420f),
                        label = "tablet player pane",
                    )
                val compact by
                    animateFloatAsState(
                        if (panel == PlayerPanel.Cover || splitPlayerPanel) 0f else 1f,
                        spring(dampingRatio = 1f, stiffness = 420f),
                        label = "player header",
                    )
                val coverPaused = screenState.audio.paused
                val pausedCoverScale by
                    animateFloatAsState(
                        if (coverPaused) .8f else 1f,
                        animationSpec =
                            if (coverPaused)
                                tween(
                                    480,
                                    easing =
                                        Easing { fraction ->
                                            val inverse = 1f - fraction
                                            1f - inverse * inverse * inverse * inverse
                                        },
                                )
                            else spring(dampingRatio = .65f, stiffness = 150f),
                        label = "paused cover scale",
                    )
                QueueGlassHost(
                    queueDrag.key != null,
                    Modifier.fillMaxSize(),
                    content = {
                        Box(Modifier.fillMaxSize()) {
                            actions.ambientArtwork(
                                mix?.incoming ?: item,
                                dynamicBackgroundEnabled,
                                audioReactiveBackground,
                                panel == PlayerPanel.Lyrics,
                                playerVisualSettings,
                                Modifier.graphicsLayer { alpha = motion?.progress ?: 1f }
                                    .then(
                                        if (lyricsShareVisible)
                                            Modifier.drawWithContent {
                                                lyricsMesh.record {
                                                    this@drawWithContent.drawContent()
                                                }
                                                drawLayer(lyricsMesh)
                                            }
                                        else Modifier
                                    ),
                            )
                            val coverTop = height * .108f
                            val largeSide =
                                minOf(
                                    (if (tabletLandscape) leftPaneWidth - 48.dp else width - 48.dp)
                                        .coerceAtLeast(1.dp),
                                    height * .405f,
                                )
                            val smallSide = 72.dp
                            val coverSide = largeSide + (smallSide - largeSide) * compact
                            val metadataHeight =
                                if (screenState.listening.active) 78.dp - 6.dp * compact
                                else 52.dp + 20.dp * compact
                            val expandedCoverX =
                                if (tabletLandscape)
                                    tabletPaneStart + (leftPaneWidth - largeSide) / 2
                                else (width - largeSide) / 2
                            val coverX = expandedCoverX + (32.dp - expandedCoverX) * compact
                            val titleX =
                                if (tabletLandscape) tabletPaneStart + 32.dp
                                else 32.dp + (smallSide + 12.dp) * compact
                            val standardTitleY =
                                height * .565f + (coverTop + 8.dp - height * .565f) * compact
                            val titleY =
                                if (tabletLandscape && panel == PlayerPanel.Lyrics)
                                    maxOf(height * .565f, coverTop + largeSide + 24.dp)
                                else standardTitleY
                            val timelineTop = if (tabletLandscape) height * .65f else height * .64f
                            val transportTop =
                                if (tabletLandscape) maxOf(height * .75f, timelineTop + 52.dp)
                                else height * .73f
                            val panelTop = coverTop + smallSide
                            val lyricsTop = if (splitPlayerPanel) coverTop else panelTop
                            val panelPaneStart = lyricsPaneStart
                            val panelPaneWidth = lyricsPaneWidth
                            val lyricsX = if (splitPlayerPanel) panelPaneStart else 0.dp
                            val lyricsWidth = if (splitPlayerPanel) panelPaneWidth else width
                            val controlX = if (tabletLandscape) tabletPaneStart else 0.dp
                            val controlWidth = if (tabletLandscape) leftPaneWidth else width
                            val bottomInset =
                                WindowInsets.navigationBars
                                    .asPaddingValues()
                                    .calculateBottomPadding()
                            // The lyric viewport touches both the metadata and the progress track.
                            // Translation controls overlay it; they do not consume lyric height.
                            val panelBottom by
                                animateDpAsState(
                                    timelineTop + 8.5.dp,
                                    spring(dampingRatio = 1f, stiffness = 420f),
                                    label = "player content bottom",
                                )
                            val lyricsBottom =
                                panelBottom + (height - bottomInset - 16.dp - panelBottom) * hidden
                            val lyricsViewportBottom =
                                if (splitPlayerPanel) height - bottomInset - 16.dp else lyricsBottom

                            // Keep the handle on top of the sheet, including in lyrics and queue
                            // modes.
                            Box(
                                Modifier.fillMaxWidth()
                                    .height(coverTop)
                                    .musicPlus(alpha = chromeAlpha)
                                    .then(dragModifier)
                                    .semantics { contentDescription = text_collapse_player }
                                    .clickable(onClick = dismiss),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.offset(y = height * .076f - coverTop / 2)
                                        .size(60.dp, 5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = .4f))
                                )
                            }
                            PlayerPanelContent(
                                panel = panel,
                                state = screenState,
                                viewModel = viewModel,
                                width = width,
                                coverTop = coverTop,
                                lyricsTop = lyricsTop,
                                lyricsX = lyricsX,
                                lyricsWidth = lyricsWidth,
                                lyricsViewportBottom = lyricsViewportBottom,
                                lyricsBottom = lyricsBottom,
                                splitPlayerPanel = splitPlayerPanel,
                                panelPaneStart = panelPaneStart,
                                panelPaneWidth = panelPaneWidth,
                                collapsedHeight = panelBottom - coverTop,
                                queueList = queueList,
                                queueDrag = queueDrag,
                                chromeAlpha = chromeAlpha,
                                lyric = lyric,
                                typography = lyricsTypography,
                                useLyricsBlur = clientPreferences["lyrics.blurEffect"] != "false",
                                showTranslation = showTranslation,
                                showPronunciation = showPronunciation,
                                noLyricsText = text_no_lyrics,
                                tabletLandscape = tabletLandscape,
                                pressedOnScreen = pressedOnScreen,
                                currentPosition = { position.intValue },
                                isPlaying = !screenState.audio.paused,
                                onToggleControls = {
                                    viewModel.accept(PlayerIntent.ToggleControls)
                                    interaction++
                                },
                                onRevealControls = ::revealControls,
                                onSeek = {
                                    if (seekEnabled) viewModel.accept(PlayerIntent.Seek(it))
                                    revealControls()
                                },
                                onOpenLyricsShare = ::openLyricsShare,
                                onAddSongs = actions.addSongsToQueue,
                            )
                            PlayerArtworkHeader(
                                state = screenState,
                                item = item,
                                viewModel = viewModel,
                                panel = panel,
                                tabletLandscape = tabletLandscape,
                                queueList = queueList,
                                coverTop = coverTop,
                                lyricsBottom = lyricsBottom,
                                coverX = coverX,
                                coverSide = coverSide,
                                pausedCoverScale = pausedCoverScale,
                                compact = compact,
                                artworkBreathingEnabled = clientPreferences["player.artworkBreathing"] == "true",
                                artworkBreathingAmount =
                                    (clientPreferences["player.artworkBreathingAmount"]?.toFloatOrNull() ?: 50f)
                                        .coerceIn(0f, 100f) / 100f,
                                titleX = titleX,
                                titleY = titleY,
                                metadataHeight = metadataHeight,
                                width = width,
                                leftPaneWidth = leftPaneWidth,
                                chromeAlpha = chromeAlpha,
                                dragModifier = dragModifier,
                                favoriteSongsText = text_favorite_songs,
                                menu = menu,
                                artistMenu = actions.artistMenu,
                                dismiss = dismiss,
                                selectPanel = ::selectPanel,
                                revealControls = ::revealControls,
                            )
                            // Keep both lyric controls outside the transport's Plus layer.
                            if (hidden < .999f && panel == PlayerPanel.Lyrics) {
                                val tablet = width >= 600.dp
                                val hasLanguage = lyricPresentation.hasTranslations || hasPronunciation
                                val right =
                                    if (tabletLandscape) lyricsPaneStart + lyricsPaneWidth - 17.dp
                                    else width - 32.dp
                                val anchor =
                                    if (tablet) lyricsTop + 9.dp
                                    else timelineTop - 26.dp + (height - timelineTop + 24.dp) * hidden
                                if (hasLanguage) {
                                    Box(
                                        Modifier.offset(
                                                x = if (tablet) right - LyricsControlSize else 32.dp,
                                                y = if (tablet) anchor else anchor - LyricsControlSize,
                                            )
                                            .graphicsLayer { alpha = (1f - hidden) * chromeAlpha() }
                                    ) {
                                        MusicMenu(
                                            actions = languageMenu,
                                            style = MusicMenuStyle.Lyrics,
                                            anchorIcon = "translation",
                                            anchorLabel = text_translation_and_pronunciation,
                                            anchorActive =
                                                (showTranslation && lyricPresentation.hasTranslations) ||
                                                    (showPronunciation && hasPronunciation),
                                            // Glasmio fits the wide translate symbol to 88% of its slot.
                                            anchorIconSize = 30.dp,
                                        )
                                    }
                                }
                                if (singing != null) {
                                    SingControl(
                                        controller = singing,
                                        itemId = item.id,
                                        right = right,
                                        anchor =
                                            if (tablet && hasLanguage) anchor + LyricsControlSize + 10.dp
                                            else anchor,
                                        fromTop = tablet,
                                        alpha = { (1f - hidden) * chromeAlpha() },
                                        revealControls = ::revealControls,
                                    )
                                }
                            }
                            PlayerControlOverlay(
                                panel = panel,
                                tabletLandscape = tabletLandscape,
                                hidden = hidden,
                                chromeAlpha = chromeAlpha,
                                width = width,
                                height = height,
                                bottomInset = bottomInset,
                                timelineTop = timelineTop,
                                transportTop = transportTop,
                                controlX = controlX,
                                controlWidth = controlWidth,
                                position = position,
                                duration = duration,
                                buffering = screenState.buffering,
                                paused = screenState.audio.paused,
                                seek = seek,
                                onSeekChange = { seek = it },
                                onSeekFinished = {
                                    seek?.let {
                                        viewModel.accept(
                                            PlayerIntent.Seek((it * duration).toLong())
                                        )
                                    }
                                    seek = null
                                    revealControls()
                                },
                                seekEnabled = seekEnabled,
                                remoteStatus = remoteStatus,
                                singing = singingEnabled,
                                mixing = screenState.autoMix && screenState.audio.mix != null,
                                trackKey = screenState.queueKeys.getOrNull(screenState.queueIndex),
                                volume = remote?.volume ?: deviceVolume?.current,
                                onVolumeChange = {
                                    if (remote == null) deviceVolume?.set(it)
                                    else viewModel.remotePlayback?.setVolume(it)
                                },
                                dragModifier = dragModifier,
                                textPreviousTrack = text_previous_track,
                                textPlay = text_play,
                                textPause = text_pause,
                                textNextTrack = text_next_track,
                                textVolume = text_volume,
                                textLyrics = text_lyrics,
                                textPlaybackQueue = text_playback_queue,
                                onPrevious = {
                                    viewModel.accept(PlayerIntent.Previous)
                                    revealControls()
                                },
                                onToggle = {
                                    viewModel.accept(PlayerIntent.Toggle)
                                    revealControls()
                                },
                                onNext = {
                                    viewModel.accept(PlayerIntent.Next())
                                    revealControls()
                                },
                                onRevealControls = ::revealControls,
                                onSelectPanel = ::selectPanel,
                                outputMenu = actions.outputMenu,
                            )
                        }
                    },
                    overlay = {
                        QueueDragOverlay(
                            screenState,
                            viewModel,
                            queueDrag,
                            height * .108f,
                            if (splitPlayerPanel && panel == PlayerPanel.Queue) lyricsPaneStart
                            else 0.dp,
                            if (splitPlayerPanel && panel == PlayerPanel.Queue) lyricsPaneWidth
                            else width,
                        )
                    },
                )
            }
        }
    }
}
// Position reads live in this restart scope, so the karaoke clock never recomposes the
// entire player, scans caption tracks or rebuilds menu actions every display frame.
