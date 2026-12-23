// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.data.network

import com.mocharealm.bell.domain.model.ArtworkImageType
import com.mocharealm.bell.domain.model.AudioQuality
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.LibraryPreferenceKey
import com.mocharealm.bell.domain.model.ServerProtocol
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.domain.model.SyncPlayRequest
import com.mocharealm.bell.domain.repository.PlaybackQueueEntry
import com.mocharealm.bell.domain.repository.RemotePlaybackCommand

internal class ProtocolServerApi(
    private val probe: ServerProtocolProbe,
    private val mediaBrowser: ServerApi,
    private val plex: ServerApi,
    private val subsonic: ServerApi,
) : ServerApi {
    private fun backend(protocol: ServerProtocol): ServerApi =
        when (protocol) {
            ServerProtocol.Device,
            ServerProtocol.Jellyfin,
            ServerProtocol.Emby -> mediaBrowser
            ServerProtocol.Plex -> plex
            ServerProtocol.Subsonic -> subsonic
        }

    private fun backend(session: Session) = backend(session.protocol)

    override suspend fun analysisDocument(session: Session, itemId: String) =
        backend(session).analysisDocument(session, itemId)

    override suspend fun detectServerProtocol(server: String) =
        probe.detect(normalizeServerAddress(server))

    override suspend fun login(
        server: String,
        username: String,
        password: String,
        deviceId: String,
    ) = login(server, username, password, deviceId, null)

    override suspend fun login(
        server: String,
        username: String,
        password: String,
        deviceId: String,
        protocol: ServerProtocol?,
    ): Session {
        val selected = protocol ?: detectServerProtocol(server) ?: ServerProtocol.Jellyfin
        return backend(selected).login(server, username, password, deviceId, selected)
    }

    override suspend fun authorizePlex(
        server: String,
        deviceId: String,
        openBrowser: (String) -> Unit,
    ) = plex.authorizePlex(server, deviceId, openBrowser)

    override suspend fun load(url: String) = mediaBrowser.load(url)

    override suspend fun serverName(session: Session) = backend(session).serverName(session)

    override suspend fun profile(session: Session) = backend(session).profile(session)

    override fun avatar(session: Session, tag: String?) = backend(session).avatar(session, tag)

    override suspend fun supportsQuickConnect(session: Session) =
        backend(session).supportsQuickConnect(session)

    override suspend fun quickConnectEnabled(session: Session) =
        backend(session).quickConnectEnabled(session)

    override suspend fun authorizeQuickConnect(session: Session, code: String) =
        backend(session).authorizeQuickConnect(session, code)

    override suspend fun listDevices(session: Session) = backend(session).listDevices(session)

    override suspend fun removeDevice(session: Session, id: String) =
        backend(session).removeDevice(session, id)

    override suspend fun updatePassword(session: Session, current: String, replacement: String) =
        backend(session).updatePassword(session, current, replacement)

    override suspend fun updateAvatar(session: Session, jpeg: ByteArray) =
        backend(session).updateAvatar(session, jpeg)

    override suspend fun changeServerAddress(session: Session, address: String) =
        backend(session).changeServerAddress(session, address)

    override suspend fun credits(session: Session, id: String) =
        backend(session).credits(session, id)

    override suspend fun items(
        session: Session,
        type: String,
        parent: String?,
        search: String?,
        favorites: Boolean,
    ) = backend(session).items(session, type, parent, search, favorites)

    override suspend fun query(
        session: Session,
        type: String,
        sort: String,
        descending: Boolean,
        limit: Int,
        extra: Map<String, String>,
    ) = backend(session).query(session, type, sort, descending, limit, extra)

    override suspend fun recommendations(session: Session) =
        backend(session).recommendations(session)

    override suspend fun genres(session: Session) = backend(session).genres(session)

    override suspend fun mix(session: Session, seed: String) = backend(session).mix(session, seed)

    override suspend fun byIds(session: Session, ids: List<String>) =
        backend(session).byIds(session, ids)

    override suspend fun item(session: Session, id: String) = backend(session).item(session, id)

    override suspend fun itemDocument(session: Session, id: String) =
        backend(session).itemDocument(session, id)

    override suspend fun artists(session: Session) = backend(session).artists(session)

    override fun image(session: Session, item: Item, width: Int) =
        backend(session).image(session, item, width)

    override fun image(session: Session, item: Item, type: ArtworkImageType, width: Int) =
        backend(session).image(session, item, type, width)

    override suspend fun search(session: Session, term: String, favorites: Boolean) =
        backend(session).search(session, term, favorites)

    override suspend fun lyrics(session: Session, id: String) = backend(session).lyrics(session, id)

    override suspend fun lyricDocument(session: Session, id: String) =
        backend(session).lyricDocument(session, id)

    override suspend fun playlistTracks(session: Session, id: String) =
        backend(session).playlistTracks(session, id)

    override suspend fun playlistInfo(session: Session, id: String) =
        backend(session).playlistInfo(session, id)

    override suspend fun addToPlaylist(session: Session, id: String, ids: List<String>) =
        backend(session).addToPlaylist(session, id, ids)

    override suspend fun createPlaylist(session: Session, name: String, ids: List<String>) =
        backend(session).createPlaylist(session, name, ids)

    override suspend fun setPlaylistCover(session: Session, id: String, jpeg: ByteArray) =
        backend(session).setPlaylistCover(session, id, jpeg)

    override suspend fun renamePlaylist(session: Session, item: Item, name: String) =
        backend(session).renamePlaylist(session, item, name)

    override suspend fun deleteItem(session: Session, id: String) =
        backend(session).deleteItem(session, id)

    override suspend fun preferences(session: Session) = backend(session).preferences(session)

    override suspend fun savePreferences(
        session: Session,
        key: LibraryPreferenceKey,
        values: List<String>,
    ) = backend(session).savePreferences(session, key, values)

    override suspend fun suggestLess(session: Session, id: String) =
        backend(session).suggestLess(session, id)

    override suspend fun favorite(session: Session, item: Item, value: Boolean) =
        backend(session).favorite(session, item, value)

    override suspend fun report(
        session: Session,
        event: String,
        item: Item,
        position: Long,
        paused: Boolean,
        queue: List<PlaybackQueueEntry>,
        playingEntryId: String?,
        volume: Int?,
    ) =
        backend(session)
            .report(session, event, item, position, paused, queue, playingEntryId, volume)

    override suspend fun stream(session: Session, id: String, quality: AudioQuality) =
        backend(session).stream(session, id, quality)

    override fun timeSeekUrl(session: Session, id: String, quality: AudioQuality) =
        backend(session).timeSeekUrl(session, id, quality)

    override suspend fun offlineItems(
        session: Session,
        type: String,
        parent: String?,
        search: String?,
        favorites: Boolean,
    ) = backend(session).offlineItems(session, type, parent, search, favorites)

    override suspend fun offlinePlaylistTracks(session: Session, id: String) =
        backend(session).offlinePlaylistTracks(session, id)

    override fun artworkUrl(session: Session, item: Item, width: Int) =
        backend(session).artworkUrl(session, item, width)

    override suspend fun users(session: Session) = backend(session).users(session)

    override suspend fun groups(session: Session) = backend(session).groups(session)

    override suspend fun serverTime(session: Session) = backend(session).serverTime(session)

    override suspend fun request(session: Session, request: SyncPlayRequest) =
        backend(session).request(session, request)

    override fun events(session: Session) = backend(session).events(session)

    override suspend fun playbackDevices(session: Session) =
        backend(session).playbackDevices(session)

    override suspend fun playOnDevice(
        session: Session,
        deviceId: String,
        command: RemotePlaybackCommand.Play,
    ) = backend(session).playOnDevice(session, deviceId, command)

    override suspend fun controlDevice(
        session: Session,
        deviceId: String,
        command: RemotePlaybackCommand.Transport,
    ) = backend(session).controlDevice(session, deviceId, command)

    override suspend fun handoff(
        session: Session,
        deviceId: String,
        command: RemotePlaybackCommand.Handoff,
    ) = backend(session).handoff(session, deviceId, command)

    override suspend fun setVolume(session: Session, deviceId: String, percent: Int) =
        backend(session).setVolume(session, deviceId, percent)

    override suspend fun jumpToQueueEntry(session: Session, deviceId: String, entryId: String) =
        backend(session).jumpToQueueEntry(session, deviceId, entryId)

    override suspend fun selectOutput(session: Session, deviceId: String) =
        backend(session).selectOutput(session, deviceId)
}
