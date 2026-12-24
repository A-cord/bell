// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.data.network

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.provider.MediaStore
import com.mocharealm.bell.data.platform.DeviceAudioPermissionBroker
import com.mocharealm.bell.data.network.plex.parsePlexLyrics
import com.mocharealm.bell.domain.model.ArtworkImageType
import com.mocharealm.bell.domain.model.AccountDevice
import com.mocharealm.bell.domain.model.CreditDocument
import com.mocharealm.bell.domain.model.AudioQuality
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.LibraryPreferenceKey
import com.mocharealm.bell.domain.model.LibraryPreferences
import com.mocharealm.bell.domain.model.LyricDocument
import com.mocharealm.bell.domain.model.NamedItem
import com.mocharealm.bell.domain.model.MusicError
import com.mocharealm.bell.domain.model.MusicErrorKind
import com.mocharealm.bell.domain.model.MusicException
import com.mocharealm.bell.domain.model.PlaylistInfo
import com.mocharealm.bell.domain.model.ServerProtocol
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.domain.model.User
import com.mocharealm.bell.domain.model.UserProfile
import com.mocharealm.bell.domain.repository.PlaybackQueueEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

/** Routes Device sessions to Android's indexed audio collection and leaves server sessions alone. */
class AndroidDeviceMusicApi(
    private val context: Context,
    private val server: ServerApi,
) : ServerApi by server {
    private val resolver = context.contentResolver
    private val deviceTracksLock = Any()
    @Volatile private var cachedDeviceIndex: DeviceIndex? = null
    private val deviceLyricsCache =
        java.util.concurrent.ConcurrentHashMap<Long, LyricDocument>()
    private val deviceMusicObserver =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                cachedDeviceIndex = null
                deviceLyricsCache.clear()
            }
        }

    init {
        resolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            deviceMusicObserver,
        )
    }

    override suspend fun login(
        server: String,
        username: String,
        password: String,
        deviceId: String,
        protocol: ServerProtocol?,
    ): Session {
        if (protocol != ServerProtocol.Device)
            return this.server.login(server, username, password, deviceId, protocol)
        if (!DeviceAudioPermissionBroker.ensureGranted(context)) {
            throw MusicException(MusicError(MusicErrorKind.DevicePermissionRequired))
        }
        return Session(
            server = "device://local",
            token = "device-library",
            user = User("device-library", "Device"),
            deviceId = deviceId,
            serverName = "Device",
            serverId = "device-library",
            protocol = ServerProtocol.Device,
        )
    }

    override suspend fun serverName(session: Session): String =
        if (session.isDeviceLibrary()) "Device" else server.serverName(session)

    override suspend fun profile(session: Session): UserProfile =
        if (session.isDeviceLibrary()) UserProfile() else server.profile(session)

    override suspend fun supportsQuickConnect(session: Session): Boolean =
        if (session.isDeviceLibrary()) false else server.supportsQuickConnect(session)

    override suspend fun quickConnectEnabled(session: Session): Boolean =
        if (session.isDeviceLibrary()) false else server.quickConnectEnabled(session)

    override suspend fun listDevices(session: Session): List<AccountDevice> =
        if (session.isDeviceLibrary()) emptyList() else server.listDevices(session)

    override suspend fun changeServerAddress(session: Session, address: String): Session =
        if (session.isDeviceLibrary()) session else server.changeServerAddress(session, address)

    override fun avatar(session: Session, tag: String?): String =
        if (session.isDeviceLibrary()) "" else server.avatar(session, tag)

    override suspend fun items(
        session: Session,
        type: String,
        parent: String?,
        search: String?,
        favorites: Boolean,
    ): List<Item> =
        if (!session.isDeviceLibrary()) server.items(session, type, parent, search, favorites)
        else {
            val index = deviceIndex()
            val term = search?.trim()?.takeIf(String::isNotEmpty)
            when (type) {
                "Audio" -> {
                    val selectedTracks =
                        when {
                            parent.isNullOrBlank() -> index.tracks
                            parent.startsWith(ALBUM_PREFIX) ->
                                index.tracksByAlbum[parent.removePrefix(ALBUM_PREFIX)].orEmpty()
                            parent.startsWith(ARTIST_PREFIX) ->
                                index.tracksByArtist[parent.removePrefix(ARTIST_PREFIX)].orEmpty()
                            else -> emptyList()
                        }
                    selectedTracks.asSequence()
                        .filter { track ->
                            term == null ||
                                track.title.contains(term, ignoreCase = true) ||
                                track.album.contains(term, ignoreCase = true) ||
                                track.artist.contains(term, ignoreCase = true) ||
                                track.albumArtist.contains(term, ignoreCase = true)
                        }
                        .map(DeviceTrack::toItem)
                        .toList()
                }
                "MusicAlbum" -> index.albums.filter { album ->
                    term == null || album.name.contains(term, ignoreCase = true) ||
                        album.albumArtist.orEmpty().contains(term, ignoreCase = true)
                }
                "MusicArtist" -> index.artists.filter { artist ->
                    term == null || artist.name.contains(term, ignoreCase = true)
                }
                else -> emptyList()
            }
        }

    override suspend fun query(
        session: Session,
        type: String,
        sort: String,
        descending: Boolean,
        limit: Int,
        extra: Map<String, String>,
    ): List<Item> =
        if (session.isDeviceLibrary()) {
            val artistIds =
                extra["ArtistIds"]
                    ?.split(',')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.toSet()
                    .orEmpty()
            val items =
                items(session, type).filter { item ->
                    artistIds.isEmpty() ||
                        item.artistItems.any { it.id in artistIds } ||
                        item.albumArtists.any { it.id in artistIds }
                }
            val sorted =
                when (sort) {
                    "DateCreated", "DateLastMediaAdded" -> items.sortedBy { it.created.orEmpty() }
                    else -> items.sortedBy { it.sortName ?: it.name }
                }
            (if (descending) sorted.reversed() else sorted).take(limit.coerceAtLeast(0))
        } else server.query(session, type, sort, descending, limit, extra)

    override suspend fun credits(session: Session, id: String): CreditDocument? =
        if (session.isDeviceLibrary()) null else server.credits(session, id)

    override suspend fun recommendations(session: Session): List<Item> =
        if (session.isDeviceLibrary()) emptyList() else server.recommendations(session)

    override suspend fun genres(session: Session): List<Item> =
        if (session.isDeviceLibrary()) emptyList() else server.genres(session)

    override suspend fun mix(session: Session, seed: String): List<Item> =
        if (session.isDeviceLibrary()) emptyList() else server.mix(session, seed)

    override suspend fun byIds(session: Session, ids: List<String>): List<Item> =
        if (session.isDeviceLibrary()) {
            val found = deviceIndex().itemsById
            ids.mapNotNull(found::get)
        } else server.byIds(session, ids)

    override suspend fun item(session: Session, id: String): Item =
        if (session.isDeviceLibrary()) {
            deviceIndex().itemsById[id]
                ?: throw IllegalArgumentException("The selected song is no longer on this device.")
        } else server.item(session, id)

    override suspend fun artists(session: Session): List<Item> =
        if (session.isDeviceLibrary()) deviceIndex().artists else server.artists(session)

    override fun image(session: Session, item: Item, width: Int): String =
        if (session.isDeviceLibrary()) deviceArtwork(item).orEmpty()
        else server.image(session, item, width)

    override fun image(
        session: Session,
        item: Item,
        type: ArtworkImageType,
        width: Int,
    ): String? =
        if (session.isDeviceLibrary()) null else server.image(session, item, type, width)

    override suspend fun search(
        session: Session,
        term: String,
        favorites: Boolean,
    ): List<Item> =
        if (session.isDeviceLibrary()) {
            val normalized = term.trim()
            deviceIndex().tracks.asSequence()
                .filter {
                    it.title.contains(normalized, true) ||
                        it.album.contains(normalized, true) ||
                        it.artist.contains(normalized, true) ||
                        it.albumArtist.contains(normalized, true)
                }
                .map(DeviceTrack::toItem)
                .toList()
        } else server.search(session, term, favorites)

    override suspend fun lyrics(session: Session, id: String): LyricDocument =
        if (session.isDeviceLibrary()) deviceLyrics(id) else server.lyrics(session, id)

    private suspend fun deviceLyrics(id: String): LyricDocument = withContext(Dispatchers.IO) {
        val mediaId = id.removePrefix(SONG_PREFIX).toLongOrNull()
            ?: return@withContext LyricDocument()
        deviceLyricsCache[mediaId]?.let { return@withContext it }
        val track = deviceIndex().tracksById[mediaId]
            ?: return@withContext LyricDocument()

        // .lrc files are not audio media. Access them through MediaStore.Files instead of DATA
        // paths, which are not readable under Android scoped storage.
        // On Android 13+ MediaStore.Files may deny non-audio sidecars even when audio
        // permission is granted. Treat that as a missing sidecar and still inspect tags.
        val sidecarLyrics = runCatching { readSidecarLyrics(track) }.getOrNull()
        val embeddedLyrics = if (sidecarLyrics.isNullOrBlank()) {
            readEmbeddedAudioLyrics(
                context,
                ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId),
            )
        } else null
        val raw = sidecarLyrics?.takeIf(String::isNotBlank) ?: embeddedLyrics
        val document =
            if (raw.isNullOrBlank()) LyricDocument()
            else LyricDocument(tracks = listOf(parsePlexLyrics(raw, null)))
        if (document.tracks.any { it.lines.isNotEmpty() } || document.legacy.isNotEmpty())
            deviceLyricsCache.putIfAbsent(mediaId, document) ?: document
        else document
    }

    private fun readSidecarLyrics(track: DeviceTrack): String? {
        val displayName = track.displayName?.takeIf(String::isNotBlank) ?: return null
        val stem = displayName.substringBeforeLast('.', displayName)
        val names = linkedSetOf(
            "$stem.lrc",
            "$displayName.lrc",
            "${track.title}.lrc",
            "${track.artist} - ${track.title}.lrc",
        ).map { it.lowercase() }
        val placeholders = names.joinToString(",") { "?" }
        val selection = buildString {
            append("LOWER(${MediaStore.MediaColumns.DISPLAY_NAME}) IN ($placeholders)")
            track.relativePath?.let { append(" AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?") }
            append(" AND ${MediaStore.MediaColumns.SIZE} > 0")
        }
        val args = buildList {
            addAll(names)
            track.relativePath?.let(::add)
        }.toTypedArray()
        val filesUri = MediaStore.Files.getContentUri("external")
        val cursor = resolver.query(
            filesUri,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE),
            selection,
            args,
            null,
        ) ?: return null
        return cursor.use { result ->
            val idColumn = result.getColumnIndex(MediaStore.MediaColumns._ID)
            while (idColumn >= 0 && result.moveToNext()) {
                val fileId = result.getLong(idColumn)
                val uri = ContentUris.withAppendedId(filesUri, fileId)
                readBoundedUtfText(uri)?.let { text ->
                    if (text.isNotBlank()) return@use text
                }
            }
            null
        }
    }

    private fun readBoundedUtfText(uri: Uri): String? = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > MAX_LYRICS_BYTES) return@use null
                output.write(buffer, 0, count)
            }
            val bytes = output.toByteArray()
            when {
                bytes.size >= 2 && bytes[0] == 0xff.toByte() && bytes[1] == 0xfe.toByte() ->
                    String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
                bytes.size >= 2 && bytes[0] == 0xfe.toByte() && bytes[1] == 0xff.toByte() ->
                    String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
                else -> String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
            }
        }
    }.getOrNull()

    override suspend fun playlistTracks(session: Session, id: String): List<Item> =
        if (session.isDeviceLibrary()) emptyList() else server.playlistTracks(session, id)

    override suspend fun playlistInfo(session: Session, id: String): PlaylistInfo =
        if (session.isDeviceLibrary()) PlaylistInfo() else server.playlistInfo(session, id)

    override suspend fun addToPlaylist(session: Session, id: String, ids: List<String>) {
        if (!session.isDeviceLibrary()) server.addToPlaylist(session, id, ids)
    }

    override suspend fun createPlaylist(session: Session, name: String, ids: List<String>): String =
        if (session.isDeviceLibrary()) error("Playlists are not available in Device mode")
        else server.createPlaylist(session, name, ids)

    override suspend fun setPlaylistCover(session: Session, id: String, jpeg: ByteArray) {
        if (!session.isDeviceLibrary()) server.setPlaylistCover(session, id, jpeg)
    }

    override suspend fun renamePlaylist(session: Session, item: Item, name: String) {
        if (!session.isDeviceLibrary()) server.renamePlaylist(session, item, name)
    }

    override suspend fun deleteItem(session: Session, id: String) {
        if (!session.isDeviceLibrary()) server.deleteItem(session, id)
    }

    override suspend fun preferences(session: Session): LibraryPreferences =
        if (session.isDeviceLibrary()) LibraryPreferences() else server.preferences(session)

    override suspend fun savePreferences(
        session: Session,
        key: LibraryPreferenceKey,
        values: List<String>,
    ) {
        if (!session.isDeviceLibrary()) server.savePreferences(session, key, values)
    }

    override suspend fun suggestLess(session: Session, id: String) {
        if (!session.isDeviceLibrary()) server.suggestLess(session, id)
    }

    override suspend fun favorite(session: Session, item: Item, value: Boolean) {
        if (!session.isDeviceLibrary()) server.favorite(session, item, value)
    }

    override suspend fun report(
        session: Session,
        event: String,
        item: Item,
        position: Long,
        paused: Boolean,
        queue: List<PlaybackQueueEntry>,
        playingEntryId: String?,
        volume: Int?,
    ) {
        if (!session.isDeviceLibrary())
            server.report(session, event, item, position, paused, queue, playingEntryId, volume)
    }

    override fun timeSeekUrl(
        session: Session,
        id: String,
        quality: AudioQuality,
    ): ((Long) -> String)? =
        if (session.isDeviceLibrary()) null else server.timeSeekUrl(session, id, quality)

    override suspend fun stream(
        session: Session,
        id: String,
        quality: AudioQuality,
    ): String =
        if (session.isDeviceLibrary()) {
            val mediaId = id.removePrefix(SONG_PREFIX).toLongOrNull()
                ?: throw IllegalArgumentException("Invalid device music item")
            ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
                .toString()
        } else server.stream(session, id, quality)

    override suspend fun offlineItems(
        session: Session,
        type: String,
        parent: String?,
        search: String?,
        favorites: Boolean,
    ): List<Item> =
        if (session.isDeviceLibrary()) items(session, type, parent, search, favorites)
        else server.offlineItems(session, type, parent, search, favorites)

    override suspend fun offlinePlaylistTracks(session: Session, id: String): List<Item> =
        if (session.isDeviceLibrary()) emptyList() else server.offlinePlaylistTracks(session, id)

    override fun artworkUrl(session: Session, item: Item, width: Int): String =
        if (session.isDeviceLibrary()) deviceArtwork(item).orEmpty()
        else server.artworkUrl(session, item, width)

    override suspend fun load(url: String): ByteArray =
        if (url.startsWith("content://", ignoreCase = true)) {
            withContext(Dispatchers.IO) {
                checkNotNull(resolver.openInputStream(Uri.parse(url))) {
                    "Could not open device artwork"
                }.use { it.readBytes() }
            }
        } else server.load(url)

    override suspend fun analysisDocument(session: Session, itemId: String): String? =
        if (session.isDeviceLibrary()) null else server.analysisDocument(session, itemId)

    override suspend fun playbackDevices(
        session: Session,
    ): List<com.mocharealm.bell.domain.repository.RemotePlaybackDevice> =
        if (session.isDeviceLibrary()) emptyList() else server.playbackDevices(session)

    private suspend fun deviceIndex(): DeviceIndex = withContext(Dispatchers.IO) {
        cachedDeviceIndex ?: synchronized(deviceTracksLock) {
            cachedDeviceIndex ?: buildDeviceIndex(queryDeviceTracks()).also {
                cachedDeviceIndex = it
            }
        }
    }

    private fun buildDeviceIndex(tracks: List<DeviceTrack>): DeviceIndex {
        val songs = tracks.map(DeviceTrack::toItem)
        val albumItems = albums(tracks)
        val artistItems = artists(tracks)
        val byArtist = tracks
            .flatMap { track ->
                listOf(track.artistKey to track, track.albumArtistKey to track)
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, values) -> values.distinctBy(DeviceTrack::id) }
        return DeviceIndex(
            tracks = tracks,
            tracksById = tracks.associateBy(DeviceTrack::id),
            tracksByAlbum = tracks.groupBy(DeviceTrack::albumIdentifier),
            tracksByArtist = byArtist,
            albums = albumItems,
            artists = artistItems,
            itemsById = (songs + albumItems + artistItems).associateBy(Item::id),
        )
    }

    private fun queryDeviceTracks(): List<DeviceTrack> {
        val projection =
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ARTIST_ID,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                ALBUM_ARTIST_COLUMN,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH,
            )
        val cursor =
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0",
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
            ) ?: return emptyList()
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) {
                    val id = result.long(MediaStore.Audio.Media._ID)
                    if (id <= 0) continue
                    val title = result.string(MediaStore.Audio.Media.TITLE).orEmpty()
                    val artist = result.string(MediaStore.Audio.Media.ARTIST).orEmpty()
                    val album = result.string(MediaStore.Audio.Media.ALBUM).orEmpty()
                    val artistId = result.long(MediaStore.Audio.Media.ARTIST_ID)
                    val albumId = result.long(MediaStore.Audio.Media.ALBUM_ID)
                    val albumArtist =
                        result.string(ALBUM_ARTIST_COLUMN).orEmpty().ifBlank {
                            artist.ifBlank { "Unknown artist" }
                        }
                    val duration = result.long(MediaStore.Audio.Media.DURATION)
                    val dateAdded = result.long(MediaStore.Audio.Media.DATE_ADDED)
                    add(
                        DeviceTrack(
                            id = id,
                            title = title.ifBlank { "Unknown title" },
                            artist = artist.ifBlank { "Unknown artist" },
                            artistId = artistId,
                            album = album.ifBlank { "Unknown album" },
                            albumId = albumId,
                            albumArtist = albumArtist,
                            durationMs = duration,
                            trackNumber = result.long(MediaStore.Audio.Media.TRACK).toInt(),
                            year = result.long(MediaStore.Audio.Media.YEAR).toInt().takeIf { it > 0 },
                            mimeType = result.string(MediaStore.Audio.Media.MIME_TYPE),
                            dateAdded = dateAdded,
                            displayName = result.string(MediaStore.MediaColumns.DISPLAY_NAME),
                            relativePath = result.string(MediaStore.MediaColumns.RELATIVE_PATH),
                        )
                    )
                }
            }
        }
    }

    private fun albums(tracks: List<DeviceTrack>): List<Item> =
        tracks
            .groupBy { track ->
                if (track.albumId > 0) "id:${track.albumId}" else "name:${track.album}"
            }
            .values
            .map { group ->
                val first = group.first()
                val artist = first.albumArtist.ifBlank { first.artist }
                Item(
                    id = "$ALBUM_PREFIX${first.albumIdentifier}",
                    name = first.album,
                    type = "MusicAlbum",
                    albumArtist = artist,
                    artists = listOf(artist),
                    year = group.mapNotNull(DeviceTrack::year).firstOrNull(),
                    created = group.maxOfOrNull(DeviceTrack::dateText),
                    sortName = first.album,
                    artistItems = listOf(NamedItem("$ARTIST_PREFIX${first.albumArtistKey}", artist)),
                    albumArtists = listOf(NamedItem("$ARTIST_PREFIX${first.albumArtistKey}", artist)),
                )
            }
            .sortedBy { it.sortName ?: it.name }

    private fun artists(tracks: List<DeviceTrack>): List<Item> =
        tracks
            .flatMap { track ->
                listOf(track.artist to track.artistKey, track.albumArtist to track.albumArtistKey)
            }
            .distinctBy { it.second }
            .groupBy({ it.second }, { it.first })
            .map { (key, names) ->
                Item(
                    id = "$ARTIST_PREFIX$key",
                    name = names.first(),
                    type = "MusicArtist",
                    sortName = names.first(),
                )
            }
            .sortedBy { it.sortName ?: it.name }

    private fun deviceArtwork(item: Item): String? {
        val albumId = item.albumId?.removePrefix(ALBUM_PREFIX)?.toLongOrNull()
            ?: item.id.takeIf { it.startsWith(ALBUM_PREFIX) }
                ?.removePrefix(ALBUM_PREFIX)?.toLongOrNull()
            ?: return null
        if (albumId <= 0) return null
        return ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"),
            albumId,
        ).toString()
    }

    private fun Session.isDeviceLibrary() = protocol == ServerProtocol.Device

    private data class DeviceIndex(
        val tracks: List<DeviceTrack>,
        val tracksById: Map<Long, DeviceTrack>,
        val tracksByAlbum: Map<String, List<DeviceTrack>>,
        val tracksByArtist: Map<String, List<DeviceTrack>>,
        val albums: List<Item>,
        val artists: List<Item>,
        val itemsById: Map<String, Item>,
    )

    private data class DeviceTrack(
        val id: Long,
        val title: String,
        val artist: String,
        val artistId: Long,
        val album: String,
        val albumId: Long,
        val albumArtist: String,
        val durationMs: Long,
        val trackNumber: Int,
        val year: Int?,
        val mimeType: String?,
        val dateAdded: Long,
        val displayName: String?,
        val relativePath: String?,
    ) {
        val artistKey: String
            get() =
                if (artistId > 0) artistId.toString()
                else artist.lowercase().hashCode().toString()

        val albumArtistKey: String
            get() =
                if (albumArtist.equals(artist, ignoreCase = true)) artistKey
                else albumArtist.lowercase().hashCode().toString()

        val albumIdentifier: String
            get() = if (albumId > 0) albumId.toString() else album.hashCode().toString()

        val dateText: String
            get() = if (dateAdded > 0) Instant.ofEpochSecond(dateAdded).toString() else ""

        fun toItem() =
            Item(
                id = "$SONG_PREFIX$id",
                name = title,
                type = "Audio",
                album = album,
                albumId = "$ALBUM_PREFIX$albumIdentifier",
                albumArtist = albumArtist,
                artists = listOf(artist),
                ticks = durationMs * 10_000L,
                number = trackNumber.takeIf { it > 0 },
                container = mimeType?.substringAfter('/'),
                year = year,
                created = dateText,
                sortName = title,
                artistItems = listOf(NamedItem("$ARTIST_PREFIX$artistKey", artist)),
                albumArtists = listOf(NamedItem("$ARTIST_PREFIX$albumArtistKey", albumArtist)),
            )
    }

    private companion object {
        const val ALBUM_ARTIST_COLUMN = "album_artist"
        const val SONG_PREFIX = "device-song:"
        const val ALBUM_PREFIX = "device-album:"
        const val ARTIST_PREFIX = "device-artist:"
        const val MAX_LYRICS_BYTES = 1024L * 1024L
    }
}

private fun Cursor.string(column: String): String? {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getString(index) else null
}

private fun Cursor.long(column: String): Long {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getLong(index) else 0L
}
