// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.data.network

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/** Reads common embedded lyric frames without decoding or buffering the audio payload. */
internal fun readEmbeddedAudioLyrics(context: Context, uri: Uri): String? {
    val tagged = runCatching {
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
                signature.size == 4 && String(signature, StandardCharsets.ISO_8859_1) == "OggS" ->
                    readOggLyrics(input, signature)
                else -> null
            }
        }
    }.getOrNull()
    return tagged?.takeIf(String::isNotBlank) ?: readMp4Lyrics(context, uri)
}

private const val MAX_TAG_BYTES = 8 * 1024 * 1024
private const val MAX_MP4_METADATA_BYTES = 32 * 1024 * 1024

/** Reads iTunes/MP4 lyrics without loading the audio payload into memory. */
private fun readMp4Lyrics(context: Context, uri: Uri): String? = runCatching {
    val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return@runCatching null
    descriptor.use descriptorUse@ { pfd ->
        FileInputStream(pfd.fileDescriptor).channel.use channelUse@ { channel ->
            val fileSize = channel.size()
            var offset = 0L
            while (offset + 8L <= fileSize) {
                val header = channel.readAt(offset, 8) ?: return@channelUse null
                val size32 = header.unsignedInt(0) ?: return@channelUse null
                val type = header.ascii(4, 4)
                val headerSize: Long
                val atomSize: Long
                if (size32 == 1L) {
                    val extended = channel.readAt(offset + 8L, 8) ?: return@channelUse null
                    headerSize = 16L
                    atomSize = extended.bigEndianLong(0) ?: return@channelUse null
                } else {
                    headerSize = 8L
                    atomSize = if (size32 == 0L) fileSize - offset else size32
                }
                if (atomSize < headerSize || offset + atomSize > fileSize) return@channelUse null
                if (type == "moov") {
                    val payloadSize = atomSize - headerSize
                    if (payloadSize > MAX_MP4_METADATA_BYTES) return@channelUse null
                    val payload = channel.readAt(offset + headerSize, payloadSize.toInt())
                        ?: return@channelUse null
                    return@channelUse parseMp4Container(payload, 0, payload.size, depth = 0)
                }
                offset += atomSize
            }
            null
        }
    }
}.getOrNull()

private fun parseMp4Container(data: ByteArray, start: Int, end: Int, depth: Int): String? {
    if (depth > 8) return null
    var offset = start
    while (offset + 8 <= end) {
        val size32 = data.unsignedInt(offset) ?: return null
        val type = data.ascii(offset + 4, 4)
        var headerSize = 8
        val atomSize = when (size32) {
            0L -> (end - offset).toLong()
            1L -> {
                if (offset + 16 > end) return null
                headerSize = 16
                data.bigEndianLong(offset + 8) ?: return null
            }
            else -> size32
        }
        if (atomSize < headerSize || atomSize > (end - offset).toLong()) return null
        val contentStart = offset + headerSize
        val atomEnd = (offset + atomSize).toInt()
        when (type) {
            "©lyr" -> readMp4ItemLyrics(data, contentStart, atomEnd)?.let { return it }
            "----" -> readMp4FreeformLyrics(data, contentStart, atomEnd)?.let { return it }
            "ID32" -> {
                val id3 = data.copyOfRange(contentStart, atomEnd)
                parseId3Lyrics(id3)?.let { return it }
            }
            "meta" -> {
                // meta is a FullBox: its four version/flags bytes precede child atoms.
                parseMp4Container(data, (contentStart + 4).coerceAtMost(atomEnd), atomEnd, depth + 1)
                    ?.let { return it }
            }
            "moov", "udta", "ilst" ->
                parseMp4Container(data, contentStart, atomEnd, depth + 1)?.let { return it }
        }
        offset = atomEnd
    }
    return null
}

private fun readMp4ItemLyrics(data: ByteArray, start: Int, end: Int): String? {
    var offset = start
    while (offset + 8 <= end) {
        val size = data.unsignedInt(offset) ?: return null
        val type = data.ascii(offset + 4, 4)
        if (size < 8L || size > (end - offset).toLong()) return null
        val atomEnd = offset + size.toInt()
        if (type == "data" && atomEnd - (offset + 16) > 0) {
            decodeMp4Text(data, offset + 16, atomEnd)?.takeIf(String::isNotBlank)?.let { return it }
        }
        offset = atomEnd
    }
    return null
}

private fun readMp4FreeformLyrics(data: ByteArray, start: Int, end: Int): String? {
    var offset = start
    var name: String? = null
    var lyrics: String? = null
    while (offset + 8 <= end) {
        val size = data.unsignedInt(offset) ?: return null
        val type = data.ascii(offset + 4, 4)
        if (size < 8L || size > (end - offset).toLong()) return null
        val atomEnd = offset + size.toInt()
        when (type) {
            "name" -> name = decodeMp4Text(data, offset + 12, atomEnd)
            "data" -> lyrics = decodeMp4Text(data, offset + 16, atomEnd)
        }
        offset = atomEnd
    }
    return lyrics?.takeIf {
        name.equals("LYRICS", ignoreCase = true) || name.equals("UNSYNCEDLYRICS", ignoreCase = true)
    }
}

