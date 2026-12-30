package com.saksham.hinglishcaptions.ui.screens

import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.saksham.hinglishcaptions.model.CaptionTemplate
import com.saksham.hinglishcaptions.model.CaptionTemplates
import com.saksham.hinglishcaptions.model.CaptionTextAlign
import com.saksham.hinglishcaptions.model.CaptionTextCase
import com.saksham.hinglishcaptions.model.CaptionWord
import com.saksham.hinglishcaptions.render.CaptionRenderer
import com.saksham.hinglishcaptions.ui.theme.CaptionColors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class EditorPanel(val title: String) {
    TEMPLATES("Templates"),
    ALIGN_MOVE("Align & Move"),
    FONTS_CASE("Fonts & Case"),
    GLOW_STYLE("Glow & Style")
}

private val SWATCH_COLORS = listOf(
    0xFFFFE600L, // Yellow
    0xFF00F5D4L, // Cyber Cyan
    0xFF38BDF8L, // Sky Blue
    0xFFFF2A85L, // Neon Pink
    0xFF39FF14L, // Neon Green
    0xFFA855F7L, // Purple
    0xFFFB923CL, // Sunset Orange
    0xFFE11D48L, // Crimson
    0xFFFFFFFFL  // White
)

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
    val safeStyle = remember(style) { style.sanitized() }
    val hasRealVideo = project.video.uriString.isNotBlank()
    val groups = remember(project.words, safeStyle.preset) {
        CaptionRenderer.groupWordsForPreset(project.words, safeStyle.preset)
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
    var activePanel by remember { mutableStateOf(EditorPanel.TEMPLATES) }
    var dragPosition by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var isDraggingCaption by remember { mutableStateOf(false) }

    val latestStyle by rememberUpdatedState(safeStyle)
    val latestOnUpdateStyle by rememberUpdatedState(onUpdateStyle)

    val displayPosX = dragPosition?.let { (rawX, _) ->
        if (abs(rawX - 0.50f) < 0.015f) 0.50f else rawX
    } ?: safeStyle.positionX
    val displayPosY = dragPosition?.let { (_, rawY) ->
        if (abs(rawY - 0.50f) < 0.015f) 0.50f else rawY
    } ?: safeStyle.positionY
    val renderStyle = remember(safeStyle, displayPosX, displayPosY) {
        safeStyle.copy(positionX = displayPosX, positionY = displayPosY)
    }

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
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. TOP: Video Preview + Live Synced Canvas Caption Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(265.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .height(265.dp)
                    .aspectRatio(aspectRatio, matchHeightConstraintsFirst = true)
                    .background(Color(0xFF101520))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                isDraggingCaption = true
                                dragPosition = latestStyle.positionX to latestStyle.positionY
                            },
                            onDragEnd = {
                                val raw = dragPosition
                                if (raw != null) {
                                    val snappedX = if (abs(raw.first - 0.50f) < 0.015f) 0.50f else raw.first
                                    val snappedY = if (abs(raw.second - 0.50f) < 0.015f) 0.50f else raw.second
                                    latestOnUpdateStyle {
                                        it.copy(
                                            positionX = snappedX.coerceIn(0.05f, 0.95f),
                                            positionY = snappedY.coerceIn(0.05f, 0.95f)
                                        )
                                    }
                                }
                                dragPosition = null
                                isDraggingCaption = false
                            },
                            onDragCancel = {
                                dragPosition = null
                                isDraggingCaption = false
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val current = dragPosition ?: (latestStyle.positionX to latestStyle.positionY)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val nextX = (current.first + dragAmount.x / w).coerceIn(0.05f, 0.95f)
                                val nextY = (current.second + dragAmount.y / h).coerceIn(0.05f, 0.95f)
                                dragPosition = nextX to nextY
                            }
                        )
                    }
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
                    if (isDraggingCaption) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        val xSnapped = abs(displayPosX - 0.50f) < 0.005f
                        val ySnapped = abs(displayPosY - 0.50f) < 0.005f
                        drawLine(
                            color = if (xSnapped) CaptionColors.AccentYellow.copy(alpha = 0.85f)
                            else Color.White.copy(alpha = 0.25f),
                            start = Offset(size.width * 0.50f, 0f),
                            end = Offset(size.width * 0.50f, size.height),
                            strokeWidth = if (xSnapped) 2.5f else 1.5f,
                            pathEffect = if (xSnapped) null else dash
                        )
                        drawLine(
                            color = if (ySnapped) CaptionColors.AccentCyan.copy(alpha = 0.85f)
                            else Color.White.copy(alpha = 0.25f),
                            start = Offset(0f, size.height * 0.50f),
                            end = Offset(size.width, size.height * 0.50f),
                            strokeWidth = if (ySnapped) 2.5f else 1.5f,
                            pathEffect = if (ySnapped) null else dash
                        )
                    }
                    if (isDraggingCaption || activePanel == EditorPanel.ALIGN_MOVE) {
                        val anchor = Offset(size.width * displayPosX, size.height * displayPosY)
                        drawCircle(
                            color = CaptionColors.AccentYellow.copy(alpha = 0.85f),
                            radius = 9f,
                            center = anchor,
                            style = Stroke(width = 2.5f)
                        )
                        drawCircle(
                            color = CaptionColors.AccentCyan,
                            radius = 3.5f,
                            center = anchor
                        )
                    }
                    drawIntoCanvas { canvas ->
                        CaptionRenderer.drawCaptions(
                            canvas = canvas.nativeCanvas,
                            width = size.width.toInt(),
                            height = size.height.toInt(),
                            positionMs = currentPosMs,
                            groups = groups,
                            rawStyle = renderStyle,
                            context = context
                        )
                    }
                }
            }

            if (isDraggingCaption || activePanel == EditorPanel.ALIGN_MOVE) {
                Text(
                    text = if (isDraggingCaption) {
                        "X ${(displayPosX * 100).roundToInt()}% · Y ${(displayPosY * 100).roundToInt()}%"
                    } else {
                        "Drag caption on video · X ${(displayPosX * 100).roundToInt()}% Y ${(displayPosY * 100).roundToInt()}%"
                    },
                    color = CaptionColors.AccentYellow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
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

        // 2. MIDDLE: Panel Switcher + Export Shortcut
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EditorPanel.entries.forEach { panel ->
                    val label = when (panel) {
                        EditorPanel.TEMPLATES -> "Templates (${CaptionTemplates.all.size})"
                        EditorPanel.ALIGN_MOVE -> "Align & Move"
                        EditorPanel.FONTS_CASE -> "Fonts & Case"
                        EditorPanel.GLOW_STYLE -> "Glow & Style"
                    }
                    FilterChip(
                        selected = activePanel == panel,
                        onClick = { activePanel = panel },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
            Button(
                onClick = onGoToExport,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CaptionColors.AccentYellow,
                    contentColor = Color.Black
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Export ->", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Panel Content
        Card(
            colors = CardDefaults.cardColors(containerColor = CaptionColors.Card),
            border = BorderStroke(1.dp, CaptionColors.CardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activePanel) {
                    EditorPanel.TEMPLATES -> TemplatesPanel(
                        style = safeStyle,
                        context = context,
                        onSelectTemplate = { tpl ->
                            onUpdateStyle { tpl.style.copy(activeTemplateId = tpl.id) }
                        }
                    )

                    EditorPanel.ALIGN_MOVE -> AlignAndMovePanel(
                        style = safeStyle,
                        onUpdateStyle = onUpdateStyle
                    )

                    EditorPanel.FONTS_CASE -> FontsAndCasePanel(
                        style = safeStyle,
                        context = context,
                        onUpdateStyle = onUpdateStyle
                    )

                    EditorPanel.GLOW_STYLE -> GlowAndStylePanel(
                        style = safeStyle,
                        onUpdateStyle = onUpdateStyle
                    )
                }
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
                    Surface(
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

@Composable
private fun AlignAndMovePanel(
    style: CaptionStyleConfig,
    onUpdateStyle: ((CaptionStyleConfig) -> CaptionStyleConfig) -> Unit
) {
    val xPct = (style.positionX * 100f).roundToInt()
    val yPct = (style.positionY * 100f).roundToInt()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Caption Position (X & Y Path)",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = CaptionColors.TextPrimary
            )
            Text(
                text = "Preview pe drag karein ya sliders se move karein",
                fontSize = 11.sp,
                color = CaptionColors.TextSecondary
            )
        }
        TextButton(
            onClick = {
                onUpdateStyle {
                    it.copy(
                        position = CaptionPosition.BOTTOM,
                        positionX = 0.50f,
                        positionY = CaptionPosition.BOTTOM.verticalFraction,
                        textAlign = CaptionTextAlign.CENTER
                    )
                }
            }
        ) {
            Text("Reset", color = CaptionColors.AccentYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    // X Path (Horizontal)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("X Path (Left ↔ Right)", fontSize = 12.sp, color = CaptionColors.TextSecondary)
        Text(
            text = "$xPct%",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CaptionColors.AccentYellow
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                onUpdateStyle { it.copy(positionX = (it.positionX - 0.02f).coerceIn(0.05f, 0.95f)) }
            },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move Left", tint = CaptionColors.TextPrimary)
        }
        Slider(
            value = style.positionX,
            onValueChange = { x -> onUpdateStyle { it.copy(positionX = x.coerceIn(0.05f, 0.95f)) } },
            valueRange = 0.05f..0.95f,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        )
        IconButton(
            onClick = {
                onUpdateStyle { it.copy(positionX = (it.positionX + 0.02f).coerceIn(0.05f, 0.95f)) }
            },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move Right", tint = CaptionColors.TextPrimary)
        }
    }

    // Y Path (Vertical)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Y Path (Top ↕ Bottom)", fontSize = 12.sp, color = CaptionColors.TextSecondary)
        Text(
            text = "$yPct%",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CaptionColors.AccentCyan
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                onUpdateStyle { it.copy(positionY = (it.positionY - 0.02f).coerceIn(0.05f, 0.95f)) }
            },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Up", tint = CaptionColors.TextPrimary)
        }
        Slider(
            value = style.positionY,
            onValueChange = { y -> onUpdateStyle { it.copy(positionY = y.coerceIn(0.05f, 0.95f)) } },
            valueRange = 0.05f..0.95f,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        )
        IconButton(
            onClick = {
                onUpdateStyle { it.copy(positionY = (it.positionY + 0.02f).coerceIn(0.05f, 0.95f)) }
            },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Down", tint = CaptionColors.TextPrimary)
        }
    }

    // Quick Horizontal Snap
    Text("Quick X Align", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = CaptionColors.TextPrimary)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            "Left" to 0.20f,
            "Center" to 0.50f,
            "Right" to 0.80f
        ).forEach { (label, targetX) ->
            FilterChip(
                selected = abs(style.positionX - targetX) < 0.03f,
                onClick = { onUpdateStyle { it.copy(positionX = targetX) } },
                label = { Text(label, fontSize = 11.sp) }
            )
        }
    }

    // Quick Vertical Snap
    Text("Quick Y Align", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = CaptionColors.TextPrimary)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CaptionPosition.entries.forEach { pos ->
            FilterChip(
                selected = abs(style.positionY - pos.verticalFraction) < 0.03f,
                onClick = {
                    onUpdateStyle { it.copy(position = pos, positionY = pos.verticalFraction) }
                },
                label = { Text(pos.label, fontSize = 11.sp) }
            )
        }
    }

    // Multi-line Text Alignment
    Text("Multi-line Text Align", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = CaptionColors.TextPrimary)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CaptionTextAlign.entries.forEach { align ->
            FilterChip(
                selected = style.textAlign == align,
                onClick = { onUpdateStyle { it.copy(textAlign = align) } },
                label = { Text(align.label, fontSize = 11.sp) }
            )
        }
    }
}

