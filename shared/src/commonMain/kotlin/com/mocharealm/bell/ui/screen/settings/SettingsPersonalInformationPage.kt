// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.domain.model.ServerProtocol
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.name
import com.mocharealm.bell.resources.settings_change_avatar
import com.mocharealm.bell.resources.settings_change_password
import com.mocharealm.bell.resources.settings_personal_information
import com.mocharealm.bell.ui.nav.MusicPage
import com.mocharealm.bell.ui.nav.Routes
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PersonalInformationSettings(
    name: String,
    account: AccountSettingsActions,
    foreground: Color,
    secondary: Color,
    groupColor: Color,
    dark: Boolean,
    navigate: (String) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val protocol = account.operations.protocol
    val title = stringResource(Res.string.settings_personal_information)
    val nameLabel = stringResource(Res.string.name)
    val changeAvatar = stringResource(Res.string.settings_change_avatar)
    val changePassword = stringResource(Res.string.settings_change_password)

    MusicPage(title, largeTitle = false, horizontalInset = 20.dp, alwaysShowTopBarTitle = true) {
        item(key = "personal-information-content") {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                SettingsGroup(groupColor) {
                    SettingsValueRow(
                        nameLabel,
                        name,
                        foreground,
                        secondary,
                        showTopSeparator = false,
                    )
                    SettingsDivider(dark)
                    SettingsTextActionRow(
                        changeAvatar,
                        enabled =
                            protocol != ServerProtocol.Subsonic && protocol != ServerProtocol.Device,
                    ) {
                        if (protocol == ServerProtocol.Plex) {
                            uriHandler.openUri("https://app.plex.tv/desktop/#!/settings/account")
                        } else
                            navigate(
                                Routes.settingsInfo(
                                    Routes.SettingsPersonalInformation,
                                    "change-avatar",
                                )
                            )
                    }
                }
                SettingsGroup(groupColor) {
                    SettingsTextActionRow(
                        changePassword,
                        showTopSeparator = false,
                        enabled = account.operations.supportsPasswordChange,
                    ) {
                        if (protocol == ServerProtocol.Plex) {
                            uriHandler.openUri("https://app.plex.tv/desktop/#!/settings/account")
                        } else
                            navigate(
                                Routes.settingsInfo(
                                    Routes.SettingsPersonalInformation,
                                    "change-password",
                                )
                            )
                    }
                }
            }
        }
    }
}
