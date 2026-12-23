// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.mocharealm.bell.domain.model.LyricDocument
import com.mocharealm.bell.domain.model.PlaybackSource
import com.mocharealm.bell.domain.playback.AudioPlayer
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.device_music_loading
import com.mocharealm.bell.resources.device_music_no_files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext
import java.io.File

private data class DeviceAudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumId: Long,
    val uri: Uri,
    val dataPath: String,
    val displayName: String,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val artworkUri: String? = null,
) {
    fun toBellTrack() =
        BellDeviceMusicTrack(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            albumId = albumId,
            artworkUri = artworkUri,
            dateAddedSeconds = dateAddedSeconds,
        )
}

/** MediaStore-backed local library shown inside the same Bell music interface as server libraries. */
@Composable
internal fun DeviceMusicLibrary(onBack: () -> Unit, darkTheme: Boolean) {
    val context = LocalContext.current
    val textNoDeviceMusic = stringResource(Res.string.device_music_no_files)
    val textLoading = stringResource(Res.string.device_music_loading)
    val engine = remember { GlobalContext.get().get<AudioPlayer>() }
    val scope = rememberCoroutineScope()

    var tracks by remember { mutableStateOf<List<DeviceAudioTrack>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var activeQueue by remember { mutableStateOf<List<DeviceAudioTrack>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }
    var playbackRevision by remember { mutableIntStateOf(0) }
    var playbackJob by remember { mutableStateOf<Job?>(null) }
    var currentLyrics by remember { mutableStateOf(LyricDocument()) }

    suspend fun loadTracks(): List<DeviceAudioTrack> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        val result = mutableListOf<DeviceAudioTrack>()
        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC, ${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val pathColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val nameColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val addedColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val artist = cursor.getString(artistColumn)?.takeIf(String::isNotBlank) ?: "Unknown artist"
                val album = cursor.getString(albumColumn)?.takeIf(String::isNotBlank) ?: "Unknown album"
                val mediaAlbumId = cursor.getLong(albumIdColumn)
                val trackUri = ContentUris.withAppendedId(collection, id)
                val mediaDuration = cursor.getLong(durationColumn).coerceAtLeast(0L)
                result += DeviceAudioTrack(
                    id = id,
                    title = cursor.getString(titleColumn)?.takeIf(String::isNotBlank) ?: "Unknown title",
                    artist = artist,
                    album = album,
                    durationMs = mediaDuration.takeIf { it > 0L } ?: readDurationMs(context, trackUri),
                    albumId = mediaAlbumId.takeIf { it > 0L } ?: unknownAlbumId(album, artist),
                    uri = trackUri,
                    dataPath = if (pathColumn >= 0) cursor.getString(pathColumn).orEmpty() else "",
                    displayName = if (nameColumn >= 0) cursor.getString(nameColumn).orEmpty() else "",
                    sizeBytes = if (sizeColumn >= 0) cursor.getLong(sizeColumn).coerceAtLeast(0L) else 0L,
                    dateAddedSeconds = if (addedColumn >= 0) cursor.getLong(addedColumn).coerceAtLeast(0L) else 0L,
                )
            }
        }
        attachArtwork(context, result)
    }

    LaunchedEffect(Unit) {
        loading = true
        tracks = runCatching { loadTracks() }.getOrDefault(emptyList())
        loading = false
    }

    fun playAt(index: Int, queue: List<DeviceAudioTrack> = activeQueue, startPositionMs: Long = 0L) {
        val target = queue.getOrNull(index) ?: return
        playbackJob?.cancel()
        activeQueue = queue
        currentIndex = index
        positionMs = startPositionMs.coerceAtLeast(0L)
            .coerceAtMost(target.durationMs.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()))
            .toInt()
        durationMs = target.durationMs.coerceAtLeast(1L)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        currentLyrics = LyricDocument()
        buffering = true
        playing = false
        playbackJob = scope.launch {
            try {
                val file = materializeAudioFile(context, target)
                val lyrics = withContext(Dispatchers.IO) { readEmbeddedLyrics(file) }
                engine.play(
                    PlaybackSource(file.toURI().toString(), "device-media:${target.id}"),
                    target.durationMs,
                    positionMs.toLong(),
                )
                currentLyrics = lyrics
                playbackRevision++
                val snapshot = engine.snapshot()
                positionMs = snapshot.positionMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                durationMs = snapshot.durationMs.takeIf { it > 0L }
                    ?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: durationMs
                playing = !snapshot.paused
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                buffering = false
                playing = false
                Toast.makeText(
                    context,
                    "Unable to play this audio file: ${error.message?.take(90).orEmpty()}",
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                buffering = false
            }
        }
    }

    LaunchedEffect(playbackRevision) {
        if (playbackRevision == 0) return@LaunchedEffect
        while (true) {
            val snapshot = engine.snapshot()
            if (!buffering) {
                positionMs = snapshot.positionMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                if (snapshot.durationMs > 0L)
                    durationMs = snapshot.durationMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                playing = !snapshot.paused && !snapshot.failed && !snapshot.ended
                if (snapshot.failed) {
                    Toast.makeText(context, "Playback failed for this file", Toast.LENGTH_SHORT).show()
                    playing = false
                    break
                }
                if (snapshot.ended) {
                    val nextIndex = currentIndex + 1
                    if (nextIndex in activeQueue.indices) playAt(nextIndex)
                    else playing = false
                    break
                }
            }
            delay(220)
        }
    }

    DisposableEffect(engine) {
        onDispose {
            playbackJob?.cancel()
            engine.stop()
        }
    }

    fun togglePlayback() {
        if (buffering || currentIndex < 0) return
        val shouldPause = playing
        engine.pause(shouldPause)
        playing = !shouldPause
    }

    BellDeviceMusicUi(
        tracks = tracks.map(DeviceAudioTrack::toBellTrack),
        queue = activeQueue.map(DeviceAudioTrack::toBellTrack),
        currentIndex = currentIndex,
        isPlaying = playing,
        isBuffering = buffering,
        positionMs = positionMs.toLong(),
        lyrics = currentLyrics,
        darkTheme = darkTheme,
        loading = loading,
        emptyMessage = textNoDeviceMusic,
        loadingMessage = textLoading,
        loadArtwork = { item, _, _ -> item.imageTags["Primary"] },
        loadArtworkPixels = { url ->
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(url))?.use { it.readBytes() }
                        ?: ByteArray(0)
                }.getOrDefault(ByteArray(0))
            }
        },
        onPlay = { selected, index, startPosition ->
            val orderedQueue = selected.mapNotNull { requested ->
                tracks.firstOrNull { it.id == requested.id }
            }
            if (orderedQueue.isNotEmpty())
                playAt(index.coerceIn(orderedQueue.indices), orderedQueue, startPosition)
        },
        onToggle = ::togglePlayback,
        onSeek = { seekMs ->
            val bounded = seekMs.coerceAtLeast(0L).coerceAtMost(durationMs.toLong())
            positionMs = bounded.toInt()
            scope.launch { runCatching { engine.seekTo(bounded) } }
        },
        onPrevious = {
            if (currentIndex > 0) playAt(currentIndex - 1)
            else if (currentIndex >= 0) playAt(0)
        },
        onNext = {
            if (currentIndex in 0 until activeQueue.lastIndex) playAt(currentIndex + 1)
        },
        onBack = onBack,
    )
}


