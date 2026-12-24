// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.browse_music
import com.mocharealm.bell.resources.clear
import com.mocharealm.bell.resources.genres_empty_description
import com.mocharealm.bell.resources.recent_searches
import com.mocharealm.bell.resources.search
import com.mocharealm.bell.resources.search_history_empty
import com.mocharealm.bell.resources.search_placeholder
import com.mocharealm.bell.ui.composables.BellField
import com.mocharealm.bell.ui.composables.BellGroup
import com.mocharealm.bell.ui.composables.EmptyMusic
import com.mocharealm.bell.ui.composables.LocalMusicGridColumns
import com.mocharealm.bell.ui.composables.LocalMusicNativeSearch
import com.mocharealm.bell.ui.composables.LocalMusicSearchFocusChange
import com.mocharealm.bell.ui.composables.LocalMusicSearchFocused
import com.mocharealm.bell.ui.composables.LocalMusicSearchQuery
import com.mocharealm.bell.ui.composables.LocalMusicTabletMode
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicSearchFieldGroup
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.musicShape
import com.mocharealm.bell.ui.nav.LocalMusicPageActive
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.screen.search.composables.MusicSearchRow
import com.mocharealm.bell.ui.screen.player.collectAsStateWhile
import com.mocharealm.bell.ui.screen.search.composables.toMusicArtworkState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private val GenreTileColors = listOf(
    Color(0xFFD72A6B), Color(0xFF4979D8), Color(0xFFA78A0B), Color(0xFF7041B5), Color(0xFFE45638),
)

@Composable
internal fun SearchScreen(viewModel: SearchViewModel) {
    val text_clear = stringResource(Res.string.clear)
    val text_genres_empty_description = stringResource(Res.string.genres_empty_description)
    val text_browse_music = stringResource(Res.string.browse_music)
    val text_search_history_empty = stringResource(Res.string.search_history_empty)
    val text_recent_searches = stringResource(Res.string.recent_searches)
    val text_search = stringResource(Res.string.search)
    val text_search_placeholder = stringResource(Res.string.search_placeholder)
    val gridColumns = LocalMusicGridColumns.current
    val pageActive = LocalMusicPageActive.current
    val screenState by viewModel.state.collectAsStateWhile(pageActive)
    val artworkState =
        remember(screenState.library, screenState.sessionRevision, screenState.sessionAvailable) {
            screenState.toMusicArtworkState()
        }
    val loadArtwork = remember(viewModel) { viewModel::loadArtwork }

    var localQuery by remember { mutableStateOf("") }
    val tabletMode = LocalMusicTabletMode.current
    val query = if (tabletMode) LocalMusicSearchQuery.current else localQuery
    val nativeSearch = LocalMusicNativeSearch.current
    val onSearchFocusChanged = LocalMusicSearchFocusChange.current
    LaunchedEffect(viewModel, pageActive) {
        if (pageActive) viewModel.accept(SearchIntent.RefreshHome)
    }
    val focused = LocalMusicSearchFocused.current
    val genreRows = remember(screenState.genres, gridColumns) {
        screenState.genres.chunked(gridColumns)
    }
    val genreArtwork = if (pageActive && !focused && query.isBlank()) {
        key(screenState.sessionRevision) {
            val genres = screenState.genres
            val albums = screenState.library.albums
            val songs = screenState.library.songs
            produceState<Map<String, Item>?>(null, genres, albums, songs) {
                value = withContext(Dispatchers.Default) {
                    val missing = genres.mapTo(hashSetOf()) { it.name.lowercase() }
                    val matches = mutableMapOf<String, Item>()
                    for (item in albums.asSequence() + songs.asSequence()) {
                        ensureActive()
                        if (missing.isEmpty()) break
                        for (genre in item.genres) {
                            val name = genre.lowercase()
                            if (missing.remove(name)) matches[name] = item
                        }
                    }
                    matches
                }
            }.value
        }
    } else null
    MusicPage(text_search, largeTitle = !focused && !tabletMode) {
        if (!nativeSearch && !tabletMode)
            item(key = "search-field") {
                MusicSearchFieldGroup {
                    BellGroup {
                        BellField(
                            query,
                            {
                                localQuery = it
                                viewModel.accept(SearchIntent.Search(it))
                            },
                            text_search_placeholder,
                            onFocusChanged = onSearchFocusChanged,
                            onDone = { viewModel.accept(SearchIntent.Search(query)) },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        if (focused && query.isBlank()) {
            item {
                Row(
                    Modifier.fillMaxWidth().height(52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MusicText(
                        text_recent_searches,
                        20,
                        weight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    MusicText(
                        text_clear,
                        16,
                        MusicAccent,
                        modifier =
                            Modifier.clickable {
                                viewModel.accept(SearchIntent.ClearSearchHistory)
                            },
                    )
                }
            }
            items(screenState.searchHistory, key = { it.id }, contentType = { "search-history" }) { item ->
                MusicSearchRow(
                    artworkState = artworkState,
                    loadArtwork = loadArtwork,
                    item = item,
                    downloaded = item.id in screenState.library.downloaded,
                    onOpen = {
                        viewModel.accept(SearchIntent.OpenItem(item, rememberSearch = true))
                    },
                    onFavorite = { viewModel.accept(SearchIntent.Favorite(item)) },
                    onEnqueue = { viewModel.accept(SearchIntent.Enqueue(item)) },
                )
            }
            if (screenState.searchHistory.isEmpty())
                item { EmptyMusic(text_recent_searches, text_search_history_empty) }
        } else if (query.isBlank()) {
            items(genreRows, key = { it.first().id }, contentType = { "genre-grid-row" }) { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { genre ->
                        val color =
                            GenreTileColors[(genre.name.hashCode() and Int.MAX_VALUE) % GenreTileColors.size]
                        val art = genreArtwork?.let { it[genre.name.lowercase()] ?: genre }
                        Box(
                            Modifier.weight(1f)
                                .aspectRatio(1.78f)
                                .clip(musicShape(14.dp))
                                .background(color)
                                .clickable { viewModel.accept(SearchIntent.OpenItem(genre)) }
                        ) {
                            MusicArtwork(
                                artworkState = artworkState,
                                item = art,
                                modifier = Modifier.fillMaxSize(),
                                loadArtwork = loadArtwork,
                                radius = 14.dp,
                                contentScale = ContentScale.Crop,
                            )
                            Box(
                                Modifier.fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                color.copy(alpha = .25f),
                                                color.copy(alpha = .85f),
                                            )
                                        )
                                    )
                            )
                            MusicText(
                                genre.name,
                                18,
                                Color.White,
                                FontWeight.Bold,
                                Modifier.align(Alignment.BottomStart).padding(12.dp),
                                lines = 2,
                            )
                        }
                    }
                    repeat(gridColumns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (screenState.genres.isEmpty())
                item { EmptyMusic(text_browse_music, text_genres_empty_description) }
        }
        if (!nativeSearch && query.isNotBlank())
            items(screenState.results, key = { it.id }, contentType = { "search-result" }) { item ->
                MusicSearchRow(
                    artworkState = artworkState,
                    loadArtwork = loadArtwork,
                    item = item,
                    downloaded = item.id in screenState.library.downloaded,
                    onOpen = {
                        viewModel.accept(SearchIntent.OpenItem(item, rememberSearch = true))
                    },
                    onFavorite = { viewModel.accept(SearchIntent.Favorite(item)) },
                    onEnqueue = { viewModel.accept(SearchIntent.Enqueue(item)) },
                )
            }
    }
}
