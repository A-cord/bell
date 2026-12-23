// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.data.network

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/** Reads common embedded lyric frames without decoding or buffering the audio payload. */
internal fun readEmbeddedAudioLyrics(context: Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val signature = input.readNBytes(4)
            when {
                signature.size == 4 &&
                    String(signature, 0, 3, StandardCharsets.ISO_8859_1) == "ID3" -> {
                    val restOfHeader = input.readNBytes(6)
                    if (restOfHeader.size != 6) null
                    else {
                        val header = signature + restOfHeader
                        val tagSize = header.syncSafeInt(6)
                        if (tagSize == null || tagSize !in 1..MAX_TAG_BYTES) null
                        else parseId3Lyrics(header + input.readNBytes(tagSize))
                    }
                }
                signature.size == 4 && String(signature, StandardCharsets.ISO_8859_1) == "fLaC" ->
                    readFlacLyrics(input, signature)
                else -> null
            }
        }
    }.getOrNull()

private const val MAX_TAG_BYTES = 8 * 1024 * 1024

private fun parseId3Lyrics(data: ByteArray): String? {
    if (data.size < 10 || data.ascii(0, 3) != "ID3") return null
    val version = data[3].toInt() and 0xff
    if (version !in 2..4) return null
    val tagSize = data.syncSafeInt(6) ?: return null
    val tagEnd = (10L + tagSize).coerceAtMost(data.size.toLong()).toInt()
    if (tagEnd <= 10) return null

    var offset = 10
    if ((data[5].toInt() and 0x40) != 0) {
        val extensionSize =
            if (version == 4) data.syncSafeInt(offset)
            else data.bigEndianInt(offset)
        if (extensionSize != null && extensionSize > 0) {
            offset += if (version == 4) extensionSize else extensionSize + 4
        }
    }

    var synchronizedLyrics: String? = null
    var unsynchronizedLyrics: String? = null
    while (offset < tagEnd) {
        val idLength = if (version == 2) 3 else 4
        val frameHeaderLength = if (version == 2) 6 else 10
        if (offset + frameHeaderLength > tagEnd) break
        val frameId = data.ascii(offset, idLength)
        if (frameId.isBlank() || frameId.all { it == '\u0000' }) break
        val frameSize =
            if (version == 2) data.bigEndian24(offset + 3)
            else if (version == 4) data.syncSafeInt(offset + 4)
            else data.bigEndianInt(offset + 4)
        if (frameSize == null || frameSize <= 0) break
        val payloadStart = offset + frameHeaderLength
        val payloadEnd =
            (payloadStart.toLong() + frameSize).coerceAtMost(tagEnd.toLong()).toInt()
        if (payloadEnd <= payloadStart) break
        val payload = data.copyOfRange(payloadStart, payloadEnd)
        when (frameId) {
            "SYLT", "SLT" ->
                synchronizedLyrics = decodeSynchronizedLyrics(payload) ?: synchronizedLyrics
            "USLT", "ULT" ->
                unsynchronizedLyrics = decodeUnsynchronizedLyrics(payload) ?: unsynchronizedLyrics
        }
        offset = payloadStart + frameSize
    }
    return synchronizedLyrics?.takeIf(String::isNotBlank)
        ?: unsynchronizedLyrics?.takeIf(String::isNotBlank)
}

private fun decodeUnsynchronizedLyrics(payload: ByteArray): String? {
    if (payload.size < 5) return null
    val encoding = payload[0].toInt() and 0xff
    val descriptionStart = 4
    val textStart = payload.findTerminator(descriptionStart, encoding) ?: return null
    val terminatorSize = if (encoding == 1 || encoding == 2) 2 else 1
    return payload.decodeText(textStart + terminatorSize, payload.size, encoding)
        .trim('\u0000', '\uFEFF', '\n', '\r', ' ')
        .takeIf(String::isNotBlank)
}

private fun decodeSynchronizedLyrics(payload: ByteArray): String? {
    if (payload.size < 7) return null
    val encoding = payload[0].toInt() and 0xff
    val timestampFormat = payload[4].toInt() and 0xff
    val descriptionStart = 6
    val descriptionEnd = payload.findTerminator(descriptionStart, encoding) ?: return null
    val terminatorSize = if (encoding == 1 || encoding == 2) 2 else 1
    var cursor = descriptionEnd + terminatorSize
    val lines = ArrayList<Pair<Long, String>>()
    while (cursor < payload.size) {
        val textEnd = payload.findTerminator(cursor, encoding) ?: break
        val text = payload.decodeText(cursor, textEnd, encoding).trim()
        cursor = textEnd + terminatorSize
        if (cursor + 4 > payload.size) break
        val timeValue = payload.bigEndianInt(cursor)?.toLong() ?: break
        cursor += 4
        if (text.isNotBlank()) {
            val millis =
                if (timestampFormat == 2) timeValue * 1000L / 75L else timeValue
            lines += millis.coerceAtLeast(0L) to text
        }
    }
    if (lines.isEmpty()) return null
    return lines.sortedBy { it.first }.joinToString("\n") { (millis, text) ->
        val minutes = millis / 60_000
        val seconds = (millis / 1_000) % 60
        val centiseconds = (millis % 1_000) / 10
        "[${minutes.toString().padStart(2, '0')}:" +
            "${seconds.toString().padStart(2, '0')}." +
            "${centiseconds.toString().padStart(2, '0')}]$text"
    }
}

