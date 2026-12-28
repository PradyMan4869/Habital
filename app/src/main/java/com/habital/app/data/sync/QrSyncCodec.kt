package com.habital.app.data.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

sealed class FrameAssemblyState {
    data object Waiting : FrameAssemblyState()

    data class InProgress(
        val sessionId: String,
        val receivedCount: Int,
        val totalCount: Int,
    ) : FrameAssemblyState()

    data class Complete(
        val rawJson: String,
        val sessionId: String,
    ) : FrameAssemblyState()

    data class Error(
        val message: String,
    ) : FrameAssemblyState()
}

object QrSyncCodec {
    const val MAGIC = "HBT1"
    const val DEFAULT_MAX_CHUNK_CHARS = 900
    const val DENSE_MAX_CHUNK_CHARS = 2400
    private const val SESSION_ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val SESSION_LENGTH = 6
    private const val CHECKSUM_HEX_LENGTH = 8

    private val random = SecureRandom()

    fun encodeToFrames(
        rawJson: String,
        maxChunkChars: Int = DEFAULT_MAX_CHUNK_CHARS,
        sessionId: String = generateSessionId(),
    ): List<String> {
        require(maxChunkChars >= 16) { "maxChunkChars must be at least 16." }
        val cleanSession = sessionId.trim()
        require(cleanSession.isNotEmpty() && '|' !in cleanSession) {
            "sessionId must be non-empty and must not contain '|'."
        }

        val utf8Bytes = rawJson.toByteArray(Charsets.UTF_8)
        val checksum = sha256Prefix(utf8Bytes, CHECKSUM_HEX_LENGTH)
        val compressed = gzipCompress(utf8Bytes)
        val encoded = Base64Url.encode(compressed)

        val chunks = if (encoded.isEmpty()) {
            listOf("")
        } else {
            encoded.chunked(maxChunkChars)
        }
        val total = chunks.size

        return chunks.mapIndexed { index, chunk ->
            "$MAGIC|$cleanSession|${index + 1}|$total|$checksum|$chunk"
        }
    }

    internal fun sha256Prefix(bytes: ByteArray, hexLength: Int = CHECKSUM_HEX_LENGTH): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.substring(0, hexLength.coerceAtMost(hex.length))
    }

    internal fun gzipCompress(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { gzip ->
            gzip.write(input)
        }
        return out.toByteArray()
    }

    internal fun gzipDecompress(input: ByteArray): ByteArray {
        GZIPInputStream(ByteArrayInputStream(input)).use { gzip ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val read = gzip.read(buffer)
                if (read == -1) break
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }

    private fun generateSessionId(): String {
        val sb = StringBuilder(SESSION_LENGTH)
        repeat(SESSION_LENGTH) {
            sb.append(SESSION_ALPHABET[random.nextInt(SESSION_ALPHABET.length)])
        }
        return sb.toString()
    }

    private const val HEX_CHARS = "0123456789abcdef"
}

class QrFrameAssembler {
    private var activeSessionId: String? = null
    private var expectedTotal: Int = 0
    private var expectedChecksum: String? = null
    private val chunks = mutableMapOf<Int, String>()

    fun reset() {
        activeSessionId = null
        expectedTotal = 0
        expectedChecksum = null
        chunks.clear()
    }

