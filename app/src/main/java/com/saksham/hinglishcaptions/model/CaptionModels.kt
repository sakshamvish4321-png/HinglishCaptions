package com.saksham.hinglishcaptions.model

import java.util.UUID

enum class CaptionPreset(
    val title: String,
    val subtitle: String,
    val maxWordsPerGroup: Int
) {
    BOLD_BOUNCE("Bold Bounce", "Bold white + yellow pop", 4),
    LINE_BOX("2-3 Word Box", "2–3 words + pill highlight", 3),
    BIG_CENTER_POP("Big Center Pop", "Single punchy center word", 1),
    FULL_PILL_BAR("Pill Banner", "Rounded pill behind whole line", 4),
    KARAOKE_FLOW("Karaoke Flow", "Progressive spoken highlight", 4),
    UNDERLINE_ACCENT("Underline Pop", "Accent bar under active word", 4),
    NEON_OUTLINE("Neon Outline", "Hollow fill + glowing border", 3),
    WORD_SPOTLIGHT("Spotlight", "Dimmed rest + active zoom", 4),
    DOUBLE_STACK("2-Word Stack", "Fast 2-word viral rhythm", 2),
    SUBTITLE_CINEMA("Cinema Strip", "Classic wide subtitle bar", 6)
}

enum class CaptionFontStyle(
    val label: String,
    val assetFile: String? = null,
    val variationWeight: Int? = null,
    val category: String = "Bold"
) {
    SANS_BOLD("Bold Sans", null, null, "Clean"),
    CONDENSED("Condensed", null, null, "Tall"),
    ROUNDED("Rounded", null, null, "Clean"),
    SERIF("Editorial", "PlayfairDisplay-Bold.ttf", 800, "Editorial"),
    POPPINS_BLACK("Poppins Black", "Poppins-Black.ttf", null, "Viral"),
    MONTSERRAT_BLACK("Montserrat", "Montserrat-Black.ttf", 900, "Viral"),
    BEBAS_NEUE("Bebas Neue", "BebasNeue-Regular.ttf", null, "Tall"),
    ANTON("Anton Impact", "Anton-Regular.ttf", null, "Viral"),
    OSWALD_BOLD("Oswald Bold", "Oswald-Bold.ttf", 700, "Tall"),
    TEKO_BOLD("Teko Bold", "Teko-Bold.ttf", 700, "Tall"),
    BANGERS("Bangers Comic", "Bangers-Regular.ttf", null, "Playful"),
    LUCKIEST_GUY("Luckiest Guy", "LuckiestGuy-Regular.ttf", null, "Playful"),
    TITAN_ONE("Titan Bubble", "TitanOne-Regular.ttf", null, "Playful"),
    PERMANENT_MARKER("Marker", "PermanentMarker-Regular.ttf", null, "Script"),
    PACIFICO("Pacifico Brush", "Pacifico-Regular.ttf", null, "Script"),
    LOBSTER("Retro Lobster", "Lobster-Regular.ttf", null, "Script"),
    CAVEAT_BOLD("Caveat Notes", "Caveat-Bold.ttf", 700, "Script"),
    SATISFY("Satisfy Flow", "Satisfy-Regular.ttf", null, "Script"),
    RIGHTEOUS("Righteous", "Righteous-Regular.ttf", null, "Tech"),
    RUSSO_ONE("Russo One", "RussoOne-Regular.ttf", null, "Tech"),
    AUDIOWIDE("Audiowide", "Audiowide-Regular.ttf", null, "Tech"),
    BLACK_OPS("Black Ops", "BlackOpsOne-Regular.ttf", null, "Tech"),
    PRESS_START("Pixel 8-Bit", "PressStart2P-Regular.ttf", null, "Tech"),
    RUBIK_GLITCH("Glitch", "RubikGlitch-Regular.ttf", null, "Tech"),
    MONO_TYPE("Typewriter", "JetBrainsMono-Bold.ttf", 700, "Tech"),
    BUNGEE("Bungee 3D", "Bungee-Regular.ttf", null, "Viral"),
    ARCHIVO_BLACK("Archivo Black", "ArchivoBlack-Regular.ttf", null, "Viral"),
    SHRIKHAND("Shrikhand Desi", "Shrikhand-Regular.ttf", null, "Desi"),
    CHEWY("Chewy Pop", "Chewy-Regular.ttf", null, "Playful"),
    CREEPSTER("Creepster", "Creepster-Regular.ttf", null, "Playful"),
    KALAM_BOLD("Kalam Notes", "Kalam-Bold.ttf", null, "Script"),
    ABRIL_FATFACE("Abril Cinema", "AbrilFatface-Regular.ttf", null, "Editorial"),
    CINZEL_BOLD("Cinzel Royal", "Cinzel-Bold.ttf", 700, "Editorial"),
    ORBITRON_BOLD("Orbitron Sci-Fi", "Orbitron-Bold.ttf", 800, "Tech"),
    SILKSCREEN("Silkscreen", "Silkscreen-Bold.ttf", null, "Tech")
}

