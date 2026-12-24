// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player.mesh

import androidx.compose.runtime.withFrameNanos
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.isActive

/** Render animated mesh scenes once per display vsync, without an app-imposed 30 FPS cadence. */
internal suspend fun runMeshFrames(
    needsAnimation: () -> Boolean,
    onFrame: suspend (Long) -> Unit,
) {
    while (coroutineContext.isActive && needsAnimation()) {
        val frameTime = withFrameNanos { it }
        onFrame(frameTime)
    }
}
