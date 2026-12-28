package com.saksham.hinglishcaptions.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saksham.hinglishcaptions.ai.CaptionAiClient
import com.saksham.hinglishcaptions.ai.CaptionAiException
import com.saksham.hinglishcaptions.ai.ChunkMerger
import com.saksham.hinglishcaptions.audio.AudioExtractor
import com.saksham.hinglishcaptions.data.SettingsRepository
import com.saksham.hinglishcaptions.export.CaptionExportService
import com.saksham.hinglishcaptions.export.DeviceCheckHelper
import com.saksham.hinglishcaptions.export.PreflightCheckResult
import com.saksham.hinglishcaptions.model.AiProviderType
import com.saksham.hinglishcaptions.model.AiSettings
import com.saksham.hinglishcaptions.model.CaptionProjectState
import com.saksham.hinglishcaptions.model.CaptionStyleConfig
import com.saksham.hinglishcaptions.model.CaptionWord
import com.saksham.hinglishcaptions.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class AppTab(val label: String) {
    IMPORT("Import"),
    EDITOR("Editor"),
    EXPORT("Export")
}

data class ProcessingUiState(
    val active: Boolean = false,
    val progressPct: Int = 0,
    val statusText: String = "",
    val errorText: String = "",
    val isRateLimitError: Boolean = false,
    val isInvalidKeyError: Boolean = false
)

class CaptionViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val settingsRepo = SettingsRepository(appContext)
    private val aiClient = CaptionAiClient()

    val aiSettings: StateFlow<AiSettings> = settingsRepo.aiSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiSettings())

    val styleConfig: StateFlow<CaptionStyleConfig> = settingsRepo.styleConfigFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, CaptionStyleConfig())

    val geminiKey = settingsRepo.geminiKey
    val customKey = settingsRepo.customKey
    val whisperKey = settingsRepo.whisperKey
    val exportState = CaptionExportService.exportState

    private val _currentTab = MutableStateFlow(AppTab.IMPORT)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _project = MutableStateFlow(
        settingsRepo.loadProjectState() ?: CaptionProjectState()
    )
    val project: StateFlow<CaptionProjectState> = _project.asStateFlow()

    private val _processing = MutableStateFlow(ProcessingUiState())
    val processing: StateFlow<ProcessingUiState> = _processing.asStateFlow()

    private val _preflight = MutableStateFlow<PreflightCheckResult?>(null)
    val preflight: StateFlow<PreflightCheckResult?> = _preflight.asStateFlow()

    private val _apiTestStatus = MutableStateFlow("")
    val apiTestStatus: StateFlow<String> = _apiTestStatus.asStateFlow()

    private var processingJob: Job? = null

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        if (tab == AppTab.EXPORT) {
            refreshExportPreflight()
        }
    }

    fun onVideoSelected(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val meta = AudioExtractor.readVideoMetadata(appContext, uri)
            val newProject = CaptionProjectState(
                projectId = UUID.randomUUID().toString().take(10),
                video = meta,
                style = styleConfig.value
            )
            _project.value = newProject
            settingsRepo.saveProjectState(newProject)
            _processing.value = ProcessingUiState()
            CaptionExportService.resetState()
            refreshExportPreflight()
        }
    }

    fun refreshExportPreflight() {
        viewModelScope.launch(Dispatchers.IO) {
            val size = _project.value.video.sizeBytes
            _preflight.value = DeviceCheckHelper.runExportPreflight(appContext, size)
        }
    }

    fun startOrResumeTranscription() {
        val current = _project.value
        if (current.video.uriString.isBlank()) {
            _processing.value = ProcessingUiState(errorText = "Pehle gallery se ek video select karo.")
            return
        }
        val aiCfg = aiSettings.value
        val key = settingsRepo.getApiKey(aiCfg.provider)
        if (key.isBlank()) {
            _processing.value = ProcessingUiState(
                errorText = "Key galat hai ya set nahi hai — Settings mein ${aiCfg.provider.label} key daalo.",
                isInvalidKeyError = true
            )
            return
        }

        processingJob?.cancel()
        processingJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _processing.value = ProcessingUiState(
                    active = true,
                    progressPct = 5,
                    statusText = "Audio extract ho raha hai..."
                )

                var working = _project.value
                if (working.chunks.isEmpty() || working.chunks.any { !File(it.filePath).exists() }) {
                    val chunks = AudioExtractor.extractChunks(
                        context = appContext,
                        videoUri = Uri.parse(working.video.uriString),
                        projectId = working.projectId,
                        durationMs = working.video.durationMs
                    ) { pct, msg ->
                        _processing.value = ProcessingUiState(
                            active = true,
                            progressPct = (pct * 0.25f).toInt().coerceIn(5, 25),
                            statusText = msg
                        )
                    }
                    working = working.copy(chunks = chunks, lastError = "")
                    _project.value = working
                    settingsRepo.saveProjectState(working)
                }

                val totalChunks = working.chunks.size.coerceAtLeast(1)
                val updatedChunks = working.chunks.toMutableList()

                for (i in updatedChunks.indices) {
                    val chunk = updatedChunks[i]
                    if (chunk.completed && chunk.words.isNotEmpty()) {
                        continue // Resume support: skip already completed chunks
                    }

                    val pct = 25 + ((i * 70) / totalChunks)
                    _processing.value = ProcessingUiState(
                        active = true,
                        progressPct = pct,
                        statusText = "AI Hinglish captions bana raha hai (chunk ${i + 1}/$totalChunks)..."
                    )

                    val chunkWords = aiClient.transcribeChunk(
                        audioFile = File(chunk.filePath),
                        settings = aiCfg,
                        apiKey = key
                    )
                    updatedChunks[i] = chunk.copy(completed = true, words = chunkWords)

                    val mergedSoFar = ChunkMerger.mergeChunks(updatedChunks.filter { it.completed })
                    working = working.copy(
                        chunks = updatedChunks.toList(),
                        words = mergedSoFar,
                        lastError = ""
                    )
                    _project.value = working
                    settingsRepo.saveProjectState(working)
                }

                val finalWords = ChunkMerger.mergeChunks(updatedChunks)
                working = working.copy(
                    chunks = updatedChunks.toList(),
                    words = finalWords,
                    transcriptionComplete = true,
                    lastError = ""
                )
                _project.value = working
                settingsRepo.saveProjectState(working)
                _processing.value = ProcessingUiState(
                    active = false,
                    progressPct = 100,
                    statusText = "Done! ${finalWords.size} Hinglish words ready."
                )
                withContext(Dispatchers.Main) {
                    _currentTab.value = AppTab.EDITOR
                }
            } catch (e: CaptionAiException.InvalidKey) {
                saveError(e.message ?: "Key galat hai")
                _processing.value = ProcessingUiState(
                    active = false,
                    errorText = e.message ?: "Key galat hai",
                    isInvalidKeyError = true
                )
            } catch (e: CaptionAiException.RateLimited) {
                saveError(e.message ?: "API limit hit")
                _processing.value = ProcessingUiState(
                    active = false,
                    errorText = e.message ?: "API limit hit",
                    isRateLimitError = true
                )
            } catch (e: Exception) {
                saveError(e.message ?: "Processing failed")
                _processing.value = ProcessingUiState(
                    active = false,
                    errorText = e.message ?: "Kuch error aaya — retry karein."
                )
            }
        }
    }

    private fun saveError(msg: String) {
        val next = _project.value.copy(lastError = msg)
        _project.value = next
        settingsRepo.saveProjectState(next)
    }

    fun loadSampleDemoProject() {
        // Allows instant testing of Editor presets & timeline even before API call
        val demoWords = listOf(
            CaptionWord(word = "Aaj", startMs = 200, endMs = 520),
            CaptionWord(word = "hum", startMs = 530, endMs = 820),
            CaptionWord(word = "ek", startMs = 830, endMs = 1050),
            CaptionWord(word = "mast", startMs = 1060, endMs = 1480),
            CaptionWord(word = "video", startMs = 1490, endMs = 1950),
            CaptionWord(word = "banayenge", startMs = 1960, endMs = 2650),
            CaptionWord(word = "bhai", startMs = 2680, endMs = 3100),
            CaptionWord(word = "solid", startMs = 3120, endMs = 3650),
            CaptionWord(word = "captions", startMs = 3660, endMs = 4250),
            CaptionWord(word = "ke", startMs = 4260, endMs = 4500),
            CaptionWord(word = "saath", startMs = 4510, endMs = 5100)
        )
        val cur = _project.value
        val updated = cur.copy(
            words = demoWords,
            transcriptionComplete = true,
            video = if (cur.video.uriString.isBlank()) {
                VideoMetadata(displayName = "demo_clip.mp4", durationMs = 5_500L)
            } else {
                cur.video
            }
        )
        _project.value = updated
        settingsRepo.saveProjectState(updated)
        _currentTab.value = AppTab.EDITOR
    }

    fun updateStyle(transform: (CaptionStyleConfig) -> CaptionStyleConfig) {
        val nextStyle = transform(styleConfig.value)
        viewModelScope.launch {
            settingsRepo.updateStyleConfig(nextStyle)
        }
        val nextProj = _project.value.copy(style = nextStyle)
        _project.value = nextProj
        settingsRepo.saveProjectState(nextProj)
    }

    fun updateWord(wordId: String, newText: String, newStartMs: Long, newEndMs: Long) {
        val cleanText = newText.trim()
        if (cleanText.isEmpty()) return
        val safeStart = newStartMs.coerceAtLeast(0L)
        val safeEnd = maxOf(newEndMs, safeStart + 60L)
        val nextWords = _project.value.words.map { w ->
            if (w.id == wordId) w.copy(word = cleanText, startMs = safeStart, endMs = safeEnd) else w
        }.sortedBy { it.startMs }
        val nextProj = _project.value.copy(words = nextWords)
        _project.value = nextProj
        settingsRepo.saveProjectState(nextProj)
    }

    fun deleteWord(wordId: String) {
        val nextWords = _project.value.words.filterNot { it.id == wordId }
        val nextProj = _project.value.copy(words = nextWords)
        _project.value = nextProj
        settingsRepo.saveProjectState(nextProj)
    }

    fun addWordAfter(afterWordId: String?, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val words = _project.value.words.toMutableList()
        val idx = if (afterWordId == null) words.lastIndex else words.indexOfFirst { it.id == afterWordId }
        val ref = words.getOrNull(idx)
        val start = (ref?.endMs ?: 0L) + 40L
        val inserted = CaptionWord(word = clean, startMs = start, endMs = start + 350L)
        if (idx >= 0) words.add(idx + 1, inserted) else words.add(inserted)
        val nextProj = _project.value.copy(words = words.sortedBy { it.startMs })
        _project.value = nextProj
        settingsRepo.saveProjectState(nextProj)
    }

    fun saveAiSettings(settings: AiSettings, apiKey: String) {
        viewModelScope.launch {
            settingsRepo.updateAiSettings(settings)
            settingsRepo.saveApiKey(settings.provider, apiKey)
        }
    }

    fun testCurrentApiKey(settings: AiSettings, apiKey: String) {
        _apiTestStatus.value = "Testing connection..."
        viewModelScope.launch(Dispatchers.IO) {
            val (ok, msg) = aiClient.testConnection(settings, apiKey)
            _apiTestStatus.value = if (ok) "OK: $msg" else msg
        }
    }

    fun startExport() {
        val proj = _project.value
        if (proj.video.uriString.isBlank()) {
            _processing.value = ProcessingUiState(errorText = "Export ke liye real gallery video select karein.")
            return
        }
        CaptionExportService.startExport(
            context = appContext,
            videoUri = proj.video.uriString,
            displayName = proj.video.displayName,
            words = proj.words,
            style = styleConfig.value
        )
    }

    fun cancelExport() {
        CaptionExportService.cancel(appContext)
    }
}
