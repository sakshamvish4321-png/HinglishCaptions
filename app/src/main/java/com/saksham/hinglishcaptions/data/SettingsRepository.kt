package com.saksham.hinglishcaptions.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.saksham.hinglishcaptions.model.AiProviderType
import com.saksham.hinglishcaptions.model.AiSettings
import com.saksham.hinglishcaptions.model.CaptionFontStyle
import com.saksham.hinglishcaptions.model.CaptionPosition
import com.saksham.hinglishcaptions.model.CaptionPreset
import com.saksham.hinglishcaptions.model.CaptionProjectState
import com.saksham.hinglishcaptions.model.CaptionStyleConfig
import com.saksham.hinglishcaptions.model.CaptionTextAlign
import com.saksham.hinglishcaptions.model.CaptionTextCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.settingsDataStore by preferencesDataStore(name = "hinglish_captions_settings")

/**
 * Stores non-secret preferences in DataStore and API keys in EncryptedSharedPreferences.
 */
class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val gson = Gson()
    private val projectFile = File(appContext.filesDir, "active_caption_project.json")

    private val keyPrefs: SharedPreferences = createEncryptedPrefs(appContext)

    private val _geminiKey = MutableStateFlow(keyPrefs.getString(KEY_GEMINI, "").orEmpty())
    val geminiKey: StateFlow<String> = _geminiKey.asStateFlow()

    private val _customKey = MutableStateFlow(keyPrefs.getString(KEY_CUSTOM, "").orEmpty())
    val customKey: StateFlow<String> = _customKey.asStateFlow()

    private val _whisperKey = MutableStateFlow(keyPrefs.getString(KEY_WHISPER, "").orEmpty())
    val whisperKey: StateFlow<String> = _whisperKey.asStateFlow()

    val aiSettingsFlow: Flow<AiSettings> = appContext.settingsDataStore.data.map { prefs ->
        AiSettings(
            provider = AiProviderType.entries.firstOrNull {
                it.name == prefs[P_PROVIDER]
            } ?: AiProviderType.GEMINI,
            geminiModel = prefs[P_GEMINI_MODEL] ?: "gemini-2.5-flash",
            customBaseUrl = prefs[P_CUSTOM_URL] ?: "https://openrouter.ai/api/v1",
            customModel = prefs[P_CUSTOM_MODEL] ?: "google/gemini-2.5-flash",
            whisperBaseUrl = prefs[P_WHISPER_URL] ?: "https://api.openai.com/v1",
            whisperModel = prefs[P_WHISPER_MODEL] ?: "whisper-1"
        )
    }

    val styleConfigFlow: Flow<CaptionStyleConfig> = appContext.settingsDataStore.data.map { prefs ->
        val pos = CaptionPosition.entries.firstOrNull { it.name == prefs[P_POS] }
            ?: CaptionPosition.BOTTOM
        CaptionStyleConfig(
            preset = CaptionPreset.entries.firstOrNull { it.name == prefs[P_PRESET] }
                ?: CaptionPreset.BOLD_BOUNCE,
            fontStyle = CaptionFontStyle.entries.firstOrNull { it.name == prefs[P_FONT] }
                ?: CaptionFontStyle.SANS_BOLD,
            fontSizeSp = prefs[P_SIZE] ?: 34f,
            primaryColorHex = prefs[P_PRIMARY_COLOR] ?: 0xFFFFFFFF,
            highlightColorHex = prefs[P_HIGHLIGHT_COLOR] ?: 0xFFFFE600,
            boxColorHex = prefs[P_BOX_COLOR] ?: 0xFFE11D48,
            position = pos,
            positionX = (prefs[P_POS_X] ?: 0.50f).coerceIn(0.05f, 0.95f),
            positionY = (prefs[P_POS_Y] ?: pos.verticalFraction).coerceIn(0.05f, 0.95f),
            textAlign = CaptionTextAlign.entries.firstOrNull { it.name == prefs[P_TEXT_ALIGN] }
                ?: CaptionTextAlign.CENTER,
            emojiEnabled = prefs[P_EMOJI] ?: true,
            textCase = CaptionTextCase.entries.firstOrNull { it.name == prefs[P_CASE] }
                ?: CaptionTextCase.ORIGINAL,
            glowEnabled = prefs[P_GLOW_ENABLED] ?: false,
            glowColorHex = prefs[P_GLOW_COLOR] ?: 0xFFFFE600,
            glowRadius = prefs[P_GLOW_RADIUS] ?: 18f,
            strokeEnabled = prefs[P_STROKE_ENABLED] ?: true,
            strokeColorHex = prefs[P_STROKE_COLOR] ?: 0xFF000000,
            shadowEnabled = prefs[P_SHADOW_ENABLED] ?: true,
            letterSpacingEm = prefs[P_LETTER_SPACING] ?: 0f,
            lineHeightMult = prefs[P_LINE_HEIGHT] ?: 1.34f,
            boxOpacity = prefs[P_BOX_OPACITY] ?: 1.0f,
            maxWordsOverride = prefs[P_MAX_WORDS] ?: 0,
            activeTemplateId = prefs[P_TEMPLATE_ID].orEmpty()
        )
    }

    suspend fun updateAiSettings(settings: AiSettings) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[P_PROVIDER] = settings.provider.name
            prefs[P_GEMINI_MODEL] = settings.geminiModel.trim().ifBlank { "gemini-2.5-flash" }
            prefs[P_CUSTOM_URL] = settings.customBaseUrl.trim().trimEnd('/')
            prefs[P_CUSTOM_MODEL] = settings.customModel.trim()
            prefs[P_WHISPER_URL] = settings.whisperBaseUrl.trim().trimEnd('/')
            prefs[P_WHISPER_MODEL] = settings.whisperModel.trim().ifBlank { "whisper-1" }
        }
    }

    suspend fun updateStyleConfig(style: CaptionStyleConfig) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[P_PRESET] = style.preset.name
            prefs[P_FONT] = style.fontStyle.name
            prefs[P_SIZE] = style.fontSizeSp.coerceIn(14f, 72f)
            prefs[P_PRIMARY_COLOR] = style.primaryColorHex
            prefs[P_HIGHLIGHT_COLOR] = style.highlightColorHex
            prefs[P_BOX_COLOR] = style.boxColorHex
            prefs[P_POS] = style.position.name
            prefs[P_POS_X] = style.positionX.coerceIn(0.05f, 0.95f)
            prefs[P_POS_Y] = style.positionY.coerceIn(0.05f, 0.95f)
            prefs[P_TEXT_ALIGN] = style.textAlign.name
            prefs[P_EMOJI] = style.emojiEnabled
            prefs[P_CASE] = style.textCase.name
            prefs[P_GLOW_ENABLED] = style.glowEnabled
            prefs[P_GLOW_COLOR] = style.glowColorHex
            prefs[P_GLOW_RADIUS] = style.glowRadius.coerceIn(4f, 40f)
            prefs[P_STROKE_ENABLED] = style.strokeEnabled
            prefs[P_STROKE_COLOR] = style.strokeColorHex
            prefs[P_SHADOW_ENABLED] = style.shadowEnabled
            prefs[P_LETTER_SPACING] = style.letterSpacingEm.coerceIn(-0.05f, 0.30f)
            prefs[P_LINE_HEIGHT] = style.lineHeightMult.coerceIn(0.95f, 1.85f)
            prefs[P_BOX_OPACITY] = style.boxOpacity.coerceIn(0.15f, 1.0f)
            prefs[P_MAX_WORDS] = style.maxWordsOverride.coerceIn(0, 6)
            prefs[P_TEMPLATE_ID] = style.activeTemplateId
        }
    }

    fun saveApiKey(provider: AiProviderType, rawKey: String) {
        val clean = rawKey.trim()
        val prefKey = when (provider) {
            AiProviderType.GEMINI -> KEY_GEMINI
            AiProviderType.OPENAI_COMPATIBLE -> KEY_CUSTOM
            AiProviderType.WHISPER_STT -> KEY_WHISPER
        }
        keyPrefs.edit().putString(prefKey, clean).apply()
        when (provider) {
            AiProviderType.GEMINI -> _geminiKey.value = clean
            AiProviderType.OPENAI_COMPATIBLE -> _customKey.value = clean
            AiProviderType.WHISPER_STT -> _whisperKey.value = clean
        }
    }

    fun getApiKey(provider: AiProviderType): String = when (provider) {
        AiProviderType.GEMINI -> _geminiKey.value
        AiProviderType.OPENAI_COMPATIBLE -> _customKey.value
        AiProviderType.WHISPER_STT -> _whisperKey.value
    }

    fun saveProjectState(state: CaptionProjectState) {
        runCatching {
            projectFile.writeText(gson.toJson(state.copy(updatedAtMs = System.currentTimeMillis())))
        }
    }

    fun loadProjectState(): CaptionProjectState? {
        if (!projectFile.exists()) return null
        return runCatching {
            val loaded = gson.fromJson(projectFile.readText(), CaptionProjectState::class.java)
            loaded?.copy(style = loaded.style.sanitized())
        }.getOrNull()
    }

    fun clearProjectState() {
        runCatching { if (projectFile.exists()) projectFile.delete() }
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "hinglish_captions_secure_keys",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.getSharedPreferences("hinglish_captions_keys_fallback", Context.MODE_PRIVATE)
        }
    }

    companion object {
        private const val KEY_GEMINI = "api_key_gemini"
        private const val KEY_CUSTOM = "api_key_custom"
        private const val KEY_WHISPER = "api_key_whisper"

        private val P_PROVIDER = stringPreferencesKey("ai_provider")
        private val P_GEMINI_MODEL = stringPreferencesKey("gemini_model")
        private val P_CUSTOM_URL = stringPreferencesKey("custom_base_url")
        private val P_CUSTOM_MODEL = stringPreferencesKey("custom_model")
        private val P_WHISPER_URL = stringPreferencesKey("whisper_base_url")
        private val P_WHISPER_MODEL = stringPreferencesKey("whisper_model")

        private val P_PRESET = stringPreferencesKey("style_preset")
        private val P_FONT = stringPreferencesKey("style_font")
        private val P_SIZE = floatPreferencesKey("style_size")
        private val P_PRIMARY_COLOR = longPreferencesKey("style_primary_color")
        private val P_HIGHLIGHT_COLOR = longPreferencesKey("style_highlight_color")
        private val P_BOX_COLOR = longPreferencesKey("style_box_color")
        private val P_POS = stringPreferencesKey("style_position")
        private val P_POS_X = floatPreferencesKey("style_position_x")
        private val P_POS_Y = floatPreferencesKey("style_position_y")
        private val P_TEXT_ALIGN = stringPreferencesKey("style_text_align")
        private val P_EMOJI = booleanPreferencesKey("style_emoji")
        private val P_CASE = stringPreferencesKey("style_case")
        private val P_GLOW_ENABLED = booleanPreferencesKey("style_glow_enabled")
        private val P_GLOW_COLOR = longPreferencesKey("style_glow_color")
        private val P_GLOW_RADIUS = floatPreferencesKey("style_glow_radius")
        private val P_STROKE_ENABLED = booleanPreferencesKey("style_stroke_enabled")
        private val P_STROKE_COLOR = longPreferencesKey("style_stroke_color")
        private val P_SHADOW_ENABLED = booleanPreferencesKey("style_shadow_enabled")
        private val P_LETTER_SPACING = floatPreferencesKey("style_letter_spacing")
        private val P_LINE_HEIGHT = floatPreferencesKey("style_line_height")
        private val P_BOX_OPACITY = floatPreferencesKey("style_box_opacity")
        private val P_MAX_WORDS = intPreferencesKey("style_max_words")
        private val P_TEMPLATE_ID = stringPreferencesKey("style_template_id")
    }
}
