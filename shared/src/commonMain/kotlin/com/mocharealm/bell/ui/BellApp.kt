// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.mocharealm.bell.domain.repository.ActiveSessionRepository
import com.mocharealm.bell.domain.repository.ClientPreferencesRepository
import com.mocharealm.bell.domain.repository.LocalMediaLibrary
import com.mocharealm.bell.ui.composables.BellAppLocale
import com.mocharealm.bell.ui.composables.BellTheme
import com.mocharealm.bell.ui.composables.LocalMusicPlusEffect
import com.mocharealm.bell.ui.composables.isVibrantPlusSupported
import com.mocharealm.bell.ui.nav.Routes
import com.mocharealm.bell.ui.screen.library.LibraryViewModel
import org.koin.core.context.GlobalContext

@Composable
fun BellApp(
    onUseDeviceMusic: (() -> Unit)? = null,
    onConnectServer: (() -> Unit) -> Unit = { action -> action() },
) {
    val koin = androidx.compose.runtime.remember { GlobalContext.get() }
    val preferences by koin.get<ClientPreferencesRepository>().values.collectAsState()
    val session by koin.get<ActiveSessionRepository>().current.collectAsState()
    val libraryPreferences by koin.get<LibraryViewModel>().preferencesState.collectAsState()
    val downloadProgress = koin.get<LocalMediaLibrary>().downloadProgress.collectAsState()
    val scope = rememberCoroutineScope()
    val appFeatures = rememberBellAppFeatures(scope)

    val appLanguage = preferences["general.language"] ?: "system"

    val darkTheme =
        when (preferences["general.theme"]) {
            "dark" -> true

            "light" -> false

            else -> isSystemInDarkTheme()
        }

    val initialRoute =
        if (preferences["general.firstScreen"] == "home") Routes.Home else Routes.Library

    val plusEffect =
        if (isVibrantPlusSupported() && preferences["player.plusEffect"] == "vibrant") "vibrant"
        else "plus"

    BellAppLocale(appLanguage) {
        BellTheme(darkTheme) {
            CompositionLocalProvider(LocalMusicPlusEffect provides plusEffect) {
                BellAppContent(
                    session,
                    libraryPreferences,
                    downloadProgress,
                    appFeatures,
                    preferences,
                    darkTheme,
                    initialRoute,
                    onUseDeviceMusic,
                    onConnectServer,
                )
            }
        }
    }
}
