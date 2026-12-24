// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.mocharealm.bell.data.platform.DeviceAudioPermissionBroker
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mocharealm.bell.R
import com.mocharealm.bell.domain.playback.PlaybackServiceController
import com.mocharealm.bell.domain.repository.ClientPreferencesRepository
import com.mocharealm.bell.ui.composables.AndroidVolumeKeyHost
import com.mocharealm.bell.ui.composables.BellAppLocale
import com.mocharealm.bell.ui.composables.BellButton
import com.mocharealm.bell.ui.composables.BellPage
import com.mocharealm.bell.ui.composables.BellTheme
import org.koin.core.context.GlobalContext

class MainActivity : ComponentActivity(), AndroidVolumeKeyHost {
    override var playerVolumeKeyHandler: ((Int) -> Unit)? = null
    private val capturedVolumeKeys = mutableSetOf<Int>()
    private var localNetworkGranted by mutableStateOf(false)
    private val permissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            localNetworkGranted =
                Build.VERSION.SDK_INT < 37 ||
                    checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK") ==
                        PackageManager.PERMISSION_GRANTED
        }
    private val deviceAudioPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            DeviceAudioPermissionBroker.finish(it)
        }

    override fun onResume() {
        super.onResume()
        requestHighestSupportedRefreshRate()
    }

    /**
     * Ask Android to schedule this window at the display's highest supported refresh rate.
     * This is a window preference, not an animation change or a fixed-resolution display-mode
     * request. The system may still apply its own battery, thermal, or user-setting policy.
     */
    private fun requestHighestSupportedRefreshRate() {
        val targetRefreshRate =
            display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: return
        if (targetRefreshRate <= 0f) return

        val attributes = window.attributes
        if (kotlin.math.abs(attributes.preferredRefreshRate - targetRefreshRate) < 0.01f)
            return

        attributes.preferredRefreshRate = targetRefreshRate
        window.attributes = attributes
    }

    override fun onStop() {
        capturedVolumeKeys.clear()
        if (localNetworkGranted)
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
        DeviceAudioPermissionBroker.attach {
            deviceAudioPermission.launch(Manifest.permission.READ_MEDIA_AUDIO)
        }
        enableEdgeToEdge()
        io.github.neoruaa.glasmio.glass.render.configureGlassDynamicRange(window, false)
        localNetworkGranted =
            Build.VERSION.SDK_INT < 37 ||
                checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK") ==
                    PackageManager.PERMISSION_GRANTED
        val requested = buildList {
            if (!localNetworkGranted) add("android.permission.ACCESS_LOCAL_NETWORK")
            if (
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
            )
                add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (requested.isNotEmpty()) permissions.launch(requested.toTypedArray())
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
            if (localNetworkGranted) BellApp()
            else
                BellAppLocale(preferences["general.language"] ?: "system") {
                    BellTheme(darkTheme) {
                        BellPage(getString(R.string.network_permission_title)) {
                            item {
                                Text(
                                    getString(R.string.network_permission_description),
                                    Modifier.padding(16.dp),
                                )
                            }
                            item {
                                BellButton(
                                    getString(R.string.grant_network_permission),
                                    {
                                        permissions.launch(
                                            arrayOf("android.permission.ACCESS_LOCAL_NETWORK")
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
        }
    }

    override fun onDestroy() {
        DeviceAudioPermissionBroker.detach()
        super.onDestroy()
    }
}