private fun readDurationMs(context: Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    } catch (_: Exception) {
        0L
    } finally {
        retriever.release()
    }
}

private fun unknownAlbumId(album: String, artist: String): Long {
    val hash = (album.trim().lowercase() + "\u0000" + artist.trim().lowercase()).hashCode().toLong()
    return -(kotlin.math.abs(hash) + 1L)
}

private suspend fun materializeAudioFile(context: Context, track: DeviceAudioTrack): File =
    withContext(Dispatchers.IO) {
        val direct = track.dataPath.takeIf(String::isNotBlank)?.let(::File)
        if (direct != null && direct.isFile && direct.canRead()) return@withContext direct

        val extension = track.displayName.substringAfterLast('.', "audio")
            .lowercase().filter { it.isLetterOrDigit() }.take(10).ifBlank { "audio" }
        val directory = File(context.cacheDir, "local-music-cache").apply { mkdirs() }
        val cached = File(directory, "${track.id}.$extension")
        if (!cached.isFile || (track.sizeBytes > 0L && cached.length() != track.sizeBytes)) {
            val temporary = File(directory, "${track.id}.$extension.part")
            context.contentResolver.openInputStream(track.uri)?.use { input ->
                temporary.outputStream().buffered().use { output -> input.copyTo(output) }
            } ?: error("Android could not open the selected music file")
            if (track.sizeBytes > 0L && temporary.length() != track.sizeBytes) {
                temporary.delete()
                error("The selected music file could not be read completely")
            }
            if (cached.exists()) cached.delete()
            check(temporary.renameTo(cached)) { "Unable to cache the selected music file" }
        }
        check(cached.isFile && cached.length() > 0L) { "The selected music file is empty" }
        cached
    }

private fun attachArtwork(context: Context, tracks: List<DeviceAudioTrack>): List<DeviceAudioTrack> {
    if (tracks.isEmpty()) return tracks
    val cache = File(context.cacheDir, "local-music-artwork").apply { mkdirs() }
    val artByAlbum = mutableMapOf<Long, String?>()
    tracks.groupBy { it.albumId }.forEach { (albumId, albumTracks) ->
        val providerUri = if (albumId > 0L) {
            Uri.parse("content://media/external/audio/albumart/$albumId")
        } else {
            Uri.withAppendedPath(albumTracks.first().uri, "albumart")
        }
        val providerHasArt = runCatching {
            context.contentResolver.openAssetFileDescriptor(providerUri, "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (providerHasArt) {
            artByAlbum[albumId] = providerUri.toString()
            return@forEach
        }

        val folderCover = albumTracks.asSequence().mapNotNull { track ->
            track.dataPath.takeIf(String::isNotBlank)?.let { File(it).parentFile }
        }.distinct().flatMap { directory ->
            sequenceOf("cover.jpg", "folder.jpg", "front.jpg", "album.jpg", "cover.png", "folder.png")
                .map { File(directory, it) }
        }.firstOrNull { it.isFile && it.length() > 0L }?.toURI()?.toString()
        if (folderCover != null) {
            artByAlbum[albumId] = folderCover
            return@forEach
        }

        // One track may have no cover even when another track on the same album does.
        val extracted = albumTracks.firstNotNullOfOrNull { track ->
            runCatching {
                val retriever = MediaMetadataRetriever()
                val bytes = try {
                    retriever.setDataSource(context, track.uri)
                    retriever.embeddedPicture
                } finally {
                    retriever.release()
                }
                bytes?.let {
                    val file = File(cache, "${albumId.takeIf { it > 0L } ?: track.id}.jpg")
                    if (!file.isFile || file.length() != it.size.toLong()) file.writeBytes(it)
                    Uri.fromFile(file).toString()
                }
            }.getOrNull()
        }
        artByAlbum[albumId] = extracted
    }
    return tracks.map { it.copy(artworkUri = artByAlbum[it.albumId]) }
}