private fun readFlacLyrics(input: java.io.InputStream, signature: ByteArray): String? {
    val metadata = ByteArrayOutputStream().apply { write(signature) }
    var totalBytes = signature.size
    while (totalBytes + 4 <= MAX_TAG_BYTES) {
        val header = input.readNBytes(4)
        if (header.size != 4) return null
        val blockSize = header.bigEndian24(1) ?: return null
        if (blockSize < 0 || totalBytes + 4L + blockSize > MAX_TAG_BYTES) return null
        val body = input.readNBytes(blockSize)
        if (body.size != blockSize) return null
        metadata.write(header)
        metadata.write(body)
        totalBytes += 4 + blockSize
        if ((header[0].toInt() and 0x7f) == 4) {
            parseFlacLyrics(metadata.toByteArray())?.let { return it }
        }
        if ((header[0].toInt() and 0x80) != 0) break
    }
    return null
}

private fun parseFlacLyrics(data: ByteArray): String? {
    if (data.size < 8 || data.ascii(0, 4) != "fLaC") return null
    var offset = 4
    while (offset + 4 <= data.size) {
        val header = data[offset].toInt() and 0xff
        val blockType = header and 0x7f
        val blockSize = data.bigEndian24(offset + 1) ?: return null
        val blockStart = offset + 4
        val blockEnd = (blockStart.toLong() + blockSize).coerceAtMost(data.size.toLong()).toInt()
        if (blockEnd - blockStart != blockSize) return null
        if (blockType == 4) {
            val comments = parseVorbisComments(data, blockStart, blockEnd)
            for (key in listOf("SYNCEDLYRICS", "LYRICS", "UNSYNCEDLYRICS")) {
                comments[key]?.takeIf(String::isNotBlank)?.let { return it }
            }
        }
        offset = blockEnd
        if ((header and 0x80) != 0) break
    }
    return null
}

private fun parseVorbisComments(data: ByteArray, start: Int, end: Int): Map<String, String> {
    var offset = start
    fun readLength(): Int? {
        if (offset + 4 > end) return null
        val length = data.littleEndianInt(offset) ?: return null
        offset += 4
        return length.takeIf { it >= 0 && offset.toLong() + it <= end }
    }
    val vendorLength = readLength() ?: return emptyMap()
    offset += vendorLength
    val count = readLength()?.coerceAtMost(20_000) ?: return emptyMap()
    val result = LinkedHashMap<String, String>()
    repeat(count) {
        val length = readLength() ?: return result
        val entry = data.decodeText(offset, offset + length, 3)
        offset += length
        val separator = entry.indexOf('=')
        if (separator > 0) {
            val key = entry.substring(0, separator).uppercase()
            if (key in setOf("LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS"))
                result[key] = entry.substring(separator + 1)
        }
    }
    return result
}

private fun ByteArray.findTerminator(start: Int, encoding: Int): Int? {
    if (encoding == 1 || encoding == 2) {
        var index = start
        while (index + 1 < size) {
            if (this[index] == 0.toByte() && this[index + 1] == 0.toByte()) return index
            index += 2
        }
    } else {
        for (index in start until size) if (this[index] == 0.toByte()) return index
    }
    return null
}

private fun ByteArray.decodeText(start: Int, end: Int, encoding: Int): String {
    if (start >= end || start < 0 || end > size) return ""
    val charset: Charset =
        when (encoding) {
            1 -> StandardCharsets.UTF_16
            2 -> StandardCharsets.UTF_16BE
            3 -> StandardCharsets.UTF_8
            else -> StandardCharsets.ISO_8859_1
        }
    return String(this, start, end - start, charset).trim('\u0000', '\uFEFF')
}

private fun ByteArray.ascii(start: Int, count: Int): String =
    if (start < 0 || count < 0 || start + count > size) ""
    else String(this, start, count, StandardCharsets.ISO_8859_1)

private fun ByteArray.syncSafeInt(offset: Int): Int? {
    if (offset < 0 || offset + 4 > size) return null
    val a = this[offset].toInt() and 0x7f
    val b = this[offset + 1].toInt() and 0x7f
    val c = this[offset + 2].toInt() and 0x7f
    val d = this[offset + 3].toInt() and 0x7f
    return (a shl 21) or (b shl 14) or (c shl 7) or d
}

private fun ByteArray.bigEndianInt(offset: Int): Int? {
    if (offset < 0 || offset + 4 > size) return null
    return ((this[offset].toInt() and 0xff) shl 24) or
        ((this[offset + 1].toInt() and 0xff) shl 16) or
        ((this[offset + 2].toInt() and 0xff) shl 8) or
        (this[offset + 3].toInt() and 0xff)
}

private fun ByteArray.bigEndian24(offset: Int): Int? {
    if (offset < 0 || offset + 3 > size) return null
    return ((this[offset].toInt() and 0xff) shl 16) or
        ((this[offset + 1].toInt() and 0xff) shl 8) or
        (this[offset + 2].toInt() and 0xff)
}

private fun ByteArray.littleEndianInt(offset: Int): Int? {
    if (offset < 0 || offset + 4 > size) return null
    return (this[offset].toInt() and 0xff) or
        ((this[offset + 1].toInt() and 0xff) shl 8) or
        ((this[offset + 2].toInt() and 0xff) shl 16) or
        ((this[offset + 3].toInt() and 0xff) shl 24)
}
