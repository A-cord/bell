// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui

import com.mocharealm.bell.domain.model.LyricDocument
import com.mocharealm.bell.domain.model.LyricLine
import com.mocharealm.bell.domain.model.LyricTrack
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.min

/** Reads common embedded lyric tags without loading an entire lossless album into memory. */
internal fun readEmbeddedLyrics(file: File): LyricDocument {
    val sidecar = runCatching {
        val name = file.nameWithoutExtension + ".lrc"
        File(file.parentFile, name).takeIf { it.isFile && it.length() <= 2L * 1024L * 1024L }
            ?.readText(Charsets.UTF_8)
    }.getOrNull()
    val text = sidecar?.takeIf(String::isNotBlank)
        ?: runCatching { readTagText(file) }.getOrNull()
        ?: return LyricDocument()
    return parseLocalLyrics(text)
}

private fun readTagText(file: File): String? = RandomAccessFile(file, "r").use { input ->
    val size = input.length()
    if (size <= 0L) return null
    val window = 16L * 1024L * 1024L
    val head = readRange(input, 0L, min(size, window).toInt())
    parseId3Lyrics(head)?.let { return it }
    parseFlacLyrics(head)?.let { return it }
    val tail = if (size > window) readRange(input, size - window, window.toInt()) else head
    parseMp4Lyrics(head)?.let { return it }
    if (tail !== head) parseMp4Lyrics(tail)?.let { return it }
    null
}

private fun readRange(input: RandomAccessFile, offset: Long, length: Int): ByteArray {
    val bytes = ByteArray(length)
    input.seek(offset)
    input.readFully(bytes)
    return bytes
}

private fun parseId3Lyrics(bytes: ByteArray): String? {
    if (bytes.size < 10 || bytes[0] != 'I'.code.toByte() ||
        bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()
    ) return null
    val version = bytes[3].toInt() and 0xff
    val tagSize = synchsafe(bytes, 6)
    val end = min(bytes.size, 10 + tagSize)
    var cursor = 10
    while (cursor + 10 <= end) {
        val frameId = String(bytes, cursor, 4, Charsets.ISO_8859_1)
        if (frameId.all { it == '\u0000' || it == ' ' }) break
        val frameSize = if (version == 4) synchsafe(bytes, cursor + 4)
        else int32(bytes, cursor + 4)
        if (frameSize <= 0 || cursor + 10 + frameSize > end) break
        if (frameId == "USLT") {
            val decoded = decodeId3Text(bytes.copyOfRange(cursor + 10, cursor + 10 + frameSize))
            if (!decoded.isNullOrBlank()) return decoded
        }
        cursor += 10 + frameSize
    }
    return null
}

private fun decodeId3Text(frame: ByteArray): String? {
    if (frame.size < 5) return null
    val encoding = frame[0].toInt() and 0xff
    val charset = when (encoding) {
        0 -> Charsets.ISO_8859_1
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> return null
    }
    // USLT starts with encoding + 3-byte language + a terminated descriptor.
    var start = 4
    if (encoding == 1 || encoding == 2) {
        while (start + 1 < frame.size) {
            if (frame[start] == 0.toByte() && frame[start + 1] == 0.toByte()) {
                start += 2
                break
            }
            start += 2
        }
    } else {
        while (start < frame.size && frame[start] != 0.toByte()) start++
        if (start < frame.size) start++
    }
    if (start >= frame.size) return null
    return String(frame, start, frame.size - start, charset).trim('\u0000', '\uFEFF', '\n', '\r', ' ')
}

private fun parseFlacLyrics(bytes: ByteArray): String? {
    if (bytes.size < 8 || String(bytes, 0, 4, Charsets.ISO_8859_1) != "fLaC") return null
    var cursor = 4
    while (cursor + 4 <= bytes.size) {
        val header = bytes[cursor].toInt() and 0xff
        val type = header and 0x7f
        val length = ((bytes[cursor + 1].toInt() and 0xff) shl 16) or
            ((bytes[cursor + 2].toInt() and 0xff) shl 8) or
            (bytes[cursor + 3].toInt() and 0xff)
        val start = cursor + 4
        val end = start + length
        if (end > bytes.size) return null
        if (type == 4) {
            var index = start
            if (index + 4 > end) return null
            val vendorLength = littleInt(bytes, index)
            index += 4 + vendorLength
            if (vendorLength < 0 || index + 4 > end) return null
            val count = littleInt(bytes, index)
            index += 4
            repeat(count.coerceIn(0, 100_000)) {
                if (index + 4 > end) return@repeat
                val itemLength = littleInt(bytes, index)
                index += 4
                if (itemLength < 0 || index + itemLength > end) return@repeat
                val item = String(bytes, index, itemLength, Charsets.UTF_8)
                index += itemLength
                val key = item.substringBefore('=', "").uppercase()
                if (key in setOf("LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS", "LYRICS-ENG")) {
                    return item.substringAfter('=', "").takeIf(String::isNotBlank)
                }
            }
        }
        cursor = end
        if (header and 0x80 != 0) break
    }
    return null
}

