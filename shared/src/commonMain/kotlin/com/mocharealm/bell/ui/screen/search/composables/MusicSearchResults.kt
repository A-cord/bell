// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.search.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.search_empty_description
import com.mocharealm.bell.resources.search_empty_title
import com.mocharealm.bell.ui.composables.EmptyMusic
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.MusicArtworkState
import com.mocharealm.bell.ui.composables.MusicMenuSource
import com.mocharealm.bell.ui.screen.search.SearchIntent
import com.mocharealm.bell.ui.screen.search.SearchState
import com.mocharealm.bell.ui.screen.search.SearchViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
fun MusicSearchResults(
    searchState: SearchState,
    viewModel: SearchViewModel,
    padding: PaddingValues,
) {
    val dark = LocalMusicDark.current
    val loadArtwork = remember(viewModel) { viewModel::loadArtwork }
    val text_search_empty_description = stringResource(Res.string.search_empty_description)
    val text_search_empty_title = stringResource(Res.string.search_empty_title)
    val artworkState =
        remember(searchState.library, searchState.sessionRevision, searchState.sessionAvailable) {
            searchState.toMusicArtworkState()
        }

    MusicMenuSource {
        LazyColumn(
            Modifier.fillMaxSize().background(if (dark) Color.Black else Color.White),
            contentPadding =
                PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding(),
                ),
        ) {
            items(
                searchState.results,
                key = { it.id },
                contentType = { "search-result" },
            ) { item ->
                MusicSearchRow(
                    artworkState = artworkState,
                    loadArtwork = loadArtwork,
                    item = item,
                    downloaded = item.id in searchState.library.downloaded,
                    onOpen = {
                        viewModel.accept(SearchIntent.OpenItem(item, rememberSearch = true))
                    },
                    onFavorite = { viewModel.accept(SearchIntent.Favorite(item)) },
                    onEnqueue = { viewModel.accept(SearchIntent.Enqueue(item)) },
                )
            }
            if (searchState.results.isEmpty() && !searchState.searching)
                item { EmptyMusic(text_search_empty_title, text_search_empty_description) }
        }
    }
}

internal fun SearchState.toMusicArtworkState() =
    MusicArtworkState(
        sessionAvailable = sessionAvailable,
        currentId = null,
        songs = library.songs,
        mixes = library.mixes,
        albums = library.albums,
        mediaRevision = library.mediaRevision,
        sessionRevision = sessionRevision,
    )
