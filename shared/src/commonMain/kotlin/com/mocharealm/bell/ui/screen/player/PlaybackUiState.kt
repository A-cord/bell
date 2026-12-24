// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.screen.player

import com.mocharealm.bell.domain.playback.MixWindow
import com.mocharealm.bell.domain.model.Item
import com.mocharealm.bell.domain.model.ListeningState
import com.mocharealm.bell.domain.model.LyricDocument
import com.mocharealm.bell.domain.model.PlaybackHistoryEntry

/** Engine status rendered by the UI. Position samples go directly to the playback clock. */
data class PlayerAudioUiState(
    val paused: Boolean = true,
    val durationMs: Long = 0,
    val buffering: Boolean = false,
    val revision: Long = 0,
    val mix: MixWindow? = null,
)

/** Playback-only projection composed from the queue, engine, session and SyncPlay owners. */
data class PlaybackUiState(
    val queue: List<Item> = emptyList(),
    val queueKeys: List<Long> = emptyList(),
    val queueIndex: Int = -1,
    val manualQueueCount: Int = 0,
    val history: List<PlaybackHistoryEntry> = emptyList(),
    val queueContext: String? = null,
    val autoPlay: Boolean = false,
    val autoMix: Boolean = false,
    val audio: PlayerAudioUiState = PlayerAudioUiState(),
    val buffering: Boolean = false,
    val lyrics: LyricDocument = LyricDocument(),
    val repeat: Boolean = false,
    val repeatOne: Boolean = false,
    val shuffle: Boolean = false,
    val listening: ListeningState = ListeningState(),
) {
    val current: Item?
        get() = queue.getOrNull(queueIndex)
}

/**
 * The navigation shell only needs stable mini-player fields. In particular, the engine's
 * per-report revision/duration/mix metadata must not invalidate every library/search page.
 * The expanded player still observes the complete PlayerState while it is visible.
 */
internal fun PlayerState.miniPlayerSnapshot(): PlayerState =
    copy(
        audio = PlayerAudioUiState(paused = audio.paused),
        lyrics = LyricDocument(),
        history = emptyList(),
        queueKeys = emptyList(),
        queueContext = null,
        autoPlay = false,
        buffering = buffering || audio.buffering,
    )
