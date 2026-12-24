// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect

/**
 * Collect a high-churn UI state only while its surface is visible. A fresh StateFlow snapshot is
 * read synchronously when visibility changes to true, so the first visible frame is current.
 * While hidden, the last snapshot remains composed but upstream emissions cannot invalidate UI.
 */
@Composable
internal fun <T> StateFlow<T>.collectAsStateWhile(
    active: Boolean,
    snapshotKey: Any? = active,
): State<T> {
    // snapshotKey can refresh the value at transition start without subscribing to the hot flow
    // until the expensive surface is fully visible.
    val snapshot = remember(this, snapshotKey) { mutableStateOf(value) }
    LaunchedEffect(this, active) {
        if (active) this@collectAsStateWhile.collect { snapshot.value = it }
    }
    return snapshot
}
