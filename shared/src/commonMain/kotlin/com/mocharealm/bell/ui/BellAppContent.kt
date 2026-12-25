// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.visible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.scale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.error
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.ui.screen.player.collectAsStateWhile
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.account
import com.mocharealm.bell.resources.create_playlist
import com.mocharealm.bell.resources.done_editing
import com.mocharealm.bell.resources.edit_pins
import com.mocharealm.bell.resources.edit_sections
import com.mocharealm.bell.resources.mix_title
import com.mocharealm.bell.resources.more
import com.mocharealm.bell.resources.name_ascending
import com.mocharealm.bell.resources.name_descending
import com.mocharealm.bell.resources.play_all
import com.mocharealm.bell.resources.settings
import com.mocharealm.bell.resources.settings_reset
import com.mocharealm.bell.resources.share
import com.mocharealm.bell.resources.shuffle
import com.mocharealm.bell.resources.sort
import com.mocharealm.bell.ui.composables.AmbientArtwork
import com.mocharealm.bell.ui.composables.BellBackHandler
import com.mocharealm.bell.ui.composables.ListeningGroupsSheet
import com.mocharealm.bell.ui.composables.LoadPlayerArtwork
import com.mocharealm.bell.ui.composables.LocalMusicArtworkColors
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.LocalMusicDownloadProgress
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicArtworkBackdrop
import com.mocharealm.bell.ui.composables.MusicLibraryDialog
import com.mocharealm.bell.ui.composables.MusicMenuAction
import com.mocharealm.bell.ui.composables.MusicMenuSource
import com.mocharealm.bell.ui.composables.MusicQueueNotice
import com.mocharealm.bell.ui.composables.MusicSystemBars
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.artistDetailMenu
import com.mocharealm.bell.ui.composables.collectionMenu
import com.mocharealm.bell.ui.composables.musicShape
import com.mocharealm.bell.ui.composables.rememberMusicSharer
import com.mocharealm.bell.ui.composables.songMenu
import com.mocharealm.bell.ui.nav.ArtworkNavigation
import com.mocharealm.bell.ui.nav.BellSidebar
import com.mocharealm.bell.ui.nav.LocalArtworkNavigation
import com.mocharealm.bell.ui.nav.LocalMusicPlayerBackdropHost
import com.mocharealm.bell.ui.nav.LocalPlayerArtworkRole
import com.mocharealm.bell.ui.nav.LocalPlayerMotion
import com.mocharealm.bell.ui.nav.LocalMusicPageActive
import com.mocharealm.bell.ui.nav.MusicNavigationHost
import com.mocharealm.bell.ui.nav.MusicPlayerBackdropHost
import com.mocharealm.bell.ui.nav.NavigationIntent
import com.mocharealm.bell.ui.nav.NavigationViewModel
import com.mocharealm.bell.ui.nav.PlayerArtworkRole
import com.mocharealm.bell.ui.nav.PlayerMotion
import com.mocharealm.bell.ui.nav.RouteKey
import com.mocharealm.bell.ui.nav.Routes
import com.mocharealm.bell.ui.nav.bellUiTrace
import com.mocharealm.bell.ui.nav.playerDrag
import com.mocharealm.bell.ui.nav.playerPanelShape
import com.mocharealm.bell.ui.nav.playerWindowCorners
import com.mocharealm.bell.ui.nav.routeTitle
import com.mocharealm.bell.ui.nav.usePlayerCanvasClip
import com.mocharealm.bell.ui.screen.album.AlbumDetailContentState
import com.mocharealm.bell.ui.screen.album.AlbumDetailStateHolder
import com.mocharealm.bell.ui.screen.album.AlbumIntent
import com.mocharealm.bell.ui.screen.credits.CreditsIntent
import com.mocharealm.bell.ui.screen.credits.CreditsState
import com.mocharealm.bell.ui.screen.home.HomeIntent
import com.mocharealm.bell.ui.screen.library.LibraryEditing
import com.mocharealm.bell.ui.screen.library.LibraryPreferencesUiState
import com.mocharealm.bell.ui.screen.library.composables.LibraryCollection
import com.mocharealm.bell.ui.screen.library.composables.LibrarySort
import com.mocharealm.bell.ui.screen.library.composables.RecentlyAddedLayoutPreference
import com.mocharealm.bell.ui.screen.library.composables.libraryLayoutMenu
import com.mocharealm.bell.ui.screen.login.LoginScreen
import com.mocharealm.bell.ui.screen.player.PlayerIntent
import com.mocharealm.bell.ui.screen.player.composables.MusicMiniPlayer
import com.mocharealm.bell.ui.screen.player.composables.clipPlayerPanel
import com.mocharealm.bell.ui.screen.player.composables.recordMiniPlayerContent
import com.mocharealm.bell.ui.screen.search.SearchIntent
import com.mocharealm.bell.ui.screen.search.composables.LocalSearchResultMenu
import com.mocharealm.bell.ui.utils.DownloadedLibrary
import com.mocharealm.bell.ui.utils.LocalMusicOffline
import com.mocharealm.bell.ui.utils.displayText
import com.mocharealm.bell.ui.utils.rememberMenuStrings
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.mocharealm.bell.ui.screen.player.miniPlayerSnapshot

