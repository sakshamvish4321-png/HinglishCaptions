package com.saksham.hinglishcaptions.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saksham.hinglishcaptions.model.AiProviderType
import com.saksham.hinglishcaptions.model.AiSettings
import com.saksham.hinglishcaptions.ui.theme.CaptionColors

@Composable
fun SettingsDialog(
    currentSettings: AiSettings,
    geminiKey: String,
    customKey: String,
    whisperKey: String,
    testStatus: String,
    versionName: String,
    onTest: (AiSettings, String) -> Unit,
    onSave: (AiSettings, String) -> Unit,
    onOpenUpdater: () -> Unit,
    onOpenAbout: () -> Unit,
    onDismiss: () -> Unit
) {
    var provider by remember { mutableStateOf(currentSettings.provider) }
    var geminiModel by remember { mutableStateOf(currentSettings.geminiModel) }
    var customBaseUrl by remember { mutableStateOf(currentSettings.customBaseUrl) }
    var customModel by remember { mutableStateOf(currentSettings.customModel) }
    var whisperBaseUrl by remember { mutableStateOf(currentSettings.whisperBaseUrl) }
    var whisperModel by remember { mutableStateOf(currentSettings.whisperModel) }

    var activeKey by remember(provider) {
        mutableStateOf(
            when (provider) {
                AiProviderType.GEMINI -> geminiKey
                AiProviderType.OPENAI_COMPATIBLE -> customKey
                AiProviderType.WHISPER_STT -> whisperKey
            }
        )
    }

    fun buildSettings() = AiSettings(
        provider = provider,
        geminiModel = geminiModel,
        customBaseUrl = customBaseUrl,
        customModel = customModel,
        whisperBaseUrl = whisperBaseUrl,
        whisperModel = whisperModel
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI Provider Settings", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select AI Engine", fontSize = 12.sp, color = CaptionColors.TextSecondary)
                AiProviderType.entries.forEach { p ->
                    FilterChip(
                        selected = provider == p,
                        onClick = { provider = p },
                        label = { Text(p.label) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = activeKey,
                    onValueChange = { activeKey = it },
                    label = { Text("API Key (Encrypted locally)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                when (provider) {
                    AiProviderType.GEMINI -> {
                        OutlinedTextField(
                            value = geminiModel,
                            onValueChange = { geminiModel = it },
                            label = { Text("Gemini Model (e.g. gemini-2.5-flash)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    AiProviderType.OPENAI_COMPATIBLE -> {
                        OutlinedTextField(
                            value = customBaseUrl,
                            onValueChange = { customBaseUrl = it },
                            label = { Text("Base URL (e.g. OpenRouter)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = customModel,
                            onValueChange = { customModel = it },
                            label = { Text("Model Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    AiProviderType.WHISPER_STT -> {
                        OutlinedTextField(
                            value = whisperBaseUrl,
                            onValueChange = { whisperBaseUrl = it },
                            label = { Text("Whisper Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = whisperModel,
                            onValueChange = { whisperModel = it },
                            label = { Text("Whisper Model (e.g. whisper-1)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(onClick = { onTest(buildSettings(), activeKey) }) {
                        Text("Test Key")
                    }
                    TextButton(onClick = onOpenUpdater) {
                        Text("Check Update", color = CaptionColors.AccentYellow)
                    }
                }
                TextButton(onClick = onOpenAbout) {
                    Text("About Us · v$versionName", color = CaptionColors.AccentCyan)
                }
                if (testStatus.isNotBlank()) {
                    Text(
                        text = testStatus,
                        fontSize = 12.sp,
                        color = if (testStatus.startsWith("OK")) CaptionColors.SuccessGreen else CaptionColors.AccentPink
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(buildSettings(), activeKey)
                onDismiss()
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
