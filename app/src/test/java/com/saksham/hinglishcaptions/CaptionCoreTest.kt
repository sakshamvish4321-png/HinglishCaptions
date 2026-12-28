package com.saksham.hinglishcaptions

import com.saksham.hinglishcaptions.ai.CaptionAiClient
import com.saksham.hinglishcaptions.ai.ChunkMerger
import com.saksham.hinglishcaptions.audio.AudioExtractor
import com.saksham.hinglishcaptions.model.AudioChunkInfo
import com.saksham.hinglishcaptions.model.CaptionPreset
import com.saksham.hinglishcaptions.model.CaptionWord
import com.saksham.hinglishcaptions.render.CaptionRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionCoreTest {

    @Test
    fun chunkPlannerSplitsLongVideoWithOverlap() {
        val single = AudioExtractor.planChunks(totalDurationMs = 120_000L)
        assertEquals(1, single.size)
        assertEquals(0L, single.first().startMs)
        assertEquals(120_000L, single.first().endMs)

        // 12 minutes -> 3 overlapping 5-min chunks
        val chunks = AudioExtractor.planChunks(
            totalDurationMs = 720_000L,
            chunkDurationMs = 300_000L,
            overlapMs = 3_000L
        )
        assertEquals(3, chunks.size)
        assertEquals(0L, chunks[0].startMs)
        assertEquals(300_000L, chunks[0].endMs)
        assertEquals(297_000L, chunks[1].startMs)
        assertEquals(3_000L, chunks[1].overlapMs)
        assertEquals(720_000L, chunks[2].endMs)
    }

    @Test
    fun chunkMergerDeduplicatesOverlapAndNormalizesTimings() {
        val c0 = AudioChunkInfo(
            index = 0,
            filePath = "c0.m4a",
            startOffsetMs = 0L,
            endOffsetMs = 10_000L,
            overlapMs = 0L,
            completed = true,
            words = listOf(
                CaptionWord(word = "Aaj", startMs = 200L, endMs = 600L),
                CaptionWord(word = "hum", startMs = 8_200L, endMs = 8_900L),
                CaptionWord(word = "video", startMs = 9_100L, endMs = 9_700L)
            )
        )
        val c1 = AudioChunkInfo(
            index = 1,
            filePath = "c1.m4a",
            startOffsetMs = 7_000L,
            endOffsetMs = 15_000L,
            overlapMs = 3_000L,
            completed = true,
            words = listOf(
                CaptionWord(word = "hum", startMs = 1_250L, endMs = 1_900L), // abs 8250 -> duplicate
                CaptionWord(word = "video", startMs = 2_120L, endMs = 2_700L), // abs 9120 -> duplicate
                CaptionWord(word = "banayenge", startMs = 3_100L, endMs = 3_900L) // abs 10100 -> kept
            )
        )

        val merged = ChunkMerger.mergeChunks(listOf(c0, c1))
        assertEquals(listOf("Aaj", "hum", "video", "banayenge"), merged.map { it.word })
        assertEquals(10_100L, merged.last().startMs)
    }

    @Test
    fun strictJsonAndWhisperParsersHandleValidResponses() {
        val geminiJson = """
            ```json
            {
              "words": [
                {"word": "Aaj", "start_ms": 100, "end_ms": 380},
                {"word": "hum", "start_ms": 400, "end_ms": 650},
                {"word": "banayenge", "start_ms": 680, "end_ms": 1200}
              ]
            }
            ```
        """.trimIndent()
        val words = CaptionAiClient.parseWordsJson(geminiJson)
        assertEquals(3, words.size)
        assertEquals("banayenge", words[2].word)
        assertEquals(680L, words[2].startMs)

        val whisperJson = """
            {
              "words": [
                {"word": "Bhai", "start": 0.2, "end": 0.55},
                {"word": "mast", "start": 0.6, "end": 1.05}
              ]
            }
        """.trimIndent()
        val wWords = CaptionAiClient.parseWhisperVerboseJson(whisperJson)
        assertEquals(2, wWords.size)
        assertEquals(200L, wWords[0].startMs)
        assertEquals(1050L, wWords[1].endMs)
    }

    @Test
    fun captionRendererGroupsPresetsAndDecoratesEmojis() {
        val words = listOf(
            CaptionWord(word = "Aaj", startMs = 100, endMs = 300),
            CaptionWord(word = "hum", startMs = 320, endMs = 500),
            CaptionWord(word = "mast", startMs = 520, endMs = 800),
            CaptionWord(word = "video", startMs = 820, endMs = 1100),
            CaptionWord(word = "banayenge", startMs = 1120, endMs = 1500)
        )

        val boxGroups = CaptionRenderer.groupWordsForPreset(words, CaptionPreset.LINE_BOX)
        assertEquals(2, boxGroups.size)
        assertEquals(3, boxGroups[0].words.size)

        val popGroups = CaptionRenderer.groupWordsForPreset(words, CaptionPreset.BIG_CENTER_POP)
        assertEquals(5, popGroups.size)
        val active = CaptionRenderer.findActiveGroup(popGroups, 880L)
        assertNotNull(active)
        assertEquals("video", active?.words?.first()?.word)

        assertTrue(ChunkMerger.decorateWordForDisplay("video", true).contains("🎬"))
        assertEquals("video", ChunkMerger.decorateWordForDisplay("video", false))
    }
}
