// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.LyricDocument
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.domain.playback.AudioSnapshot
import com.mocharealm.bell.domain.repository.SearchRepository
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.albums
import com.mocharealm.bell.resources.artists
import com.mocharealm.bell.resources.back
import com.mocharealm.bell.resources.library
import com.mocharealm.bell.resources.recently_added
import com.mocharealm.bell.resources.search_music
import com.mocharealm.bell.resources.songs
import com.mocharealm.bell.ui.composables.AmbientArtwork
import com.mocharealm.bell.ui.composables.BellBackHandler
import com.mocharealm.bell.ui.composables.BellField
import com.mocharealm.bell.ui.composables.BellGroup
import com.mocharealm.bell.ui.composables.BellRow
import com.mocharealm.bell.ui.composables.LocalMusicArtworkColors
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicArtworkState
import com.mocharealm.bell.ui.composables.MusicHeader
import com.mocharealm.bell.ui.composables.MusicIcon
import com.mocharealm.bell.ui.composables.MusicMenuSource
import com.mocharealm.bell.ui.composables.MusicOutputMenu
import com.mocharealm.bell.ui.composables.MusicSystemBars
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.rememberMusicSharer
import com.mocharealm.bell.ui.nav.ArtworkNavigation
import com.mocharealm.bell.ui.nav.DecodedPlayerArtwork
import com.mocharealm.bell.ui.nav.BellSidebar
import com.mocharealm.bell.ui.nav.LocalArtworkNavigation
import com.mocharealm.bell.ui.nav.LocalMusicPlayerBackdropHost
import com.mocharealm.bell.ui.nav.LocalPlayerArtworkRole
import com.mocharealm.bell.ui.nav.LocalPlayerMotion
import com.mocharealm.bell.ui.nav.MusicNavigationHost
import com.mocharealm.bell.ui.nav.MusicPlayerBackdropHost
import com.mocharealm.bell.ui.nav.NavigationIntent
import com.mocharealm.bell.ui.nav.NavigationViewModel
import com.mocharealm.bell.ui.nav.PlayerArtworkRole
import com.mocharealm.bell.ui.nav.PlayerMotion
import com.mocharealm.bell.ui.nav.Routes
import com.mocharealm.bell.ui.screen.player.composables.clipPlayerPanel
import com.mocharealm.bell.ui.nav.playerDrag
import com.mocharealm.bell.ui.nav.playerPanelShape
import com.mocharealm.bell.ui.nav.playerWindowCorners
import com.mocharealm.bell.ui.nav.usePlayerCanvasClip
import com.mocharealm.bell.ui.screen.library.LibraryActions
import com.mocharealm.bell.ui.screen.player.PlayerActions
import com.mocharealm.bell.ui.screen.player.PlayerAudioUiState
import com.mocharealm.bell.ui.screen.player.PlayerIntent
import com.mocharealm.bell.ui.screen.player.PlayerScreen
import com.mocharealm.bell.ui.screen.player.PlayerScreenActions
import com.mocharealm.bell.ui.screen.player.PlayerState
import com.mocharealm.bell.ui.screen.player.PlayerViewModel
import com.mocharealm.bell.ui.screen.player.composables.MusicMiniPlayer
import com.mocharealm.bell.ui.screen.player.composables.MusicPlayerSurface
import com.mocharealm.bell.ui.screen.player.composables.recordMiniPlayerContent
import com.mocharealm.bell.ui.screen.player.composables.recordPlayerSurface
import com.mocharealm.bell.ui.screen.search.SearchActions
import com.mocharealm.bell.ui.screen.search.SearchLibraryState
import com.mocharealm.bell.ui.screen.search.SearchViewModel
import com.mocharealm.bell.ui.utils.LocalMusicOffline
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.stringResource

/** A device audio row projected into Bell's existing item/player model. */
data class BellDeviceMusicTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumId: Long,
    val artworkUri: String? = null,
    val dateAddedSeconds: Long = 0L,
) {
    internal fun asItem() =
        Item(
            id = "device-track:$id",
            name = title,
            type = "Audio",
            album = album,
            albumId = "device-album:$albumId",
            artists = listOf(artist),
            albumArtist = artist,
            ticks = durationMs.coerceAtLeast(0L) * 10_000L,
            imageTags = artworkUri?.let { mapOf("Primary" to it) } ?: emptyMap(),
        )
}