@Composable
internal fun BellAppContent(
    session: Session?,
    libraryPreferences: LibraryPreferencesUiState,
    downloadProgress: State<Map<String, Float>>,
    appFeatures: BellAppFeatures,
    preferences: Map<String, String>,
    darkTheme: Boolean,
    initialRoute: String,
) {
    val displayLocaleTag = preferences["general.language"] ?: "system"

    val routeTitleRoutes =
        remember {
            (listOf(
                Routes.Home,
                Routes.Library,
                Routes.Search,
                Routes.Albums,
                Routes.Playlists,
                Routes.Artists,
                Routes.Songs,
                Routes.Favorites,
                Routes.FavoriteSongs,
                Routes.Settings,
                Routes.SettingsAccount,
                Routes.SettingsPersonalInformation,
                Routes.SettingsAudio,
                Routes.SettingsData,
                Routes.SettingsGeneral,
                Routes.SettingsNowPlaying,
                Routes.SettingsSoundCheck,
                Routes.SettingsSongTransitions,
                Routes.SettingsAbout,
                Routes.SettingsLicenses,
                Routes.SettingsFullLicenses,
                Routes.SettingsFeedback,
                Routes.Recent,
                Routes.Downloaded,
                Routes.DownloadedAlbums,
                Routes.DownloadedArtists,
                Routes.DownloadedPlaylists,
                Routes.DownloadedSongs,
                Routes.DownloadedFavoriteSongs,
            ) +
                listOf(
                    Routes.settingsPreference(Routes.SettingsData, "data.cellularQuality"),
                    Routes.settingsPreference(Routes.SettingsData, "data.wifiQuality"),
                    Routes.settingsPreference(Routes.SettingsData, "data.downloadQuality"),
                    Routes.settingsPreference(Routes.SettingsData, "data.artworkCache"),
                    Routes.settingsPreference(Routes.SettingsData, "data.streamingCache"),
                    Routes.settingsPreference(Routes.SettingsGeneral, "general.firstScreen"),
                    Routes.settingsPreference(Routes.SettingsGeneral, "general.theme"),
                    Routes.settingsPreference(Routes.SettingsGeneral, "general.language"),
                    Routes.settingsPreference(Routes.SettingsGeneral, "general.animatedArtWifi"),
                    Routes.settingsPreference(Routes.SettingsNowPlaying, "player.plusEffect"),
                    Routes.settingsPreference(Routes.SettingsNowPlaying, "lyrics.style"),
                    Routes.settingsPreference(
                        Routes.SettingsNowPlaying,
                        "lyrics.translationLanguage",
                    ),
                    Routes.settingsPreference(Routes.SettingsNowPlaying, "lyrics.phonetics"),
                    Routes.settingsInfo(Routes.SettingsAccount, "devices"),
                    Routes.settingsInfo(Routes.SettingsAccount, "server-name"),
                    Routes.settingsInfo(Routes.SettingsAccount, "server-address"),
                    Routes.settingsInfo(Routes.SettingsPersonalInformation, "change-avatar"),
                    Routes.settingsInfo(Routes.SettingsPersonalInformation, "change-password"),
                    Routes.settingsInfo(Routes.SettingsAudio, "equalizer"),
                    Routes.settingsInfo(Routes.SettingsAudio, "decoder"),
                    Routes.settingsInfo(Routes.SettingsAudio, "spatial-audio"),
                    Routes.settingsInfo(Routes.SettingsAudio, "output"),
                ))
        }
    val localizedRouteTitles =
        routeTitleRoutes.map { route -> route to routeTitle(route, displayLocaleTag) }
    val routeTitles = remember(localizedRouteTitles) { localizedRouteTitles.toMap() }

    val menuStrings = rememberMenuStrings()
    val headerStrings =
        BellAppHeaderStrings(
            account = stringResource(Res.string.account),
            createPlaylist = stringResource(Res.string.create_playlist),
            editPins = stringResource(Res.string.edit_pins),
            editSections = stringResource(Res.string.edit_sections),
            doneEditing = stringResource(Res.string.done_editing),
            more = stringResource(Res.string.more),
            nameAscending = stringResource(Res.string.name_ascending),
            nameDescending = stringResource(Res.string.name_descending),
            playAll = stringResource(Res.string.play_all),
            resetLyricsStyle = stringResource(Res.string.settings_reset),
            settings = stringResource(Res.string.settings),
            share = stringResource(Res.string.share),
            shuffle = stringResource(Res.string.shuffle),
            sort = stringResource(Res.string.sort),
        )

    val clientPreferences = preferences
    val libraryEditing = remember(session) { LibraryEditing() }
    val collections =
        remember(session) {
            val songs = listOf(LibrarySort.Title, LibrarySort.Added, LibrarySort.Artist)
            val albums =
                listOf(
                    LibrarySort.Title,
                    LibrarySort.Added,
                    LibrarySort.LastPlayed,
                    LibrarySort.Updated,
                )
            val playlists = albums + LibrarySort.PlaylistType
            mapOf(
                Routes.Albums to LibraryCollection(albums),
                Routes.DownloadedAlbums to LibraryCollection(albums),
                Routes.Playlists to LibraryCollection(playlists, LibrarySort.PlaylistType),
                Routes.DownloadedPlaylists to
                    LibraryCollection(playlists, LibrarySort.PlaylistType),
                Routes.Songs to LibraryCollection(songs, allowsGrid = false),
                Routes.DownloadedSongs to LibraryCollection(songs, allowsGrid = false),
            )
        }
    val onRecentlyAddedLayoutChanged: (Boolean) -> Unit =
        remember(appFeatures.settingsActions) {
            { grid ->
                appFeatures.settingsActions.setPreference(
                    RecentlyAddedLayoutPreference,
                    if (grid) "grid" else "list",
                )
            }
        }
    val recentlyAddedMenu =
        libraryLayoutMenu(
            clientPreferences[RecentlyAddedLayoutPreference] != "list",
            onRecentlyAddedLayoutChanged,
        )
    // The individual menus are remembered by LibraryCollection; preserve the aggregate map too,
    // otherwise every root recomposition invalidates the header and its remembered content.
    val currentCollectionMenus =
        collections.mapValues { (_, collection) -> collection.menu() }
    val collectionMenus =
        remember(currentCollectionMenus, recentlyAddedMenu) {
            currentCollectionMenus + (Routes.Recent to recentlyAddedMenu)
        }
    val navigator = remember { NavigationViewModel(initialRoute) }
    val scope = rememberCoroutineScope()
    val navigation by navigator.state.collectAsState()
    val tab = navigation.tab.value
    val route = navigation.route
    val backStack = remember(navigation.backStack) { navigation.backStack.map { it.value } }
    val loginViewModel = appFeatures.login
    val libraryScreenState by appFeatures.libraryState.collectAsState()
    val catalogState by appFeatures.catalogState.collectAsState()
    val downloadState by appFeatures.downloadState.collectAsState()
    val downloadedLibrary =
        remember(
            downloadState.library,
            downloadState.downloaded,
            catalogState.albums,
            catalogState.songs,
            catalogState.artists,
            catalogState.playlists,
            libraryPreferences,
        ) {
            DownloadedLibrary(downloadState, catalogState, libraryPreferences)
        }
    val libraryActions = appFeatures.libraryActions
    val libraryDialogState by appFeatures.libraryDialogState.collectAsState()
    val libraryDialogActions = appFeatures.libraryDialogActions
    val homeViewModel = appFeatures.home
    val playerViewModel = appFeatures.player
    // The navigation shell deliberately observes only mini-player fields. Audio report revisions,
    // duration, mix and lyric changes are consumed by the expanded player, not by every page.
    val miniPlayerStateFlow =
        remember(playerViewModel) {
            playerViewModel.state.map { it.miniPlayerSnapshot() }.distinctUntilChanged()
        }
    val miniPlayerState by
        miniPlayerStateFlow.collectAsState(
            initial = playerViewModel.state.value.miniPlayerSnapshot()
        )
    val latestMiniPlayerState = rememberUpdatedState(miniPlayerState)
    val pagePlayerState =
        remember(
            miniPlayerState.current,
            miniPlayerState.audio.paused,
            miniPlayerState.autoMix,
            miniPlayerState.manualQueueCount,
        ) {
            BellAppPagePlayerState(
                current = miniPlayerState.current,
                paused = miniPlayerState.audio.paused,
                autoMix = miniPlayerState.autoMix,
                manualQueueCount = miniPlayerState.manualQueueCount,
            )
        }
    var listeningSheet by remember(session) { mutableStateOf(false) }
    val albumViewModel = appFeatures.album
    val creditsViewModel = appFeatures.credits
    val creditsFeatureState by appFeatures.creditsState.collectAsState()
    val searchViewModel = appFeatures.search
    val playerMotion = remember(scope) { PlayerMotion(scope) }
    val miniContentLayer = rememberGraphicsLayer()
    val playerLayer = rememberGraphicsLayer()
    val windowCorners = playerWindowCorners()
    val layoutDirection = LocalLayoutDirection.current
    val windowShape = remember(windowCorners, layoutDirection) {
        playerPanelShape(1f, windowCorners, layoutDirection)
    }
    LaunchedEffect(session) { playerMotion.settle(false) }
    val artworkNavigation = remember { ArtworkNavigation() }
    val artworkColors = remember { mutableStateMapOf<String, Color>() }
    val playerBackdrop = remember { MusicPlayerBackdropHost() }
    val detailOwners = remember(session) { mutableStateMapOf<RouteKey, AlbumDetailStateHolder>() }
    val composedDetailPages = remember(detailOwners) { mutableStateMapOf<String, Int>() }
    DisposableEffect(detailOwners) {
        onDispose { detailOwners.values.forEach(AlbumDetailStateHolder::close) }
    }
    val creditsSnapshots = remember(session) { mutableMapOf<RouteKey, CreditsState>() }
    val creditsDark = darkTheme
    val pageKey = route
    val initialDetailKey =
        navigation.backStack.lastOrNull { it.value == pageKey } ?: RouteKey(pageKey)
    val activeDetailOwner =
        if (pageKey.startsWith("album:"))
            detailOwners.getOrPut(initialDetailKey) {
                appFeatures.createAlbumDetail(initialDetailKey)
            }
        else null
    val composedDetailRoutes = composedDetailPages.keys.toSet()
    LaunchedEffect(navigation.backStack, composedDetailRoutes) {
        val retained = navigation.backStack.toSet()
        detailOwners.keys
            .filter { it !in retained && it.value !in composedDetailRoutes }
            .forEach { key ->
                detailOwners.remove(key)?.close()
            }
    }
    if (activeDetailOwner != null) {
        initialDetailKey.itemSeed?.let { activeDetailOwner.showRoute(it, initialDetailKey.offline) }
    }
    val albumDetailState =
        activeDetailOwner?.state?.collectAsState()?.value ?: AlbumDetailContentState()
    fun openDetail(item: Item, offline: Boolean) {
        creditsViewModel.accept(CreditsIntent.Close)
        val routeKey = RouteKey("album:${item.id}${if (offline) ":offline" else ""}", item, offline)
        val owner = detailOwners.getOrPut(routeKey) { appFeatures.createAlbumDetail(routeKey) }
        owner.showRoute(item, offline)
        navigator.accept(NavigationIntent.ShowDetail(routeKey.value, item, offline))
    }
    SideEffect {
        appFeatures.detailNavigation.onOpen = ::openDetail
        appFeatures.detailNavigation.currentAlbum = { activeDetailOwner?.activeAlbum }
        appFeatures.detailNavigation.onInvalidate = {
            detailOwners.values.forEach(AlbumDetailStateHolder::invalidateCache)
        }
        appFeatures.detailNavigation.onUpdateTracks = { id, favorite ->
            detailOwners.values.forEach { it.updateTracks(id, favorite) }
        }
        appFeatures.detailNavigation.onUpdateAlbum = { item ->
            detailOwners.values
                .filter { it.activeAlbum?.id == item.id }
                .forEach { it.updateAlbum(item) }
        }
        appFeatures.detailNavigation.onRefresh = { item ->
            detailOwners.entries
                .firstOrNull { it.value.activeAlbum?.id == item.id }
                ?.let { (key, owner) -> owner.showRoute(item, key.offline) }
        }
        appFeatures.detailNavigation.onClose = {
            if (pageKey.startsWith("album:") && navigation.backStack.size > 1)
                navigator.accept(NavigationIntent.Back)
        }
    }
    val creditsItem = creditsFeatureState.item
    LaunchedEffect(creditsItem?.id) {
        if (creditsItem != null) {
            val creditsRoute = "credits:${creditsItem.id}"
            if (navigator.state.value.route != creditsRoute) {
                navigator.accept(NavigationIntent.ShowDetail(creditsRoute, creditsItem, false))
            }
        }
    }
    creditsFeatureState.item?.let {
        creditsSnapshots[RouteKey("credits:${it.id}", it)] = creditsFeatureState
    }
    LaunchedEffect(pageKey, libraryEditing) {
        if (pageKey != Routes.Library) libraryEditing.close()
    }
    LaunchedEffect(pageKey, playerMotion.visible, session) {
        homeViewModel.accept(HomeIntent.SetVisible(pageKey == Routes.Home && !playerMotion.visible))
    }
    val albums =
        remember(catalogState.albums, catalogState.songs) {
            catalogState.albums.ifEmpty {
                catalogState.songs
                    .filter { !it.album.isNullOrBlank() }
                    .groupBy { it.album }
                    .map { (name, songs) ->
                        Item(
                            id = "jellify-album:$name",
                            name = name.orEmpty(),
                            type = "MusicAlbum",
                            albumArtist = songs.first().artist,
                            ticks = songs.sumOf { it.ticks },
                        )
                    }
            }
        }
    val navigate: (String) -> Unit =
        remember(navigator, creditsViewModel, albumViewModel) {
            { next ->
                creditsViewModel.accept(CreditsIntent.Close)
                navigator.accept(NavigationIntent.Navigate(next))
                albumViewModel.accept(AlbumIntent.Close)
            }
        }
    val completeSettingsSelection: (String) -> Unit =
        remember(navigator) {
            { target -> navigator.accept(NavigationIntent.PopTo(target)) }
        }
    val onNavigationBack: (String) -> Unit =
        remember(navigator, creditsViewModel, creditsSnapshots, appFeatures.credits) {
            { key ->
                if (!key.startsWith("credits:")) {
                    creditsViewModel.accept(CreditsIntent.Close)
                }
                navigator.accept(NavigationIntent.Back)
                if (key.startsWith("credits:")) {
                    creditsSnapshots[RouteKey(key)]?.item?.let(appFeatures.credits::open)
                }
            }
        }
    val onNavigationTab: (String) -> Unit =
        remember(navigator, creditsViewModel, albumViewModel) {
            { target ->
                creditsViewModel.accept(CreditsIntent.Close)
                navigator.accept(NavigationIntent.SelectTab(target))
                albumViewModel.accept(AlbumIntent.Close)
            }
        }
    val onNavigationSearch: () -> Unit = remember(navigate) { { navigate(Routes.Search) } }
    val share = rememberMusicSharer()
    val searchMenuState =
        remember(session, libraryPreferences, catalogState, downloadState) {
            catalogState.libraryMenuState(session, libraryPreferences, catalogState, downloadState)
        }
    val searchMenuActions =
        remember(appFeatures.libraryMenuActions, searchViewModel) {
            appFeatures.libraryMenuActions.copy(
                favorite = { searchViewModel.accept(SearchIntent.Favorite(it)) }
            )
        }
    val albumTracksById =
        remember(catalogState.songs) {
            lazy { catalogState.songs.groupBy { it.albumId } }
        }
    // This is a static CompositionLocal. Keep its provider value stable across playback ticks,
    // otherwise every consumer page is invalidated even though its menu inputs did not change.
    val searchResultMenu: @Composable (Item) -> List<MusicMenuAction> =
        remember(
            menuStrings,
            searchMenuState,
            searchMenuActions,
            searchViewModel,
            albumTracksById,
            share,
            session,
        ) {
            { item ->
                when (item.type) {
                    "Audio" ->
                        songMenu(
                            menuStrings,
                            searchMenuState,
                            searchMenuActions,
                            item,
                            share,
                        )
                    "MusicAlbum" -> {
                        val cached = albumTracksById.value[item.id].orEmpty()
                        val tracks by
                            produceState(cached, session, item.id, cached) {
                                value = cached.ifEmpty {
                                    searchViewModel.loadAlbumTracks(item.id)
                                }
                            }
                        collectionMenu(
                            menuStrings,
                            searchMenuState,
                            searchMenuActions,
                            item,
                            remember(tracks) {
                                tracks.sortedWith(
                                    compareBy<Item> { (it.discNumber ?: 1).coerceAtLeast(1) }
                                        .thenBy { it.number ?: Int.MAX_VALUE }
                                )
                            },
                            share,
                        )
                    }
                    "MusicArtist" ->
                        artistDetailMenu(
                            menuStrings,
                            searchMenuState,
                            searchMenuActions,
                            item,
                            share,
                        )
                    else -> emptyList()
                }
            }
        }
    val loadPlayerArtwork = remember(playerViewModel) { playerViewModel::loadArtwork }
    val playerOverlayActions =
        remember(appFeatures.libraryMenuActions, appFeatures.libraryDialogActions, share) {
            BellPlayerOverlayActions(
                libraryMenu = appFeatures.libraryMenuActions,
                share = share,
                addSongsToQueue = {
                    appFeatures.libraryDialogActions.show(LibraryDialog.AddToQueue)
                },
            )
        }
    val miniOfflineOnly = LocalMusicOffline.current && miniPlayerState.remote == null
    MusicSystemBars(
        playerMotion.pastMidpoint ||
            creditsDark ||
            Routes.isFavoriteSongs(pageKey) ||
            (albumDetailState.album != null)
    )
    when {
        session == null -> LoginScreen(loginViewModel)
        else ->
            Box {
                CompositionLocalProvider(
                    LocalMusicArtworkColors provides artworkColors,
                    LocalMusicDownloadProgress provides downloadProgress,
                    LocalMusicPlayerBackdropHost provides playerBackdrop,
                    LocalArtworkNavigation provides artworkNavigation,
                    LocalPlayerMotion provides playerMotion,
                    LocalSearchResultMenu provides searchResultMenu,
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
                            LoadPlayerArtwork(
                                playerMotion,
                                miniPlayerState.artwork,
                                miniPlayerState.current,
                                maxWidth,
                                maxHeight,
                                miniOfflineOnly,
                                loadPlayerArtwork,
                            )
                            Box(
                                Modifier.fillMaxSize()
                                    .drawWithContent {
                                        // The full player is opaque. Keep navigation state and
                                        // layout,
                                        // but do not replay its images and glass behind every
                                        // lyric frame.
                                        if (playerMotion.progress < 1f) drawContent()
                                    }
                                    .graphicsLayer {
                                        val scale = 1f - .1f * playerMotion.progress
                                        scaleX = scale
                                        scaleY = scale
                                        shape = windowShape
                                        clip = !usePlayerCanvasClip && playerMotion.visible
                                    }
                                    .clipPlayerPanel(enabled = { playerMotion.visible }) { windowShape }
                                    .onGloballyPositioned {
                                        playerMotion.navigationCoordinates = it
                                    }
                            ) {
                                val pageContext =
                                    remember(
                                        catalogState,
                                        downloadState,
                                        downloadedLibrary,
                                        session,
                                        libraryPreferences,
                                        pageKey,
                                        route,
                                        detailOwners,
                                        creditsSnapshots,
                                        creditsFeatureState,
                                        appFeatures,
                                        libraryScreenState,
                                        libraryEditing,
                                        collections,
                                        albums,
                                        clientPreferences,
                                        displayLocaleTag,
                                        creditsDark,
                                        menuStrings,
                                        share,
                                        navigate,
                                        completeSettingsSelection,
                                        playerMotion,
                                        pagePlayerState,
                                    ) {
                                        BellAppPageContext(
                                            catalogState = catalogState,
                                            downloadState = downloadState,
                                            downloadedLibrary = downloadedLibrary,
                                            session = session,
                                            libraryPreferences = libraryPreferences,
                                            pageKey = pageKey,
                                            route = route,
                                            detailOwners = detailOwners,
                                            creditsSnapshots = creditsSnapshots,
                                            creditsState = creditsFeatureState,
                                            appFeatures = appFeatures,
                                            libraryScreenState = libraryScreenState,
                                            libraryEditing = libraryEditing,
                                            collections = collections,
                                            albums = albums,
                                            clientPreferences = clientPreferences,
                                            displayLocaleTag = displayLocaleTag,
                                            creditsDark = creditsDark,
                                            menuStrings = menuStrings,
                                            share = share,
                                            navigate = navigate,
                                            completeSettingsSelection = completeSettingsSelection,
                                            playerMotion = playerMotion,
                                            playerState = pagePlayerState,
                                        )
                                    }
                                val localizedMixTitles =
                                    detailOwners.mapNotNull { (detailKey, owner) ->
                                        val album = owner.state.value.album
                                        if (album?.type == "Mix") {
                                            detailKey to
                                                stringResource(Res.string.mix_title, album.name)
                                        } else null
                                    }
                                val mixTitles = remember(localizedMixTitles) {
                                    localizedMixTitles.toMap()
                                }
                                val headerContext =
                                    remember(
                                        catalogState,
                                        downloadState,
                                        downloadedLibrary,
                                        session,
                                        libraryPreferences,
                                        detailOwners,
                                        creditsSnapshots,
                                        routeTitles,
                                        mixTitles,
                                        collectionMenus,
                                        libraryEditing,
                                        appFeatures,
                                        menuStrings,
                                        share,
                                        navigate,
                                        displayLocaleTag,
                                        creditsDark,
                                        headerStrings,
                                    ) {
                                        BellAppHeaderContext(
                                            catalogState = catalogState,
                                            downloadState = downloadState,
                                            downloadedLibrary = downloadedLibrary,
                                            session = session,
                                            libraryPreferences = libraryPreferences,
                                            detailOwners = detailOwners,
                                            creditsSnapshots = creditsSnapshots,
                                            routeTitles = routeTitles,
                                            mixTitles = mixTitles,
                                            collectionMenus = collectionMenus,
                                            libraryEditing = libraryEditing,
                                            appFeatures = appFeatures,
                                            menuStrings = menuStrings,
                                            share = share,
                                            navigate = navigate,
                                            displayLocaleTag = displayLocaleTag,
                                            creditsDark = creditsDark,
                                            strings = headerStrings,
                                        )
                                    }
                                val headerContent = remember(headerContext) {
                                    { key: String -> BellAppHeader(key, headerContext) }
                                }
                                val backgroundContent: @Composable (String) -> Unit =
                                    remember(
                                        detailOwners,
                                        artworkNavigation,
                                        creditsDark,
                                        albumDetailState,
                                        albumViewModel,
                                        libraryActions,
                                    ) {
                                        { key ->
                                            val detail = detailOwners[RouteKey(key)]?.state?.value
                                            val detailAlbum = detail?.album
                                            val albumColor =
                                                if (key.startsWith("album:")) {
                                                    artworkNavigation.origins[
                                                            key.removePrefix("album:")
                                                                .removeSuffix(":offline")
                                                        ]?.backgroundColor
                                                } else null
                                            CompositionLocalProvider(
                                                LocalMusicOffline provides
                                                    (detail?.offline ?: false)
                                            ) {
                                                if (key.startsWith("credits:"))
                                                    Box(
                                                        Modifier.fillMaxSize().background(
                                                            if (creditsDark) Color.Black
                                                            else Color(0xFFF2F2F7)
                                                        )
                                                    )
                                                else if (Routes.isFavoriteSongs(key))
                                                    MusicArtworkBackdrop()
                                                else if (albumColor != null)
                                                    MusicArtworkBackdrop(
                                                        albumColor,
                                                        animateColorChanges = false,
                                                    )
                                                else if (
                                                    key.startsWith("album:") && detailAlbum != null
                                                )
                                                    AmbientArtwork(
                                                        albumViewModel.state
                                                            .collectAsStateWhile(
                                                                LocalMusicPageActive.current
                                                            )
                                                            .value.artwork,
                                                        detailAlbum,
                                                        detail.offline,
                                                        libraryActions.loadArtwork,
                                                        albumViewModel::loadArtworkPixels,
                                                        animateColorChanges = false,
                                                    )
                                                else if (key.startsWith("album:"))
                                                    MusicArtworkBackdrop(animateColorChanges = false)
                                                else
                                                    Box(
                                                        Modifier.fillMaxSize().background(
                                                            if (creditsDark) Color.Black
                                                            else Color.White
                                                        )
                                                    )
                                            }
                                        }
                                    }
                                val pageContent: @Composable (String) -> Unit =
                                    remember(pageContext, composedDetailPages) {
                                        { pageName ->
                                            if (pageName.startsWith("album:")) {
                                                // Navigation keeps the outgoing page composed during
                                                // its exit.
                                                DisposableEffect(composedDetailPages, pageName) {
                                                    composedDetailPages[pageName] =
                                                        (composedDetailPages[pageName] ?: 0) + 1
                                                    onDispose {
                                                        val remaining =
                                                            composedDetailPages.getValue(pageName) - 1
                                                        if (remaining == 0) {
                                                            composedDetailPages.remove(pageName)
                                                        } else {
                                                            composedDetailPages[pageName] = remaining
                                                        }
                                                    }
                                                }
                                            }
                                            BellAppPageContent(pageName, pageContext)
                                        }
                                    }
                                val miniPlayerContent: @Composable () -> Unit =
                                    remember(
                                        latestMiniPlayerState,
                                        playerViewModel,
                                        menuStrings,
                                        searchMenuState,
                                        appFeatures,
                                        share,
                                        playerMotion,
                                        miniContentLayer,
                                        miniOfflineOnly,
                                        tabletMode,
                                        heightPx,
                                        velocityThreshold,
                                    ) {
                                        {
                                            val miniState = latestMiniPlayerState.value
                                            CompositionLocalProvider(
                                                LocalPlayerArtworkRole provides
                                                    PlayerArtworkRole.Mini,
                                                LocalMusicOffline provides miniOfflineOnly,
                                            ) {
                                                MusicMiniPlayer(
                                                    state = miniState,
                                                    viewModel = playerViewModel,
                                                    trackMenu = { item ->
                                                        songMenu(
                                                            menuStrings,
                                                            searchMenuState,
                                                            appFeatures.libraryMenuActions,
                                                            item,
                                                            share,
                                                            leavePlayer = {
                                                                if (
                                                                    latestMiniPlayerState.value.current !=
                                                                        null
                                                                ) {
                                                                    playerMotion.settle(true)
                                                                }
                                                            },
                                                            offlineOnly = miniOfflineOnly,
                                                        )
                                                    },
                                                    modifier =
                                                        Modifier.onGloballyPositioned(
                                                                playerMotion::updateMiniBounds
                                                            )
                                                            .bellUiTrace("MiniPlayer")
                                                            .drawWithContent {
                                                                if (
                                                                    playerMotion.showMiniTransitionContent
                                                                ) {
                                                                    drawContent()
                                                                }
                                                            }
                                                            .then(
                                                                if (miniState.current != null)
                                                                    Modifier.playerDrag(
                                                                        playerMotion,
                                                                        heightPx,
                                                                        velocityThreshold,
                                                                    )
                                                                else Modifier
                                                            ),
                                                    transitionContent =
                                                        Modifier.recordMiniPlayerContent(
                                                            miniContentLayer
                                                        ) {
                                                            playerMotion.inProgress &&
                                                                playerMotion.showMiniTransitionContent
                                                        },
                                                    tabletMode = tabletMode,
                                                    onPanel = { panel ->
                                                        playerViewModel.accept(
                                                            PlayerIntent.SelectPanel(panel)
                                                        )
                                                        playerViewModel.accept(
                                                            PlayerIntent.RevealControls
                                                        )
                                                        playerMotion.settle(true)
                                                    },
                                                ) {
                                                    if (miniState.current != null)
                                                        playerMotion.settle(true)
                                                }
                                            }
                                        }
                                    }
                                val sidebar =
                                    remember(
                                        libraryPreferences.pins,
                                        libraryPreferences.sections,
                                        miniPlayerState.artwork,
                                        libraryActions,
                                        session,
                                        catalogState.userImageTag,
                                    ) {
                                        BellSidebar(
                                            pins = libraryPreferences.pins,
                                            sections = libraryPreferences.sections,
                                            artwork = miniPlayerState.artwork,
                                            actions = libraryActions,
                                            accountName = session.user.name,
                                            avatarUrl =
                                                appFeatures.accountAvatar(
                                                    session,
                                                    catalogState.userImageTag,
                                                ),
                                            navigate = navigate,
                                        )
                                    }
                                MusicNavigationHost(
                                    route = pageKey,
                                    backStack = backStack,
                                    selectedTab = tab,
                                    searchModel = searchViewModel,
                                    header = headerContent,
                                    onBack = onNavigationBack,
                                    onTab = onNavigationTab,
                                    onSearch = onNavigationSearch,
                                    background = backgroundContent,
                                    miniPlayer = miniPlayerContent,
                                    sidebar = sidebar,
                                    content = pageContent,
                                )
                            }
                            BellPlayerOverlay(
                                state =
                                    BellPlayerOverlayState(
                                        session = session,
                                        menu = searchMenuState,
                                        offlineOnly = miniOfflineOnly,
                                    ),
                                actions = playerOverlayActions,
                                strings = menuStrings,
                                viewModel = playerViewModel,
                                motion = playerMotion,
                                heightPx = heightPx,
                                velocityThreshold = velocityThreshold,
                                miniContentLayer = miniContentLayer,
                                playerLayer = playerLayer,
                                windowCorners = windowCorners,
                                listeningSheetVisible = listeningSheet,
                                onShowListeningSheet = { listeningSheet = true },
                            )
                            ListeningGroupsSheet(
                                miniPlayerState.listening,
                                miniPlayerState.currentUserName,
                                miniPlayerState.currentUserId,
                                playerViewModel,
                                visible = listeningSheet,
                            ) {
                                listeningSheet = false
                            }
                            BellBackHandler(
                                pageKey == Routes.Library && libraryEditing.mode != null
                            ) {
                                libraryEditing.finish(libraryActions)
                            }
                            BellBackHandler(playerMotion.visible) {
                                playerMotion.settle(false)
                            }
                            CompositionLocalProvider(
                                LocalMusicDark provides playerMotion.pastMidpoint
                            ) {
                                MusicLibraryDialog(libraryDialogState, libraryDialogActions)
                            }
                            MusicQueueNotice(
                                appFeatures.nextQueueNotice,
                                Modifier.align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 190.dp),
                            )
                            if (
                                catalogState.error != null &&
                                    !Routes.isDownloaded(route) &&
                                    !albumDetailState.offline
                            )
                                Box(
                                    Modifier.align(Alignment.TopCenter)
                                        .statusBarsPadding()
                                        .padding(20.dp)
                                        .clip(musicShape(12.dp))
                                        .background(Color(0xFFFFE8EC))
                                        .clickable { libraryActions.clearError() }
                                        .padding(12.dp)
                                ) {
                                    MusicText(
                                        catalogState.error?.displayText().orEmpty(),
                                        14,
                                        MusicAccent,
                                        lines = 3,
                                    )
                                }
                        }
                    }
                }
            }
    }
}
