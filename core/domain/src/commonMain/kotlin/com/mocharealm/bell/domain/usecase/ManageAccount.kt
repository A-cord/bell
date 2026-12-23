// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.domain.usecase

import com.mocharealm.bell.domain.model.ServerProtocol
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.domain.repository.AccountRepository
import com.mocharealm.bell.domain.repository.ActiveSessionRepository
import kotlinx.coroutines.ensureActive

class ManageAccount(
    private val account: AccountRepository,
    private val sessions: ActiveSessionRepository,
    val connections: ManageServerConnections,
    private val switchSession: suspend (Session?, Session) -> Unit,
    private val onAvatarChanged: () -> Unit,
) {
    val deviceId
        get() = sessions.current.value?.deviceId

    private fun session() = requireNotNull(sessions.current.value)

    val protocol
        get() = sessions.current.value?.protocol

    val supportsPasswordChange
        get() =
            sessions.current.value?.let {
                it.protocol != ServerProtocol.Device &&
                    (it.protocol != ServerProtocol.Subsonic ||
                        it.server.startsWith("https://", ignoreCase = true))
            } ?: false

    suspend fun quickConnectEnabled() = account.quickConnectEnabled(session())

    suspend fun supportsQuickConnect() = account.supportsQuickConnect(session())

    suspend fun authorize(code: String) {
        require(account.authorizeQuickConnect(session(), code))
    }

    suspend fun devices() = account.listDevices(session())

    suspend fun removeDevice(id: String) = account.removeDevice(session(), id)

    suspend fun updatePassword(current: String, replacement: String) {
        val previous = session()
        account.updatePassword(previous, current, replacement)
        if (previous.protocol == ServerProtocol.Subsonic) {
            val renewed =
                account.login(
                    previous.server,
                    previous.user.name,
                    replacement,
                    previous.deviceId,
                    previous.protocol,
                )
            kotlin.coroutines.coroutineContext.ensureActive()
            if (sessions.current.value == previous) {
                sessions.setCurrent(previous.copy(token = renewed.token))
            }
        }
    }

    suspend fun updateAvatar(jpeg: ByteArray) {
        val session = session()
        account.updateAvatar(session, jpeg)
        if (sessions.current.value == session) onAvatarChanged()
    }

    suspend fun detectServerProtocol(address: String) = account.detectServerProtocol(address)

    suspend fun addPlexServer(address: String, openBrowser: (String) -> Unit) {
        val previous = session()
        val next = account.authorizePlex(address, previous.deviceId, openBrowser)
        kotlin.coroutines.coroutineContext.ensureActive()
        switchSession(previous, next)
    }

    suspend fun addServer(
        address: String,
        username: String,
        password: String,
        protocol: ServerProtocol,
    ) {
        val previous = session()
        val next = account.login(address, username, password, previous.deviceId, protocol)
        switchSession(previous, next)
    }

    suspend fun switchServer(saved: Session) {
        val previous = sessions.current.value
        switchSession(previous, connections.connect(saved))
    }

    suspend fun refreshServerName() {
        val session = session()
        val name = account.serverName(session)
        if (sessions.current.value == session && name.isNotBlank())
            sessions.setCurrent(session.copy(serverName = name))
    }
}
