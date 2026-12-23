// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import android.content.ContentUris
import android.media.MediaPlayer
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.albums
import com.mocharealm.bell.resources.artists
import com.mocharealm.bell.resources.back
import com.mocharealm.bell.resources.device_music
import com.mocharealm.bell.resources.device_music_no_files
import com.mocharealm.bell.resources.device_music_loading
import com.mocharealm.bell.resources.device_music_subtitle
import com.mocharealm.bell.resources.music_library
import com.mocharealm.bell.resources.next_track
import com.mocharealm.bell.resources.pause
import com.mocharealm.bell.resources.play
import com.mocharealm.bell.resources.previous_track
import com.mocharealm.bell.resources.search_music
import com.mocharealm.bell.resources.songs
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class DeviceAudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumId: Long,
    val uri: Uri,
)

private enum class DeviceLibraryTab { Songs, Albums, Artists }

/** MediaStore-backed local library. Server-backed Bell navigation remains untouched. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeviceMusicLibrary(onBack: () -> Unit) {
    val context = LocalContext.current
    val textDeviceMusic = stringResource(Res.string.device_music)
    val textDeviceMusicSubtitle = stringResource(Res.string.device_music_subtitle)
    val textNoDeviceMusic = stringResource(Res.string.device_music_no_files)
    val textLoading = stringResource(Res.string.device_music_loading)
    val textMusicLibrary = stringResource(Res.string.music_library)
    val textBack = stringResource(Res.string.back)
    val textSearchMusic = stringResource(Res.string.search_music)
    val textSongs = stringResource(Res.string.songs)
    val textAlbums = stringResource(Res.string.albums)
    val textArtists = stringResource(Res.string.artists)
    val textPrevious = stringResource(Res.string.previous_track)
    val textNext = stringResource(Res.string.next_track)
    val textPlay = stringResource(Res.string.play)
    val textPause = stringResource(Res.string.pause)
    var tracks by remember { mutableStateOf<List<DeviceAudioTrack>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableStateOf(DeviceLibraryTab.Songs) }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var activeQueue by remember { mutableStateOf<List<DeviceAudioTrack>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }
    val player = remember { MediaPlayer() }

    suspend fun loadTracks(): List<DeviceAudioTrack> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
        )
        val result = mutableListOf<DeviceAudioTrack>()
        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                result += DeviceAudioTrack(
                    id = id,
                    title = cursor.getString(titleColumn)?.takeIf(String::isNotBlank) ?: "Unknown title",
                    artist = cursor.getString(artistColumn)?.takeIf(String::isNotBlank) ?: "Unknown artist",
                    album = cursor.getString(albumColumn)?.takeIf(String::isNotBlank) ?: "Unknown album",
                    durationMs = cursor.getLong(durationColumn).coerceAtLeast(0L),
                    albumId = cursor.getLong(albumIdColumn),
                    uri = ContentUris.withAppendedId(collection, id),
                )
            }
        }
        result
    }

    LaunchedEffect(Unit) {
        loading = true
        tracks = runCatching { loadTracks() }.getOrDefault(emptyList())
        loading = false
    }

    fun playAt(index: Int, queue: List<DeviceAudioTrack> = activeQueue) {
        val target = queue.getOrNull(index) ?: return
        activeQueue = queue
        currentIndex = index
        positionMs = 0
        durationMs = target.durationMs.coerceAtLeast(1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        buffering = true
        playing = false
        runCatching {
            player.reset()
            player.setDataSource(context, target.uri)
            player.prepareAsync()
        }.onFailure {
            buffering = false
            Toast.makeText(context, "Unable to play this audio file", Toast.LENGTH_SHORT).show()
        }
    }

    val onTrackCompleted = rememberUpdatedState {
        val nextIndex = currentIndex + 1
        if (nextIndex < activeQueue.size) playAt(nextIndex)
        else playing = false
    }

    DisposableEffect(player) {
        player.setOnPreparedListener { mediaPlayer ->
            buffering = false
            durationMs = mediaPlayer.duration.coerceAtLeast(1)
            mediaPlayer.start()
            playing = true
        }
        player.setOnCompletionListener { onTrackCompleted.value() }
        player.setOnErrorListener { _, _, _ ->
            buffering = false
            playing = false
            Toast.makeText(context, "Playback failed for this file", Toast.LENGTH_SHORT).show()
            true
        }
        onDispose {
            runCatching { if (player.isPlaying) player.stop() }
            player.release()
        }
    }

    LaunchedEffect(playing) {
        while (playing) {
            if (runCatching { player.isPlaying }.getOrDefault(false)) {
                positionMs = runCatching { player.currentPosition }.getOrDefault(positionMs)
            }
            delay(250)
        }
    }

    val current = activeQueue.getOrNull(currentIndex)
    val filteredTracks = tracks.filter { track ->
        (selectedAlbum == null || track.album == selectedAlbum) &&
            (selectedArtist == null || track.artist == selectedArtist) &&
            (search.isBlank() || track.title.contains(search, true) || track.artist.contains(search, true) || track.album.contains(search, true))
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(if (selectedAlbum != null) selectedAlbum!! else if (selectedArtist != null) selectedArtist!! else textDeviceMusic)
                    Text(textDeviceMusicSubtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            navigationIcon = {
                TextButton(
                    onClick = {
                        if (selectedAlbum != null || selectedArtist != null) {
                            selectedAlbum = null
                            selectedArtist = null
                        } else onBack()
                    }
                ) { Text(if (selectedAlbum != null || selectedArtist != null) "‹ $textMusicLibrary" else "‹ $textBack") }
            },
        )
        if (selectedAlbum == null && selectedArtist == null) {
            TabRow(selectedTabIndex = selectedTab.ordinal) {
                DeviceLibraryTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = {
                            Text(
                                when (tab) {
                                    DeviceLibraryTab.Songs -> textSongs
                                    DeviceLibraryTab.Albums -> textAlbums
                                    DeviceLibraryTab.Artists -> textArtists
                                }
                            )
                        },
                    )
                }
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            label = { Text(textSearchMusic) },
            singleLine = true,
        )
        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            tracks.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(textNoDeviceMusic, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            selectedAlbum == null && selectedArtist == null && selectedTab == DeviceLibraryTab.Albums -> {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(tracks.distinctBy { it.album to it.albumId }.filter { it.album.contains(search, true) }) { album ->
                        Column(
                            Modifier.fillMaxWidth().clickable {
                                selectedAlbum = album.album
                                selectedArtist = null
                                selectedTab = DeviceLibraryTab.Songs
                            }.padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Text(album.album, fontWeight = FontWeight.SemiBold)
                            Text("${album.artist} · ${tracks.count { it.albumId == album.albumId }} tracks", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                }
            }
            selectedAlbum == null && selectedArtist == null && selectedTab == DeviceLibraryTab.Artists -> {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(tracks.distinctBy { it.artist }.filter { it.artist.contains(search, true) }) { artist ->
                        Column(
                            Modifier.fillMaxWidth().clickable {
                                selectedArtist = artist.artist
                                selectedAlbum = null
                                selectedTab = DeviceLibraryTab.Songs
                            }.padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Text(artist.artist, fontWeight = FontWeight.SemiBold)
                            Text("${tracks.count { it.artist == artist.artist }} tracks", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                }
            }
            else -> {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(filteredTracks, key = { it.id }) { track ->
                        Column(
                            Modifier.fillMaxWidth().clickable {
                                playAt(filteredTracks.indexOf(track), filteredTracks)
                            }.padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Text(track.title, fontWeight = FontWeight.Medium, maxLines = 1)
                            Text("${track.artist} · ${track.album}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        if (current != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                tonalElevation = 4.dp,
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(current.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(current.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                    Slider(
                        value = positionMs.coerceIn(0, durationMs).toFloat(),
                        onValueChange = { positionMs = it.toInt() },
                        onValueChangeFinished = { runCatching { player.seekTo(positionMs) } },
                        valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        TextButton(onClick = { if (currentIndex > 0) playAt(currentIndex - 1) }) { Text(textPrevious) }
                        Spacer(Modifier.size(8.dp))
                        Button(
                            onClick = {
                                when {
                                    buffering -> Unit
                                    playing -> {
                                        runCatching { player.pause() }
                                        playing = false
                                    }
                                    runCatching { player.isPlaying }.getOrDefault(false) -> Unit
                                    else -> runCatching { player.start(); playing = true }
                                }
                            },
                            enabled = !buffering,
                        ) { Text(when { buffering -> textLoading; playing -> textPause; else -> textPlay }) }
                        Spacer(Modifier.size(8.dp))
                        TextButton(onClick = { if (currentIndex < activeQueue.lastIndex) playAt(currentIndex + 1) }) { Text(textNext) }
                    }
                }
            }
        }
    }
}
