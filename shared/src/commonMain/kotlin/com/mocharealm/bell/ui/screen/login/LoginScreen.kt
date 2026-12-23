// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.ServerProtocol
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.app_name
import com.mocharealm.bell.resources.cancel
import com.mocharealm.bell.resources.connect_library
import com.mocharealm.bell.resources.connecting
import com.mocharealm.bell.resources.login_choose_source
import com.mocharealm.bell.resources.login_connect_server_optional
import com.mocharealm.bell.resources.login_device_music
import com.mocharealm.bell.resources.login_subtitle
import com.mocharealm.bell.resources.password
import com.mocharealm.bell.resources.server_address
import com.mocharealm.bell.resources.server_type_plex_sign_in
import com.mocharealm.bell.resources.settings_server
import com.mocharealm.bell.resources.username
import com.mocharealm.bell.ui.composables.BellButton
import com.mocharealm.bell.ui.composables.BellField
import com.mocharealm.bell.ui.composables.BellFormSurface
import com.mocharealm.bell.ui.composables.BellGroup
import com.mocharealm.bell.ui.composables.MusicAccent
import com.mocharealm.bell.ui.composables.MusicText
import com.mocharealm.bell.ui.composables.referenceTopInset
import com.mocharealm.bell.ui.screen.settings.ServerProtocolSelector
import com.mocharealm.bell.ui.screen.settings.rememberServerProtocolSelection
import com.mocharealm.bell.ui.utils.displayText
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LoginScreen(
    viewModel: LoginViewModel,
    onUseDeviceMusic: (() -> Unit)?,
    onConnectServer: (() -> Unit) -> Unit,
) {
    val textAppName = stringResource(Res.string.app_name)
    val textConnectLibrary = stringResource(Res.string.connect_library)
    val textConnecting = stringResource(Res.string.connecting)
    val textLoginSubtitle = stringResource(Res.string.login_subtitle)
    val textDeviceMusic = stringResource(Res.string.login_device_music)
    val textConnectServer = stringResource(Res.string.login_connect_server_optional)
    val textChooseSource = stringResource(Res.string.login_choose_source)
    val textPassword = stringResource(Res.string.password)
    val textServerAddress = stringResource(Res.string.server_address)
    val textUsername = stringResource(Res.string.username)

    var serverFormExpanded by remember { mutableStateOf(false) }
    val observedState by viewModel.state.collectAsState()
    val errorText = observedState.error?.displayText()
    val form by viewModel.form.collectAsState()
    val savedServers by viewModel.inactive.collectAsState()
    val server = form.server
    val protocol =
        rememberServerProtocolSelection(
            server,
            serverFormExpanded && !observedState.loading,
            viewModel.detectServerProtocol,
        )
    val isPlex = protocol.selected == ServerProtocol.Plex
    val openBrowser = LocalUriHandler.current
    val user = form.user
    val password = form.password

    BellFormSurface {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(horizontal = 20.dp, vertical = referenceTopInset() + 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item { MusicText(textAppName, 34, weight = FontWeight.Bold) }
            item { MusicText(textLoginSubtitle, 20, color = Color(0xFF737373)) }
            if (onUseDeviceMusic != null) {
                item { MusicText(textChooseSource, 15, color = Color(0xFF737373)) }
                item {
                    BellButton(
                        textDeviceMusic,
                        onUseDeviceMusic,
                        Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                BellButton(
                    textConnectServer,
                    {
                        if (serverFormExpanded) serverFormExpanded = false
                        else onConnectServer { serverFormExpanded = true }
                    },
                    Modifier.fillMaxWidth(),
                )
            }
            if (serverFormExpanded) {
                item {
                    BellGroup {
                        BellField(
                            server,
                            {
                                if (!observedState.loading)
                                    viewModel.accept(LoginIntent.ServerChanged(it))
                            },
                            textServerAddress,
                        )
                        ServerProtocolSelector(protocol, !observedState.loading)
                        if (!isPlex) {
                            BellField(
                                user,
                                { viewModel.accept(LoginIntent.UserChanged(it)) },
                                textUsername,
                            )
                            BellField(
                                password,
                                { viewModel.accept(LoginIntent.PasswordChanged(it)) },
                                textPassword,
                                true,
                            )
                        }
                    }
                }
                errorText?.let { item { MusicText(it, 15, MusicAccent, lines = 3) } }
                item {
                    BellButton(
                        when {
                            observedState.loading -> textConnecting
                            isPlex -> stringResource(Res.string.server_type_plex_sign_in)
                            else -> textConnectLibrary
                        },
                        {
                            if (isPlex) viewModel.signInWithPlex(openBrowser::openUri)
                            else
                                protocol.selected?.let {
                                    viewModel.accept(LoginIntent.SubmitWithProtocol(it))
                                }
                        },
                        Modifier.fillMaxWidth(),
                        !observedState.loading &&
                            (isPlex || user.isNotBlank()) &&
                            server.isNotBlank() &&
                            protocol.canConnect,
                    )
                }
                if (isPlex && observedState.loading) {
                    item {
                        BellButton(stringResource(Res.string.cancel), viewModel::cancelSignIn)
                    }
                }
                if (savedServers.isNotEmpty()) {
                    item { MusicText(stringResource(Res.string.settings_server), 20) }
                    items(savedServers) { savedServer ->
                        BellButton(
                            savedServer.serverName.ifBlank { savedServer.server },
                            { viewModel.resumeSavedServer(savedServer) },
                            Modifier.fillMaxWidth(),
                            enabled = !observedState.loading,
                        )
                    }
                }
            }
        }
    }
}
