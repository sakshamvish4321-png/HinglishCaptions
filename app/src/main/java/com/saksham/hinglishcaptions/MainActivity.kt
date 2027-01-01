package com.saksham.hinglishcaptions

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.saksham.hinglishcaptions.model.AiProviderType
import com.saksham.hinglishcaptions.ui.screens.AboutUsDialog
import com.saksham.hinglishcaptions.ui.screens.EditorScreen
import com.saksham.hinglishcaptions.ui.screens.ExportScreen
import com.saksham.hinglishcaptions.ui.screens.ImportScreen
import com.saksham.hinglishcaptions.ui.screens.SettingsDialog
import com.saksham.hinglishcaptions.ui.screens.UpdateDialog
import com.saksham.hinglishcaptions.ui.theme.CaptionColors
import com.saksham.hinglishcaptions.ui.theme.HinglishCaptionsTheme
import com.saksham.hinglishcaptions.updater.AppUpdater
import com.saksham.hinglishcaptions.updater.UpdateCheckResult
import com.saksham.hinglishcaptions.viewmodel.AppTab
import com.saksham.hinglishcaptions.viewmodel.CaptionViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: CaptionViewModel by viewModels()

    private val pickVideoLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onVideoSelected(uri)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bgInt = CaptionColors.Bg.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(bgInt),
            navigationBarStyle = SystemBarStyle.dark(bgInt)
        )
        requestStorageAndNotifPermissionsIfNeeded()

        setContent {
            val currentTab by viewModel.currentTab.collectAsState()
            val project by viewModel.project.collectAsState()
            val processing by viewModel.processing.collectAsState()
            val aiSettings by viewModel.aiSettings.collectAsState()
            val styleConfig by viewModel.styleConfig.collectAsState()
            val geminiKey by viewModel.geminiKey.collectAsState()
            val customKey by viewModel.customKey.collectAsState()
            val whisperKey by viewModel.whisperKey.collectAsState()
            val exportState by viewModel.exportState.collectAsState()
            val preflight by viewModel.preflight.collectAsState()
            val apiTestStatus by viewModel.apiTestStatus.collectAsState()

            var showSettings by remember { mutableStateOf(false) }
            var showAboutUs by remember { mutableStateOf(false) }
            var showUpdater by remember { mutableStateOf(false) }
            var updateCheckResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
            val appVersion = remember {
                runCatching {
                    packageManager.getPackageInfo(packageName, 0).versionName ?: "1.3.0"
                }.getOrDefault("1.3.0")
            }
            val updateAvailable = updateCheckResult is UpdateCheckResult.Available

            LaunchedEffect(appVersion) {
                val res = AppUpdater.checkForUpdates(appVersion)
                if (res is UpdateCheckResult.Available || res is UpdateCheckResult.UpToDate) {
                    updateCheckResult = res
                }
            }
            val hasActiveKey = when (aiSettings.provider) {
                AiProviderType.GEMINI -> geminiKey.isNotBlank()
                AiProviderType.OPENAI_COMPATIBLE -> customKey.isNotBlank()
                AiProviderType.WHISPER_STT -> whisperKey.isNotBlank()
            }

            HinglishCaptionsTheme {
                Scaffold(
                    containerColor = CaptionColors.Bg,
                    topBar = {
                        Column {
                            TopAppBar(
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "HinglishCaptions",
                                            fontWeight = FontWeight.Bold,
                                            color = CaptionColors.TextPrimary
                                        )
                                        Text(
                                            text = "v$appVersion",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CaptionColors.AccentCyan
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(onClick = { showUpdater = true }) {
                                        Box {
                                            Icon(
                                                imageVector = Icons.Default.SystemUpdate,
                                                contentDescription = "Check Updates",
                                                tint = if (updateAvailable) CaptionColors.AccentYellow else CaptionColors.AccentCyan
                                            )
                                            if (updateAvailable) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .align(Alignment.TopEnd)
                                                        .clip(CircleShape)
                                                        .background(CaptionColors.AccentPink)
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { showAboutUs = true }) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = "About Us",
                                            tint = CaptionColors.AccentCyan
                                        )
                                    }
                                    IconButton(onClick = { showSettings = true }) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Settings",
                                            tint = CaptionColors.AccentYellow
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = CaptionColors.Bg
                                )
                            )
                            TabRow(
                                selectedTabIndex = currentTab.ordinal,
                                containerColor = CaptionColors.Bg,
                                contentColor = CaptionColors.AccentYellow
                            ) {
                                AppTab.entries.forEach { tab ->
                                    Tab(
                                        selected = currentTab == tab,
                                        onClick = { viewModel.selectTab(tab) },
                                        text = {
                                            Text(
                                                text = tab.label,
                                                fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTab) {
                            AppTab.IMPORT -> ImportScreen(
                                project = project,
                                processing = processing,
                                aiSettings = aiSettings,
                                hasApiKey = hasActiveKey,
                                versionName = appVersion,
                                updateAvailable = updateAvailable,
                                onPickVideo = { pickVideoLauncher.launch(arrayOf("video/*")) },
                                onGenerateCaptions = { viewModel.startOrResumeTranscription() },
                                onOpenSettings = { showSettings = true },
                                onOpenUpdater = { showUpdater = true },
                                onOpenAbout = { showAboutUs = true },
                                onOpenDemo = { viewModel.loadSampleDemoProject() }
                            )

                            AppTab.EDITOR -> EditorScreen(
                                project = project,
                                style = styleConfig,
                                onUpdateStyle = { viewModel.updateStyle(it) },
                                onUpdateWord = { id, text, s, e -> viewModel.updateWord(id, text, s, e) },
                                onDeleteWord = { id -> viewModel.deleteWord(id) },
                                onAddWordAfter = { afterId, text -> viewModel.addWordAfter(afterId, text) },
                                onGoToExport = { viewModel.selectTab(AppTab.EXPORT) }
                            )

                            AppTab.EXPORT -> ExportScreen(
                                project = project,
                                exportState = exportState,
                                preflight = preflight,
                                onStartExport = { viewModel.startExport() },
                                onCancelExport = { viewModel.cancelExport() },
                                onRefreshPreflight = { viewModel.refreshExportPreflight() }
                            )
                        }
                    }
                }

                if (showSettings) {
                    SettingsDialog(
                        currentSettings = aiSettings,
                        geminiKey = geminiKey,
                        customKey = customKey,
                        whisperKey = whisperKey,
                        testStatus = apiTestStatus,
                        versionName = appVersion,
                        onTest = { cfg, key -> viewModel.testCurrentApiKey(cfg, key) },
                        onSave = { cfg, key -> viewModel.saveAiSettings(cfg, key) },
                        onOpenUpdater = {
                            showSettings = false
                            showUpdater = true
                        },
                        onOpenAbout = {
                            showSettings = false
                            showAboutUs = true
                        },
                        onDismiss = { showSettings = false }
                    )
                }

                if (showAboutUs) {
                    AboutUsDialog(
                        versionName = appVersion,
                        onOpenUpdater = {
                            showAboutUs = false
                            showUpdater = true
                        },
                        onDismiss = { showAboutUs = false }
                    )
                }

                if (showUpdater) {
                    UpdateDialog(
                        currentVersion = appVersion,
                        initialResult = updateCheckResult,
                        onResultChanged = { updateCheckResult = it },
                        onDismiss = { showUpdater = false }
                    )
                }
            }
        }
    }

    private fun requestStorageAndNotifPermissionsIfNeeded() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!hasPerm(Manifest.permission.READ_MEDIA_VIDEO)) {
                needed.add(Manifest.permission.READ_MEDIA_VIDEO)
            }
            if (!hasPerm(Manifest.permission.POST_NOTIFICATIONS)) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else if (!hasPerm(Manifest.permission.READ_EXTERNAL_STORAGE)) {
            needed.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun hasPerm(p: String): Boolean =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
}
