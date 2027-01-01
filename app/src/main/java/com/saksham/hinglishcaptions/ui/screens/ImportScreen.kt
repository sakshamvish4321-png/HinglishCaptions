package com.saksham.hinglishcaptions.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saksham.hinglishcaptions.model.AiSettings
import com.saksham.hinglishcaptions.model.CaptionProjectState
import com.saksham.hinglishcaptions.ui.theme.CaptionColors
import com.saksham.hinglishcaptions.viewmodel.ProcessingUiState

@Composable
fun ImportScreen(
    project: CaptionProjectState,
    processing: ProcessingUiState,
    aiSettings: AiSettings,
    hasApiKey: Boolean,
    versionName: String,
    updateAvailable: Boolean,
    onPickVideo: () -> Unit,
    onGenerateCaptions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdater: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDemo: () -> Unit
) {
    val hasVideo = project.video.uriString.isNotBlank()
    val completedChunks = project.chunks.count { it.completed }
    val totalChunks = project.chunks.size
    val canResume = totalChunks > 0 && completedChunks in 1 until totalChunks

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Hinglish Auto Captions",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = CaptionColors.TextPrimary
        )
        Text(
            text = "Video select karo — AI audio sunke Roman Hinglish mein word-by-word trending captions banayega.",
            fontSize = 14.sp,
            color = CaptionColors.TextSecondary
        )

        if (!hasApiKey) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(1.dp, CaptionColors.AccentPink.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${aiSettings.provider.label} key missing",
                            fontWeight = FontWeight.SemiBold,
                            color = CaptionColors.AccentPink
                        )
                        Text(
                            text = "Settings mein Gemini / Custom API key add karein.",
                            fontSize = 12.sp,
                            color = CaptionColors.TextSecondary
                        )
                    }
                    OutlinedButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Text(" Settings")
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
            border = BorderStroke(1.dp, CaptionColors.CardBorder),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onPickVideo,
                    enabled = !processing.active,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CaptionColors.AccentYellow,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null)
                    Text("  Gallery Se Video Chuno", fontWeight = FontWeight.Bold)
                }

                if (hasVideo) {
                    Text(
                        text = project.video.displayName,
                        fontWeight = FontWeight.SemiBold,
                        color = CaptionColors.TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = project.video.formattedResolution(),
                            fontSize = 12.sp,
                            color = CaptionColors.AccentCyan
                        )
                        Text(
                            text = formatDurationMs(project.video.durationMs),
                            fontSize = 12.sp,
                            color = CaptionColors.TextSecondary
                        )
                        Text(
                            text = "${(project.video.sizeBytes / (1024L * 1024L)).coerceAtLeast(1L)} MB",
                            fontSize = 12.sp,
                            color = CaptionColors.TextSecondary
                        )
                    }
                }
            }
        }

        if (canResume && !processing.active) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(1.dp, CaptionColors.AccentCyan),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Resume Available ($completedChunks/$totalChunks chunks saved)",
                        fontWeight = FontWeight.SemiBold,
                        color = CaptionColors.AccentCyan
                    )
                    Text(
                        text = "Beech mein rukne par saved chunks safe hain — wahi se continue hoga.",
                        fontSize = 12.sp,
                        color = CaptionColors.TextSecondary
                    )
                }
            }
        }

        Button(
            onClick = onGenerateCaptions,
            enabled = hasVideo && !processing.active,
            colors = ButtonDefaults.buttonColors(
                containerColor = CaptionColors.AccentCyan,
                contentColor = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Text(
                text = if (canResume) "  Resume Hinglish Captions" else "  Generate Hinglish Captions",
                fontWeight = FontWeight.Bold
            )
        }

        if (processing.active) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(1.dp, CaptionColors.AccentCyan.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = processing.statusText.ifBlank { "Processing..." },
                            color = CaptionColors.TextPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${processing.progressPct}%",
                            color = CaptionColors.AccentYellow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (processing.progressPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = CaptionColors.AccentYellow
                    )
                }
            }
        } else if (processing.statusText.isNotBlank() && processing.errorText.isBlank()) {
            Text(
                text = processing.statusText,
                color = CaptionColors.SuccessGreen,
                fontWeight = FontWeight.Medium
            )
        }

        if (processing.errorText.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(1.dp, CaptionColors.ErrorRed),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = processing.errorText,
                        color = CaptionColors.ErrorRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (processing.isInvalidKeyError || processing.isRateLimitError) {
                            OutlinedButton(onClick = onOpenSettings) {
                                Text("Switch Provider / Key")
                            }
                        }
                        if (hasVideo) {
                            OutlinedButton(onClick = onGenerateCaptions) {
                                Text("Retry / Resume")
                            }
                        }
                    }
                }
            }
        }

        if (updateAvailable) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(1.dp, CaptionColors.AccentYellow),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("New Update Available!", fontWeight = FontWeight.Bold, color = CaptionColors.AccentYellow)
                        Text("Bina app delete kiye seedha yahin se update karein.", fontSize = 12.sp, color = CaptionColors.TextSecondary)
                    }
                    Button(
                        onClick = onOpenUpdater,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CaptionColors.AccentYellow,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Update", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = onOpenDemo,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Try Instant Hinglish Editor Demo (No API Needed)")
        }
        androidx.compose.material3.TextButton(
            onClick = onOpenAbout,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                text = "@credit saksham17ishere · Follow on Instagram · v$versionName",
                fontSize = 12.sp,
                color = CaptionColors.TextSecondary
            )
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return "%02d:%02d".format(m, s)
}
