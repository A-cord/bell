// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.data.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Bridges the Android runtime permission prompt to the suspendable device-library login flow. */
object DeviceAudioPermissionBroker {
    private val lock = Any()
    private var launchRequest: (() -> Unit)? = null
    private var pending: CancellableContinuation<Boolean>? = null

    fun attach(request: () -> Unit) {
        synchronized(lock) { launchRequest = request }
    }

    fun detach() {
        val continuation =
            synchronized(lock) {
                launchRequest = null
                pending.also { pending = null }
            }
        if (continuation?.isActive == true) continuation.resume(false)
    }

    suspend fun ensureGranted(context: Context): Boolean {
        if (
            Build.VERSION.SDK_INT < 33 ||
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
        )
            return true

        return suspendCancellableCoroutine { continuation ->
            val canLaunch =
                synchronized(lock) {
                    if (pending == null) {
                        pending = continuation
                        true
                    } else false
                }
            if (!canLaunch) {
                if (continuation.isActive) continuation.resume(false)
                return@suspendCancellableCoroutine
            }
            continuation.invokeOnCancellation {
                synchronized(lock) {
                    if (pending === continuation) pending = null
                }
            }
            val request = synchronized(lock) { launchRequest }
            if (request == null) {
                finish(false)
            } else {
                runCatching(request).onFailure { finish(false) }
            }
        }
    }

    fun finish(granted: Boolean) {
        val continuation = synchronized(lock) { pending.also { pending = null } }
        if (continuation?.isActive == true) continuation.resume(granted)
    }
}