enum class CaptionTextCase(val label: String, val badge: String) {
    ORIGINAL("Original", "Aa"),
    UPPERCASE("UPPER", "AA"),
    LOWERCASE("lower", "aa"),
    TITLE_CASE("Title", "Aa Bb"),
    SENTENCE_CASE("Sentence", "Abc")
}

enum class CaptionPosition(val label: String, val verticalFraction: Float) {
    TOP("Top", 0.16f),
    CENTER("Center", 0.50f),
    BOTTOM("Bottom", 0.80f)
}

enum class CaptionTextAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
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
    val positionX: Float = 0.50f,
    val positionY: Float = position.verticalFraction,
    val textAlign: CaptionTextAlign = CaptionTextAlign.CENTER,
    val emojiEnabled: Boolean = true,
    val textCase: CaptionTextCase = CaptionTextCase.ORIGINAL,
    val glowEnabled: Boolean = false,
    val glowColorHex: Long = 0xFFFFE600,
    val glowRadius: Float = 18f,
    val strokeEnabled: Boolean = true,
    val strokeColorHex: Long = 0xFF000000,
    val shadowEnabled: Boolean = true,
    val letterSpacingEm: Float = 0f,
    val lineHeightMult: Float = 1.34f,
    val boxOpacity: Float = 1.0f,
    val maxWordsOverride: Int = 0,
    val activeTemplateId: String = ""
) {
    /**
     * Guards against null fields when deserializing older JSON with Gson.
     */
    @Suppress("SENSELESS_COMPARISON")
    fun sanitized(): CaptionStyleConfig {
        val safePosition = if (position != null) position else CaptionPosition.BOTTOM
        return CaptionStyleConfig(
            preset = if (preset != null) preset else CaptionPreset.BOLD_BOUNCE,
            fontStyle = if (fontStyle != null) fontStyle else CaptionFontStyle.SANS_BOLD,
            fontSizeSp = if (fontSizeSp > 0f) fontSizeSp.coerceIn(14f, 72f) else 34f,
            primaryColorHex = if (primaryColorHex != 0L) primaryColorHex else 0xFFFFFFFF,
            highlightColorHex = if (highlightColorHex != 0L) highlightColorHex else 0xFFFFE600,
            boxColorHex = if (boxColorHex != 0L) boxColorHex else 0xFFE11D48,
            position = safePosition,
            positionX = if (positionX > 0f) positionX.coerceIn(0.05f, 0.95f) else 0.50f,
            positionY = if (positionY > 0f) positionY.coerceIn(0.05f, 0.95f) else safePosition.verticalFraction,
            textAlign = if (textAlign != null) textAlign else CaptionTextAlign.CENTER,
            emojiEnabled = emojiEnabled,
            textCase = if (textCase != null) textCase else CaptionTextCase.ORIGINAL,
            glowEnabled = glowEnabled,
            glowColorHex = if (glowColorHex != 0L) glowColorHex else 0xFFFFE600,
            glowRadius = if (glowRadius > 0f) glowRadius.coerceIn(4f, 40f) else 18f,
            strokeEnabled = strokeEnabled,
            strokeColorHex = if (strokeColorHex != 0L) strokeColorHex else 0xFF000000,
            shadowEnabled = shadowEnabled,
            letterSpacingEm = letterSpacingEm.coerceIn(-0.05f, 0.30f),
            lineHeightMult = if (lineHeightMult > 0f) lineHeightMult.coerceIn(0.95f, 1.85f) else 1.34f,
            boxOpacity = if (boxOpacity > 0f) boxOpacity.coerceIn(0.15f, 1.0f) else 1.0f,
            maxWordsOverride = maxWordsOverride.coerceIn(0, 6),
            activeTemplateId = activeTemplateId.orEmpty()
        )
    }
}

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
