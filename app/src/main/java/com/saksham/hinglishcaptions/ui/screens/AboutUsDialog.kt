package com.saksham.hinglishcaptions.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saksham.hinglishcaptions.ui.theme.CaptionColors

@Composable
fun AboutUsDialog(
    versionName: String,
    onOpenUpdater: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CaptionColors.Card,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "About Us",
                    fontWeight = FontWeight.Bold,
                    color = CaptionColors.TextPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CaptionColors.AccentYellow.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "v$versionName",
                        color = CaptionColors.AccentYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "HinglishCaptions",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = CaptionColors.TextPrimary
                )
                Text(
                    text = "Roman Hinglish auto-captions app for creators, Reels, and Shorts.",
                    fontSize = 13.sp,
                    color = CaptionColors.TextSecondary
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = CaptionColors.Bg),
                    border = BorderStroke(1.dp, CaptionColors.AccentPink.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "@credit saksham17ishere",
                            color = CaptionColors.AccentYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Follow on Instagram to support us",
                            color = CaptionColors.TextPrimary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                val igUri = Uri.parse("https://www.instagram.com/saksham17ishere/")
                                val intent = Intent(Intent.ACTION_VIEW, igUri)
                                runCatching { context.startActivity(intent) }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CaptionColors.AccentPink,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Follow @saksham17ishere on Instagram",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = CaptionColors.Bg),
                    border = BorderStroke(1.dp, CaptionColors.CardBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "What's New in v$versionName",
                            fontWeight = FontWeight.SemiBold,
                            color = CaptionColors.AccentCyan,
                            fontSize = 13.sp
                        )
                        Text("• Pinch-to-zoom & slider caption resizing (14–72sp)", fontSize = 12.sp, color = CaptionColors.TextSecondary)
                        Text("• 35 font styles, 50 templates & 10 animation presets", fontSize = 12.sp, color = CaptionColors.TextSecondary)
                        Text("• Letter spacing, line height, shadow, box opacity & words/line", fontSize = 12.sp, color = CaptionColors.TextSecondary)
                        Text("• Copy SRT subtitles & cleaner editor UI", fontSize = 12.sp, color = CaptionColors.TextSecondary)
                        Text("• Built-in GitHub updater with SHA-256 & signature verification", fontSize = 12.sp, color = CaptionColors.TextSecondary)
                    }
                }

                Button(
                    onClick = onOpenUpdater,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CaptionColors.AccentCyan,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Check for Updates", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = CaptionColors.AccentYellow, fontWeight = FontWeight.Bold)
            }
        }
    )
}
