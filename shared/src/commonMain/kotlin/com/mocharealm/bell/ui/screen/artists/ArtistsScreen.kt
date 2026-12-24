// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.artists

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.artists
import com.mocharealm.bell.resources.artists_empty_description
import com.mocharealm.bell.resources.no_artists
import com.mocharealm.bell.ui.composables.EmptyMusic
import com.mocharealm.bell.ui.composables.LocalMusicDark
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicIcon
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.nav.LocalMusicPageActive
import com.mocharealm.bell.ui.nav.MusicAlphabetIndex
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.screen.player.collectAsStateWhile
import com.mocharealm.bell.ui.utils.LocalMusicOffline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private data class ArtistScreenIndex(
    val artists: List<com.mocharealm.bell.domain.model.Item>,
    val groups: List<Pair<String, List<com.mocharealm.bell.domain.model.Item>>>,
    val sections: List<Pair<String, Int>>,
) {
    companion object {
        val Empty = ArtistScreenIndex(emptyList(), emptyList(), emptyList())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArtistsScreen(viewModel: ArtistsViewModel) {
    val offline = LocalMusicOffline.current

    val text_artists = stringResource(Res.string.artists)
    val text_artists_empty_description = stringResource(Res.string.artists_empty_description)
    val text_no_artists = stringResource(Res.string.no_artists)

    val pageActive = LocalMusicPageActive.current
    val screenState by viewModel.state.collectAsStateWhile(pageActive)
    val loadArtwork = remember(viewModel) { viewModel::loadArtwork }

    // Sorting and grouping thousands of artists in remember{} blocks work on the UI thread.
    // Build the complete index on Default so entering this screen does not stall the first
    // scroll frames; keep the previous index visible until the replacement is ready.
    val index by
        produceState(ArtistScreenIndex.Empty, screenState.artists, screenState.artistDescending) {
            val source = screenState.artists
            val descending = screenState.artistDescending
            value =
                withContext(Dispatchers.Default) {
                    ensureActive()
                    val sorted =
                        source.sortedBy { it.sortName ?: it.name.lowercase() }.let {
                            if (descending) it.reversed() else it
                        }
                    val grouped =
                        sorted.groupBy { artist ->
                            (artist.sortName ?: artist.name.removePrefix("The "))
                                .trim()
                                .firstOrNull()
                                ?.takeIf { it.isLetter() }
                                ?.uppercase() ?: "#"
                        }.toList()
                    var nextIndex = 1
                    val sections =
                        grouped.map { (letter, items) ->
                            (letter to nextIndex).also { nextIndex += items.size + 1 }
                        }
                    ArtistScreenIndex(sorted, grouped, sections)
                }
        }
    val artists = index.artists
    val groups = index.groups
    Box(Modifier.fillMaxSize()) {
        MusicPage(text_artists) {
            groups.forEach { (letter, artists) ->
                stickyHeader(key = "section:$letter") {
                    Box(
                        Modifier.fillMaxWidth()
                            .background(if (LocalMusicDark.current) Color.Black else Color.White)
                            .padding(top = 24.dp, bottom = 8.dp)
                    ) {
                        MusicText(letter, 18, weight = FontWeight.SemiBold)
                    }
                }
                items(artists, key = { it.id }, contentType = { "artist-row" }) { artist ->
                    Row(
                        Modifier.fillMaxWidth().height(56.dp).clickable {
                            viewModel.accept(ArtistsIntent.OpenAlbum(artist, offline))
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MusicArtwork(
                            screenState.artwork,
                            artist,
                            Modifier.size(48.dp),
                            loadArtwork,
                            24.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            Row(
                                Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MusicText(artist.name, 17, modifier = Modifier.weight(1f))
                                MusicIcon("chevron", Color(0xFFC5C5C7), 19.dp)
                            }
                            Box(Modifier.fillMaxWidth().height(.5.dp).background(Color(0xFFE4E4E6)))
                        }
                    }
                }
            }
            if (artists.isEmpty() && !screenState.loading)
                item { EmptyMusic(text_no_artists, text_artists_empty_description) }
        }
        MusicAlphabetIndex(index.sections)
    }
}
