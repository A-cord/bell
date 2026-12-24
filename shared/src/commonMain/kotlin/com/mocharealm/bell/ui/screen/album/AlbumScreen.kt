// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.album

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.album_duration_minutes
import com.mocharealm.bell.resources.album_track_count
import com.mocharealm.bell.resources.album_track_summary
import com.mocharealm.bell.resources.disc_number
import com.mocharealm.bell.resources.favorite_songs
import com.mocharealm.bell.resources.mix_title
import com.mocharealm.bell.resources.play
import com.mocharealm.bell.resources.play_album
import com.mocharealm.bell.ui.composables.AlbumArtistLink
import com.mocharealm.bell.ui.composables.AlbumDownloadButton
import com.mocharealm.bell.ui.composables.DefaultMusicArtworkColor
import com.mocharealm.bell.ui.composables.LocalMusicTabletMode
import com.mocharealm.bell.ui.composables.MusicArtwork
import com.mocharealm.bell.ui.composables.MusicIcon
import com.mocharealm.bell.ui.composables.MusicMenuAction
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.MusicTrackRow
import com.mocharealm.bell.ui.composables.artworkRequestWidth
import com.mocharealm.bell.ui.composables.fittedMusicArtwork
import com.mocharealm.bell.ui.composables.musicSwipeDivider
import com.mocharealm.bell.ui.composables.rememberMusicArtworkColor
import com.mocharealm.bell.ui.nav.LocalArtworkNavigation
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.nav.Routes
import com.mocharealm.bell.ui.screen.album.composables.MusicAlbumOverview
import com.mocharealm.bell.ui.screen.album.composables.albumArtistDisplay
import com.mocharealm.bell.ui.screen.album.composables.albumTrackArtist
import com.mocharealm.bell.ui.screen.playlists.FavoriteSongsCover
import com.mocharealm.bell.ui.utils.LocalMusicOffline
import com.mocharealm.bell.ui.utils.LocalMusicPlayerPlus
import com.mocharealm.bell.ui.utils.formatLocalizedDate
import com.mocharealm.bell.ui.utils.musicBackground
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlbumScreen(
    state: AlbumState,
    viewModel: AlbumViewModel,
    trackMenu: (Item) -> List<MusicMenuAction>,
    favoriteSongs: Boolean = false,
) {
    val text_play = stringResource(Res.string.play)
    val text_play_album = stringResource(Res.string.play_album)

    val album =
        if (favoriteSongs) {
            Item(Routes.FavoriteSongs, stringResource(Res.string.favorite_songs), "Playlist")
        } else state.album ?: return
    val playlist = album.type == "Playlist"
    val artist = album.albumArtistDisplay
    val classification = listOfNotNull(album.genre, album.year?.toString()).joinToString(" · ")
    val tabletMode = LocalMusicTabletMode.current
    val albumTitle =
        if (album.type == "Mix") stringResource(Res.string.mix_title, album.name) else album.name
    val songs =
        if (favoriteSongs) remember(state.songs) { state.songs.filter { it.userData.favorite } }
        else
            remember(state.albumSongs, album.type) {
                if (album.type == "MusicAlbum")
                    state.albumSongs.sortedWith(
                        compareBy<Item> { (it.discNumber ?: 1).coerceAtLeast(1) }
                            .thenBy { it.number ?: Int.MAX_VALUE }
                    )
                else state.albumSongs
            }
    val discs =
        remember(songs, album.type) {
            if (album.type == "MusicAlbum")
                songs
                    .groupBy { (it.discNumber ?: 1).coerceAtLeast(1) }
                    .toList()
                    .sortedBy { it.first }
            else listOf(1 to songs)
        }
    val multiDisc = discs.size > 1
    val artworkOrigin = LocalArtworkNavigation.current?.origins?.get(album.id)
    val albumAccent =
        if (favoriteSongs) DefaultMusicArtworkColor
        else
            artworkOrigin?.backgroundColor
                ?: rememberMusicArtworkColor(
                        state.artwork,
                        album,
                        LocalMusicOffline.current,
                        viewModel::loadArtwork,
                        viewModel::loadArtworkPixels,
                    )
                    .value
    val (coverWidth, coverHeight) =
        fittedMusicArtwork(258.dp, 258.dp, album.primaryImageAspectRatio ?: 1f)
    val coverKey = artworkOrigin?.coverKey
    val animateCover = artworkOrigin?.animateCover == true
    val coverResolution =
        if (coverKey == null) null
        else
            with(androidx.compose.ui.platform.LocalDensity.current) {
                artworkRequestWidth(coverWidth.toPx())
            }
    val cover: @Composable () -> Unit = {
        val modifier = Modifier.size(coverWidth, coverHeight)
        if (favoriteSongs)
            FavoriteSongsCover(modifier, 9.dp, coverKey.takeIf { animateCover }, shadow = 12.dp)
        else
            MusicArtwork(
                state.artwork,
                album,
                modifier,
                viewModel::loadArtwork,
                9.dp,
                sharedKey = coverKey,
                shadowElevation = 12.dp,
                resolutionHint = coverResolution,
                sharedDestination = coverKey != null,
                animateSharedArtwork = animateCover,
            )
    }
    CompositionLocalProvider(LocalMusicPlayerPlus provides true) {
        MusicPage(albumTitle, largeTitle = false, topBarBlurEnabled = false) {
            item {
                Spacer(Modifier.height(16.dp))
                if (tabletMode) {
                    Row(
                        Modifier.fillMaxWidth().height(coverHeight),
                        verticalAlignment = Alignment.Top,
                    ) {
                        cover()
                        Spacer(Modifier.width(28.dp))
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Box(
                                Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Column {
                                    MusicText(
                                        albumTitle,
                                        28,
                                        Color.White,
                                        FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth(),
                                        lines = 2,
                                    )
                                    if (artist.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        AlbumArtistLink(
                                            state.artistChoices,
                                            LocalMusicOffline.current,
                                            viewModel::loadArtwork,
                                            { choice, offline ->
                                                viewModel.accept(
                                                    AlbumIntent.OpenArtist(choice, offline)
                                                )
                                            },
                                        ) {
                                            MusicText(
                                                artist,
                                                20,
                                                Color.White,
                                                modifier = Modifier.fillMaxWidth(),
                                                lines = 2,
                                            )
                                        }
                                    }
                                    if (classification.isNotBlank()) {
                                        Spacer(Modifier.height(7.dp))
                                        MusicText(
                                            classification,
                                            14,
                                            Color.White.copy(alpha = .65f),
                                            FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Box(
                                        Modifier.size(48.dp)
                                            .clip(CircleShape)
                                            .musicBackground(Color.White.copy(alpha = .12f))
                                            .clickable {
                                                viewModel.accept(AlbumIntent.Play(songs.shuffled()))
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MusicIcon("shuffle", Color.White, 25.dp)
                                    }
                                    Row(
                                        Modifier.width(160.dp)
                                            .height(48.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .clickable { viewModel.accept(AlbumIntent.Play(songs)) }
                                            .semantics { contentDescription = text_play_album },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        MusicIcon("play", albumAccent, 20.dp)
                                        Spacer(Modifier.width(7.dp))
                                        MusicText(text_play, 18, albumAccent, FontWeight.Bold)
                                    }
                                    if (!favoriteSongs)
                                        AlbumDownloadButton(
                                            album,
                                            album.id in state.downloading,
                                            album.id in state.downloadedCollections,
                                            onDownload = {
                                                viewModel.accept(AlbumIntent.Download(album, songs))
                                            },
                                            onCancel = {
                                                viewModel.accept(AlbumIntent.CancelDownload(album))
                                            },
                                            onRemove = {
                                                viewModel.accept(AlbumIntent.RemoveDownload(album))
                                            },
                                        )
                                }
                                val overview = album.overview
                                if (!overview.isNullOrBlank()) {
                                    Spacer(Modifier.height(12.dp))
                                    MusicAlbumOverview(album.id, albumTitle, overview)
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        cover()
                        Spacer(Modifier.height(24.dp))
                        MusicText(
                            albumTitle,
                            22,
                            Color.White,
                            FontWeight.Bold,
                            lines = 2,
                            align = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        if (artist.isNotBlank()) {
                            Spacer(Modifier.height(5.dp))
                            AlbumArtistLink(
                                state.artistChoices,
                                LocalMusicOffline.current,
                                viewModel::loadArtwork,
                                { choice, offline ->
                                    viewModel.accept(AlbumIntent.OpenArtist(choice, offline))
                                },
                            ) {
                                MusicText(
                                    artist,
                                    20,
                                    Color.White,
                                    lines = 2,
                                    align = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                        if (classification.isNotBlank()) {
                            Spacer(Modifier.height(7.dp))
                            MusicText(
                                classification,
                                12,
                                Color.White.copy(alpha = .65f),
                                FontWeight.Medium,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                Modifier.size(48.dp)
                                    .clip(CircleShape)
                                    .musicBackground(Color.White.copy(alpha = .12f))
                                    .clickable {
                                        viewModel.accept(AlbumIntent.Play(songs.shuffled()))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                MusicIcon("shuffle", Color.White, 25.dp)
                            }
                            Row(
                                Modifier.width(160.dp)
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable { viewModel.accept(AlbumIntent.Play(songs)) }
                                    .semantics { contentDescription = text_play_album },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                MusicIcon("play", albumAccent, 20.dp)
                                Spacer(Modifier.width(7.dp))
                                MusicText(text_play, 18, albumAccent, FontWeight.Bold)
                            }
                            if (!favoriteSongs)
                                AlbumDownloadButton(
                                    album,
                                    album.id in state.downloading,
                                    album.id in state.downloadedCollections,
                                    onDownload = {
                                        viewModel.accept(AlbumIntent.Download(album, songs))
                                    },
                                    onCancel = {
                                        viewModel.accept(AlbumIntent.CancelDownload(album))
                                    },
                                    onRemove = {
                                        viewModel.accept(AlbumIntent.RemoveDownload(album))
                                    },
                                )
                        }
                    }
                    val overview = album.overview
                    if (!overview.isNullOrBlank()) {
                        Spacer(Modifier.height(20.dp))
                        MusicAlbumOverview(album.id, albumTitle, overview)
                        Spacer(Modifier.height(20.dp))
                    } else Spacer(Modifier.height(24.dp))
                }
                if (tabletMode) Spacer(Modifier.height(20.dp))
                Box(
                    Modifier.fillMaxWidth()
                        .height(.5.dp)
                        .musicSwipeDivider(afterId = songs.firstOrNull()?.id)
                        .musicBackground(Color.White.copy(alpha = .15f))
                )
            }
            var offset = 0
            discs.forEach { (disc, tracks) ->
                val startIndex = offset
                if (multiDisc)
                    item(key = "disc:$disc") {
                        MusicText(
                            stringResource(Res.string.disc_number, disc),
                            17,
                            Color.White,
                            FontWeight.SemiBold,
                            Modifier.padding(top = 20.dp, bottom = 12.dp),
                        )
                    }
                itemsIndexed(
                    tracks,
                    key = { index, item ->
                        if (playlist) "playlist:$index:${item.id}" else item.id
                    },
                    contentType = { _, _ -> "music-track-row" },
                ) { index, item ->
                    MusicTrackRow(
                        artworkState = state.artwork,
                        loadArtwork = viewModel::loadArtwork,
                        item = item,
                        index = startIndex + index,
                        tracks = songs,
                        downloaded = item.id in state.downloaded,
                        onPlay = {
                            viewModel.accept(AlbumIntent.Play(songs, startIndex + index))
                        },
                        menuActions = trackMenu(item),
                        swipeEnabled = true,
                        hasManualQueue = state.manualQueueCount > 0,
                        canDelete = item.canDelete ?: state.mayDelete,
                        onPlayNext = { viewModel.accept(AlbumIntent.PlayNext(it)) },
                        onPlayLast = { viewModel.accept(AlbumIntent.PlayLast(it)) },
                        onDownload = { viewModel.accept(AlbumIntent.Download(it)) },
                        onDelete = { viewModel.accept(AlbumIntent.Delete(it)) },
                        numbered = !playlist,
                        subtitle =
                            when {
                                playlist -> item.artist
                                album.type == "MusicAlbum" -> albumTrackArtist(item, album)
                                else -> null
                            },
                        numberLabel = item.number ?: index + 1,
                        fullWidthDivider = index == tracks.lastIndex,
                    )
                }
                offset += tracks.size
            }
            item {
                Spacer(Modifier.height(18.dp))
                val minutes = (songs.sumOf { it.durationMs } / 60_000).toInt()
                MusicText(
                    stringResource(
                        Res.string.album_track_summary,
                        pluralStringResource(Res.plurals.album_track_count, songs.size, songs.size),
                        pluralStringResource(
                            Res.plurals.album_duration_minutes,
                            minutes,
                            minutes,
                        ),
                    ),
                    15,
                    Color.White.copy(alpha = .5f),
                )
                val date = album.released?.take(10)?.split('-')
                val release =
                    if (date?.size == 3 && date.all { it.toIntOrNull() != null })
                        formatLocalizedDate(date[0].toInt(), date[1].toInt(), date[2].toInt())
                    else album.year?.toString()
                release?.let { MusicText(it, 15, Color.White.copy(alpha = .5f)) }
            }
        }
    }
}