    fun addFrame(rawFrame: String): FrameAssemblyState {
        val trimmed = rawFrame.trim()
        val parts = trimmed.split('|', limit = 6)
        if (parts.size != 6 || parts[0] != QrSyncCodec.MAGIC) {
            return FrameAssemblyState.Error("Not a Habital QR sync frame.")
        }

        val sessionId = parts[1]
        if (sessionId.isBlank()) {
            return FrameAssemblyState.Error("Frame is missing a session id.")
        }

        val index = parts[2].toIntOrNull()
        val total = parts[3].toIntOrNull()
        val checksum = parts[4]
        val chunk = parts[5]

        if (index == null || total == null || total < 1 || index !in 1..total) {
            return FrameAssemblyState.Error("Frame has an invalid chunk index.")
        }
        if (checksum.length != 8 || !checksum.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return FrameAssemblyState.Error("Frame has an invalid checksum.")
        }
        val normalizedChecksum = checksum.lowercase()

        val currentSession = activeSessionId
        if (currentSession == null) {
            activeSessionId = sessionId
            expectedTotal = total
            expectedChecksum = normalizedChecksum
        } else {
            if (currentSession != sessionId) {
                return FrameAssemblyState.Error(
                    "Mixed sync session detected. Reset to scan a different backup.",
                )
            }
            if (expectedTotal != total || expectedChecksum != normalizedChecksum) {
                return FrameAssemblyState.Error("Frame header does not match current session.")
            }
        }

        chunks.putIfAbsent(index, chunk)

        if (chunks.size < expectedTotal) {
            return FrameAssemblyState.InProgress(
                sessionId = sessionId,
                receivedCount = chunks.size,
                totalCount = expectedTotal,
            )
        }

        val combined = buildString {
            for (i in 1..expectedTotal) {
                append(chunks[i] ?: return FrameAssemblyState.Error("Missing chunk $i."))
            }
        }

        val compressed = try {
            Base64Url.decode(combined)
        } catch (e: Exception) {
            return FrameAssemblyState.Error("Could not decode QR payload.")
        }

        val rawBytes = try {
            QrSyncCodec.gzipDecompress(compressed)
        } catch (e: Exception) {
            return FrameAssemblyState.Error("Could not decompress QR payload.")
        }

        val actualChecksum = QrSyncCodec.sha256Prefix(rawBytes)
        if (actualChecksum != expectedChecksum) {
            return FrameAssemblyState.Error("Checksum mismatch. Reset and scan again.")
        }

        return FrameAssemblyState.Complete(
            rawJson = rawBytes.toString(Charsets.UTF_8),
            sessionId = sessionId,
        )
    }
}

/**
 * Pure-Kotlin RFC 4648 Base64URL (no padding) codec.
 * Safe on Android API 21+ without requiring java.util.Base64 (API 26+).
 */
internal object Base64Url {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        for (i in ALPHABET.indices) {
            this[ALPHABET[i].code] = i
        }
    }

    fun encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2

            out.append(ALPHABET[(triple ushr 18) and 0x3F])
            out.append(ALPHABET[(triple ushr 12) and 0x3F])
            if (i + 1 < bytes.size) {
                out.append(ALPHABET[(triple ushr 6) and 0x3F])
            }
            if (i + 2 < bytes.size) {
                out.append(ALPHABET[triple and 0x3F])
            }
            i += 3
        }
        return out.toString()
    }

    fun decode(input: String): ByteArray {
        val cleaned = input.trim().trimEnd('=')
        if (cleaned.isEmpty()) return ByteArray(0)
        val rem = cleaned.length % 4
        if (rem == 1) throw IllegalArgumentException("Invalid Base64URL length.")

        val outputLength = (cleaned.length * 3) / 4
        val out = ByteArray(outputLength)
        var outIndex = 0
        var i = 0
        while (i < cleaned.length) {
            val c0 = decodeChar(cleaned[i])
            val c1 = decodeChar(cleaned[i + 1])
            val c2 = if (i + 2 < cleaned.length) decodeChar(cleaned[i + 2]) else 0
            val c3 = if (i + 3 < cleaned.length) decodeChar(cleaned[i + 3]) else 0
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3

            out[outIndex++] = ((triple ushr 16) and 0xFF).toByte()
            if (i + 2 < cleaned.length) {
                out[outIndex++] = ((triple ushr 8) and 0xFF).toByte()
            }
            if (i + 3 < cleaned.length) {
                out[outIndex++] = (triple and 0xFF).toByte()
            }
            i += 4
        }
        return out
    }

    private fun decodeChar(ch: Char): Int {
        val code = ch.code
        if (code >= 128) throw IllegalArgumentException("Invalid Base64URL character.")
        val value = DECODE_TABLE[code]
        if (value == -1) throw IllegalArgumentException("Invalid Base64URL character.")
        return value
    }
}