private fun parseMp4Lyrics(bytes: ByteArray): String? {
    // iTunes/MP4 stores the standard lyrics atom as the fourcc ©lyr, with a child data atom.
    val marker = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
    var index = indexOf(bytes, marker)
    while (index >= 4) {
        val atomStart = index - 4
        val atomSize = int32(bytes, atomStart)
        val atomEnd = if (atomSize in 8..(bytes.size - atomStart)) atomStart + atomSize else bytes.size
        var data = index + 4
        while (data + 16 <= atomEnd) {
            if (bytes[data + 4] == 'd'.code.toByte() &&
                bytes[data + 5] == 'a'.code.toByte() &&
                bytes[data + 6] == 't'.code.toByte() &&
                bytes[data + 7] == 'a'.code.toByte()
            ) {
                val childSize = int32(bytes, data)
                val textStart = data + 16 // size + "data" + type + locale
                val textEnd = if (childSize >= 16) min(atomEnd, data + childSize) else atomEnd
                if (textEnd > textStart) {
                    val text = decodeMp4Text(bytes.copyOfRange(textStart, textEnd))
                    if (!text.isNullOrBlank()) return text
                }
                break
            }
            data++
        }
        index = indexOf(bytes, marker, index + marker.size)
    }
    return null
}

private fun decodeMp4Text(bytes: ByteArray): String? {
    val utf8 = String(bytes, Charsets.UTF_8).trim('\u0000', '\uFEFF', '\n', '\r', ' ')
    if (utf8.any { it.isLetterOrDigit() }) return utf8
    val latin = String(bytes, Charsets.ISO_8859_1).trim('\u0000', '\uFEFF', '\n', '\r', ' ')
    return latin.takeIf { it.any(Char::isLetterOrDigit) }
}

private fun indexOf(source: ByteArray, target: ByteArray, from: Int = 0): Int {
    if (target.isEmpty()) return from.coerceIn(0, source.size)
    for (i in from.coerceAtLeast(0)..(source.size - target.size)) {
        var matches = true
        for (j in target.indices) if (source[i + j] != target[j]) {
            matches = false
            break
        }
        if (matches) return i
    }
    return -1
}

private fun synchsafe(bytes: ByteArray, offset: Int): Int =
    ((bytes[offset].toInt() and 0x7f) shl 21) or
        ((bytes[offset + 1].toInt() and 0x7f) shl 14) or
        ((bytes[offset + 2].toInt() and 0x7f) shl 7) or
        (bytes[offset + 3].toInt() and 0x7f)

private fun int32(bytes: ByteArray, offset: Int): Int =
    ((bytes[offset].toInt() and 0xff) shl 24) or
        ((bytes[offset + 1].toInt() and 0xff) shl 16) or
        ((bytes[offset + 2].toInt() and 0xff) shl 8) or
        (bytes[offset + 3].toInt() and 0xff)

private fun littleInt(bytes: ByteArray, offset: Int): Int =
    (bytes[offset].toInt() and 0xff) or
        ((bytes[offset + 1].toInt() and 0xff) shl 8) or
        ((bytes[offset + 2].toInt() and 0xff) shl 16) or
        ((bytes[offset + 3].toInt() and 0xff) shl 24)

internal fun parseLocalLyrics(raw: String): LyricDocument {
    val source = raw.removePrefix("\uFEFF").replace("\r", "")
    val offsetMs = Regex("(?im)^\\[offset:([+-]?\\d+)\\].*$")
        .find(source)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    val timestamp = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    val timed = mutableListOf<Pair<Long, String>>()
    val plain = mutableListOf<String>()

    source.lineSequence().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.isBlank() || Regex("(?i)^\\[(ti|ar|al|by|re|ve|length|offset|kana|la):.*]$").matches(trimmed))
            return@forEach
        val matches = timestamp.findAll(trimmed).toList()
        if (matches.isEmpty()) {
            plain += trimmed
        } else {
            val text = timestamp.replace(trimmed, "").trim()
            if (text.isNotBlank()) {
                matches.forEach { match ->
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val fraction = match.groupValues[3]
                    val millis = fraction.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                    val time = ((minutes * 60L + seconds) * 1000L + millis + offsetMs)
                        .coerceAtLeast(0L)
                    timed += time to text
                }
            }
        }
    }

    val lines = if (timed.isNotEmpty()) {
        val sorted = timed.sortedBy { it.first }
        sorted.mapIndexed { index, (startMs, text) ->
            val endMs = sorted.getOrNull(index + 1)?.first
            LyricLine(
                text = text,
                start = startMs * 10_000L,
                end = endMs?.times(10_000L),
            )
        }
    } else {
        plain.map { LyricLine(text = it) }
    }
    if (lines.isEmpty()) return LyricDocument()
    return LyricDocument(tracks = listOf(LyricTrack(type = "Main", lines = lines)))
}