/**
 * Local playback is rendered through Bell's own library navigation, mini-player,
 * expanded player and transition surface.
 */
@Composable
fun BellDeviceMusicUi(
    tracks: List<BellDeviceMusicTrack>,
    queue: List<BellDeviceMusicTrack>,
    currentIndex: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    lyrics: LyricDocument,
    darkTheme: Boolean,
    loading: Boolean,
    loadingMessage: String,
    emptyMessage: String,
    loadArtwork: (Item, Int, Boolean) -> String?,
    loadArtworkPixels: suspend (String) -> ByteArray,
    onPlay: (List<BellDeviceMusicTrack>, Int, Long) -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    val latestOnPlay = rememberUpdatedState(onPlay)
    val latestOnToggle = rememberUpdatedState(onToggle)
    val latestOnSeek = rememberUpdatedState(onSeek)
    val latestOnPrevious = rememberUpdatedState(onPrevious)
    val latestOnNext = rememberUpdatedState(onNext)
    val latestLoadArtwork = rememberUpdatedState(loadArtwork)
    val latestLoadArtworkPixels = rememberUpdatedState(loadArtworkPixels)
    val trackByItemId = rememberUpdatedState(tracks.associateBy { it.asItem().id })
    val playerBridge =
        remember {
            DevicePlayerUiBridge(
                onPlay = { items, index, position ->
                    val selected = items.mapNotNull { trackByItemId.value[it.id] }
                    if (selected.isNotEmpty()) latestOnPlay.value(selected, index, position)
                },
                onToggle = { latestOnToggle.value() },
                onSeek = { latestOnSeek.value(it) },
                onPrevious = { latestOnPrevious.value() },
                onNext = { latestOnNext.value() },
                loadArtwork = { item, width, offline -> latestLoadArtwork.value(item, width, offline) },
                loadArtworkPixels = { url -> latestLoadArtworkPixels.value(url) },
            )
        }
    DisposableEffect(playerBridge) { onDispose { playerBridge.close() } }

    val allItems = remember(tracks) { tracks.map(BellDeviceMusicTrack::asItem) }
    val albumItems = remember(tracks) {
        tracks.distinctBy { it.albumId }.map { it.asItem().copy(type = "MusicAlbum") }
    }
    val queueItems = remember(queue) { queue.map(BellDeviceMusicTrack::asItem) }
    val currentTrack = queue.getOrNull(currentIndex)
    val artworkState =
        remember(allItems, albumItems, currentTrack) {
            MusicArtworkState(
                // Local items do not have a server session, but the artwork resolver is valid.
                sessionAvailable = true,
                currentId = currentTrack?.asItem()?.id,
                songs = allItems,
                albums = albumItems,
            )
        }
    val artworkContext = LocalPlatformContext.current
    LaunchedEffect(allItems, queueItems, currentIndex, isPlaying, isBuffering, positionMs, lyrics) {
        playerBridge.update(
            songs = allItems,
            queue = queueItems,
            currentIndex = currentIndex,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            positionMs = positionMs,
            artwork = artworkState,
            lyrics = lyrics,
        )
    }

    val searchModel = rememberDeviceSearchModel()
    val searchState by searchModel.state.collectAsState()
    val search = searchState.query
    val searchLabel = stringResource(Res.string.search_music)
    val songsLabel = stringResource(Res.string.songs)
    val albumsLabel = stringResource(Res.string.albums)
    val artistsLabel = stringResource(Res.string.artists)
    val backLabel = stringResource(Res.string.back)
    val libraryLabel = stringResource(Res.string.library)
    val recentlyAddedLabel = stringResource(Res.string.recently_added)

    val scope = rememberCoroutineScope()
    val navigator = remember { NavigationViewModel(Routes.Library) }
    val navigation by navigator.state.collectAsState()
    val route = navigation.route
    val backStack = navigation.backStack.map { it.value }
    val selectedTab = navigation.tab.value
    val playerState by playerBridge.viewModel.state.collectAsState()
    val playerMotion = remember(scope) { PlayerMotion(scope) }

    LaunchedEffect(playerMotion, currentTrack?.id, currentTrack?.artworkUri) {
        playerMotion.playingArtwork = null
        val track = currentTrack ?: return@LaunchedEffect
        val url = track.artworkUri ?: return@LaunchedEffect
        val itemId = track.asItem().id
        val request = ImageRequest.Builder(artworkContext).data(url).size(1024).build()
        val result = try {
            SingletonImageLoader.get(artworkContext).execute(request) as? SuccessResult
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (result != null) {
            playerMotion.playingArtwork =
                DecodedPlayerArtwork(
                    session = null,
                    itemId = itemId,
                    sessionRevision = 0L,
                    offline = true,
                    image = result.image,
                )
        }
    }
    val miniContentLayer = rememberGraphicsLayer()
    val playerLayer = rememberGraphicsLayer()
    val windowCorners = playerWindowCorners()
    val layoutDirection = LocalLayoutDirection.current
    val windowShape = remember(windowCorners, layoutDirection) {
        playerPanelShape(1f, windowCorners, layoutDirection)
    }
    val artworkNavigation = remember { ArtworkNavigation() }
    val artworkColors = remember { mutableStateMapOf<String, Color>() }
    val playerBackdrop = remember { MusicPlayerBackdropHost() }
    val share = rememberMusicSharer()
    val visibleTracks = remember(tracks, route, search) {
        tracks.filter { track ->
            val matchesRoute =
                when {
                    route.startsWith("device:album:") ->
                        track.albumId.toString() == route.removePrefix("device:album:")
                    route.startsWith("device:artist:") ->
                        track.artist == route.removePrefix("device:artist:")
                    else -> true
                }
            matchesRoute &&
                (search.isBlank() ||
                    track.title.contains(search, ignoreCase = true) ||
                    track.artist.contains(search, ignoreCase = true) ||
                    track.album.contains(search, ignoreCase = true))
        }
    }
    val albumGroups = remember(tracks) {
        tracks.distinctBy { it.albumId }.sortedByDescending { it.dateAddedSeconds }
    }
    val artistNames = remember(tracks) { tracks.map { it.artist }.distinct().sortedBy { it.lowercase() } }

    fun navigate(target: String) = navigator.accept(NavigationIntent.Navigate(target))

    fun titleFor(key: String): String =
        when {
            key.startsWith("device:album:") ->
                tracks.firstOrNull { it.albumId.toString() == key.removePrefix("device:album:") }
                    ?.album.orEmpty()
            key.startsWith("device:artist:") -> key.removePrefix("device:artist:")
            key == Routes.Songs || key == Routes.Search -> songsLabel
            key == Routes.Albums -> albumsLabel
            key == Routes.Artists -> artistsLabel
            key == Routes.Library || key == Routes.Home -> libraryLabel
            else -> libraryLabel
        }

    val playerActions =
        remember(artworkState, playerBridge.viewModel, playerState, share) {
            PlayerScreenActions(
                share = share,
                songMenu = { _, _, _ -> emptyList() },
                artistMenu = { _, _ -> emptyList() },
                addSongsToQueue = {},
                ambientArtwork = { item, dynamic, audioReactive, showLyrics, settings, modifier ->
                    AmbientArtwork(
                        artworkState = artworkState,
                        item = item,
                        offline = true,
                        loadArtwork = loadArtwork,
                        loadArtworkPixels = loadArtworkPixels,
                        player = dynamic,
                        audio = playerBridge.playback.value.toPlayerAudioUiState(),
                        audioReactive = audioReactive,
                        showLyrics = showLyrics,
                        readVisualSpectrum = playerBridge.viewModel::readVisualSpectrum,
                        visualSettings = settings,
                        modifier = modifier,
                    )
                },
                outputMenu = { modifier, center ->
                    MusicOutputMenu(
                        current = playerState.current,
                        artworkState = artworkState,
                        loadArtwork = { item, width, offline ->
                            playerBridge.viewModel.loadArtwork(item, width, offline)
                        },
                        modifier = modifier,
                        centerHorizontally = center,
                        onGroups = null,
                    )
                },
            )
        }

    MusicSystemBars(playerMotion.pastMidpoint || darkTheme)
    CompositionLocalProvider(
        LocalMusicArtworkColors provides artworkColors,
        LocalMusicPlayerBackdropHost provides playerBackdrop,
        LocalArtworkNavigation provides artworkNavigation,
        LocalPlayerMotion provides playerMotion,
        LocalMusicOffline provides true,
    ) {
        MusicMenuSource {
            BoxWithConstraints(
                Modifier.fillMaxSize().onGloballyPositioned {
                    playerMotion.screenBounds = it.boundsInRoot()
                }
            ) {
                val tabletMode = maxWidth >= 600.dp
                val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
                val velocityThreshold = with(LocalDensity.current) { 700.dp.toPx() }

                Box(
                    Modifier.fillMaxSize()
                        .drawWithContent { if (playerMotion.progress < 1f) drawContent() }
                        .graphicsLayer {
                            val scale = 1f - .1f * playerMotion.progress
                            scaleX = scale
                            scaleY = scale
                            shape = windowShape
                            clip = !usePlayerCanvasClip && playerMotion.visible
                        }
                        .clipPlayerPanel(enabled = { playerMotion.visible }) { windowShape }
                        .onGloballyPositioned { playerMotion.navigationCoordinates = it }
                ) {
                    MusicNavigationHost(
                        route = route,
                        backStack = backStack,
                        selectedTab = selectedTab,
                        searchModel = searchModel,
                        header = { key ->
                            MusicHeader(
                                title = titleFor(key),
                                root = key == Routes.Library || key == Routes.Home || key == Routes.Search,
                                dark = darkTheme,
                                largeTitle = true,
                            )
                        },
                        onBack = {
                            if (navigation.backStack.size > 1)
                                navigator.accept(NavigationIntent.Back)
                            else onBack()
                        },
                        onTab = { navigator.accept(NavigationIntent.SelectTab(it)) },
                        onSearch = { navigate(Routes.Songs) },
                        background = {
                            Box(Modifier.fillMaxSize().background(if (darkTheme) Color.Black else Color.White))
                        },
                        miniPlayer = {
                            CompositionLocalProvider(
                                LocalPlayerArtworkRole provides PlayerArtworkRole.Mini,
                                LocalMusicOffline provides true,
                            ) {
                                MusicMiniPlayer(
                                    state = playerState,
                                    viewModel = playerBridge.viewModel,
                                    trackMenu = { emptyList() },
                                    modifier = Modifier
                                        .onGloballyPositioned(playerMotion::updateMiniBounds)
                                        .then(
                                            if (playerState.current != null)
                                                Modifier.playerDrag(playerMotion, heightPx, velocityThreshold)
                                            else Modifier
                                        ),
                                    transitionContent = Modifier.recordMiniPlayerContent(miniContentLayer) {
                                        playerMotion.inProgress && playerMotion.showMiniTransitionContent
                                    },
                                    tabletMode = tabletMode,
                                    onPanel = { panel ->
                                        playerBridge.viewModel.accept(PlayerIntent.SelectPanel(panel))
                                        playerBridge.viewModel.accept(PlayerIntent.RevealControls)
                                        playerMotion.settle(true)
                                    },
                                ) {
                                    if (playerState.current != null) playerMotion.settle(true)
                                }
                            }
                        },
                        sidebar = BellSidebar(
                            pins = emptyList(),
                            sections = listOf(Routes.Albums, Routes.Artists, Routes.Songs),
                            artwork = artworkState,
                            actions = LibraryActions(
                                editPins = { _, _ -> },
                                setSections = {},
                                openItem = { _, _ -> },
                                loadArtwork = { item, width, offline ->
                                    playerBridge.viewModel.loadArtwork(item, width, offline)
                                },
                            ),
                            accountName = "On this device",
                            avatarUrl = "",
                            navigate = ::navigate,
                        ),
                        content = { key ->
                            DeviceMusicPage(
                                route = key,
                                tracks = tracks,
                                songs = visibleTracks,
                                albums = albumGroups,
                                artists = artistNames,
                                search = search,
                                onSearchChange = searchModel::search,
                                onNavigate = ::navigate,
                                onBack = { navigator.accept(NavigationIntent.Back) },
                                onPlay = { selected, index ->
                                    playerBridge.viewModel.accept(
                                        PlayerIntent.Play(
                                            selected.map(BellDeviceMusicTrack::asItem),
                                            index,
                                        )
                                    )
                                },
                                artwork = artworkState,
                                loading = loading,
                                loadingMessage = loadingMessage,
                                emptyMessage = emptyMessage,
                                darkTheme = darkTheme,
                                labels = DeviceMusicLabels(
                                    songs = songsLabel,
                                    albums = albumsLabel,
                                    artists = artistsLabel,
                                    search = searchLabel,
                                    back = backLabel,
                                    library = libraryLabel,
                                    recentlyAdded = recentlyAddedLabel,
                                ),
                                loadArtwork = { item, width, offline ->
                                    playerBridge.viewModel.loadArtwork(item, width, offline)
                                },
                            )
                        },
                    )
                }

                CompositionLocalProvider(LocalPlayerArtworkRole provides PlayerArtworkRole.Expanded) {
                    Layout(
                        modifier = Modifier.fillMaxSize(),
                        content = {
                            Box(
                                Modifier.fillMaxSize()
                                    .recordPlayerSurface(
                                        playerLayer,
                                        recordWhenHidden = { playerMotion.inProgress },
                                        drawOriginal = { playerMotion.fullyExpanded },
                                    )
                                    .graphicsLayer()
                            ) {
                                PlayerScreen(
                                    dismiss = { playerMotion.settle(false) },
                                    viewModel = playerBridge.viewModel,
                                    actions = playerActions,
                                    listeningSheetVisible = false,
                                    dragModifier = Modifier.playerDrag(
                                        playerMotion,
                                        heightPx,
                                        velocityThreshold,
                                    ),
                                )
                            }
                        },
                    ) { measurables, constraints ->
                        val player = measurables.single().measure(constraints)
                        layout(player.width, player.height) {
                            if (playerMotion.visible) player.place(0, 0)
                        }
                    }
                }
                MusicPlayerSurface(playerMotion, miniContentLayer, playerLayer, windowCorners)
            }
        }
    }

    BellBackHandler(playerMotion.visible) { playerMotion.settle(false) }
    BellBackHandler(route !in listOf(Routes.Library, Routes.Home, Routes.Search)) {
        if (navigation.backStack.size > 1) navigator.accept(NavigationIntent.Back) else onBack()
    }
    BellBackHandler(route in listOf(Routes.Library, Routes.Home, Routes.Search)) { onBack() }
}

private data class DeviceMusicLabels(
    val songs: String,
    val albums: String,
    val artists: String,
    val search: String,
    val back: String,
    val library: String,
    val recentlyAdded: String,
)

@Composable
private fun DeviceMusicPage(
    route: String,
    tracks: List<BellDeviceMusicTrack>,
    songs: List<BellDeviceMusicTrack>,
    albums: List<BellDeviceMusicTrack>,
    artists: List<String>,
    search: String,
    onSearchChange: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    onPlay: (List<BellDeviceMusicTrack>, Int) -> Unit,
    artwork: MusicArtworkState,
    darkTheme: Boolean,
    loading: Boolean,
    loadingMessage: String,
    emptyMessage: String,
    labels: DeviceMusicLabels,
    loadArtwork: (Item, Int, Boolean) -> String?,
) {
    val title =
        when {
            route.startsWith("device:album:") ->
                tracks.firstOrNull { it.albumId.toString() == route.removePrefix("device:album:") }
                    ?.album.orEmpty()
            route.startsWith("device:artist:") -> route.removePrefix("device:artist:")
            route == Routes.Albums -> labels.albums
            route == Routes.Artists -> labels.artists
            route == Routes.Search -> labels.search
            route == Routes.Library || route == Routes.Home -> labels.library
            else -> labels.songs
        }
    val visibleAlbums = albums.filter {
        search.isBlank() || it.album.contains(search, true) || it.artist.contains(search, true)
    }
    val visibleArtists = artists.filter { search.isBlank() || it.contains(search, true) }

    CompositionLocalProvider(LocalMusicDark provides darkTheme) {
        com.mocharealm.bell.ui.nav.MusicPage(title = title) {
            if (route == Routes.Library || route == Routes.Home) {
                item("device-library-sections") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                        MusicText("Local music", 13, Color.Gray)
                        MusicText(labels.library, 30, if (darkTheme) Color.White else Color.Black, FontWeight.Bold)
                    }
                }
                item("device-library-shortcuts") {
                    BellGroup {
                        BellRow(
                            "Playlists",
                            "Local playlists",
                            onClick = { onNavigate(Routes.Playlists) },
                            leading = { MusicIcon("music.note.list", MusicAccent, 22.dp) },
                        )
                        BellRow(
                            labels.artists,
                            "${artists.size} artists",
                            onClick = { onNavigate(Routes.Artists) },
                            leading = { MusicIcon("music.mic", MusicAccent, 22.dp) },
                            showTopSeparator = true,
                        )
                        BellRow(
                            labels.albums,
                            "${albums.size} albums",
                            onClick = { onNavigate(Routes.Albums) },
                            leading = { MusicIcon("square.stack", MusicAccent, 22.dp) },
                            showTopSeparator = true,
                        )
                        BellRow(
                            labels.songs,
                            "${tracks.size} songs",
                            onClick = { onNavigate(Routes.Songs) },
                            leading = { MusicIcon("music.note", MusicAccent, 22.dp) },
                            showTopSeparator = true,
                        )
                    }
                }
                item("device-recently-added-title") {
                    MusicText(
                        labels.recentlyAdded,
                        23,
                        if (darkTheme) Color.White else Color.Black,
                        FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 20.dp, top = 14.dp, end = 20.dp),
                    )
                }
                item("device-recently-added-artwork") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        albums.take(6).chunked(2).forEach { rowAlbums ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                rowAlbums.forEach { album ->
                                    Column(
                                        Modifier.weight(1f).clickable {
                                            onNavigate("device:album:${album.albumId}")
                                        },
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        MusicArtwork(
                                            artwork,
                                            album.asItem().copy(type = "MusicAlbum"),
                                            Modifier.fillMaxWidth().aspectRatio(1f),
                                            loadArtwork,
                                            radius = 12.dp,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        )
                                        MusicText(
                                            album.album,
                                            15,
                                            if (darkTheme) Color.White else Color.Black,
                                            lines = 1,
                                        )
                                        MusicText(album.artist, 13, Color.Gray, lines = 1)
                                    }
                                }
                                if (rowAlbums.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item("device-search") {
                Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    BellField(search, onSearchChange, labels.search)
                }
            }

            when {
                loading -> item("device-loading") {
                    MusicText(loadingMessage, 14, Color.Gray, modifier = Modifier.padding(20.dp))
                }
                tracks.isEmpty() -> item("device-empty") {
                    MusicText(emptyMessage, 14, Color.Gray, modifier = Modifier.padding(20.dp))
                }
                route == Routes.Albums -> {
                    items(visibleAlbums, key = { "album:${it.albumId}" }) { album ->
                        BellRow(
                            album.album,
                            "${tracks.count { it.albumId == album.albumId }} tracks · ${album.artist}",
                            onClick = { onNavigate("device:album:${album.albumId}") },
                            leading = {
                                MusicArtwork(
                                    artwork,
                                    album.asItem().copy(type = "MusicAlbum"),
                                    Modifier.size(48.dp),
                                    loadArtwork,
                                )
                            },
                        )
                    }
                }
                route == Routes.Artists -> {
                    items(visibleArtists, key = { "artist:$it" }) { artist ->
                        BellRow(
                            artist,
                            "${tracks.count { it.artist == artist }} tracks",
                            onClick = { onNavigate("device:artist:$artist") },
                            leading = { MusicIcon("music.mic", MusicAccent, 24.dp) },
                        )
                    }
                }
                route == Routes.Library || route == Routes.Home -> Unit
                else -> {
                    if (route.startsWith("device:album:") || route.startsWith("device:artist:")) {
                        item("device-detail-back") {
                            BellRow(
                                labels.back,
                                onClick = onBack,
                                leading = { MusicIcon("chevron.left", MusicAccent, 21.dp) },
                            )
                        }
                    }
                    items(songs, key = { it.id }) { track ->
                        BellRow(
                            track.title,
                            "${track.artist} · ${track.album}",
                            onClick = { onPlay(songs, songs.indexOf(track)) },
                            leading = {
                                MusicArtwork(
                                    artwork,
                                    track.asItem(),
                                    Modifier.size(48.dp),
                                    loadArtwork,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDeviceSearchModel(): SearchViewModel {
    val viewModel = remember {
        val emptySession = MutableStateFlow<Session?>(null)
        val emptyHistory = MutableStateFlow<List<Item>>(emptyList())
        val emptyGenres = MutableStateFlow<List<Item>>(emptyList())
        val emptyLibrary = MutableStateFlow(SearchLibraryState())
        SearchViewModel(
            searchRepository = object : SearchRepository {
                override suspend fun search(session: Session, term: String, favorites: Boolean) =
                    emptyList<Item>()
            },
            session = emptySession,
            searchHistory = emptyHistory,
            genres = emptyGenres,
            library = emptyLibrary,
            actions = SearchActions(
                clearHistory = {},
                openItem = { _, _ -> },
                favorite = { Job() },
                enqueue = {},
                reportError = {},
                refreshHome = {},
                loadArtwork = { _, _, _ -> null },
            ),
        )
    }
    DisposableEffect(viewModel) { onDispose { viewModel.close() } }
    return viewModel
}

private class DevicePlayerUiBridge(
    onPlay: (List<Item>, Int, Long) -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    loadArtwork: (Item, Int, Boolean) -> String?,
    loadArtworkPixels: suspend (String) -> ByteArray,
) {
    private val mutableState =
        MutableStateFlow(
            PlayerState(
                current = null,
                queue = emptyList(),
                queueIndex = -1,
                audio = PlayerAudioUiState(),
                lyrics = LyricDocument(),
                shuffle = false,
                repeat = false,
                repeatOne = false,
                buffering = false,
                history = emptyList(),
            )
        )
    private val mutablePlayback = MutableStateFlow(AudioSnapshot())
    val playback: StateFlow<AudioSnapshot> = mutablePlayback

    val viewModel =
        PlayerViewModel(
            mutableState,
            PlayerActions(
                clearHistory = {},
                clearQueue = {},
                ensureLyrics = {},
                moveQueue = { _, _ -> },
                playHistory = {},
                toggleAutoPlay = {},
                toggleAutoMix = {},
                play = onPlay,
                toggle = onToggle,
                seek = onSeek,
                next = { onNext() },
                previous = onPrevious,
                shuffle = {},
                repeat = {},
                remove = {},
                enqueue = {},
                loadArtwork = loadArtwork,
                loadArtworkPixels = loadArtworkPixels,
            ),
            mutablePlayback,
        )

    fun update(
        songs: List<Item>,
        queue: List<Item>,
        currentIndex: Int,
        isPlaying: Boolean,
        isBuffering: Boolean,
        positionMs: Long,
        artwork: MusicArtworkState,
        lyrics: LyricDocument,
    ) {
        val index = currentIndex.takeIf { it in queue.indices } ?: -1
        val current = queue.getOrNull(index)
        val durationMs = current?.durationMs ?: 0L
        val revision = mutablePlayback.value.revision + 1
        mutableState.value =
            PlayerState(
                current = current,
                queue = queue,
                queueIndex = index,
                audio = PlayerAudioUiState(
                    paused = !isPlaying,
                    durationMs = durationMs,
                    buffering = isBuffering,
                    revision = revision,
                ),
                lyrics = lyrics,
                shuffle = false,
                repeat = false,
                repeatOne = false,
                buffering = isBuffering,
                history = emptyList(),
                currentUserName = "On this device",
                artwork = artwork.copy(currentId = current?.id),
                songs = songs,
            )
        mutablePlayback.value = AudioSnapshot(
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            paused = !isPlaying,
            revision = revision,
            buffering = isBuffering,
        )
    }

    fun close() = viewModel.close()
}

private fun AudioSnapshot.toPlayerAudioUiState() =
    PlayerAudioUiState(
        paused = paused,
        durationMs = durationMs,
        buffering = buffering,
        revision = revision,
        mix = mix,
    )
