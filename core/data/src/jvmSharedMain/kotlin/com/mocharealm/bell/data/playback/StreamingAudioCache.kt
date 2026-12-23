// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.data.playback

import com.mocharealm.bell.data.storage.atomicMediaText
import com.mocharealm.bell.data.storage.storageJson
import com.mocharealm.bell.domain.model.MusicError
import com.mocharealm.bell.domain.model.MusicErrorKind
import com.mocharealm.bell.domain.model.MusicException
import com.mocharealm.bell.domain.model.PlaybackSource
import com.mocharealm.bell.domain.model.ServerProtocol
import com.mocharealm.bell.domain.model.Session
import com.mocharealm.bell.domain.repository.DiagnosticCode
import com.mocharealm.bell.domain.repository.DiagnosticReporter
import com.mocharealm.bell.domain.repository.NoopDiagnosticReporter
import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.readFully
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable

internal fun mediaHash(value: String) =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") {
        "%02x".format(it)
    }

internal fun mediaScope(session: Session): String {
    val account = session.storageServer.trimEnd('/').lowercase() + "/" + session.user.id
    return mediaHash(
        when (session.protocol) {
            ServerProtocol.Device -> "Device/$account"
            ServerProtocol.Subsonic,
            ServerProtocol.Plex -> "${session.protocol.name}/$account"
            ServerProtocol.Jellyfin,
            ServerProtocol.Emby -> account
        }
    )
}

private class RetryableAudioCacheException(message: String) : IOException(message)

private class AudioVersionChanged : IOException("Audio resource changed during playback")

private const val RANGE_SIZE = 256 * 1024L

private fun String?.strongETag(): String? =
    this?.takeIf { it.length >= 2 && it.first() == '"' && it.last() == '"' }

private data class ResponseRange(val start: Long, val end: Long, val total: Long)

private fun String?.responseRange(): ResponseRange? {
    val parts = this?.let { CONTENT_RANGE.matchEntire(it)?.groupValues } ?: return null
    val start = parts[1].toLongOrNull() ?: return null
    val last = parts[2].toLongOrNull() ?: return null
    val total = parts[3].toLongOrNull() ?: return null
    if (start > last || last >= total) return null
    return ResponseRange(start, last + 1, total)
}

private val CONTENT_RANGE = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")

private enum class TransferResult {
    Accepted,
    NeedFull,
}

private fun HttpRequestBuilder.audioTimeout() {
    expectSuccess = false
    timeout {
        requestTimeoutMillis = Long.MAX_VALUE
        connectTimeoutMillis = 5_000
        socketTimeoutMillis = 15_000
    }
}

private fun checkAudioStatus(status: HttpStatusCode) {
    if (status.value == 408 || status.value == 429 || status.value >= 500)
        throw RetryableAudioCacheException("Audio transfer temporarily failed (${status.value})")
    check(status == HttpStatusCode.OK || status == HttpStatusCode.PartialContent) {
        "Audio transfer failed (${status.value})"
    }
}

private fun Throwable.isRetryableAudioTransfer(): Boolean {
    var cause: Throwable? = this
    while (cause != null) {
        if (cause is IOException || cause::class.simpleName?.contains("Timeout") == true)
            return true
        cause = cause.cause
    }
    return false
}

