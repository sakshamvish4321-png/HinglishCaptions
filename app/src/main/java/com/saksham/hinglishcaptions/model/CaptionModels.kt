package com.saksham.hinglishcaptions.model

import java.util.UUID

enum class CaptionPreset(val title: String, val subtitle: String) {
    BOLD_BOUNCE("Bold Bounce", "Bold white + yellow pop"),
    LINE_BOX("2-3 Word Box", "2–3 words + pill highlight"),
    BIG_CENTER_POP("Big Center Pop", "Single punchy center word")
}

enum class CaptionFontStyle(val label: String) {
    SANS_BOLD("Bold Sans"),
    CONDENSED("Condensed"),
    ROUNDED("Rounded"),
    SERIF("Editorial")
}

enum class CaptionPosition(val label: String, val verticalFraction: Float) {
    TOP("Top", 0.16f),
    CENTER("Center", 0.50f),
    BOTTOM("Bottom", 0.80f)
}

enum class AiProviderType(val label: String) {
    GEMINI("Gemini API"),
    OPENAI_COMPATIBLE("Custom OpenAI / OpenRouter"),
    WHISPER_STT("Whisper-Style STT")
}

data class CaptionWord(
    val id: String = UUID.randomUUID().toString().take(8),
    val word: String,
    val startMs: Long,
    val endMs: Long
) {
    fun durationMs(): Long = (endMs - startMs).coerceAtLeast(1L)
}

data class CaptionStyleConfig(
    val preset: CaptionPreset = CaptionPreset.BOLD_BOUNCE,
    val fontStyle: CaptionFontStyle = CaptionFontStyle.SANS_BOLD,
    val fontSizeSp: Float = 34f,
    val primaryColorHex: Long = 0xFFFFFFFF,
    val highlightColorHex: Long = 0xFFFFE600,
    val boxColorHex: Long = 0xFFE11D48,
    val position: CaptionPosition = CaptionPosition.BOTTOM,
    val emojiEnabled: Boolean = true
)

data class AiSettings(
    val provider: AiProviderType = AiProviderType.GEMINI,
    val geminiModel: String = "gemini-2.5-flash",
    val customBaseUrl: String = "https://openrouter.ai/api/v1",
    val customModel: String = "google/gemini-2.5-flash",
    val whisperBaseUrl: String = "https://api.openai.com/v1",
    val whisperModel: String = "whisper-1"
)

data class VideoMetadata(
    val uriString: String = "",
    val displayName: String = "",
    val durationMs: Long = 0L,
    val width: Int = 1080,
    val height: Int = 1920,
    val fps: Float = 30f,
    val sizeBytes: Long = 0L
) {
    fun formattedResolution(): String = "${width}x${height} · ${fps.toInt()}fps"
}

data class AudioChunkInfo(
    val index: Int,
    val filePath: String,
    val startOffsetMs: Long,
    val endOffsetMs: Long,
    val overlapMs: Long,
    val completed: Boolean = false,
    val words: List<CaptionWord> = emptyList()
)

data class CaptionProjectState(
    val projectId: String = UUID.randomUUID().toString().take(10),
    val video: VideoMetadata = VideoMetadata(),
    val chunks: List<AudioChunkInfo> = emptyList(),
    val words: List<CaptionWord> = emptyList(),
    val style: CaptionStyleConfig = CaptionStyleConfig(),
    val transcriptionComplete: Boolean = false,
    val lastError: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)
