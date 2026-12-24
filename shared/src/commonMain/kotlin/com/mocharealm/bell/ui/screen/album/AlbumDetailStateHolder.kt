// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.album

import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.PlaylistInfo
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.domain.model.ServerProtocol
import com.mocharealm.bell.domain.repository.BellRepositories
import com.mocharealm.bell.domain.repository.LocalMediaLibrary
import com.mocharealm.bell.domain.repository.SavedLibrary
import com.mocharealm.bell.domain.time.monotonicMillis
import com.mocharealm.bell.ui.mvi.FeatureViewModel
import com.mocharealm.bell.ui.screen.library.FavoriteDetailPort
import com.mocharealm.bell.ui.screen.library.LibraryFeatureState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AlbumDetailIntent {
    data class Show(val item: Item, val offline: Boolean) : AlbumDetailIntent
}

data class AlbumDetailContentState(
    val album: Item? = null,
    val tracks: List<Item> = emptyList(),
    val artistAlbums: List<Item> = emptyList(),
    val playlistInfo: PlaylistInfo? = null,
    val offline: Boolean = false,
)

/** Owns the active album, artist, playlist, or favorite-songs detail content. */
class AlbumDetailStateHolder(
    private val activeSession: StateFlow<Session?>,
    private val repositories: BellRepositories,
    private val media: LocalMediaLibrary,
    private val library: StateFlow<LibraryFeatureState>,
    routeSeed: Item? = null,
    routeOffline: Boolean = false,
) : FeatureViewModel<AlbumDetailIntent>(), FavoriteDetailPort {
    private data class CachedPage(val album: Item, val tracks: List<Item>, val at: Long)

    private val mutableState =
        MutableStateFlow(AlbumDetailContentState(album = routeSeed, offline = routeOffline))
    val state = mutableState.asStateFlow()
    override val activeAlbum: Item?
        get() = state.value.album

    private var requestId = 0L
    private var routeJob: Job? = null
    private var currentRouteSeed: Pair<Item, Boolean>? = null
    private val pages = mutableMapOf<Pair<Session, String>, CachedPage>()

    init {
        scope.launch { library.collect { pages.clear() } }
        if (routeSeed != null) showRoute(routeSeed, routeOffline)
    }

    override fun accept(intent: AlbumDetailIntent) {
        when (intent) {
            is AlbumDetailIntent.Show -> showRoute(intent.item, intent.offline)
        }
    }

    fun showRoute(item: Item, offlineOnly: Boolean) {
        val seed = item to offlineOnly
        if (currentRouteSeed == seed) return
        currentRouteSeed = seed
        if (state.value.album?.id != item.id || state.value.offline != offlineOnly)
            show(item, offline = offlineOnly)
        routeJob?.cancel()
        routeJob = scope.launch { open(item, offlineOnly) }
    }

    fun show(
        album: Item,
        tracks: List<Item> = emptyList(),
        artistAlbums: List<Item> = emptyList(),
        playlistInfo: PlaylistInfo? = null,
        offline: Boolean = false,
    ) = mutableState.update {
        it.copy(
            album = album,
            tracks = tracks,
            artistAlbums = artistAlbums,
            playlistInfo = playlistInfo,
            offline = offline,
        )
    }

    fun updateContent(
        tracks: List<Item>? = null,
        artistAlbums: List<Item>? = null,
        playlistInfo: PlaylistInfo? = null,
        album: Item? = null,
    ) = mutableState.update { current ->
        current.copy(
            album = album ?: current.album,
            tracks = tracks ?: current.tracks,
            artistAlbums = artistAlbums ?: current.artistAlbums,
            playlistInfo = playlistInfo ?: current.playlistInfo,
        )
    }

    override fun updateAlbum(album: Item) = mutableState.update { it.copy(album = album) }

    override fun updateTracks(id: String, favorite: Boolean) = mutableState.update { current ->
        fun List<Item>.updated() = map { item ->
            if (item.id == id) item.copy(userData = item.userData.copy(favorite = favorite))
            else item
        }
        current.copy(
            tracks = current.tracks.updated(),
            artistAlbums = current.artistAlbums.updated(),
        )
    }

    /** Loads detail data while keeping cache and stale request policy inside its route owner. */
    suspend fun open(item: Item, offlineOnly: Boolean = false) {
        val request = ++requestId
        val session = requireNotNull(activeSession.value)

        // Device catalog entries are already indexed by MediaStore. Avoid probing the
        // server-oriented LocalMediaLibrary cache/disk path when opening local albums.
        if (session.protocol == ServerProtocol.Device) {
            val cached =
                pages[session to item.id]?.takeIf { monotonicMillis() - it.at < 300_000 }
            when (item.type) {
                "MusicAlbum" -> {
                    if (cached != null) {
                        show(cached.album, cached.tracks)
                        return
                    }
                    coroutineScope {
                        val album =
                            async { optional(item) { repositories.catalog.item(session, item.id) } }
                        val tracks =
                            async { repositories.catalog.items(session, "Audio", parent = item.id) }
                        val resolvedAlbum = album.await()
                        val resolvedTracks = tracks.await()
                        if (request == requestId && activeSession.value == session) {
                            if (pages.size >= 24) pages.remove(pages.keys.first())
                            pages[session to item.id] =
                                CachedPage(resolvedAlbum, resolvedTracks, monotonicMillis())
                            show(resolvedAlbum, resolvedTracks)
                        }
                    }
                    return
                }
                "MusicArtist" -> {
                    coroutineScope {
                        val tracks =
                            async { repositories.catalog.items(session, "Audio", parent = item.id) }
                        val albums = async {
                            repositories.catalog.query(
                                session, "MusicAlbum", "PremiereDate", true, 500,
                                extra = mapOf("ArtistIds" to item.id),
                            )
                        }
                        val songs = tracks.await()
                        val artistAlbums = albums.await()
                        if (request == requestId && activeSession.value == session) {
                            if (pages.size >= 24) pages.remove(pages.keys.first())
                            pages[session to item.id] = CachedPage(item, songs, monotonicMillis())
                            show(item, songs, artistAlbums)
                        }
                    }
                    return
                }
                else -> {
                    if (request == requestId && activeSession.value == session) show(item)
                    return
                }
            }
        }

        if (offlineOnly) {
            val catalog = media.offlineLibrary(session) ?: SavedLibrary()
            val album = media.item(session, item.id) ?: item
            val ids = catalog.songs.map { it.id }.toSet()
            val tracks =
                if (item.type == "MusicArtist")
                    catalog.songs.filter { song ->
                        song.artistItems.any { it.id == item.id } ||
                            item.name in song.artists ||
                            song.albumArtist == item.name
                    }
                else
                    (media.tracks(session, item.id)
                            ?: catalog.songs.filter { it.albumId == item.id })
                        .filter { it.id in ids }
            val albums =
                if (item.type == "MusicArtist") {
                    val trackAlbumIds = tracks.mapNotNullTo(hashSetOf()) { it.albumId }
                    catalog.albums.filter { album ->
                        album.albumArtists.any { it.id == item.id } ||
                            album.albumArtist == item.name ||
                            album.id in trackAlbumIds
                    }
                } else emptyList()
            if (request == requestId && activeSession.value == session)
                show(album, tracks, albums, offline = true)
            return
        }

        val cached = pages[session to item.id]?.takeIf { monotonicMillis() - it.at < 300_000 }
        val knownTracks =
            cached?.tracks
                ?: if (item.type == "MusicAlbum")
                    withContext(Dispatchers.Default) {
                        library.value.songs.filter { it.albumId == item.id }
                    }
                else emptyList()
        if (request != requestId || activeSession.value != session) return
        show(cached?.album ?: item, knownTracks)
        if (cached != null && item.type == "MusicAlbum") return

        if (item.type == "MusicArtist") {
            coroutineScope {
                val detailed = async {
                    optional(cached?.album ?: item) { repositories.catalog.item(session, item.id) }
                }
                val songs = async {
                    try {
                        repositories.catalog.query(
                            session,
                            "Audio",
                            "PlayCount",
                            true,
                            500,
                            extra = mapOf("ArtistIds" to item.id),
                        )
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        media.tracks(session, item.id) ?: throw error
                    }
                }
                val albums = async {
                    repositories.catalog.query(
                        session,
                        "MusicAlbum",
                        "PremiereDate",
                        true,
                        500,
                        extra = mapOf("ArtistIds" to item.id),
                    )
                }
                val artist = detailed.await()
                if (request != requestId || activeSession.value != session) return@coroutineScope
                val shownFavorite = state.value.album?.userData?.favorite
                val seedFavorite = (cached?.album ?: item).userData.favorite
                updateContent(
                    album =
                        if (shownFavorite != null && shownFavorite != seedFavorite)
                            artist.copy(userData = artist.userData.copy(favorite = shownFavorite))
                        else artist
                )
                val tracks = songs.await()
                val artistAlbums = albums.await()
                if (request == requestId && activeSession.value == session) {
                    val shown = state.value.album ?: artist
                    if (pages.size >= 24) pages.remove(pages.keys.first())
                    pages[session to item.id] = CachedPage(shown, tracks, monotonicMillis())
                    updateContent(tracks = tracks, artistAlbums = artistAlbums)
                }
            }
            return
        }

        val cachedTracks = media.tracks(session, item.id)
        if (cachedTracks != null && item.type in listOf("MusicAlbum", "Playlist")) {
            if (request != requestId || activeSession.value != session) return
            val cachedAlbum = media.item(session, item.id) ?: item
            pages[session to item.id] = CachedPage(cachedAlbum, cachedTracks, monotonicMillis())
            if (request == requestId && state.value.album?.id == item.id)
                updateContent(tracks = cachedTracks, album = cachedAlbum)
            return
        }

        val tracks =
            try {
                when {
                    item.id.startsWith("jellify-mix:") ->
                        library.value.mixes
                            .firstOrNull { it.seed.id == item.id.removePrefix("jellify-mix:") }
                            ?.tracks
                            .orEmpty()
                    item.id.startsWith("jellify-album:") ->
                        withContext(Dispatchers.Default) {
                            library.value.songs.filter { it.album == item.name }
                        }
                    item.type == "Playlist" ->
                        repositories.playlists.playlistTracks(session, item.id)
                    item.type == "MusicGenre" ->
                        repositories.catalog.query(
                            session,
                            "Audio",
                            limit = 500,
                            extra = mapOf("GenreIds" to item.id),
                        )
                    else -> repositories.catalog.items(session, "Audio", parent = item.id)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                media.tracks(session, item.id) ?: throw error
            }
        val playlistInfo =
            if (item.type == "Playlist")
                optional<PlaylistInfo?>(null) {
                    repositories.playlists.playlistInfo(session, item.id)
                }
            else null
        val detailed =
            if (item.type == "MusicAlbum" && !item.id.startsWith("jellify-"))
                optional(media.item(session, item.id) ?: item) {
                    repositories.catalog.item(session, item.id)
                }
            else item
        if (request == requestId && activeSession.value == session) {
            if (pages.size >= 24) pages.remove(pages.keys.first())
            pages[session to item.id] = CachedPage(detailed, tracks, monotonicMillis())
        }
        if (
            request == requestId &&
                state.value.album?.id == item.id &&
                activeSession.value == session
        )
            updateContent(
                tracks = tracks,
                playlistInfo = playlistInfo,
                album = detailed,
            )
    }

    override fun invalidateCache() = pages.clear()

    private suspend fun <T> optional(fallback: T, block: suspend () -> T): T =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            fallback
        }

    fun reset() {
        routeJob?.cancel()
        requestId++
        mutableState.value = AlbumDetailContentState()
    }

    override fun close() {
        reset()
        super.close()
    }
}
