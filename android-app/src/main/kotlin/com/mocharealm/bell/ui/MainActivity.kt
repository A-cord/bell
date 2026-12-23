// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.mocharealm.bell.domain.playback.PlaybackServiceController
import com.mocharealm.bell.domain.repository.ClientPreferencesRepository
import com.mocharealm.bell.ui.composables.AndroidVolumeKeyHost
import com.mocharealm.bell.ui.composables.BellAppLocale
import com.mocharealm.bell.ui.composables.BellTheme
import org.koin.core.context.GlobalContext

class MainActivity : ComponentActivity(), AndroidVolumeKeyHost {
    override var playerVolumeKeyHandler: ((Int) -> Unit)? = null
    private val capturedVolumeKeys = mutableSetOf<Int>()
    private var showDeviceMusic by mutableStateOf(false)
    private var pendingServerConnect: (() -> Unit)? = null

    private val audioPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) showDeviceMusic = true
            else Toast.makeText(this, "Audio permission is needed to browse device music", Toast.LENGTH_LONG).show()
        }

    private val networkPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val continuation = pendingServerConnect
            pendingServerConnect = null
            if (granted) requestNotificationPermissionThen(continuation)
            else Toast.makeText(this, "Local network permission is needed to connect to a server", Toast.LENGTH_LONG).show()
        }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            val continuation = pendingServerConnect
            pendingServerConnect = null
            continuation?.invoke()
        }

    private fun requestNotificationPermissionThen(continuation: (() -> Unit)?) {
        if (
            Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingServerConnect = continuation
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            continuation?.invoke()
        }
    }

    override fun onStop() {
        capturedVolumeKeys.clear()
        GlobalContext.getOrNull()?.get<PlaybackServiceController>()?.persistPlaybackNow()
        super.onStop()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = event.keyCode
        if (
            key == KeyEvent.KEYCODE_VOLUME_UP ||
                key == KeyEvent.KEYCODE_VOLUME_DOWN ||
                key == KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    val handler = playerVolumeKeyHandler
                    if (event.repeatCount == 0) {
                        if (handler == null) capturedVolumeKeys.remove(key)
                        else capturedVolumeKeys.add(key)
                    }
                    if (key in capturedVolumeKeys) {
                        if (key != KeyEvent.KEYCODE_VOLUME_MUTE || event.repeatCount == 0)
                            handler?.invoke(key)
                        return true
                    }
                }
                KeyEvent.ACTION_UP -> if (capturedVolumeKeys.remove(key)) return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        io.github.neoruaa.glasmio.glass.render.configureGlassDynamicRange(window, false)
        setContent {
            val preferencesRepository = remember {
                GlobalContext.get().get<ClientPreferencesRepository>()
            }
            val preferences by preferencesRepository.values.collectAsState()
            val darkTheme =
                when (preferences["general.theme"]) {
                    "dark" -> true
                    "light" -> false
                    else -> isSystemInDarkTheme()
                }
            val language = preferences["general.language"] ?: "system"

            if (showDeviceMusic) {
                BellAppLocale(language) {
                    BellTheme(darkTheme) {
                        DeviceMusicLibrary(onBack = { showDeviceMusic = false }, darkTheme = darkTheme)
                    }
                }
            } else {
                BellApp(
                    onUseDeviceMusic = {
                        if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            showDeviceMusic = true
                        } else {
                            audioPermission.launch(Manifest.permission.READ_MEDIA_AUDIO)
                        }
                    },
                    onConnectServer = { continueToServer ->
                        if (pendingServerConnect == null) {
                            val permission = "android.permission.ACCESS_LOCAL_NETWORK"
                            if (
                                Build.VERSION.SDK_INT < 37 ||
                                    checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
                            ) {
                                requestNotificationPermissionThen(continueToServer)
                            } else {
                                pendingServerConnect = continueToServer
                                networkPermission.launch(permission)
                            }
                        }
                    },
                )
            }
        }
    }
}
