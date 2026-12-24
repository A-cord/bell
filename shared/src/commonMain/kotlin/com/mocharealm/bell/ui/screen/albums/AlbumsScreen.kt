// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.albums

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.albums
import com.mocharealm.bell.resources.library_empty_description
import com.mocharealm.bell.resources.library_empty_title
import com.mocharealm.bell.resources.recently_added
import com.mocharealm.bell.ui.composables.AlbumTile
import com.mocharealm.bell.ui.composables.CoverListRow
import com.mocharealm.bell.ui.composables.EmptyMusic
import com.mocharealm.bell.ui.composables.LocalMusicGridColumns
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicArtworkState
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.nav.rememberArtworkLink
import com.mocharealm.bell.ui.screen.library.LibraryActions
import com.mocharealm.bell.ui.screen.library.composables.LibraryCollection
import com.mocharealm.bell.ui.screen.library.composables.libraryCollectionGrid
import com.mocharealm.bell.ui.utils.LocalMusicOffline
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AlbumsScreen(
    artworkState: MusicArtworkState,
    actions: LibraryActions,
    albums: List<Item>,
    collection: LibraryCollection,
) {
    AlbumCollectionScreen(
        stringResource(Res.string.albums),
        artworkState,
        actions,
        collection.sorted(albums),
        collection.grid,
    )
}

@Composable
internal fun RecentlyAddedScreen(
    artworkState: MusicArtworkState,
    actions: LibraryActions,
    albums: List<Item>,
    grid: Boolean,
) {
    AlbumCollectionScreen(
        stringResource(Res.string.recently_added),
        artworkState,
        actions,
        albums,
        grid,
    ) {
        EmptyMusic(
            stringResource(Res.string.library_empty_title),
            stringResource(Res.string.library_empty_description),
        )
    }
}

@Composable
private fun AlbumCollectionScreen(
    title: String,
    artworkState: MusicArtworkState,
    actions: LibraryActions,
    albums: List<Item>,
    grid: Boolean,
    empty: (@Composable () -> Unit)? = null,
) {
    val columns = LocalMusicGridColumns.current
    val offline = LocalMusicOffline.current
    val loadArtwork = actions.loadArtwork

    MusicPage(title) {
        if (albums.isEmpty() && empty != null) {
            item(contentType = "collection-empty") { empty() }
        }
        if (grid) {
            libraryCollectionGrid(albums, columns) { item, modifier ->
                AlbumTile(
                    artworkState = artworkState,
                    loadArtwork = loadArtwork,
                    item = item,
                    modifier = modifier,
                    onOpen = { actions.openItem(item, offline) },
                )
            }
        } else {
            items(albums, key = { it.id }, contentType = { "album-row" }) { item ->
                val link =
                    rememberArtworkLink(item.id) {
                        actions.openItem(item, offline)
                    }
                CoverListRow(
                    item.name,
                    item.artist,
                    {
                        MusicArtwork(
                            artworkState,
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
}
