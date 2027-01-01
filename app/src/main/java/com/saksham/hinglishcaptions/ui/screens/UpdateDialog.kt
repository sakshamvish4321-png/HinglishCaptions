package com.saksham.hinglishcaptions.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saksham.hinglishcaptions.ui.theme.CaptionColors
import com.saksham.hinglishcaptions.updater.AppUpdater
import com.saksham.hinglishcaptions.updater.ReleaseUpdateInfo
import com.saksham.hinglishcaptions.updater.UpdateCheckResult
import com.saksham.hinglishcaptions.updater.UpdateDownloadResult
import kotlinx.coroutines.launch

@Composable
fun UpdateDialog(
    currentVersion: String,
    initialResult: UpdateCheckResult? = null,
    onResultChanged: (UpdateCheckResult) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installedCert = remember { AppUpdater.getInstalledCertSha256(context) }

    var checking by remember { mutableStateOf(initialResult == null) }
    var checkResult by remember { mutableStateOf<UpdateCheckResult?>(initialResult) }

    var downloading by remember { mutableStateOf(false) }
    var downloadPct by remember { mutableIntStateOf(0) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var downloadResult by remember { mutableStateOf<UpdateDownloadResult?>(null) }
    var installHint by remember { mutableStateOf("") }

    fun runCheck() {
        checking = true
        downloadResult = null
        installHint = ""
        scope.launch {
            val res = AppUpdater.checkForUpdates(currentVersion)
            checkResult = res
            onResultChanged(res)
            checking = false
        }
    }

    LaunchedEffect(Unit) {
        if (initialResult == null) {
            runCheck()
        }
    }

    fun startDownload(info: ReleaseUpdateInfo) {
        downloading = true
        downloadPct = 0
        downloadResult = null
        installHint = ""
        scope.launch {
            val res = AppUpdater.downloadAndVerifyApk(context, info) { pct, done, total ->
                scope.launch {
                    downloadPct = pct
                    downloadedBytes = done
                    totalBytes = total
                }
            }
            downloading = false
            downloadResult = res
            if (res is UpdateDownloadResult.Ready && res.signatureMatches) {
                val launched = AppUpdater.launchApkInstaller(context, res.apkFile)
                if (!launched) {
                    installHint = "Unknown apps install permission enable karke wapas 'Install Update' tap karein."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        containerColor = CaptionColors.Card,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "App Updater",
                    fontWeight = FontWeight.Bold,
                    color = CaptionColors.TextPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CaptionColors.AccentCyan.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "v$currentVersion",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CaptionColors.AccentCyan
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (checking) {
                    Text(
                        text = "GitHub se latest release check ho rahi hai...",
                        fontSize = 13.sp,
                        color = CaptionColors.TextSecondary
                    )
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = CaptionColors.AccentCyan
                    )
                } else {
                    when (val res = checkResult) {
                        is UpdateCheckResult.Available -> {
                            val info = res.info
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CaptionColors.Bg),
                                border = BorderStroke(1.dp, CaptionColors.AccentYellow.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "New Update Ready: v${info.latestVersion}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = CaptionColors.AccentYellow
                                    )
                                    Text(
                                        text = "Size: ${formatMb(info.apkSizeBytes)} · Direct in-app install",
                                        fontSize = 12.sp,
                                        color = CaptionColors.TextSecondary
                                    )
                                    if (info.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = info.releaseNotes.take(450),
                                            fontSize = 11.sp,
                                            color = CaptionColors.TextPrimary
                                        )
                                    }
                                    if (info.expectedSha256 != null) {
                                        Text(
                                            text = "SHA-256: ${info.expectedSha256.take(18)}…",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = CaptionColors.AccentCyan
                                        )
                                    }
                                }
                            }
                        }

                        is UpdateCheckResult.UpToDate -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CaptionColors.Bg),
                                border = BorderStroke(1.dp, CaptionColors.SuccessGreen.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "App bilkul up-to-date hai!",
                                        fontWeight = FontWeight.Bold,
                                        color = CaptionColors.SuccessGreen
                                    )
                                    Text(
                                        text = "Installed: v$currentVersion · Latest: v${res.info.latestVersion}",
                                        fontSize = 12.sp,
                                        color = CaptionColors.TextSecondary
                                    )
                                }
                            }
                        }

                        is UpdateCheckResult.Error -> {
                            Text(
                                text = res.message,
                                fontSize = 13.sp,
                                color = CaptionColors.ErrorRed
                            )
                        }

                        null -> Unit
                    }
                }

                if (downloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Downloading & verifying SHA-256...",
                                fontSize = 12.sp,
                                color = CaptionColors.TextPrimary
                            )
                            Text(
                                text = "$downloadPct%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CaptionColors.AccentYellow
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (downloadPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = CaptionColors.AccentYellow
                        )
                        if (totalBytes > 0L) {
                            Text(
                                text = "${formatMb(downloadedBytes)} / ${formatMb(totalBytes)}",
                                fontSize = 11.sp,
                                color = CaptionColors.TextSecondary
                            )
                        }
                    }
                }

                when (val dl = downloadResult) {
                    is UpdateDownloadResult.Ready -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CaptionColors.Bg),
                            border = BorderStroke(
                                1.dp,
                                if (dl.signatureMatches) CaptionColors.SuccessGreen else CaptionColors.AccentPink
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (dl.shaVerified) "SHA-256 Verified ✓" else "Downloaded (SHA unavailable)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dl.shaVerified) CaptionColors.SuccessGreen else CaptionColors.AccentYellow
                                )
                                Text(
                                    text = if (dl.signatureMatches) {
                                        "Signature Match ✓ (In-place update safe)"
                                    } else {
                                        "Signature Changed (one-time reinstall note)"
                                    },
                                    fontSize = 12.sp,
                                    color = if (dl.signatureMatches) CaptionColors.SuccessGreen else CaptionColors.AccentPink
                                )
                                dl.warning?.let { warn ->
                                    Text(text = warn, fontSize = 11.sp, color = CaptionColors.TextSecondary)
                                }
                                Text(
                                    text = "APK SHA: ${dl.actualSha256.take(20)}…",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = CaptionColors.TextSecondary
                                )
                            }
                        }
                    }

                    is UpdateDownloadResult.Failed -> {
                        Text(
                            text = dl.message,
                            fontSize = 12.sp,
                            color = CaptionColors.ErrorRed
                        )
                    }

                    null -> Unit
                }

                if (installHint.isNotBlank()) {
                    Text(
                        text = installHint,
                        fontSize = 11.sp,
                        color = CaptionColors.AccentYellow
                    )
                }

                if (installedCert != null) {
                    Text(
                        text = "Installed Cert SHA-256:\n${installedCert.take(35)}…",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = CaptionColors.TextSecondary.copy(alpha = 0.75f)
                    )
                }
            }
        },
        confirmButton = {
            val ready = downloadResult as? UpdateDownloadResult.Ready
            val avail = checkResult as? UpdateCheckResult.Available
            when {
                downloading -> {
                    TextButton(enabled = false, onClick = {}) {
                        Text("Downloading...")
                    }
                }
                ready != null -> {
                    Button(
                        onClick = {
                            val ok = AppUpdater.launchApkInstaller(context, ready.apkFile)
                            if (!ok) {
                                installHint = "Install unknown apps permission enable karke dubara Install dabayein."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CaptionColors.AccentYellow,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Install Update", fontWeight = FontWeight.Bold)
                    }
                }
                avail != null -> {
                    Button(
                        onClick = { startDownload(avail.info) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CaptionColors.AccentYellow,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Download & Update", fontWeight = FontWeight.Bold)
                    }
                }
                else -> {
                    OutlinedButton(onClick = { runCheck() }, enabled = !checking) {
                        Text("Check Again")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !downloading) {
                Text("Close", color = CaptionColors.TextSecondary)
            }
        }
    )
}

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "—"
    return "%.1f MB".format(bytes / (1024.0 * 1024.0))
}
