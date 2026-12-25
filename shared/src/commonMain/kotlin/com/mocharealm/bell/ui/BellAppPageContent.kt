// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.error
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.resources.share
import com.mocharealm.bell.resources.songs
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.artistChoices
import com.mocharealm.bell.ui.composables.songMenu
import com.mocharealm.bell.ui.nav.PlayerMotion
import com.mocharealm.bell.ui.nav.RouteKey
import com.mocharealm.bell.ui.nav.Routes
import com.mocharealm.bell.ui.nav.LocalMusicPageActive
import com.mocharealm.bell.ui.nav.routeTitle
import com.mocharealm.bell.ui.screen.album.AlbumDetailContentState
import com.mocharealm.bell.ui.screen.album.AlbumDetailStateHolder
import com.mocharealm.bell.ui.screen.album.AlbumLyricsShare
import com.mocharealm.bell.ui.screen.album.AlbumLyricsShareRequest
import com.mocharealm.bell.ui.screen.album.AlbumScreen
import com.mocharealm.bell.ui.screen.album.AlbumState
import com.mocharealm.bell.ui.screen.albums.AlbumsScreen
import com.mocharealm.bell.ui.screen.albums.RecentlyAddedScreen
import com.mocharealm.bell.ui.screen.artist.ArtistScreen
import com.mocharealm.bell.ui.screen.artists.ArtistsScreen
import com.mocharealm.bell.ui.screen.credits.CreditsScreen
import com.mocharealm.bell.ui.screen.credits.CreditsState
import com.mocharealm.bell.ui.screen.downloaded.DownloadState
import com.mocharealm.bell.ui.screen.downloaded.DownloadedScreen
import com.mocharealm.bell.ui.screen.home.HomeScreen
import com.mocharealm.bell.ui.screen.library.LibraryEditing
import com.mocharealm.bell.ui.screen.library.LibraryFeatureState
import com.mocharealm.bell.ui.screen.library.LibraryPreferencesUiState
import com.mocharealm.bell.ui.screen.library.LibraryScreen
import com.mocharealm.bell.ui.screen.library.LibraryScreenState
import com.mocharealm.bell.ui.screen.library.composables.LibraryCollection
import com.mocharealm.bell.ui.screen.library.composables.RecentlyAddedLayoutPreference
import com.mocharealm.bell.ui.screen.player.PlayerIntent
import com.mocharealm.bell.ui.screen.player.collectAsStateWhile
import com.mocharealm.bell.ui.screen.player.PlayerPanel
import com.mocharealm.bell.ui.screen.playlists.PlaylistsScreen
import com.mocharealm.bell.ui.screen.search.SearchScreen
import com.mocharealm.bell.ui.screen.settings.SettingsScreen
import com.mocharealm.bell.ui.screen.settings.SettingsScreenState
import com.mocharealm.bell.ui.screen.songs.SongsScreen
import com.mocharealm.bell.ui.screen.songs.SongsScreenActions
import com.mocharealm.bell.ui.screen.songs.SongsScreenState
import com.mocharealm.bell.ui.utils.BellStrings
import com.mocharealm.bell.ui.utils.DownloadedLibrary
import com.mocharealm.bell.ui.utils.LocalMusicOffline

internal data class BellAppPagePlayerState(
    val current: Item?,
    val paused: Boolean,
    val autoMix: Boolean,
    val manualQueueCount: Int,
)

internal data class BellAppPageContext(
    val catalogState: LibraryFeatureState,
    val downloadState: DownloadState,
    val downloadedLibrary: DownloadedLibrary,
    val session: Session?,
    val libraryPreferences: LibraryPreferencesUiState,
    val pageKey: String,
    val route: String,
    val detailOwners: Map<RouteKey, AlbumDetailStateHolder>,
    val creditsSnapshots: Map<RouteKey, CreditsState>,
    val creditsState: CreditsState,
    val appFeatures: BellAppFeatures,
    val libraryScreenState: LibraryScreenState,
    val libraryEditing: LibraryEditing,
    val collections: Map<String, LibraryCollection>,
    val albums: List<Item>,
    val clientPreferences: Map<String, String>,
    val displayLocaleTag: String,
    val creditsDark: Boolean,
    val menuStrings: BellStrings,
    val share: (String) -> Unit,
    val navigate: (String) -> Unit,
    val completeSettingsSelection: (String) -> Unit,
    val playerMotion: PlayerMotion,
    val playerState: BellAppPagePlayerState,
)

