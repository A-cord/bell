// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class User(@SerialName("Id") val id: String, @SerialName("Name") val name: String = "")

@Serializable
data class Session(
    val server: String,
    val token: String,
    val user: User,
    val deviceId: String,
    val serverName: String = "",
    val serverId: String = "",
    val addresses: List<String> = listOf(server),
    val addressAssist: Boolean = false,
    val storageServer: String = server,
    val protocol: ServerProtocol = ServerProtocol.Jellyfin,
    val audioTranscodeOffset: Boolean = false,
    val accountAvatar: String? = null,
) {
    fun sameServer(other: Session): Boolean {
        if (protocol != other.protocol) return false
        return if (serverId.isNotBlank() && other.serverId.isNotBlank()) serverId == other.serverId
        else addresses.any { it in other.addresses } || server == other.server
    }
}

@Serializable
enum class ServerProtocol {
    Device,
    Jellyfin,
    Emby,
    Subsonic,
    Plex,
}

@Serializable
data class StoredSessions(val active: Session?, val inactive: List<Session> = emptyList())
