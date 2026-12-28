package com.saksham.hinglishcaptions.ai

import android.util.Base64
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.saksham.hinglishcaptions.model.AiProviderType
import com.saksham.hinglishcaptions.model.AiSettings
import com.saksham.hinglishcaptions.model.CaptionWord
import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class CaptionAiException(message: String) : Exception(message) {
    class InvalidKey(message: String) : CaptionAiException(message)
    class RateLimited(message: String) : CaptionAiException(message)
    class NetworkError(message: String) : CaptionAiException(message)
    class InvalidSchema(message: String) : CaptionAiException(message)
}

/**
 * AI transcription client supporting:
 * 1) Gemini API (inline audio + strict JSON schema + auto-retry)
 * 2) Custom OpenAI-compatible API (OpenRouter / custom base URL)
 * 3) Whisper-style STT fallback (multipart verbose_json word timestamps)
 */
class CaptionAiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun transcribeChunk(
        audioFile: File,
        settings: AiSettings,
        apiKey: String
    ): List<CaptionWord> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw CaptionAiException.InvalidKey("Key galat hai ya empty hai — Settings mein API key daalein.")
        }
        if (!audioFile.exists() || audioFile.length() == 0L) {
            throw CaptionAiException.InvalidSchema("Audio chunk file empty hai.")
        }

        return when (settings.provider) {
            AiProviderType.GEMINI -> transcribeWithGemini(audioFile, settings.geminiModel, cleanKey)
            AiProviderType.OPENAI_COMPATIBLE -> transcribeWithOpenAiCompat(
                audioFile = audioFile,
                baseUrl = settings.customBaseUrl,
                model = settings.customModel,
                apiKey = cleanKey
            )
            AiProviderType.WHISPER_STT -> transcribeWithWhisper(
                audioFile = audioFile,
                baseUrl = settings.whisperBaseUrl,
                model = settings.whisperModel,
                apiKey = cleanKey
            )
        }
    }

    suspend fun testConnection(settings: AiSettings, apiKey: String): Pair<Boolean, String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return false to "Key galat hai — API key empty hai."

        return try {
            val url = when (settings.provider) {
                AiProviderType.GEMINI ->
                    "https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey"
                AiProviderType.OPENAI_COMPATIBLE ->
                    "${settings.customBaseUrl.trimEnd('/')}/models"
                AiProviderType.WHISPER_STT ->
                    "${settings.whisperBaseUrl.trimEnd('/')}/models"
            }
            val req = Request.Builder()
                .url(url)
                .apply {
                    if (settings.provider != AiProviderType.GEMINI) {
                        header("Authorization", "Bearer $cleanKey")
                    }
                }
                .get()
                .build()
            executeWithRetry {
                client.newCall(req).execute().use { resp ->
                    when (resp.code) {
                        in 200..299 -> true to "Connected (${settings.provider.label})"
                        401, 403 -> false to "Key galat hai (HTTP ${resp.code})"
                        429 -> false to "API limit hit (HTTP 429)"
                        else -> false to "Server error HTTP ${resp.code}"
                    }
                }
            }
        } catch (e: CaptionAiException) {
            false to (e.message ?: "Connection failed")
        } catch (e: Exception) {
            false to "Network error: ${e.message}"
        }
    }

    private suspend fun transcribeWithGemini(
        audioFile: File,
        model: String,
        apiKey: String
    ): List<CaptionWord> {
        val audioB64 = Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP)
        val cleanModel = model.trim().ifBlank { "gemini-2.5-flash" }.removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey"

        // Strict JSON parse auto-retry (1 retry with stricter hint if malformed)
        var lastParseError: Exception? = null
        for (attempt in 0..1) {
            val payload = buildGeminiRequest(audioB64, strictRetry = attempt == 1)
            val req = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            val bodyStr = executeHttpCall(req)
            try {
                val root = JsonParser.parseString(bodyStr).asJsonObject
                val text = root.getAsJsonArray("candidates")
                    ?.firstOrNull()?.asJsonObject
                    ?.getAsJsonObject("content")
                    ?.getAsJsonArray("parts")
                    ?.firstOrNull()?.asJsonObject
                    ?.get("text")?.asString.orEmpty()
                return parseWordsJson(text)
            } catch (e: Exception) {
                lastParseError = e
            }
        }
        throw CaptionAiException.InvalidSchema(
            "AI response JSON parse nahi hua: ${lastParseError?.message}"
        )
    }

    private suspend fun transcribeWithOpenAiCompat(
        audioFile: File,
        baseUrl: String,
        model: String,
        apiKey: String
    ): List<CaptionWord> {
        val audioB64 = Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP)
        val cleanUrl = "${baseUrl.trimEnd('/')}/chat/completions"

        var lastParseError: Exception? = null
        for (attempt in 0..1) {
            val bodyJson = JsonObject().apply {
                addProperty("model", model.trim().ifBlank { "google/gemini-2.5-flash" })
                addProperty("temperature", 0.1)
                add("response_format", JsonObject().apply { addProperty("type", "json_object") })
                add("messages", JsonArray().apply {
                    add(JsonObject().apply {
                        addProperty("role", "system")
                        addProperty("content", HINGLISH_SYSTEM_PROMPT)
                    })
                    add(JsonObject().apply {
                        addProperty("role", "user")
                        add("content", JsonArray().apply {
                            add(JsonObject().apply {
                                addProperty("type", "text")
                                addProperty(
                                    "text",
                                    if (attempt == 1) STRICT_RETRY_PROMPT else HINGLISH_USER_PROMPT
                                )
                            })
                            add(JsonObject().apply {
                                addProperty("type", "input_audio")
                                add("input_audio", JsonObject().apply {
                                    addProperty("data", audioB64)
                                    addProperty("format", "mp4")
                                })
                            })
                        })
                    })
                })
            }

            val req = Request.Builder()
                .url(cleanUrl)
                .header("Authorization", "Bearer $apiKey")
                .post(bodyJson.toString().toRequestBody(jsonMedia))
                .build()

            val respStr = executeHttpCall(req)
            try {
                val root = JsonParser.parseString(respStr).asJsonObject
                val content = root.getAsJsonArray("choices")
                    ?.firstOrNull()?.asJsonObject
                    ?.getAsJsonObject("message")
                    ?.get("content")?.asString.orEmpty()
                return parseWordsJson(content)
            } catch (e: Exception) {
                lastParseError = e
            }
        }
        throw CaptionAiException.InvalidSchema(
            "Custom API JSON parse failed: ${lastParseError?.message}"
        )
    }

    private suspend fun transcribeWithWhisper(
        audioFile: File,
        baseUrl: String,
        model: String,
        apiKey: String
    ): List<CaptionWord> {
        val cleanUrl = "${baseUrl.trimEnd('/')}/audio/transcriptions"
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                audioFile.name,
                audioFile.asRequestBody("audio/mp4".toMediaType())
            )
            .addFormDataPart("model", model.trim().ifBlank { "whisper-1" })
            .addFormDataPart("response_format", "verbose_json")
            .addFormDataPart("timestamp_granularities[]", "word")
            .addFormDataPart(
                "prompt",
                "aaj hum video banayenge, Hinglish Roman script only, no English translation"
            )
            .build()

        val req = Request.Builder()
            .url(cleanUrl)
            .header("Authorization", "Bearer $apiKey")
            .post(multipart)
            .build()

        val bodyStr = executeHttpCall(req)
        return parseWhisperVerboseJson(bodyStr)
    }

    private suspend fun executeHttpCall(req: Request): String = executeWithRetry {
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            when (resp.code) {
                in 200..299 -> raw
                401, 403 -> throw CaptionAiException.InvalidKey(
                    "Key galat hai — API key invalid ya unauthorized hai (HTTP ${resp.code})."
                )
                429 -> throw CaptionAiException.RateLimited(
                    "API limit hit ho gayi (HTTP 429). Wait karke resume karo ya Custom API pe switch karo."
                )
                in 500..599 -> throw IOException("Server temporary error HTTP ${resp.code}")
                else -> throw CaptionAiException.InvalidSchema("API error HTTP ${resp.code}: ${raw.take(180)}")
            }
        }
    }

    private suspend fun <T> executeWithRetry(block: () -> T): T {
        var delayMs = 900L
        var lastErr: Exception? = null
        for (attempt in 0 until 3) {
            try {
                return block()
            } catch (e: CaptionAiException.InvalidKey) {
                throw e
            } catch (e: CaptionAiException.RateLimited) {
                throw e
            } catch (e: CaptionAiException.InvalidSchema) {
                throw e
            } catch (e: IOException) {
                lastErr = e
                if (attempt < 2) {
                    delay(delayMs)
                    delayMs *= 2
                }
            }
        }
        throw CaptionAiException.NetworkError(
            "Network fail ho gaya: ${lastErr?.message ?: "internet check karein"}"
        )
    }

    private fun buildGeminiRequest(audioB64: String, strictRetry: Boolean): JsonObject {
        val schema = JsonObject().apply {
            addProperty("type", "OBJECT")
            add("properties", JsonObject().apply {
                add("words", JsonObject().apply {
                    addProperty("type", "ARRAY")
                    add("items", JsonObject().apply {
                        addProperty("type", "OBJECT")
                        add("properties", JsonObject().apply {
                            add("word", JsonObject().apply { addProperty("type", "STRING") })
                            add("start_ms", JsonObject().apply { addProperty("type", "INTEGER") })
                            add("end_ms", JsonObject().apply { addProperty("type", "INTEGER") })
                        })
                        add("required", JsonArray().apply {
                            add("word"); add("start_ms"); add("end_ms")
                        })
                    })
                })
            })
            add("required", JsonArray().apply { add("words") })
        }

        return JsonObject().apply {
            add("systemInstruction", JsonObject().apply {
                add("parts", JsonArray().apply {
                    add(JsonObject().apply { addProperty("text", HINGLISH_SYSTEM_PROMPT) })
                })
            })
            add("contents", JsonArray().apply {
                add(JsonObject().apply {
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("text", if (strictRetry) STRICT_RETRY_PROMPT else HINGLISH_USER_PROMPT)
                        })
                        add(JsonObject().apply {
                            add("inlineData", JsonObject().apply {
                                addProperty("mimeType", "audio/mp4")
                                addProperty("data", audioB64)
                            })
                        })
                    })
                })
            })
            add("generationConfig", JsonObject().apply {
                addProperty("temperature", 0.1)
                addProperty("responseMimeType", "application/json")
                add("responseSchema", schema)
            })
        }
    }

    companion object {
        private const val HINGLISH_SYSTEM_PROMPT = """
You are an ultra-accurate Hinglish audio captioning engine for short-form Reels/Shorts.
CRITICAL RULES:
1. Transcribe spoken Hindi, Urdu, and Hinglish strictly into Roman script Hinglish (example: "aaj hum video banayenge", "bhai ye mast lag raha hai").
2. NEVER translate Hindi into English. NEVER output Devanagari script. Keep spoken English words as normal English.
3. Provide accurate word-by-word timestamps (start_ms, end_ms) in milliseconds relative to this audio clip.
4. Output strictly valid JSON matching {"words":[{"word":"...","start_ms":0,"end_ms":250}]}.
"""
        private const val HINGLISH_USER_PROMPT =
            "Listen to this audio carefully and return word-by-word Roman-script Hinglish captions with start_ms and end_ms in strict JSON."
        private const val STRICT_RETRY_PROMPT =
            "Previous output was not valid JSON. Return ONLY raw JSON object with key 'words', where each item has string 'word', integer 'start_ms', integer 'end_ms'. No markdown."

        fun parseWordsJson(rawText: String): List<CaptionWord> {
            val cleaned = rawText.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val root = JsonParser.parseString(cleaned).asJsonObject
            val arr = root.getAsJsonArray("words")
                ?: throw IllegalArgumentException("Missing 'words' array")

            val out = mutableListOf<CaptionWord>()
            for (el in arr) {
                val obj = el.asJsonObject
                val w = obj.get("word")?.asString?.trim().orEmpty()
                if (w.isEmpty()) continue
                val start = obj.get("start_ms")?.asLong ?: continue
                val end = obj.get("end_ms")?.asLong ?: (start + 220L)
                out.add(CaptionWord(word = w, startMs = start.coerceAtLeast(0L), endMs = maxOf(end, start + 60L)))
            }
            if (out.isEmpty()) throw IllegalArgumentException("No words parsed from AI response")
            return out
        }

        fun parseWhisperVerboseJson(rawJson: String): List<CaptionWord> {
            val root = JsonParser.parseString(rawJson).asJsonObject
            val wordsArr = root.getAsJsonArray("words")
            if (wordsArr != null && wordsArr.size() > 0) {
                return wordsArr.mapNotNull { el ->
                    val obj = el.asJsonObject
                    val w = obj.get("word")?.asString?.trim().orEmpty()
                    if (w.isEmpty()) null else {
                        val s = ((obj.get("start")?.asDouble ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)
                        val e = ((obj.get("end")?.asDouble ?: (s / 1000.0 + 0.25)) * 1000.0).toLong()
                        CaptionWord(word = w, startMs = s, endMs = maxOf(e, s + 60L))
                    }
                }
            }
            // Fallback: distribute segment text evenly if word array wasn't returned
            val segments = root.getAsJsonArray("segments") ?: JsonArray()
            val out = mutableListOf<CaptionWord>()
            for (segEl in segments) {
                val seg = segEl.asJsonObject
                val text = seg.get("text")?.asString?.trim().orEmpty()
                val segStart = ((seg.get("start")?.asDouble ?: 0.0) * 1000.0).toLong()
                val segEnd = ((seg.get("end")?.asDouble ?: (segStart / 1000.0 + 1.0)) * 1000.0).toLong()
                val tokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }
                if (tokens.isEmpty()) continue
                val step = ((segEnd - segStart).coerceAtLeast(200L)) / tokens.size
                tokens.forEachIndexed { idx, tok ->
                    val ws = segStart + idx * step
                    out.add(CaptionWord(word = tok, startMs = ws, endMs = ws + step))
                }
            }
            if (out.isEmpty()) throw IllegalArgumentException("Whisper response contained no timed words")
            return out
        }
    }
}