@Composable
internal fun BellAppPageContent(key: String, context: BellAppPageContext) {
    val catalogState = context.catalogState
    val downloadState = context.downloadState
    val session = context.session
    val libraryPreferences = context.libraryPreferences
    val pageKey = context.pageKey
    val route = context.route
    val detailOwners = context.detailOwners
    val creditsSnapshots = context.creditsSnapshots
    val appFeatures = context.appFeatures
    val libraryScreenState = context.libraryScreenState
    val libraryEditing = context.libraryEditing
    val collections = context.collections
    val albums = context.albums
    val clientPreferences = context.clientPreferences
    val displayLocaleTag = context.displayLocaleTag
    val creditsDark = context.creditsDark
    val menuStrings = context.menuStrings
    val share = context.share
    val navigate = context.navigate
    val playerMotion = context.playerMotion
    val playerState = context.playerState
    val pageActive = LocalMusicPageActive.current
    val libraryActions = appFeatures.libraryActions
    val albumViewModel = appFeatures.album
    val playlistsViewModel = appFeatures.playlists
    val artistViewModel = appFeatures.artist
    val creditsViewModel = appFeatures.credits
    val creditsFeatureState = context.creditsState
    val artistsViewModel = appFeatures.artists
    val homeViewModel = appFeatures.home
    val playerViewModel = appFeatures.player
    val searchViewModel = appFeatures.search
    val routeDetailState = detailOwners[RouteKey(key)]?.state?.value ?: AlbumDetailContentState()
    val rawCreditsState =
        if (key == pageKey) creditsFeatureState
        else creditsSnapshots[RouteKey(key)] ?: creditsFeatureState
    val offline = Routes.isDownloaded(key) || routeDetailState.offline
    val pageLibraryPreferences =
        if (offline) context.downloadedLibrary.preferences else libraryPreferences
    val pageCatalog =
        if (offline) context.downloadedLibrary.catalog
        else
            com.mocharealm.bell.domain.repository.SavedLibrary(
                albums = catalogState.albums,
                songs = catalogState.songs,
                playlists = catalogState.playlists,
                artists = catalogState.artists,
                latest = catalogState.latest,
            )
    val routeAlbum = routeDetailState.album
    val favoriteSongs = Routes.isFavoriteSongs(key)
    val libraryPageState =
        libraryScreenState.copy(
            pins = pageLibraryPreferences.pins,
            latest =
                if (offline) {
                    remember(pageCatalog.albums) {
                        pageCatalog.albums.sortedByDescending { it.created }
                    }
                } else libraryScreenState.latest,
            error = catalogState.error,
            librarySections = pageLibraryPreferences.sections,
            artwork =
                catalogState.musicArtworkState(
                    libraryScreenState.artwork.sessionRevision,
                    session,
                ),
        )
    val albumPageState =
        if (
            favoriteSongs ||
                (key.startsWith("album:") && routeAlbum != null && routeAlbum.type != "MusicArtist")
        ) {
            val albumFeatureState = albumViewModel.state.collectAsStateWhile(pageActive).value
            AlbumState(
                album = routeAlbum,
                albumSongs = routeDetailState.tracks,
                songs = albumFeatureState.songs,
                downloading = downloadState.downloading,
                downloaded = downloadState.downloaded,
                downloadedCollections = downloadState.collections,
                manualQueueCount = playerState.manualQueueCount,
                mayDelete = catalogState.policy.delete,
                artistChoices =
                    routeAlbum
                        ?.let {
                            artistChoices(
                                it,
                                catalogState.libraryMenuState(
                                    session,
                                    pageLibraryPreferences,
                                    catalogState,
                                    downloadState,
                                ),
                                true,
                                offline,
                            )
                        }
                        .orEmpty(),
                artwork = albumFeatureState.artwork,
            )
        } else null
    val pageRoute = if (key.startsWith("album:")) route else key
    LaunchedEffect(pageRoute, session) {
        if (
            (pageRoute == Routes.Settings || pageRoute.startsWith("route:settings/")) &&
                session != null &&
                session.serverName.isBlank()
        )
            appFeatures.refreshServerName()
    }
    CompositionLocalProvider(
        LocalMusicOffline provides offline,
        LocalMusicDark provides
            (creditsDark ||
                Routes.isFavoriteSongs(key) ||
                (key.startsWith("album:") && routeAlbum?.type != "MusicArtist")),
    ) {
        when {
            key.startsWith("credits:") -> {
                val creditsPageState =
                    if (key == pageKey) creditsFeatureState
                    else
                        CreditsState(
                            item = rawCreditsState.item,
                            document = rawCreditsState.document,
                            loading = rawCreditsState.loading,
                            currentId = playerState.current?.id,
                            paused = playerState.paused,
                            artwork =
                                catalogState.musicArtworkState(
                                    creditsFeatureState.artwork.sessionRevision,
                                    session,
                                ),
                        )
                CreditsScreen(
                    creditsPageState,
                    creditsViewModel,
                ) {
                    if (playerViewModel.presentation.value.panel != PlayerPanel.Lyrics)
                        playerViewModel.accept(PlayerIntent.SelectPanel(PlayerPanel.Lyrics))
                    playerViewModel.accept(PlayerIntent.RevealControls)
                    playerMotion.settle(true)
                }
            }
            key.startsWith("album:") && routeAlbum?.type == "MusicArtist" -> {
                val artistPageState =
                    artistViewModel.state
                        .collectAsStateWhile(pageActive)
                        .value
                        .copy(
                            artist = routeAlbum,
                            albums = routeDetailState.artistAlbums,
                            songs = routeDetailState.tracks,
                            downloaded = downloadState.downloaded,
                        )
                ArtistScreen(
                    artistPageState,
                    artistViewModel,
                ) { item ->
                    songMenu(
                        menuStrings,
                        catalogState.libraryMenuState(
                            session,
                            pageLibraryPreferences,
                            catalogState,
                            downloadState,
                        ),
                        appFeatures.libraryMenuActions,
                        item,
                        share,
                        offlineOnly = offline,
                    )
                }
            }
            albumPageState != null -> {
                var lyricsShare by
                    remember(key, pageKey, session, offline) {
                        mutableStateOf<AlbumLyricsShareRequest?>(null)
                    }
                AlbumScreen(
                    albumPageState,
                    albumViewModel,
                    trackMenu = { item ->
                        songMenu(
                            menuStrings,
                            catalogState.libraryMenuState(
                                session,
                                pageLibraryPreferences,
                                catalogState,
                                downloadState,
                            ),
                            appFeatures.libraryMenuActions,
                            item,
                            share,
                            onShareLyrics =
                                if (session != null && key == pageKey) {
                                    { lyricsShare = AlbumLyricsShareRequest(item) }
                                } else null,
                            offlineOnly = offline,
                        )
                    },
                    favoriteSongs = favoriteSongs,
                )
                if (session != null) {
                    lyricsShare?.let { request ->
                        key(request) {
                            AlbumLyricsShare(
                                item = request.item,
                                session = session,
                                offlineOnly = offline,
                                artwork = albumPageState.artwork,
                                viewModel = albumViewModel,
                                share = share,
                            )
                        }
                    }
                }
            }
            pageRoute == Routes.Library ->
                LibraryScreen(
                    libraryPageState,
                    libraryActions,
                    navigate,
                    editing = libraryEditing,
                )
            pageRoute == Routes.Recent ->
                RecentlyAddedScreen(
                    artworkState = libraryPageState.artwork,
                    actions = libraryActions,
                    albums = libraryPageState.latest,
                    grid = clientPreferences[RecentlyAddedLayoutPreference] != "list",
                )
            pageRoute == Routes.Downloaded ->
                DownloadedScreen(
                    libraryPageState,
                    libraryActions,
                    navigate,
                )
            pageRoute == Routes.Albums || pageRoute == Routes.DownloadedAlbums ->
                AlbumsScreen(
                    artworkState = libraryPageState.artwork,
                    actions = libraryActions,
                    albums = if (offline) pageCatalog.albums else albums,
                    collection = collections.getValue(pageRoute),
                )
            pageRoute == Routes.Playlists || pageRoute == Routes.DownloadedPlaylists ->
                PlaylistsScreen(
                    playlistsViewModel.state
                        .collectAsStateWhile(pageActive)
                        .value
                        .copy(playlists = pageCatalog.playlists),
                    {
                        navigate(if (offline) Routes.Downloaded else Routes.Library)
                    },
                    collections.getValue(pageRoute),
                    {
                        navigate(if (offline) Routes.downloaded(it) else it)
                    },
                    playlistsViewModel,
                )
            pageRoute == Routes.Artists || pageRoute == Routes.DownloadedArtists ->
                ArtistsScreen(artistsViewModel)
            pageRoute == Routes.Search -> SearchScreen(searchViewModel)
            pageRoute == Routes.Settings || pageRoute.startsWith("route:settings/") ->
                SettingsScreen(
                    state =
                        SettingsScreenState(
                            preferences = clientPreferences,
                            name = session?.user?.name.orEmpty(),
                            serverName = session?.serverName.orEmpty(),
                            server = session?.server.orEmpty(),
                            avatarUrl =
                                remember(
                                    session,
                                    catalogState.userImageTag,
                                ) {
                                    session?.let {
                                        appFeatures.accountAvatar(
                                            it,
                                            catalogState.userImageTag,
                                        )
                                    }
                                },
                            autoMix = playerState.autoMix,
                            currentItem = playerState.current,
                            artwork =
                                catalogState.musicArtworkState(
                                    libraryScreenState.artwork.sessionRevision,
                                    session,
                                ),
                            sessionAvailable = session != null,
                            canManageDevices = catalogState.policy.admin,
                            mediaRevision = downloadState.mediaRevision,
                            sessionRevision = libraryScreenState.artwork.sessionRevision,
                        ),
                    actions = appFeatures.settingsActions,
                    pageRoute,
                    navigate,
                    context.completeSettingsSelection,
                )
            pageRoute == Routes.Home ->
                HomeScreen(
                    routeTitle(pageRoute, displayLocaleTag),
                    homeViewModel,
                )
            else -> {
                val songs =
                    remember(pageCatalog.songs, pageRoute) {
                        when {
                            pageRoute.startsWith(Routes.ArtistPrefix) ->
                                pageCatalog.songs.filter {
                                    pageRoute.removePrefix(Routes.ArtistPrefix) in it.artists
                                }
                            else -> pageCatalog.songs
                        }
                    }
                SongsScreen(
                    state =
                        SongsScreenState(
                            artwork =
                                catalogState.musicArtworkState(
                                    libraryScreenState.artwork.sessionRevision,
                                    session,
                                ),
                            downloaded = downloadState.downloaded,
                            manualQueueCount = playerState.manualQueueCount,
                            mayDelete = catalogState.policy.delete,
                        ),
                    actions =
                        SongsScreenActions(
                            play = { items, index ->
                                playerViewModel.accept(
                                    PlayerIntent.Play(
                                        items,
                                        index,
                                    )
                                )
                            },
                            playNext = {
                                playerViewModel.accept(PlayerIntent.PlayNext(it))
                            },
                            playLast = {
                                playerViewModel.accept(PlayerIntent.Enqueue(it))
                            },
                            download = {
                                appFeatures.libraryMenuActions.download(it, emptyList())
                            },
                            delete = {
                                appFeatures.libraryDialogActions.show(LibraryDialog.Delete(it))
                            },
                            loadArtwork = libraryActions.loadArtwork,
                        ),
                    songs = collections[pageRoute]?.sorted(songs) ?: songs,
                    routeTitle(
                        pageRoute.removePrefix(Routes.ArtistPrefix),
                        displayLocaleTag,
                    ),
                    back = null,
                    trackMenu = { item ->
                        songMenu(
                            menuStrings,
                            catalogState.libraryMenuState(
                                session,
                                pageLibraryPreferences,
                                catalogState,
                            ),
                            appFeatures.libraryMenuActions,
                            item,
                            share,
                            offlineOnly = offline,
                        )
                    },
                )
            }
        }
    }
}
