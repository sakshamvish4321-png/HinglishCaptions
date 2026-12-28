package com.saksham.hinglishcaptions.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.saksham.hinglishcaptions.model.CaptionFontStyle
import com.saksham.hinglishcaptions.model.CaptionPosition
import com.saksham.hinglishcaptions.model.CaptionPreset
import com.saksham.hinglishcaptions.model.CaptionProjectState
import com.saksham.hinglishcaptions.model.CaptionStyleConfig
import com.saksham.hinglishcaptions.model.CaptionWord
import com.saksham.hinglishcaptions.render.CaptionRenderer
import com.saksham.hinglishcaptions.ui.theme.CaptionColors
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun EditorScreen(
    project: CaptionProjectState,
    style: CaptionStyleConfig,
    onUpdateStyle: ((CaptionStyleConfig) -> CaptionStyleConfig) -> Unit,
    onUpdateWord: (String, String, Long, Long) -> Unit,
    onDeleteWord: (String) -> Unit,
    onAddWordAfter: (String?, String) -> Unit,
    onGoToExport: () -> Unit
) {
    val context = LocalContext.current
    val hasRealVideo = project.video.uriString.isNotBlank()
    val groups = remember(project.words, style.preset) {
        CaptionRenderer.groupWordsForPreset(project.words, style.preset)
    }

    val exoPlayer = remember(project.video.uriString) {
        if (hasRealVideo) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(project.video.uriString)))
                repeatMode = Player.REPEAT_MODE_ALL
                prepare()
            }
        } else {
            null
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer?.release() }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var editingWord by remember { mutableStateOf<CaptionWord?>(null) }
    var addWordDialogOpen by remember { mutableStateOf(false) }

    val totalDurMs = remember(project.video.durationMs, project.words) {
        maxOf(project.video.durationMs, project.words.lastOrNull()?.endMs ?: 5_000L, 1_000L)
    }

    LaunchedEffect(exoPlayer, isPlaying, totalDurMs) {
        while (true) {
            if (exoPlayer != null) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                isPlaying = exoPlayer.isPlaying
            } else if (isPlaying) {
                currentPosMs = (currentPosMs + 32L) % totalDurMs
            }
            delay(16L)
        }
    }

    val aspectRatio = remember(project.video.width, project.video.height) {
        if (project.video.width > 0 && project.video.height > 0) {
            (project.video.width.toFloat() / project.video.height.toFloat()).coerceIn(0.48f, 1.85f)
        } else {
            9f / 16f
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. TOP: Video Preview + Live Synced Canvas Caption Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .height(280.dp)
                    .aspectRatio(aspectRatio, matchHeightConstraintsFirst = true)
                    .background(Color(0xFF101520))
            ) {
                if (exoPlayer != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Demo Preview Canvas",
                            color = CaptionColors.TextSecondary.copy(alpha = 0.45f),
                            fontSize = 12.sp
                        )
                    }
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        CaptionRenderer.drawCaptions(
                            canvas = canvas.nativeCanvas,
                            width = size.width.toInt(),
                            height = size.height.toInt(),
                            positionMs = currentPosMs,
                            groups = groups,
                            style = style
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    if (exoPlayer != null) {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        isPlaying = exoPlayer.isPlaying
                    } else {
                        isPlaying = !isPlaying
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .background(Color.Black.copy(alpha = 0.65f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = CaptionColors.AccentYellow
                )
            }

            Text(
                text = "${currentPosMs / 1000.0}s",
                color = CaptionColors.TextPrimary,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Scrub bar
        Slider(
            value = currentPosMs.toFloat().coerceIn(0f, totalDurMs.toFloat()),
            onValueChange = { pos ->
                currentPosMs = pos.toLong()
                exoPlayer?.seekTo(currentPosMs)
            },
            valueRange = 0f..totalDurMs.toFloat()
        )

        // 2. MIDDLE: Presets & Style Controls
        Text("Caption Style Presets", fontWeight = FontWeight.SemiBold, color = CaptionColors.TextPrimary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CaptionPreset.entries.forEach { preset ->
                FilterChip(
                    selected = style.preset == preset,
                    onClick = { onUpdateStyle { it.copy(preset = preset) } },
                    label = { Text(preset.title) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CaptionFontStyle.entries.forEach { font ->
                FilterChip(
                    selected = style.fontStyle == font,
                    onClick = { onUpdateStyle { it.copy(fontStyle = font) } },
                    label = { Text(font.label) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Size (${style.fontSizeSp.toInt()})", color = CaptionColors.TextSecondary, fontSize = 13.sp)
            Slider(
                value = style.fontSizeSp,
                onValueChange = { sz -> onUpdateStyle { it.copy(fontSizeSp = sz) } },
                valueRange = 22f..54f,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CaptionPosition.entries.forEach { pos ->
                    FilterChip(
                        selected = style.position == pos,
                        onClick = { onUpdateStyle { it.copy(position = pos) } },
                        label = { Text(pos.label, fontSize = 12.sp) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Emoji", color = CaptionColors.TextSecondary, fontSize = 12.sp)
                Switch(
                    checked = style.emojiEnabled,
                    onCheckedChange = { enabled -> onUpdateStyle { it.copy(emojiEnabled = enabled) } }
                )
            }
        }

        // Highlight / Box Color Swatches
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Highlight:", color = CaptionColors.TextSecondary, fontSize = 12.sp)
            listOf(0xFFFFE600L, 0xFF38BDF8L, 0xFFFF4D6DL, 0xFF22C55EL, 0xFFFFFFFFL).forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .clickable {
                            onUpdateStyle {
                                if (it.preset == CaptionPreset.LINE_BOX) it.copy(boxColorHex = hex)
                                else it.copy(highlightColorHex = hex)
                            }
                        }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = onGoToExport,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CaptionColors.AccentYellow,
                    contentColor = Color.Black
                )
            ) {
                Text("Export ->", fontWeight = FontWeight.Bold)
            }
        }

        // 3. BOTTOM: Word-by-Word Interactive Timeline
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Word Timeline (${project.words.size}) · Tap to edit",
                fontWeight = FontWeight.SemiBold,
                color = CaptionColors.TextPrimary
            )
            OutlinedButton(onClick = { addWordDialogOpen = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Add Word", fontSize = 12.sp)
            }
        }

        if (project.words.isEmpty()) {
            Text(
                text = "Abhi koi captions nahi hain. Import tab se video transcribe karo.",
                color = CaptionColors.TextSecondary,
                fontSize = 13.sp
            )
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(project.words, key = { it.id }) { item ->
                    val active = currentPosMs in item.startMs..item.endMs
                    androidx.compose.material3.Surface(
                        color = if (active) CaptionColors.AccentYellow else CaptionColors.Card,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (active) CaptionColors.AccentYellow else CaptionColors.CardBorder
                        ),
                        modifier = Modifier.clickable {
                            currentPosMs = item.startMs
                            exoPlayer?.seekTo(item.startMs)
                            editingWord = item
                        }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = item.word,
                                color = if (active) Color.Black else CaptionColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${item.startMs}–${item.endMs}ms",
                                color = if (active) Color.Black.copy(alpha = 0.7f) else CaptionColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    editingWord?.let { target ->
        var textInput by remember(target.id) { mutableStateOf(target.word) }
        var startInput by remember(target.id) { mutableStateOf(target.startMs.toString()) }
        var endInput by remember(target.id) { mutableStateOf(target.endMs.toString()) }

        AlertDialog(
            onDismissRequest = { editingWord = null },
            title = { Text("Word & Timing Edit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        label = { Text("Word (Hinglish)") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startInput,
                            onValueChange = { startInput = it },
                            label = { Text("Start (ms)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = endInput,
                            onValueChange = { endInput = it },
                            label = { Text("End (ms)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val s = startInput.toLongOrNull() ?: target.startMs
                    val e = endInput.toLongOrNull() ?: target.endMs
                    onUpdateWord(target.id, textInput, s, e)
                    editingWord = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    IconButton(onClick = {
                        onDeleteWord(target.id)
                        editingWord = null
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CaptionColors.ErrorRed)
                    }
                    TextButton(onClick = { editingWord = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (addWordDialogOpen) {
        var newWord by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addWordDialogOpen = false },
            title = { Text("Add Word") },
            text = {
                OutlinedTextField(
                    value = newWord,
                    onValueChange = { newWord = it },
                    label = { Text("Hinglish word") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddWordAfter(project.words.lastOrNull()?.id, newWord)
                    addWordDialogOpen = false
                }) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { addWordDialogOpen = false }) { Text("Cancel") }
            }
        )
    }
}
