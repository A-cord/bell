// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.mocharealm.bell.domain.model.ServerProtocol
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.server_type
import com.mocharealm.bell.resources.server_type_choose
import com.mocharealm.bell.resources.server_type_detecting
import com.mocharealm.bell.resources.local_music
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

internal class ServerProtocolSelection {
    var manual by mutableStateOf<ServerProtocol?>(null)
    var detected by mutableStateOf<ServerProtocol?>(null)
    var detecting by mutableStateOf(false)

    val selected
        get() = manual ?: detected

    val canConnect
        get() = selected != null
}

@Composable
internal fun rememberServerProtocolSelection(
    address: String,
    active: Boolean,
    detect: suspend (String) -> ServerProtocol?,
): ServerProtocolSelection {
    val server = address.trim()
    val selection = remember(server.trimEnd('/')) { ServerProtocolSelection() }
    LaunchedEffect(selection, active) {
        if (!active || server.isBlank() || selection.manual != null || selection.detected != null)
            return@LaunchedEffect
        selection.detecting = true
        try {
            delay(450)
            selection.detected = detect(server)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            selection.detected = null
        } finally {
            selection.detecting = false
        }
    }
    return selection
}

@Composable
internal fun ServerProtocolSelector(
    selection: ServerProtocolSelection,
    enabled: Boolean,
    onLocalMusic: (() -> Unit)? = null,
) {
    val selected = selection.selected
    val placeholder =
        stringResource(
            if (selection.detecting) Res.string.server_type_detecting
            else Res.string.server_type_choose
        )
    val localMusicLabel = stringResource(Res.string.local_music)
    val options = buildMap {
        ServerProtocol.entries.forEach { put(it.name, it.name) }
        if (onLocalMusic != null) put(localMusicLabel, localMusicLabel)
    }
    SettingsListRow(
        title = stringResource(Res.string.server_type),
        detail = if (!enabled) selected?.name ?: placeholder else null,
        showDisclosure = false,
        enabled = enabled,
        trailing =
            if (enabled) {
                {
                    SettingsPopupSelector(
                        selected?.name ?: placeholder,
                        options,
                    ) { choice ->
                        if (onLocalMusic != null && choice == localMusicLabel) {
                            onLocalMusic.invoke()
                        } else {
                            selection.manual = ServerProtocol.valueOf(choice)
                        }
                    }
                }
            } else null,
    )
}