@Composable
private fun TemplatesPanel(
    style: CaptionStyleConfig,
    context: Context,
    onSelectTemplate: (CaptionTemplate) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("All") }
    val filtered = remember(selectedCategory) {
        if (selectedCategory == "All") CaptionTemplates.all
        else CaptionTemplates.all.filter { it.category == selectedCategory }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CaptionTemplates.categories.forEach { cat ->
            FilterChip(
                selected = selectedCategory == cat,
                onClick = { selectedCategory = cat },
                label = { Text(cat, fontSize = 11.sp) }
            )
        }
    }

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(filtered, key = { it.id }) { tpl ->
            val selected = style.activeTemplateId == tpl.id
            val fontFamily = remember(tpl.style.fontStyle) {
                FontFamily(CaptionRenderer.resolveTypeface(tpl.style.fontStyle, context))
            }
            val sampleWord = remember(tpl.style.textCase) {
                CaptionRenderer.applyTextCase("Mast", tpl.style.textCase, true)
            }
            val glowShadow = if (tpl.style.glowEnabled) {
                Shadow(
                    color = Color(tpl.style.glowColorHex),
                    offset = Offset.Zero,
                    blurRadius = 16f
                )
            } else {
                Shadow(color = Color.Black, offset = Offset(2f, 2f), blurRadius = 4f)
            }

            Surface(
                color = CaptionColors.Bg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) CaptionColors.AccentYellow else CaptionColors.CardBorder
                ),
                modifier = Modifier
                    .width(136.dp)
                    .clickable { onSelectTemplate(tpl) }
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (tpl.style.preset == CaptionPreset.LINE_BOX ||
                                    tpl.style.preset == CaptionPreset.FULL_PILL_BAR
                                ) {
                                    Color(tpl.style.boxColorHex).copy(alpha = 0.85f)
                                } else {
                                    Color(0xFF141A29)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sampleWord,
                            style = TextStyle(
                                fontFamily = fontFamily,
                                fontSize = 18.sp,
                                color = Color(tpl.style.highlightColorHex),
                                shadow = glowShadow
                            ),
                            maxLines = 1
                        )
                    }
                    Text(
                        text = tpl.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (selected) CaptionColors.AccentYellow else CaptionColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tpl.tagline,
                        fontSize = 10.sp,
                        color = CaptionColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FontsAndCasePanel(
    style: CaptionStyleConfig,
    context: Context,
    onUpdateStyle: ((CaptionStyleConfig) -> CaptionStyleConfig) -> Unit
) {
    Text("Text Case", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CaptionColors.TextPrimary)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CaptionTextCase.entries.forEach { tc ->
            FilterChip(
                selected = style.textCase == tc,
                onClick = { onUpdateStyle { it.copy(textCase = tc, activeTemplateId = "") } },
                label = { Text("${tc.label} (${tc.badge})", fontSize = 11.sp) }
            )
        }
    }

    var fontCategory by remember { mutableStateOf("All") }
    val categories = remember { listOf("All", "Viral", "Tall", "Playful", "Script", "Tech", "Clean", "Editorial") }
    val fonts = remember(fontCategory) {
        if (fontCategory == "All") CaptionFontStyle.entries
        else CaptionFontStyle.entries.filter { it.category == fontCategory }
    }

    Text(
        text = "Font Style (${CaptionFontStyle.entries.size} fonts)",
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = CaptionColors.TextPrimary
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        categories.forEach { cat ->
            FilterChip(
                selected = fontCategory == cat,
                onClick = { fontCategory = cat },
                label = { Text(cat, fontSize = 11.sp) }
            )
        }
    }

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(fonts, key = { it.name }) { font ->
            val selected = style.fontStyle == font
            val fontFamily = remember(font) {
                FontFamily(CaptionRenderer.resolveTypeface(font, context))
            }
            Surface(
                color = CaptionColors.Bg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) CaptionColors.AccentYellow else CaptionColors.CardBorder
                ),
                modifier = Modifier
                    .width(114.dp)
                    .clickable { onUpdateStyle { it.copy(fontStyle = font, activeTemplateId = "") } }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Bhai!",
                        fontFamily = fontFamily,
                        fontSize = 18.sp,
                        color = if (selected) CaptionColors.AccentYellow else CaptionColors.TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = font.label,
                        fontSize = 11.sp,
                        color = CaptionColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GlowAndStylePanel(
    style: CaptionStyleConfig,
    onUpdateStyle: ((CaptionStyleConfig) -> CaptionStyleConfig) -> Unit
) {
    Text("Animation Preset (${CaptionPreset.entries.size})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CaptionColors.TextPrimary)
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(CaptionPreset.entries, key = { it.name }) { preset ->
            FilterChip(
                selected = style.preset == preset,
                onClick = { onUpdateStyle { it.copy(preset = preset, activeTemplateId = "") } },
                label = { Text(preset.title, fontSize = 12.sp) }
            )
        }
    }

    // Text Glow Controls
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("Text Glow", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CaptionColors.TextPrimary)
            Text("Neon halo behind caption text", fontSize = 11.sp, color = CaptionColors.TextSecondary)
        }
        Switch(
            checked = style.glowEnabled,
            onCheckedChange = { enabled ->
                onUpdateStyle { it.copy(glowEnabled = enabled, activeTemplateId = "") }
            }
        )
    }

    if (style.glowEnabled) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Glow (${style.glowRadius.toInt()})", color = CaptionColors.TextSecondary, fontSize = 12.sp)
            Slider(
                value = style.glowRadius,
                onValueChange = { r -> onUpdateStyle { it.copy(glowRadius = r, activeTemplateId = "") } },
                valueRange = 6f..36f,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Glow Color:", color = CaptionColors.TextSecondary, fontSize = 12.sp)
            SWATCH_COLORS.forEach { hex ->
                val selected = style.glowColorHex == hex
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) CaptionColors.TextPrimary else CaptionColors.CardBorder,
                            shape = CircleShape
                        )
                        .clickable { onUpdateStyle { it.copy(glowColorHex = hex, activeTemplateId = "") } }
                )
            }
        }
    }

    // Highlight / Box Color Swatches
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val colorLabel = if (style.preset == CaptionPreset.LINE_BOX || style.preset == CaptionPreset.FULL_PILL_BAR) {
            "Box Color:"
        } else {
            "Highlight:"
        }
        Text(colorLabel, color = CaptionColors.TextSecondary, fontSize = 12.sp)
        SWATCH_COLORS.forEach { hex ->
            val isBox = style.preset == CaptionPreset.LINE_BOX || style.preset == CaptionPreset.FULL_PILL_BAR
            val selected = if (isBox) style.boxColorHex == hex else style.highlightColorHex == hex
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) CaptionColors.TextPrimary else CaptionColors.CardBorder,
                        shape = CircleShape
                    )
                    .clickable {
                        onUpdateStyle {
                            if (isBox) it.copy(boxColorHex = hex, activeTemplateId = "")
                            else it.copy(highlightColorHex = hex, activeTemplateId = "")
                        }
                    }
            )
        }
    }

    // Size Slider
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Size (${style.fontSizeSp.toInt()})", color = CaptionColors.TextSecondary, fontSize = 12.sp)
        Slider(
            value = style.fontSizeSp,
            onValueChange = { sz -> onUpdateStyle { it.copy(fontSizeSp = sz, activeTemplateId = "") } },
            valueRange = 20f..56f,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        )
    }

    // Position + Emoji + Outline
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CaptionPosition.entries.forEach { pos ->
                FilterChip(
                    selected = abs(style.positionY - pos.verticalFraction) < 0.03f,
                    onClick = { onUpdateStyle { it.copy(position = pos, positionY = pos.verticalFraction) } },
                    label = { Text(pos.label, fontSize = 11.sp) }
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Emoji", color = CaptionColors.TextSecondary, fontSize = 12.sp)
            Switch(
                checked = style.emojiEnabled,
                onCheckedChange = { enabled -> onUpdateStyle { it.copy(emojiEnabled = enabled) } }
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Outline", color = CaptionColors.TextSecondary, fontSize = 12.sp)
            Switch(
                checked = style.strokeEnabled,
                onCheckedChange = { enabled ->
                    onUpdateStyle { it.copy(strokeEnabled = enabled, activeTemplateId = "") }
                }
            )
        }
    }
}
