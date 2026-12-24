// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.columns
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.favorite_songs
import com.mocharealm.bell.resources.playlists
import com.mocharealm.bell.ui.composables.AlbumTile
import com.mocharealm.bell.ui.composables.CoverListRow
import com.mocharealm.bell.ui.composables.DetailList
import com.mocharealm.bell.ui.composables.LocalMusicGridColumns
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicIcon
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.musicArtworkPlaceholderBackground
import com.mocharealm.bell.ui.composables.musicShape
import com.mocharealm.bell.ui.nav.Routes
import com.mocharealm.bell.ui.nav.musicSharedArtwork
import com.mocharealm.bell.ui.nav.rememberArtworkLink
import com.mocharealm.bell.ui.screen.library.composables.LibraryCollection
import com.mocharealm.bell.ui.screen.library.composables.libraryCollectionGrid
import com.mocharealm.bell.ui.utils.LocalMusicOffline
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlaylistsScreen(
    state: PlaylistsState,
    back: () -> Unit,
    collection: LibraryCollection,
    navigate: (String) -> Unit,
    viewModel: PlaylistsViewModel,
) {
    val offline = LocalMusicOffline.current

    val text_favorite_songs = stringResource(Res.string.favorite_songs)
    val text_playlists = stringResource(Res.string.playlists)

    val loadArtwork = remember(viewModel) { viewModel::loadArtwork }
    val playlists = collection.sorted(state.playlists)
    val grid = collection.grid
    val columns = LocalMusicGridColumns.current
    val favorites =
        remember(text_favorite_songs) {
            Item(Routes.FavoriteSongs, text_favorite_songs, "Playlist")
        }

    DetailList(text_playlists, back) {
        if (grid) {
            libraryCollectionGrid(listOf(favorites) + playlists, columns) { item, modifier ->
                if (item.id == favorites.id) {
                    val link =
                        rememberArtworkLink(favorites.id, container = false) {
                            navigate(Routes.FavoriteSongs)
                        }
                    Column(modifier.clickable(onClick = link.open)) {
                        FavoriteSongsCover(Modifier.fillMaxWidth().aspectRatio(1f), 9.dp, link.key)
                        Spacer(Modifier.height(5.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MusicText(item.name, 14, modifier = Modifier.weight(1f, fill = false))
                            Spacer(Modifier.width(4.dp))
                            MusicIcon("star.fill", MusicAccent, 12.dp)
                        }
                    }
                } else {
                    AlbumTile(
                        artworkState = state.artwork,
                        loadArtwork = loadArtwork,
                        item = item,
                        modifier = modifier,
                        onOpen = {
                            viewModel.accept(PlaylistsIntent.OpenAlbum(item, offline))
                        },
                        showArtist = false,
                    )
                }
            }
            return@DetailList
        }
        item {
            val link =
                rememberArtworkLink(favorites.id, container = false) {
                    navigate(Routes.FavoriteSongs)
                }
            CoverListRow(
                text_favorite_songs,
                null,
                { FavoriteSongsCover(Modifier.size(64.dp), 5.dp, link.key) },
                link.open,
            )
        }
        items(playlists, key = { it.id }, contentType = { "playlist-row" }) { item ->
            val link =
                rememberArtworkLink(item.id) {
                    viewModel.accept(PlaylistsIntent.OpenAlbum(item, offline))
                }
            CoverListRow(
                item.name,
                null,
                {
                    MusicArtwork(
                        state.artwork,
                        item,
                        Modifier.size(64.dp),
                        loadArtwork,
                        5.dp,
                        sharedKey = link.key,
                    )
                },
                link.open,
            )
        }
    }
}

@Composable
internal fun FavoriteSongsCover(
    modifier: Modifier,
    radius: Dp,
    sharedKey: String? = null,
    shadow: Dp = 0.dp,
) {
    val background = musicArtworkPlaceholderBackground(dark = false)
    val shape = musicShape(radius)
    BoxWithConstraints(
        modifier
            .then(musicSharedArtwork(sharedKey))
            .shadow(shadow, shape, clip = false)
            .clip(shape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        MusicIcon("star.fill", MusicAccent, minOf(maxWidth, maxHeight) * .30f)
    }
}