private fun decodeMp4Text(data: ByteArray, start: Int, end: Int): String? {
    if (start < 0 || end > data.size || start >= end) return null
    return String(data, start, end - start, StandardCharsets.UTF_8)
        .trim('\u0000', '\uFEFF', '\n', '\r', ' ')
        .takeIf(String::isNotBlank)
}

private fun FileChannel.readAt(position: Long, count: Int): ByteArray? {
    if (count < 0 || count > MAX_MP4_METADATA_BYTES) return null
    val buffer = ByteBuffer.allocate(count)
    var current = position
    while (buffer.hasRemaining()) {
        val read = read(buffer, current)
        if (read <= 0) return null
        current += read
    }
    return buffer.array()
}

private fun ByteArray.unsignedInt(offset: Int): Long? =
    if (offset < 0 || offset + 4 > size) null
    else ((this[offset].toLong() and 0xff) shl 24) or
        ((this[offset + 1].toLong() and 0xff) shl 16) or
        ((this[offset + 2].toLong() and 0xff) shl 8) or
        (this[offset + 3].toLong() and 0xff)

private fun ByteArray.bigEndianLong(offset: Int): Long? {
    if (offset < 0 || offset + 8 > size) return null
    var value = 0L
    repeat(8) { index -> value = (value shl 8) or (this[offset + index].toLong() and 0xff) }
    return value.takeIf { it >= 0 }
}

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

/** Extracts Vorbis/Opus comment packets from Ogg pages without decoding audio frames. */
private fun readOggLyrics(input: java.io.InputStream, signature: ByteArray): String? {
    val bytes = ByteArrayOutputStream().apply {
        write(signature)
        val buffer = ByteArray(8192)
        var total = signature.size
        val maxOggMetadata = 2 * 1024 * 1024
        while (total < maxOggMetadata) {
            val count = input.read(buffer, 0, minOf(buffer.size, maxOggMetadata - total))
            if (count < 0) break
            write(buffer, 0, count)
            total += count
        }
    }.toByteArray()
    var offset = 0
    val packet = ByteArrayOutputStream()
    while (offset + 27 <= bytes.size) {
        if (bytes.ascii(offset, 4) != "OggS") {
            val next = bytes.indexOfOggCapture(offset + 1)
            if (next < 0) break
            offset = next
            continue
        }
        val segmentCount = bytes[offset + 26].toInt() and 0xff
        val tableStart = offset + 27
        val bodyStart = tableStart + segmentCount
        if (bodyStart > bytes.size) break
        var bodyOffset = bodyStart
        var packetComplete = false
        for (segment in 0 until segmentCount) {
            val length = bytes[tableStart + segment].toInt() and 0xff
            if (bodyOffset + length > bytes.size) return null
            packet.write(bytes, bodyOffset, length)
            bodyOffset += length
            if (length < 255) {
                packetComplete = true
                val contents = packet.toByteArray()
                val lyrics = parseOggCommentPacket(contents)
                if (!lyrics.isNullOrBlank()) return lyrics
                packet.reset()
            }
        }
        // A packet spanning pages is kept in packet until a lacing value below 255 arrives.
        if (!packetComplete && packet.size() > MAX_TAG_BYTES) return null
        offset = bodyOffset
    }
    return null
}

private fun ByteArray.indexOfOggCapture(from: Int): Int {
    var index = from.coerceAtLeast(0)
    while (index + 4 <= size) {
        if (ascii(index, 4) == "OggS") return index
        index++
    }
    return -1
}

private fun parseOggCommentPacket(packet: ByteArray): String? {
    val signatureSize = when {
        packet.size >= 8 && packet.ascii(0, 8) == "OpusTags" -> 8
        packet.size >= 7 && packet[0] == 3.toByte() && packet.ascii(1, 6) == "vorbis" -> 7
        else -> return null
    }
    var offset = signatureSize
    fun readLittleInt(): Int? {
        if (offset + 4 > packet.size) return null
        val value = packet.littleEndianInt(offset) ?: return null
        offset += 4
        return value.takeIf { it >= 0 }
    }
    val vendorLength = readLittleInt() ?: return null
    if (offset.toLong() + vendorLength > packet.size) return null
    offset += vendorLength
    val count = (readLittleInt() ?: return null).coerceAtMost(20_000)
    repeat(count) {
        val length = readLittleInt() ?: return null
        if (offset.toLong() + length > packet.size) return null
        val entry = packet.decodeText(offset, offset + length, 3)
        offset += length
        val split = entry.indexOf('=')
        if (split > 0 && entry.substring(0, split).uppercase() in
            setOf("LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS")
        ) return entry.substring(split + 1).takeIf(String::isNotBlank)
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
