package com.saksham.hinglishcaptions

import com.google.gson.Gson
import com.saksham.hinglishcaptions.ai.CaptionAiClient
import com.saksham.hinglishcaptions.ai.ChunkMerger
import com.saksham.hinglishcaptions.audio.AudioExtractor
import com.saksham.hinglishcaptions.model.AudioChunkInfo
import com.saksham.hinglishcaptions.model.CaptionFontStyle
import com.saksham.hinglishcaptions.model.CaptionPreset
import com.saksham.hinglishcaptions.model.CaptionStyleConfig
import com.saksham.hinglishcaptions.model.CaptionTemplates
import com.saksham.hinglishcaptions.model.CaptionTextAlign
import com.saksham.hinglishcaptions.model.CaptionTextCase
import com.saksham.hinglishcaptions.model.CaptionWord
import com.saksham.hinglishcaptions.render.CaptionRenderer
import com.saksham.hinglishcaptions.updater.AppUpdater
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

    @Test
    fun textCaseChangerFormatsWordsAndPreservesEmoji() {
        assertEquals("aAj", CaptionRenderer.applyTextCase("aAj", CaptionTextCase.ORIGINAL, true))
        assertEquals("BHAI", CaptionRenderer.applyTextCase("bhai", CaptionTextCase.UPPERCASE, false))
        assertEquals("bhai", CaptionRenderer.applyTextCase("BHAI", CaptionTextCase.LOWERCASE, true))
        assertEquals("Video", CaptionRenderer.applyTextCase("vIDEO", CaptionTextCase.TITLE_CASE, false))
        assertEquals("Aaj", CaptionRenderer.applyTextCase("aaj", CaptionTextCase.SENTENCE_CASE, true))
        assertEquals("hum", CaptionRenderer.applyTextCase("HUM", CaptionTextCase.SENTENCE_CASE, false))

        assertEquals("FIRE 🔥", CaptionRenderer.formatWordForDisplay("fire", CaptionTextCase.UPPERCASE, true, true))
        assertEquals("fire 🔥", CaptionRenderer.formatWordForDisplay("FIRE", CaptionTextCase.LOWERCASE, false, true))
    }

    @Test
    fun templatesAndFontsLibraryIsCompleteAndLegacyJsonSafe() {
        assertTrue(CaptionTemplates.all.size >= 50)
        assertEquals(CaptionTemplates.all.size, CaptionTemplates.all.map { it.id }.distinct().size)
        assertTrue(CaptionFontStyle.entries.size >= 35)
        assertTrue(CaptionPreset.entries.size >= 10)

        // Simulate loading a v1.0.0 JSON config without v1.1.0 / v1.2.0 / v1.3.0 fields
        val legacyJson = """{"preset":"BOLD_BOUNCE","fontStyle":"SANS_BOLD","fontSizeSp":34.0}"""
        val decoded = Gson().fromJson(legacyJson, CaptionStyleConfig::class.java).sanitized()
        assertEquals(CaptionTextCase.ORIGINAL, decoded.textCase)
        assertEquals(CaptionPreset.BOLD_BOUNCE, decoded.preset)
        assertEquals(0xFFFFE600L, decoded.glowColorHex)
        assertEquals(0.50f, decoded.positionX, 0.001f)
        assertEquals(0.80f, decoded.positionY, 0.001f)
        assertEquals(CaptionTextAlign.CENTER, decoded.textAlign)
        assertEquals(1.34f, decoded.lineHeightMult, 0.001f)
        assertEquals(1.0f, decoded.boxOpacity, 0.001f)
        assertEquals(0, decoded.maxWordsOverride)
    }

    @Test
    fun resizeAndTypographyFieldsClampSafely() {
        val tiny = CaptionStyleConfig(fontSizeSp = 4f, letterSpacingEm = -1f, lineHeightMult = 0.2f, boxOpacity = 0.01f, maxWordsOverride = -2).sanitized()
        assertEquals(14f, tiny.fontSizeSp, 0.01f)
        assertEquals(-0.05f, tiny.letterSpacingEm, 0.001f)
        assertEquals(0.95f, tiny.lineHeightMult, 0.001f)
        assertEquals(0.15f, tiny.boxOpacity, 0.001f)
        assertEquals(0, tiny.maxWordsOverride)
        // verify explicit high clamps
        val huge = CaptionStyleConfig(fontSizeSp = 120f, letterSpacingEm = 1.5f, lineHeightMult = 5.0f, boxOpacity = 3.0f, maxWordsOverride = 20).sanitized()
        assertEquals(72f, huge.fontSizeSp, 0.01f)
        assertEquals(0.30f, huge.letterSpacingEm, 0.001f)
        assertEquals(1.85f, huge.lineHeightMult, 0.001f)
        assertEquals(1.0f, huge.boxOpacity, 0.001f)
        assertEquals(6, huge.maxWordsOverride)
    }

    @Test
    fun srtExportAndMaxWordsOverrideWork() {
        val words = listOf(
            CaptionWord(word = "Aaj", startMs = 0, endMs = 300),
            CaptionWord(word = "bhai", startMs = 310, endMs = 600),
            CaptionWord(word = "mast", startMs = 610, endMs = 1000)
        )
        val singleWordGroups = CaptionRenderer.groupWordsForPreset(words, CaptionPreset.BOLD_BOUNCE, maxWordsOverride = 1)
        assertEquals(3, singleWordGroups.size)

        val srt = ChunkMerger.buildSrtTranscript(words, maxWordsPerLine = 2)
        assertTrue(srt.contains("00:00:00,000 --> 00:00:00,600"))
        assertTrue(srt.contains("Aaj bhai"))
        assertTrue(srt.contains("mast"))
    }

    @Test
    fun updaterVersionCompareAndShaParserWork() {
        assertTrue(AppUpdater.compareVersions("1.3.0", "1.2.0") > 0)
        assertTrue(AppUpdater.compareVersions("v1.10.0", "1.3.0") > 0)
        assertEquals(0, AppUpdater.compareVersions("v1.3.0", "1.3.0"))
        assertTrue(AppUpdater.compareVersions("1.2.9", "1.3.0") < 0)

        val sample = "4ae804a03ad04f3401344b8f52802c3ea8a65d661e359e528dae8b3a30c56e5b  HinglishCaptions-v1.3.0.apk\n"
        assertEquals(
            "4ae804a03ad04f3401344b8f52802c3ea8a65d661e359e528dae8b3a30c56e5b",
            AppUpdater.parseSha256Checksum(sample)
        )
    }

    @Test
    fun captionAlignmentComputesXPathAndMultiLineAlign() {
        // Center anchor at 50% of 1000px = 500px; blockWidth=400 -> blockLeft=300
        assertEquals(400f, CaptionRenderer.computeLineStartX(1000f, 400f, 200f, 0.50f, CaptionTextAlign.CENTER), 0.1f)
        assertEquals(300f, CaptionRenderer.computeLineStartX(1000f, 400f, 200f, 0.50f, CaptionTextAlign.LEFT), 0.1f)
        assertEquals(500f, CaptionRenderer.computeLineStartX(1000f, 400f, 200f, 0.50f, CaptionTextAlign.RIGHT), 0.1f)

        // Shifted left to 25% of 1000px = 250px; blockWidth=200 -> blockLeft=150
        assertEquals(150f, CaptionRenderer.computeLineStartX(1000f, 200f, 200f, 0.25f, CaptionTextAlign.CENTER), 0.1f)

        // Clamping extreme positive values
        val clamped = CaptionStyleConfig(positionX = 1.5f, positionY = 0.01f).sanitized()
        assertEquals(0.95f, clamped.positionX, 0.001f)
        assertEquals(0.05f, clamped.positionY, 0.001f)
    }
}
