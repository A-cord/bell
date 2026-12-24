// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import android.app.Application
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.bitmapFactoryMaxParallelism
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.DeDupeConcurrentRequestStrategy
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.mocharealm.bell.data.network.createServerApi
import com.mocharealm.bell.data.network.AndroidDeviceMusicApi
import com.mocharealm.bell.data.network.networkMusicError
import com.mocharealm.bell.data.network.repositories
import com.mocharealm.bell.data.platform.AndroidAudio
import com.mocharealm.bell.data.platform.AndroidDiagnosticReporter
import com.mocharealm.bell.data.platform.AndroidSessionStore
import com.mocharealm.bell.data.platform.androidClient
import com.mocharealm.bell.data.storage.FilePlaylistArtworkStorage
import com.mocharealm.bell.data.storage.MetadataRefreshJob
import com.mocharealm.bell.data.storage.PersistentActiveSessionRepository
import com.mocharealm.bell.data.storage.PersistentClientPreferencesRepository
import com.mocharealm.bell.data.storage.androidMediaLibrary
import com.mocharealm.bell.di.startBell
import com.mocharealm.bell.domain.model.MusicErrorMapper
import com.mocharealm.bell.ui.service.PlaybackService
import io.ktor.client.HttpClient
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import okio.Path.Companion.toOkioPath

class BellApplication : Application(), SingletonImageLoader.Factory {
    private lateinit var client: HttpClient

    override fun onCreate() {
        super.onCreate()
        client = androidClient()
        val diagnostics = AndroidDiagnosticReporter(this)
        diagnostics.initialize()
        val sessionStore = AndroidSessionStore(this)
        val name = { com.mocharealm.bell.data.platform.androidDeviceName(this) }
        val api =
            createServerApi(
                client,
                deviceName = name,
                supportsVolumeControl = true,
                preferencesStorage = sessionStore,
                playlistArtwork = FilePlaylistArtworkStorage(filesDir.resolve("playlist-covers")),
            )
        val media = androidMediaLibrary(this, client, api, diagnostics)
        startBell(
            AndroidDeviceMusicApi(this, api).repositories(),
            PersistentActiveSessionRepository(sessionStore),
            PersistentClientPreferencesRepository(sessionStore),
            sessionStore.deviceId,
            AndroidAudio(
                this,
                client,
                media.audioCache,
                diagnostics = diagnostics,
            ) {
                startForegroundService(Intent(this, PlaybackService::class.java))
            },
            media,
            diagnostics,
            errorMapper = MusicErrorMapper(::networkMusicError),
            deviceName = name,
            networkChanges = networkChanges(),
            deviceVolume = com.mocharealm.bell.ui.composables.androidDeviceVolume(this),
        )
        MetadataRefreshJob.schedule(this)
    }

    private fun networkChanges() = callbackFlow {
        val manager = getSystemService(ConnectivityManager::class.java)
        var previous = manager.activeNetwork
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (previous != network) trySend(Unit)
                    previous = network
                }

                override fun onLost(network: Network) {
                    if (previous == network) previous = null
                }
            }
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }

    @OptIn(ExperimentalCoilApi::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(
                    KtorNetworkFetcherFactory(
                        httpClient = { client },
                        concurrentRequestStrategy = { DeDupeConcurrentRequestStrategy() },
                    )
                )
            }
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(context, 0.28).build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("bell_image_cache").toOkioPath())
                    .maxSizePercent(0.10)
                    .build()
            }
            // Album-grid scrolling can enqueue many image decodes at once. Restrict concurrent
            // BitmapFactory/ImageDecoder work so decode bursts do not compete with Compose's
            // UI and RenderThread for CPU time. This affects loading throughput, not image size
            // or quality.
            .bitmapFactoryMaxParallelism(2)
            .build()
}