/** Playback and offline downloads share disk entries, including sparse HTTP ranges. */
class StreamingAudioCache
internal constructor(
    private val root: File,
    private val client: HttpClient,
    @Volatile private var maximumBytes: Long = 2L * 1024 * 1024 * 1024,
    private val diagnostics: DiagnosticReporter = NoopDiagnosticReporter,
    private val availableSpace: () -> Long,
) {
    constructor(
        root: File,
        client: HttpClient,
        maximumBytes: Long = 2L * 1024 * 1024 * 1024,
        diagnostics: DiagnosticReporter = NoopDiagnosticReporter,
    ) : this(root, client, maximumBytes, diagnostics, { root.usableSpace })

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val slots = Semaphore(2)
    private val entries = ConcurrentHashMap<String, Entry>()
    @Volatile private var currentKey: String? = null

    @Serializable
    private data class Info(
        val length: Long = 0,
        val etag: String? = null,
        val prefix: Long? = null,
        val ranges: List<Interval> = emptyList(),
        val rangeSupported: Boolean = false,
    )

    @Serializable private data class Interval(val start: Long, val end: Long)

    private class RangeGate(val mutex: Mutex = Mutex(), var readers: Int = 0)

    init {
        root.mkdirs()
        val orphanedBefore = System.currentTimeMillis() - 24 * 60 * 60 * 1000
        root
            .listFiles()
            ?.filter { it.name.startsWith("offset-") && it.lastModified() < orphanedBefore }
            ?.forEach { it.delete() }
    }

    fun entry(source: PlaybackSource): Entry =
        entries
            .computeIfAbsent(mediaHash(source.cacheKey)) {
                Entry(it, source.url, source.seekUrl == null)
            }
            .also { it.url = source.url }

    fun completed(source: PlaybackSource): File? =
        File(root, mediaHash(source.cacheKey) + ".audio")
            .takeIf { it.isFile && it.length() > 0 }
            ?.also { it.setLastModified(System.currentTimeMillis()) }

    fun prioritize(source: PlaybackSource) {
        val keep = mediaHash(source.cacheKey)
        currentKey = keep
        entries.forEach { (key, entry) -> if (key != keep) entry.cancelSpeculation() }
    }

    fun prefetch(source: PlaybackSource) {
        entry(source).start()
    }

    /** Stop speculative transfers. Explicit downloads and other decoder leases keep their pins. */
    fun stopPlayback() {
        currentKey = null
        entries.values.forEach { it.cancelSpeculation() }
        scope.launch { trim("") }
    }

    internal fun open(source: PlaybackSource, positionMs: Long): HttpAudioSource {
        val seekUrl = source.seekUrl
        val offsetStream = positionMs > 0 && seekUrl != null
        val input =
            if (offsetStream) {
                val key = "offset-" + mediaHash(source.cacheKey + "/" + java.util.UUID.randomUUID())
                Entry(key, requireNotNull(seekUrl).invoke(positionMs), false, temporary = true)
                    .also { entries[key] = it }
            } else entry(source)
        return HttpAudioSource(input, positionMs, offsetStream, seekUrl == null, diagnostics)
    }

    fun close() {
        scope.cancel()
    }

    fun storageBytes(): Long = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    inner class Entry
    internal constructor(
        private val key: String,
        @Volatile internal var url: String,
        private val allowRanges: Boolean,
        private val temporary: Boolean = false,
    ) {
        private val complete = File(root, "$key.audio")
        private val partial = File(root, "$key.part")
        private val metadata = File(root, "$key.json")
        @Volatile
        private var info = runCatching {
            storageJson.decodeFromString<Info>(metadata.readText())
        }
            .getOrDefault(Info())
        @Volatile
        private var prefix = (info.prefix ?: partial.length()).coerceIn(0, partial.length())
        @Volatile private var worker: Deferred<File>? = null
        @Volatile private var pins = 0
        @Volatile private var headersSeen = false
        @Volatile private var invalidated = false
        private val files = Any()
        private val rangeGates = mutableMapOf<Long, RangeGate>()
        private val changes = MutableStateFlow(0L)

        @Synchronized
        fun start(): Deferred<File> {
            if (complete.isFile && complete.length() > 0) return CompletableDeferred(complete)
            val preceding = worker
            if (preceding?.isActive == true) return preceding
            headersSeen = false
            return scope
                .async {
                    preceding?.join()
                    try {
                        if (temporary || key == currentKey) transfer()
                        else slots.withPermit { transfer() }
                    } finally {
                        if (invalidated && pins == 0) entries.remove(key, this@Entry)
                    }
                }
                .also {
                    worker = it
                    it.invokeOnCompletion { signalReaders() }
                }
        }

        internal suspend fun length(download: Deferred<File>): Long {
            while (true) {
                val observed = changes.value
                if (download.isCompleted) return download.await().length()
                if (headersSeen) return info.length.takeIf { it > 0 } ?: -1
                changes.first { it != observed }
            }
        }

        internal suspend fun read(
            download: Deferred<File>,
            offset: Long,
            count: Int,
            data: ByteArray,
        ): Int {
            while (true) {
                val observed = changes.value
                currentCoroutineContext().ensureActive()
                if (invalidated) throw AudioVersionChanged()
                prefixRead(offset, count, data)
                    .takeIf { it > 0 }
                    ?.let {
                        return it
                    }
                if (download.isCompleted) {
                    download.await()
                    return prefixRead(offset, count, data)
                }
                val version = info
                if (headersSeen && version.length > 0 && offset >= version.length) return 0
                if (headersSeen && version.rangeSupported) {
                    fetchRange(offset, version, foreground = true)
                } else changes.first { it != observed }
            }
        }

        private fun signalReaders() = changes.update { it + 1 }

        suspend fun awaitComplete(): File {
            acquire()
            return try {
                start().await()
            } finally {
                release()
            }
        }

        fun downloadFraction(): Float =
            if (complete.isFile) 1f
            else if (info.length > 0) (prefix.toDouble() / info.length).toFloat().coerceIn(0f, 1f)
            else 0f

        fun prefixRead(offset: Long, count: Int, data: ByteArray, dataOffset: Int = 0): Int =
            synchronized(files) {
                if (invalidated) throw AudioVersionChanged()
                val file = if (complete.isFile) complete else partial
                val end =
                    if (file == complete) file.length()
                    else if (!headersSeen && worker?.isCompleted != true) 0
                    else if (offset < prefix) prefix
                    else info.ranges.firstOrNull { offset >= it.start && offset < it.end }?.end ?: 0
                val take = minOf(count.toLong(), (end - offset).coerceAtLeast(0)).toInt()
                if (take == 0) return@synchronized 0
                RandomAccessFile(file, "r").use { input ->
                    input.seek(offset)
                    input.readFully(data, dataOffset, take)
                }
                take
            }

        private suspend fun transfer(): File {
            diagnostics.record(DiagnosticCode.AudioCacheTransferStarted)
            var attempt = 0
            var retryReported = false
            while (true) {
                try {
                    return transferOnce().also {
                        diagnostics.record(DiagnosticCode.AudioCacheTransferCompleted)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (e is AudioVersionChanged || attempt >= 3 || !e.isRetryableAudioTransfer()) {
                        diagnostics.record(
                            DiagnosticCode.AudioCacheTransferFailure,
                            e::class.simpleName,
                        )
                        throw e
                    }
                    if (attempt >= 1 && !retryReported) {
                        diagnostics.record(
                            DiagnosticCode.AudioCacheTransferRetrying,
                            e::class.simpleName,
                        )
                        retryReported = true
                    }
                    delay(250L shl attempt)
                    attempt++
                }
            }
        }

        private suspend fun transferOnce(): File {
            if (complete.isFile) return complete
            if (info.length > 0 && prefix == info.length) return promote()
            if (info.rangeSupported && info.etag.strongETag() != null) {
                fetchRange(prefix, info)
            } else {
                val resume = allowRanges && prefix > 0 && info.etag.strongETag() != null
                val probe = allowRanges && prefix == 0L && !headersSeen
                if (transferResponse(if (resume) prefix else 0, probe) == TransferResult.NeedFull) {
                    transferResponse(0, false)
                }
            }
            while (info.rangeSupported && prefix < info.length) fetchRange(prefix, info)
            return promote()
        }

        private suspend fun transferResponse(offset: Long, probe: Boolean): TransferResult =
            client
                .prepareGet(url) {
                    audioTimeout()
                    header(HttpHeaders.AcceptEncoding, "identity")
                    if (offset > 0) {
                        header(HttpHeaders.Range, "bytes=$offset-")
                        info.etag?.let { header(HttpHeaders.IfRange, it) }
                    } else if (probe) {
                        header(HttpHeaders.Range, "bytes=0-${RANGE_SIZE - 1}")
                    }
                }
                .execute { response ->
                    val status = response.status
                    if (
                        (probe || offset > 0) &&
                            status == HttpStatusCode.RequestedRangeNotSatisfiable
                    ) {
                        if (headersSeen && prefix > 0) invalidate()
                        return@execute TransferResult.NeedFull
                    }
                    checkAudioStatus(status)
                    val encoding = response.headers[HttpHeaders.ContentEncoding]
                    check(encoding == null || encoding.equals("identity", ignoreCase = true)) {
                        "Unexpected encoding for audio response"
                    }
                    val etag = response.headers[HttpHeaders.ETag].strongETag()
                    val range = response.headers[HttpHeaders.ContentRange].responseRange()
                    val length = response.contentLength()
                    if (status == HttpStatusCode.PartialContent) {
                        if (
                            range == null ||
                                range.start != offset ||
                                etag == null ||
                                range.end !=
                                    (if (probe) minOf(RANGE_SIZE, range.total) else range.total) ||
                                (length != null && length != range.end - range.start)
                        ) {
                            if (headersSeen) invalidate()
                            if (probe || offset > 0) return@execute TransferResult.NeedFull
                            error("Invalid Content-Range for audio")
                        }
                        if (offset > 0 && (info.etag != etag || info.length != range.total)) {
                            if (headersSeen) invalidate()
                            return@execute TransferResult.NeedFull
                        }
                        synchronized(files) {
                            if (offset == 0L) reset(Info(range.total, etag, prefix = 0))
                            info = info.copy(rangeSupported = false, prefix = null)
                            saveInfo()
                            headersSeen = true
                        }
                        signalReaders()
                        writeResponse(response.bodyAsChannel(), range.end)
                        if (probe)
                            synchronized(files) {
                                info = info.copy(rangeSupported = true, prefix = prefix)
                                saveInfo()
                            }
                        signalReaders()
                    } else {
                        synchronized(files) {
                            if (headersSeen && prefix > 0) invalidate()
                            reset(Info(length ?: 0, etag))
                            headersSeen = true
                        }
                        signalReaders()
                        writeResponse(response.bodyAsChannel(), length)
                    }
                    TransferResult.Accepted
                }

        private suspend fun writeResponse(input: io.ktor.utils.io.ByteReadChannel, end: Long?) {
            val bytes = ByteArray(64 * 1024)
            RandomAccessFile(partial, "rw").use { output ->
                output.seek(prefix)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val size = input.readAvailable(bytes)
                    if (size < 0) break
                    if (size == 0) continue
                    synchronized(files) {
                        if (end != null && size > end - prefix) invalidate()
                        ensureSpace()
                        output.write(bytes, 0, size)
                        prefix += size
                    }
                    signalReaders()
                }
                output.fd.sync()
            }
            if (end != null && prefix != end)
                throw RetryableAudioCacheException("Incomplete audio response")
        }

        private fun hasRange(offset: Long) =
            offset < prefix || info.ranges.any { offset >= it.start && offset < it.end }

        private suspend fun fetchRange(offset: Long, version: Info, foreground: Boolean = false) {
            val start =
                synchronized(files) {
                    if (invalidated) throw AudioVersionChanged()
                    if (offset >= version.length || hasRange(offset)) return
                    maxOf(prefix, (offset / RANGE_SIZE) * RANGE_SIZE)
                }
            // Different ranges can proceed independently. Contending readers of a single
            // range reuse its bytes, and cancellation hands ownership to the next waiter.
            val gate =
                synchronized(rangeGates) {
                    rangeGates.getOrPut(start) { RangeGate() }.also { it.readers++ }
                }
            try {
                gate.mutex.withLock {
                    if (invalidated) throw AudioVersionChanged()
                    if (!hasRange(offset)) requestRangeWithRetry(start, version, foreground)
                }
            } finally {
                synchronized(rangeGates) {
                    if (--gate.readers == 0) rangeGates.remove(start)
                }
            }
        }

        private suspend fun requestRangeWithRetry(start: Long, version: Info, foreground: Boolean) {
            // The main transfer has its own retry schedule. A seek miss may have no other reader.
            var attempt = 0
            while (true) {
                try {
                    requestRange(start, version)
                    return
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!foreground || invalidated || attempt >= 2 || !e.isRetryableAudioTransfer())
                        throw e
                    delay(250L shl attempt++)
                }
            }
        }

        private suspend fun requestRange(start: Long, version: Info) {
            val end = start + minOf(version.length - start, RANGE_SIZE)
            client
                .prepareGet(url) {
                    audioTimeout()
                    header(HttpHeaders.AcceptEncoding, "identity")
                    header(HttpHeaders.Range, "bytes=$start-${end - 1}")
                    header(HttpHeaders.IfRange, requireNotNull(version.etag))
                }
                .execute { response ->
                    if (response.status == HttpStatusCode.RequestedRangeNotSatisfiable) invalidate()
                    checkAudioStatus(response.status)
                    val length = response.contentLength()
                    val encoding = response.headers[HttpHeaders.ContentEncoding]
                    if (
                        response.status != HttpStatusCode.PartialContent ||
                            (encoding != null && !encoding.equals("identity", ignoreCase = true)) ||
                            response.headers[HttpHeaders.ETag].strongETag() != version.etag ||
                            response.headers[HttpHeaders.ContentRange].responseRange() !=
                                ResponseRange(start, end, version.length) ||
                            (length != null && length != end - start)
                    )
                        invalidate()
                    headersSeen = true
                    signalReaders()
                    val bytes = ByteArray((end - start).toInt())
                    val body = response.bodyAsChannel()
                    body.readFully(bytes)
                    val trailing = ByteArray(1)
                    var read: Int
                    do {
                        read = body.readAvailable(trailing)
                    } while (read == 0)
                    if (read != -1) invalidate()
                    synchronized(files) {
                        if (invalidated) throw AudioVersionChanged()
                        ensureSpace()
                        RandomAccessFile(partial, "rw").use { output ->
                            output.seek(start)
                            output.write(bytes)
                            output.fd.sync()
                        }
                        val ranges = (info.ranges + Interval(start, end)).sortedBy { it.start }
                        val remaining = ranges.dropWhile {
                            if (it.start <= prefix) {
                                prefix = maxOf(prefix, it.end)
                                true
                            } else false
                        }
                        info = info.copy(prefix = prefix, ranges = remaining)
                        saveInfo()
                    }
                    signalReaders()
                }
        }

        private fun invalidate(): Nothing {
            synchronized(files) {
                invalidated = true
                complete.delete()
                partial.delete()
                metadata.delete()
            }
            signalReaders()
            throw AudioVersionChanged()
        }

        private fun saveInfo() = atomicMediaText(metadata, storageJson.encodeToString(info))

        private fun reset(newInfo: Info) {
            RandomAccessFile(partial, "rw").use { it.setLength(0) }
            prefix = 0
            info = newInfo
            saveInfo()
        }

        private fun ensureSpace() {
            if (availableSpace() <= 32L * 1024 * 1024) {
                throw MusicException(MusicError(MusicErrorKind.InsufficientStorage))
            }
        }

        private fun promote(): File {
            synchronized(files) {
                if (invalidated) throw AudioVersionChanged()
                check(prefix > 0) { "Empty audio" }
                java.nio.file.Files.move(
                    partial.toPath(),
                    complete.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                )
                complete.setLastModified(System.currentTimeMillis())
            }
            if (!temporary) trim(key)
            return complete
        }

        @Synchronized
        fun acquire() {
            pins++
        }

        @Synchronized
        fun release() {
            pins--
            if (pins == 0) {
                val transfer = worker
                transfer?.cancel()
                if (temporary)
                    transfer?.invokeOnCompletion {
                        synchronized(files) {
                            complete.delete()
                            partial.delete()
                            metadata.delete()
                        }
                        entries.remove(key, this)
                    }
                if (invalidated) entries.remove(key, this)
            }
        }

        @Synchronized
        internal fun cancelSpeculation() {
            if (pins == 0) worker?.cancel()
        }

        internal fun disposable(): Boolean =
            pins == 0 && key != currentKey && worker?.isActive != true
    }

    fun setMaximumBytes(bytes: Long) {
        maximumBytes = bytes
        trim("")
    }

    @Synchronized
    private fun trim(keep: String) {
        val files =
            root
                .listFiles()
                ?.filter { it.extension in setOf("audio", "part") }
                ?.sortedBy { it.lastModified() }
                .orEmpty()
        var size = files.sumOf { it.length() }
        for (file in files) {
            if (size <= maximumBytes) break
            val key = file.nameWithoutExtension
            if (key == keep || key == currentKey || entries[key]?.disposable() == false) continue
            val bytes = file.length()
            if (file.delete()) {
                size -= bytes
                File(root, "$key.json").delete()
                entries.remove(key)
            }
        }
    }
}
