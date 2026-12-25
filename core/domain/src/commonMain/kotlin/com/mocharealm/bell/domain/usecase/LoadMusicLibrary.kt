// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.domain.usecase

import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.LibraryPreferences
import com.mocharealm.bell.domain.model.MusicMix
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.domain.model.UserProfile
import com.mocharealm.bell.domain.repository.AccountRepository
import com.mocharealm.bell.domain.repository.CatalogRepository
import com.mocharealm.bell.domain.repository.LibraryPreferencesRepository
import com.mocharealm.bell.domain.repository.LocalMediaLibrary
import com.mocharealm.bell.domain.repository.SavedLibrary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class MusicLibrarySnapshot(
    val albums: List<Item>,
    val songs: List<Item>,
    val playlists: List<Item>,
    val latest: List<Item>,
    val recentlyPlayed: List<Item>,
    val recommendations: List<Item>,
    val genres: List<Item>,
    val pins: List<Item>,
    val searchHistory: List<Item>,
    val profile: UserProfile,
    val artists: List<Item>,
    val mixSeeds: List<Item>,
    val librarySections: List<String>? = null,
)

class LoadMusicLibrary(
    private val catalog: CatalogRepository,
    private val libraryPreferences: LibraryPreferencesRepository,
    private val accounts: AccountRepository,
    private val media: LocalMediaLibrary,
) {
    private suspend fun <T> optional(fallback: T, block: suspend () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            fallback
        }

    suspend fun load(
        session: Session,
        previousRecommendations: List<Item> = emptyList(),
        refreshRecommendations: Boolean = true,
    ): MusicLibrarySnapshot = coroutineScope {
        val albums = async { catalog.items(session, "MusicAlbum") }
        val songs = async { catalog.items(session, "Audio") }
        val playlists = async { catalog.items(session, "Playlist") }
        val latest = async {
            optional(emptyList<Item>()) {
                catalog.query(session, "MusicAlbum", "DateCreated", true)
            }
        }
        val recent = async {
            optional(emptyList<Item>()) {
                catalog.query(session, "Audio", "DatePlayed", true, 120).filter {
                    it.userData.lastPlayed != null || it.userData.playCount > 0
                }
            }
        }
        val picks =
            if (refreshRecommendations) {
                async { optional<List<Item>?>(null) { catalog.recommendations(session) } }
            } else null
        val genres = async { optional(emptyList<Item>()) { catalog.genres(session) } }
        val preferences = async {
            optional(LibraryPreferences()) { libraryPreferences.preferences(session) }
        }
        val profile = async { optional(UserProfile()) { accounts.profile(session) } }
        val artists = async { optional(emptyList<Item>()) { catalog.artists(session) } }
        val a = albums.await()
        val s = songs.await()
        val p = playlists.await()
        val latestItems = latest.await()
        val recentItems = recent.await()
        val genreItems = genres.await()
        val recommendationItems = picks?.await()
        val prefs = preferences.await()
        suspend fun savedItems(ids: List<String>): List<Item> {
            val found =
                optional(emptyList<Item>()) { catalog.byIds(session, ids) }.associateBy { it.id }
            return ids.mapNotNull { found[it] }
        }
        val pins = savedItems(prefs.pinIds)
        val history = savedItems(prefs.searchHistoryIds)
        val userProfile = profile.await()
        val ar = artists.await()

        // Large catalogs can contain thousands of tracks. Their grouping, sorting and derived
        // collections are pure CPU work; keep that work off the UI dispatcher used by the
        // ViewModel so opening or refreshing a library does not block frame production.
        val snapshot =
            withContext(Dispatchers.Default) {
                val albumIndex = a.associateBy { it.id }
                fun List<Item>.asAlbums() =
                    mapNotNull { item ->
                        when (item.type) {
                            "MusicAlbum" -> albumIndex[item.id] ?: item
                            "Audio" -> item.albumId?.let(albumIndex::get)
                            else -> null
                        }
                    }
                        .distinctBy { it.id }

                val latestAlbums =
                    latestItems.asAlbums().ifEmpty { a.sortedByDescending { it.created }.take(24) }
                val recentlyPlayed = recentItems.asAlbums().take(24)
                val recommendations =
                    recommendationItems?.filter { it.userData.likes != false }?.asAlbums()
                        ?: previousRecommendations
                val mixSeeds =
                    (recentItems + s.filter { it.userData.favorite })
                        .distinctBy { it.id }
                        .take(3)

                MusicLibrarySnapshot(
                    albums = a,
                    songs = s,
                    playlists = p,
                    latest = latestAlbums,
                    recentlyPlayed = recentlyPlayed,
                    recommendations = recommendations,
                    genres = genreItems,
                    pins = pins,
                    searchHistory = history,
                    profile = userProfile,
                    artists = ar,
                    mixSeeds = mixSeeds,
                    librarySections = prefs.librarySections,
                )
            }

        media.saveLibrary(
            session,
            SavedLibrary(
                albums = snapshot.albums,
                songs = snapshot.songs,
                playlists = snapshot.playlists,
                artists = snapshot.artists,
                pins = snapshot.pins,
                latest = snapshot.latest,
            ),
        )
        snapshot
    }

    suspend fun mixes(session: Session, seeds: List<Item>): List<MusicMix> = coroutineScope {
        seeds
            .map { seed ->
                async {
                    optional<MusicMix?>(null) {
                        catalog
                            .mix(session, seed.id)
                            .takeIf { it.isNotEmpty() }
                            ?.let { MusicMix(seed, it) }
                    }
                }
            }
            .mapNotNull { it.await() }
    }
}
