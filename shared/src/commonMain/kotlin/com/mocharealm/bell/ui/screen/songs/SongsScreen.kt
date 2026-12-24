// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.songs

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.favorites_empty_description
import com.mocharealm.bell.resources.no_songs
import com.mocharealm.bell.resources.play_all
import com.mocharealm.bell.resources.shuffle
import com.mocharealm.bell.resources.songs_empty_description
import com.mocharealm.bell.ui.composables.DetailList
import com.mocharealm.bell.ui.composables.EmptyMusic
import com.mocharealm.bell.ui.composables.MusicArtworkState
import com.mocharealm.bell.ui.composables.MusicMenu
import com.mocharealm.bell.ui.composables.MusicMenuAction
import com.mocharealm.bell.ui.composables.MusicTrackRow
import com.mocharealm.bell.ui.nav.Routes
import org.jetbrains.compose.resources.stringResource

internal data class SongsScreenState(
    val artwork: MusicArtworkState,
    val downloaded: Set<String>,
    val manualQueueCount: Int,
    val mayDelete: Boolean,
)

internal data class SongsScreenActions(
    val play: (List<Item>, Int) -> Unit,
    val playNext: (Item) -> Unit,
    val playLast: (Item) -> Unit,
    val download: (Item) -> Unit,
    val delete: (Item) -> Unit,
    val loadArtwork: (Item, Int, Boolean) -> String?,
)

@Composable
internal fun SongsScreen(
    state: SongsScreenState,
    actions: SongsScreenActions,
    songs: List<Item>,
    title: String,
    back: (() -> Unit)?,
    trackMenu: (Item) -> List<MusicMenuAction>,
) {
    val text_favorites_empty_description = stringResource(Res.string.favorites_empty_description)
    val text_no_songs = stringResource(Res.string.no_songs)
    val text_songs_empty_description = stringResource(Res.string.songs_empty_description)
    val text_play_all = stringResource(Res.string.play_all)
    val text_shuffle = stringResource(Res.string.shuffle)

    DetailList(
        title,
        back,
        actions = {
            MusicMenu(
                listOf(
                    MusicMenuAction(text_play_all, "play") {
                        actions.play(songs, 0)
                    },
                    MusicMenuAction(text_shuffle, "shuffle") {
                        actions.play(songs.shuffled(), 0)
                    },
                )
            )
        },
    ) {
        itemsIndexed(
            songs,
            key = { _, item -> item.id },
            contentType = { _, _ -> "music-track-row" },
        ) { index, item ->
            MusicTrackRow(
                artworkState = state.artwork,
                loadArtwork = actions.loadArtwork,
                item = item,
                index = index,
                tracks = songs,
                downloaded = item.id in state.downloaded,
                onPlay = { actions.play(songs, index) },
                menuActions = trackMenu(item),
                swipeEnabled = true,
                hasManualQueue = state.manualQueueCount > 0,
                canDelete = item.canDelete ?: state.mayDelete,
                onPlayNext = actions.playNext,
                onPlayLast = actions.playLast,
                onDownload = actions.download,
                onDelete = actions.delete,
            )
        }
        if (songs.isEmpty())
            item {
                EmptyMusic(
                    text_no_songs,
                    if (title == Routes.Favorites) text_favorites_empty_description
                    else text_songs_empty_description,
                )
            }
    }
}
