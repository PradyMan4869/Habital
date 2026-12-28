package com.habital.app

import com.habital.app.data.sync.FrameAssemblyState
import com.habital.app.data.sync.QrFrameAssembler
import com.habital.app.data.sync.QrSyncCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrSyncCodecTest {

    @Test
    fun singleFrameRoundTrip_smallPayload() {
        val rawJson = """{"schemaVersion":1,"habits":[{"id":"h1","title":"Read"}]}"""
        val frames = QrSyncCodec.encodeToFrames(rawJson, maxChunkChars = 900, sessionId = "abc123")
        assertEquals(1, frames.size)
        assertTrue(frames[0].startsWith("HBT1|abc123|1|1|"))

        val assembler = QrFrameAssembler()
        val state = assembler.addFrame(frames[0])
        assertTrue(state is FrameAssemblyState.Complete)
        val complete = state as FrameAssemblyState.Complete
        assertEquals("abc123", complete.sessionId)
        assertEquals(rawJson, complete.rawJson)
    }

    @Test
    fun multiFrameRoundTrip_largePayload() {
        val items = (1..200).joinToString(",") { i ->
            """{"id":"evt-$i","habitId":"h-${i % 10}","logicalDate":"2026-12-${(i % 28) + 1}","damageDealt":${10 + (i % 50)}}"""
        }
        val rawJson = """{"schemaVersion":1,"completionEvents":[$items]}"""

        val frames = QrSyncCodec.encodeToFrames(rawJson, maxChunkChars = 120, sessionId = "big789")
        assertTrue("Expected multiple frames for large payload", frames.size > 3)

        val assembler = QrFrameAssembler()
        for (i in 0 until frames.lastIndex) {
            val state = assembler.addFrame(frames[i])
            assertTrue(state is FrameAssemblyState.InProgress)
            val progress = state as FrameAssemblyState.InProgress
            assertEquals("big789", progress.sessionId)
            assertEquals(i + 1, progress.receivedCount)
            assertEquals(frames.size, progress.totalCount)
        }

        val finalState = assembler.addFrame(frames.last())
        assertTrue(finalState is FrameAssemblyState.Complete)
        val complete = finalState as FrameAssemblyState.Complete
        assertEquals("big789", complete.sessionId)
        assertEquals(rawJson, complete.rawJson)
    }

    @Test
    fun outOfOrderAndDuplicateFrames_assembleCleanly() {
        val rawJson = """{"schemaVersion":1,"notes":"${"habital-".repeat(80)}"}"""
        val frames = QrSyncCodec.encodeToFrames(rawJson, maxChunkChars = 32, sessionId = "ord111")
        assertTrue(frames.size >= 3)

        val assembler = QrFrameAssembler()
        // Send reversed order with duplicates interleaved
        val reversed = frames.reversed()
        val first = assembler.addFrame(reversed[0])
        assertTrue(first is FrameAssemblyState.InProgress)
        val dup = assembler.addFrame(reversed[0])
        assertTrue(dup is FrameAssemblyState.InProgress)
        assertEquals(1, (dup as FrameAssemblyState.InProgress).receivedCount)

        for (i in 1 until reversed.lastIndex) {
            val state = assembler.addFrame(reversed[i])
            assertTrue(state is FrameAssemblyState.InProgress)
            assertEquals(i + 1, (state as FrameAssemblyState.InProgress).receivedCount)
        }

        val done = assembler.addFrame(reversed.last())
        assertTrue(done is FrameAssemblyState.Complete)
        assertEquals(rawJson, (done as FrameAssemblyState.Complete).rawJson)
    }

    @Test
    fun corruptedChunkAndBadChecksum_returnError() {
        val rawJson = """{"schemaVersion":1,"title":"Corrupt check"}"""
        val frames = QrSyncCodec.encodeToFrames(rawJson, maxChunkChars = 900, sessionId = "chk999")
        val parts = frames[0].split('|', limit = 6)

        // Flip checksum to a different valid 8-char hex value
        val badChecksum = if (parts[4] == "00000000") "ffffffff" else "00000000"
        val badChecksumFrame = "${parts[0]}|${parts[1]}|${parts[2]}|${parts[3]}|$badChecksum|${parts[5]}"
        val assembler1 = QrFrameAssembler()
        val checksumResult = assembler1.addFrame(badChecksumFrame)
        assertTrue(checksumResult is FrameAssemblyState.Error)
        assertTrue((checksumResult as FrameAssemblyState.Error).message.contains("checksum", ignoreCase = true))

        // Corrupt the chunk payload
        val corruptedChunk = parts[5].reversed()
        val badChunkFrame = "${parts[0]}|${parts[1]}|${parts[2]}|${parts[3]}|${parts[4]}|$corruptedChunk"
        val assembler2 = QrFrameAssembler()
        val chunkResult = assembler2.addFrame(badChunkFrame)
        assertTrue(chunkResult is FrameAssemblyState.Error)
    }

    @Test
    fun mixedSessionId_rejectedUntilReset() {
        val jsonA = """{"schemaVersion":1,"a":"${"x".repeat(120)}"}"""
        val jsonB = """{"schemaVersion":1,"b":"${"y".repeat(120)}"}"""
        val framesA = QrSyncCodec.encodeToFrames(jsonA, maxChunkChars = 24, sessionId = "sessAA")
        val framesB = QrSyncCodec.encodeToFrames(jsonB, maxChunkChars = 24, sessionId = "sessBB")
        assertTrue(framesA.size >= 2)
        assertTrue(framesB.size >= 2)

        val assembler = QrFrameAssembler()
        assertTrue(assembler.addFrame(framesA[0]) is FrameAssemblyState.InProgress)

        val mixed = assembler.addFrame(framesB[0])
        assertTrue(mixed is FrameAssemblyState.Error)
        assertTrue((mixed as FrameAssemblyState.Error).message.contains("session", ignoreCase = true))

        // After reset(), session B assembles cleanly
        assembler.reset()
        var finalState: FrameAssemblyState = FrameAssemblyState.Waiting
        for (frame in framesB) {
            finalState = assembler.addFrame(frame)
        }
        assertTrue(finalState is FrameAssemblyState.Complete)
        assertEquals(jsonB, (finalState as FrameAssemblyState.Complete).rawJson)
    }

    @Test
    fun malformedAndNonHabitalQrText_returnsError() {
        val assembler = QrFrameAssembler()
        assertTrue(assembler.addFrame("") is FrameAssemblyState.Error)
        assertTrue(assembler.addFrame("https://example.com") is FrameAssemblyState.Error)
        assertTrue(assembler.addFrame("OTHER|abc|1|1|deadbeef|data") is FrameAssemblyState.Error)
        assertTrue(assembler.addFrame("HBT1||1|1|deadbeef|data") is FrameAssemblyState.Error)
        assertTrue(assembler.addFrame("HBT1|abc|2|1|deadbeef|data") is FrameAssemblyState.Error)
        assertTrue(assembler.addFrame("HBT1|abc|1|1|bad|data") is FrameAssemblyState.Error)
    }
}
