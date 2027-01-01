package com.saksham.hinglishcaptions.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saksham.hinglishcaptions.ai.ChunkMerger
import com.saksham.hinglishcaptions.export.DeviceCheckHelper
import com.saksham.hinglishcaptions.export.ExportPhase
import com.saksham.hinglishcaptions.export.ExportProgressState
import com.saksham.hinglishcaptions.export.PreflightCheckResult
import com.saksham.hinglishcaptions.model.CaptionProjectState
import com.saksham.hinglishcaptions.ui.theme.CaptionColors

@Composable
fun ExportScreen(
    project: CaptionProjectState,
    exportState: ExportProgressState,
    preflight: PreflightCheckResult?,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onRefreshPreflight: () -> Unit
) {
    val context = LocalContext.current
    val hasVideo = project.video.uriString.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Fast Hardware Export",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = CaptionColors.TextPrimary
        )
        Text(
            text = "Original resolution aur original FPS ke saath Media3 Transformer hardware encoder se background export.",
            fontSize = 13.sp,
            color = CaptionColors.TextSecondary
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
            border = BorderStroke(1.dp, CaptionColors.CardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoRow("Video", project.video.displayName.ifBlank { "No video selected" })
                InfoRow("Resolution & FPS", project.video.formattedResolution())
                InfoRow("Audio", "Original track pass-through (no quality loss)")
                InfoRow("Captions", "${project.words.size} words · ${project.style.preset.title}")
                InfoRow("Style", "${project.style.fontStyle.label} · ${project.style.fontSizeSp.toInt()}sp")
                InfoRow("Background Service", "Enabled (app minimize karne par bhi chalega)")
                if (project.words.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            val srt = ChunkMerger.buildSrtTranscript(
                                project.words,
                                if (project.style.maxWordsOverride in 1..6) project.style.maxWordsOverride
                                else project.style.preset.maxWordsPerGroup
                            )
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("HinglishCaptions SRT", srt))
                            Toast.makeText(context, "SRT subtitles copied!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copy SRT Subtitles")
                    }
                }
            }
        }

        if (preflight != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(
                    1.dp,
                    if (preflight.warnings.isEmpty()) CaptionColors.CardBorder else CaptionColors.AccentPink
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Device Check: ${preflight.freeStorageMb} MB free · ${preflight.batteryPct}% battery",
                            fontSize = 12.sp,
                            color = CaptionColors.AccentCyan
                        )
                        Text(
                            text = "Refresh",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CaptionColors.AccentYellow,
                            modifier = Modifier
                                .clickable { onRefreshPreflight() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    preflight.warnings.forEach { w ->
                        Text(text = "• $w", fontSize = 12.sp, color = CaptionColors.AccentPink)
                    }
                }
            }
        }

        if (exportState.phase == ExportPhase.EXPORTING) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(1.dp, CaptionColors.AccentYellow),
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
                        Text(exportState.message.ifBlank { "Exporting..." }, color = CaptionColors.TextPrimary)
                        Text(
                            "${exportState.progressPct}%",
                            color = CaptionColors.AccentYellow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (exportState.progressPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = CaptionColors.AccentYellow
                    )
                    OutlinedButton(onClick = onCancelExport, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel Export")
                    }
                }
            }
        } else {
            Button(
                onClick = {
                    onRefreshPreflight()
                    onStartExport()
                },
                enabled = hasVideo && project.words.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CaptionColors.AccentYellow,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Export & Save to Gallery", fontWeight = FontWeight.Bold)
            }
        }

        if (exportState.phase == ExportPhase.COMPLETED && exportState.outputUriString.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(1.dp, CaptionColors.SuccessGreen),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Gallery mein save ho gaya! (${exportState.elapsedMs / 1000.0}s)",
                        color = CaptionColors.SuccessGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Location: Movies/HinglishCaptions",
                        fontSize = 12.sp,
                        color = CaptionColors.TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val uri = Uri.parse(exportState.outputUriString)
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "video/mp4")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Watch Video")
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = Uri.parse(exportState.outputUriString)
                                val share = Intent.createChooser(DeviceCheckHelper.createShareIntent(uri), "Share Video")
                                runCatching { context.startActivity(share) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share")
                        }
                    }
                }
            }
        }

        if (exportState.phase == ExportPhase.FAILED && exportState.error.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
                border = BorderStroke(1.dp, CaptionColors.ErrorRed),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(exportState.error, color = CaptionColors.ErrorRed, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = CaptionColors.TextSecondary)
        Text(value, fontSize = 13.sp, color = CaptionColors.TextPrimary, fontWeight = FontWeight.Medium)
    }
}
