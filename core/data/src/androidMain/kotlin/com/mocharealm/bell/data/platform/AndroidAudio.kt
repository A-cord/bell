// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.data.platform

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.mocharealm.bell.data.playback.AndroidStemInference
import com.mocharealm.bell.data.playback.HttpAudioSource
import com.mocharealm.bell.data.playback.NativePlaybackTransitions
import com.mocharealm.bell.data.playback.StreamingAudioCache
import com.mocharealm.bell.data.playback.toFoundationSettings
import com.mocharealm.bell.domain.model.Equalizer
import com.mocharealm.bell.domain.model.PlaybackSource
import com.mocharealm.bell.domain.playback.AudioPlayer
import com.mocharealm.bell.domain.playback.AudioSnapshot
import com.mocharealm.bell.domain.playback.AutoMixHints
import com.mocharealm.bell.domain.playback.SongTransition
import com.mocharealm.bell.domain.repository.DiagnosticCode
import com.mocharealm.bell.domain.repository.DiagnosticReporter
import com.mocharealm.bell.domain.repository.NoopDiagnosticReporter
import com.mocharealm.bell.domain.time.monotonicMillis
import com.mocharealm.foundation.audio.AudioEngine
import io.ktor.client.HttpClient
import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AndroidAudio(
    private val context: Context,
    private val client: HttpClient,
    private val cache: StreamingAudioCache =
        StreamingAudioCache(java.io.File(context.cacheDir, "audio-stream"), client),
    private val diagnostics: DiagnosticReporter = NoopDiagnosticReporter,
    private val onStart: () -> Unit,
) : AudioPlayer {
    private val lock = Mutex()
    private val controlScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val playGeneration = java.util.concurrent.atomic.AtomicLong(0)
    private var activeSource: PlaybackSource? = null
    @Volatile private var desiredTransition = 0 to false
    private var appliedTransition = 0 to false
    private var separatorsReady = false
    private var singing = false
    @Volatile private var desiredSoundCheck = false
    private val transitionLock = Any()
    @Volatile private var generation = 0L
    private val transitions = NativePlaybackTransitions()
    private var transitionCount = 0L
    private var nativeEntryKey: Long? = null
    private var lastAdvanceAt = 0L
    private var nativePosition = -1L
    private var wasBuffering = false
    private var failureLogged = false
    private var duration = 0L
    @Volatile private var started = false
    @Volatile private var explicitlyPaused = true
    @Volatile private var lastSample = AudioSnapshot()

    init {
        AudioEngine.init(context)
    }

    override suspend fun play(url: String, durationMs: Long) =
        play(PlaybackSource(url, url.substringBefore('?')), durationMs)

    override suspend fun play(source: PlaybackSource, durationMs: Long) =
        play(source, durationMs, 0)

    override suspend fun play(source: PlaybackSource, durationMs: Long, positionMs: Long) =
        play(source, durationMs, positionMs, paused = false)

    override suspend fun play(
        source: PlaybackSource,
        durationMs: Long,
        positionMs: Long,
        paused: Boolean,
    ) =
        withContext(Dispatchers.IO) {
            val expected = playGeneration.incrementAndGet()
            synchronized(transitionLock) {
                generation++
                transitions.reset()
            }
            lock.withLock {
                ensureActive()
                if (expected != playGeneration.get()) return@withLock
                started = false
                explicitlyPaused = true
                lastSample = AudioSnapshot()
                nativePosition = -1
                lastAdvanceAt = monotonicMillis()
                wasBuffering = false
                failureLogged = false
                AudioEngine.stop()
                cache.prioritize(source)
                duration = durationMs
                activeSource = null
                try {
                    val accepted =
                        when {
                            source.url.startsWith("file:") ->
                                AudioEngine.playPath(File(URI(source.url)).absolutePath, paused)
                            source.url.startsWith("content:") ->
                                playContent(source.url, boundedPosition(positionMs), paused)
                            else -> playRemote(source, boundedPosition(positionMs), paused)
                        }
                    check(accepted) { "foundation.audio could not open audio" }
                    if (positionMs > 0 && source.url.startsWith("file:"))
                        AudioEngine.seekTo(boundedPosition(positionMs))
                    ensureActive()
                    if (expected != playGeneration.get()) return@withLock
                    transitionCount = 0
                    nativeEntryKey = null
                    activeSource = source
                    explicitlyPaused = paused
                    started = true
                    onStart()
                } catch (e: Exception) {
                    AudioEngine.stop()
                    cache.stopPlayback()
                    throw e
                }
            }
        }

    private fun playRemote(source: PlaybackSource, positionMs: Long, paused: Boolean): Boolean {
        val input = cache.open(source, positionMs)
        var accepted = false
        try {
            accepted =
                AudioEngine.playSource(
                    input.asNativeSource(),
                    input.seekable,
                    input.positionMs,
                    input.seekMs,
                    duration,
                    paused,
                )
            return accepted
        } finally {
            if (!accepted) input.close()
        }
    }

    private fun playContent(uri: String, positionMs: Long, paused: Boolean): Boolean {
        val input = openContentSource(uri)
        var accepted = false
        try {
            accepted =
                AudioEngine.playSource(
                    input,
                    true,
                    positionMs,
                    0L,
                    duration,
                    paused,
                )
            return accepted
        } finally {
            if (!accepted) input.close()
        }
    }

    private fun openContentSource(uri: String): AudioEngine.Source {
        val descriptor =
            checkNotNull(context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")) {
                "Could not open this audio file"
            }
        val input = ParcelFileDescriptor.AutoCloseInputStream(descriptor)
        val channel = input.channel
        return object : AudioEngine.Source {
            @Volatile private var closed = false

            override fun readAt(offset: Long, buffer: ByteBuffer): Int =
                if (closed) -1 else channel.read(buffer, offset)

            override fun getSize(): Long = descriptor.statSize

            override fun cancel() = close()

            override fun close() {
                if (closed) return
                closed = true
                runCatching { input.close() }
            }
        }
    }

    private fun HttpAudioSource.asNativeSource(): AudioEngine.Source =
        object : AudioEngine.Source {
            override fun readAt(offset: Long, buffer: ByteBuffer) =
                this@asNativeSource.readAt(offset, buffer)

            override fun getSize() = this@asNativeSource.getSize()

            override fun cancel() = this@asNativeSource.cancel()

            override fun close() = this@asNativeSource.close()
        }

    private fun acceptNativeTransition() {
        val target = transitions.acceptPresented(AudioEngine.getPresentedTransition()) ?: return
        target.plan?.let(diagnostics::recordPresentedMix)
        nativeEntryKey = target.key
        transitionCount++
        duration = target.durationMs
        activeSource = target.source
        cache.prioritize(target.source)
    }

    override suspend fun prepareTransition(source: PlaybackSource, key: Long, durationMs: Long) =
        prepareTransition(source, key, durationMs, null)

    override suspend fun prepareTransition(source: PlaybackSource, key: Long, durationMs: Long, hints: AutoMixHints?) =
        withContext(Dispatchers.IO) {
            val expected = generation
            lock.withLock {
                ensureActive()
                if (expected != generation || !started) return@withLock
                synchronized(transitionLock) {
                    acceptNativeTransition()
                    if (transitions.queued?.key == key) return@synchronized
                    transitions.detachQueued()?.let { cancelPrepared(it.id) }
                    val target = transitions.newTarget(key, durationMs, source, hints)
                    val wire = hints?.wire()
                    val accepted =
                        if (source.url.startsWith("file:")) {
                            AudioEngine.prepareTransitionPath(File(URI(source.url)).absolutePath, target.id, wire)
                        } else if (source.url.startsWith("content:")) {
                            val input = openContentSource(source.url)
                            var prepared = false
                            try {
                                prepared =
                                    AudioEngine.prepareTransitionSource(
                                        input,
                                        true,
                                        durationMs,
                                        target.id,
                                        wire,
                                    )
                                prepared
                            } finally {
                                if (!prepared) input.close()
                            }
                        } else {
                            val input = cache.open(source, 0)
                            var prepared = false
                            try {
                                prepared =
                                    AudioEngine.prepareTransitionSource(
                                        input.asNativeSource(),
                                        input.seekable,
                                        durationMs,
                                        target.id,
                                        wire,
                                    )
                                prepared
                            } finally {
                                if (!prepared) input.close()
                            }
                        }
                    if (accepted) transitions.prepared(target)
                }
            }
        }

    override fun cancelTransition() {
        val target = synchronized(transitionLock) {
            generation++
            acceptNativeTransition()
            transitions.detachQueued()
        } ?: return
        controlScope.launch {
            lock.withLock {
                synchronized(transitionLock) { cancelPrepared(target.id) }
            }
        }
    }

    private fun cancelPrepared(id: Long) {
        if (AudioEngine.cancelPreparedTransition(id)) transitions.cancelled(id)
    }

    override fun setSongTransition(style: SongTransition, crossfadeSeconds: Int) {
        desiredTransition = style.durationMs(crossfadeSeconds) to (style == SongTransition.AutoMix)
        controlScope.launch {
            lock.withLock {
                val requested = desiredTransition
                if (requested == appliedTransition) return@withLock
                val (duration, autoMix) = requested
                if (!AudioEngine.setCrossfadeDuration(duration)) return@withLock
                if (autoMix != appliedTransition.second) {
                    AudioEngine.setSoundstageCrossfade(autoMix)
                    configureSeparators(autoMix || singing)
                }
                appliedTransition = requested
            }
        }
    }

    private fun configureSeparators(enabled: Boolean) {
        if (enabled == separatorsReady) return
        if (enabled) {
            separatorsReady = try {
                (0..1).all { lane ->
                    val inference = AndroidStemInference.open(context.assets)
                    var accepted = false
                    try {
                        accepted = AudioEngine.setAutoMixSeparator(lane, inference)
                        accepted
                    } finally {
                        if (!accepted) inference.close()
                    }
                }
            } catch (_: RuntimeException) {
                false
            } catch (_: java.io.IOException) {
                false
            }
            if (separatorsReady) return
        }
        AudioEngine.setAutoMixSeparator(1, null)
        AudioEngine.setAutoMixSeparator(0, null)
        separatorsReady = false
    }

    override suspend fun setSinging(gain: Float?, semitones: Int): Boolean =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (gain != null) {
                    configureSeparators(true)
                    if (!separatorsReady) return@withLock false
                }
                val accepted =
                    AudioEngine.setSingPitch(if (gain == null) 0 else semitones) &&
                        AudioEngine.setStemGain(0, gain ?: 1f)
                singing = accepted && gain != null
                if (!singing && !appliedTransition.second) configureSeparators(false)
                accepted
            }
        }

    override fun setAlbumReplayGain(album: Boolean) {
        controlScope.launch { lock.withLock { AudioEngine.setAlbumReplayGain(album) } }
    }

    override fun setEqualizer(settings: Equalizer?) {
        val packed = settings.toFoundationSettings()
        controlScope.launch { lock.withLock { AudioEngine.setEqualizer(packed) } }
    }

    suspend fun setStemSeparator(model: File?): Boolean =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val inference = model?.let(AndroidStemInference::open)
                var accepted = false
                try {
                    accepted = AudioEngine.setStemSeparator(inference)
                    accepted
                } finally {
                    if (!accepted) inference?.close()
                }
            }
        }

    fun setStemGain(stem: Int, gain: Float): Boolean = AudioEngine.setStemGain(stem, gain)

    override fun setSoundCheck(enabled: Boolean) {
        desiredSoundCheck = enabled
        controlScope.launch {
            lock.withLock { AudioEngine.setEbuR128Enabled(desiredSoundCheck) }
        }
    }

    override fun pause(paused: Boolean) =
        synchronized(transitionLock) {
            explicitlyPaused = paused
            if (paused) AudioEngine.pause() else AudioEngine.resume()
        }

    override fun seek(positionMs: Long) {
        // Never block the caller (often the UI thread) while waiting for the native engine.
        controlScope.launch { runCatching { seekTo(positionMs) } }
    }

    override suspend fun seekTo(positionMs: Long) {
        withContext(Dispatchers.IO) {
            val expected = playGeneration.get()
            lock.withLock {
                if (expected != playGeneration.get() || !started) return@withLock
                synchronized(transitionLock) {
                    acceptNativeTransition()
                    val source = activeSource
                    val target = boundedPosition(positionMs)
                    when {
                        source == null -> AudioEngine.seekTo(target)
                        source.url.startsWith("content:") || source.url.startsWith("file:") -> {
                            // Both MediaStore and file sources expose random-access reads. Seek
                            // in place to keep the decoder alive instead of reopening the source.
                            AudioEngine.seekTo(target)
                            lastSample = lastSample.copy(positionMs = target, durationMs = duration)
                            nativePosition = -1
                            lastAdvanceAt = monotonicMillis()
                        }
                        else -> {
                            check(playRemote(source, target, explicitlyPaused)) {
                                "foundation.audio could not seek audio"
                            }
                            lastSample = lastSample.copy(positionMs = target, durationMs = duration)
                            nativePosition = -1
                            lastAdvanceAt = monotonicMillis()
                        }
                    }
                }
            }
        }
    }

    private fun boundedPosition(positionMs: Long): Long =
        if (duration > 0) positionMs.coerceIn(0, duration) else positionMs.coerceAtLeast(0)

    override fun readVisualSpectrum(output: FloatArray): Boolean {
        if (!started || explicitlyPaused) {
            output.fill(0f)
            return false
        }
        return AudioEngine.readVisualSpectrum(output)
    }

    override fun snapshot(): AudioSnapshot =
        synchronized(transitionLock) {
            acceptNativeTransition()
            val status = AudioEngine.getPlaybackStatus()
            if (status != null) {
                val now = monotonicMillis()
                if (status.currentMs != nativePosition || status.isPaused) {
                    nativePosition = status.currentMs
                    lastAdvanceAt = now
                }
                val stalled = !status.isPaused && now - lastAdvanceAt >= 200
                if (stalled != wasBuffering) {
                    wasBuffering = stalled
                    if (stalled) diagnostics.record(DiagnosticCode.AudioEngineBuffering)
                }
                return@synchronized AudioSnapshot(
                        status.currentMs,
                        status.durationMs.takeIf { it > 0 } ?: duration,
                        status.isPaused,
                        transitionCount = transitionCount,
                        nativeEntryKey = nativeEntryKey,
                        buffering = stalled,
                        mix = transitions.mixingAt(status.currentMs, duration),
                    )
                    .also { lastSample = it }
            }
            // foundation.audio's JNI returns null for State.stopped, including a fully drained EOF.
            // Only an explicit app stop clears ownership; a natural EOF is a completion event.
            val total = lastSample.durationMs.takeIf { it > 0 } ?: duration
            if (
                started &&
                    (AudioEngine.sourceFailed() ||
                        (total > 0 && lastSample.positionMs < total - 1500))
            ) {
                if (!explicitlyPaused && !failureLogged) {
                    failureLogged = true
                    diagnostics.record(DiagnosticCode.AudioEngineStoppedEarly)
                }
                return@synchronized lastSample.copy(
                    paused = explicitlyPaused,
                    buffering = !explicitlyPaused,
                    failed = true,
                    ended = false,
                    sampledAt = monotonicMillis(),
                    transitionCount = transitionCount,
                    nativeEntryKey = nativeEntryKey,
                )
            }
            if (started)
                lastSample.copy(
                    positionMs = total,
                    durationMs = total,
                    paused = true,
                    sampledAt = monotonicMillis(),
                    ended = !explicitlyPaused,
                    buffering = false,
                    transitionCount = transitionCount,
                    nativeEntryKey = nativeEntryKey,
                )
            else AudioSnapshot()
        }

    override fun stop() {
        val expected = playGeneration.incrementAndGet()
        synchronized(transitionLock) {
            generation++
            transitions.reset()
            started = false
            explicitlyPaused = true
            lastSample = AudioSnapshot()
        }
        controlScope.launch {
            lock.withLock {
                if (expected == playGeneration.get()) {
                    AudioEngine.stop()
                    activeSource = null
                    cache.stopPlayback()
                }
            }
        }
    }

    override fun close() {
        stop()
        controlScope
            .launch {
                lock.withLock {
                    AudioEngine.stop()
                    AudioEngine.setSingPitch(0)
                    AudioEngine.setStemGain(0, 1f)
                    configureSeparators(false)
                    activeSource = null
                    cache.stopPlayback()
                }
            }
            .invokeOnCompletion { controlScope.cancel() }
    }
}
