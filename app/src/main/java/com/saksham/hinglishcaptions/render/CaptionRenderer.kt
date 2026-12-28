package com.saksham.hinglishcaptions.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.saksham.hinglishcaptions.ai.ChunkMerger
import com.saksham.hinglishcaptions.model.CaptionFontStyle
import com.saksham.hinglishcaptions.model.CaptionPreset
import com.saksham.hinglishcaptions.model.CaptionStyleConfig
import com.saksham.hinglishcaptions.model.CaptionWord
import kotlin.math.sin

data class CaptionGroup(
    val words: List<CaptionWord>,
    val startMs: Long,
    val endMs: Long
)

/**
 * Unified Android Canvas renderer used by both the live ExoPlayer preview overlay
 * and Media3 Transformer CanvasOverlay export for exact WYSIWYG parity.
 */
object CaptionRenderer {

    fun groupWordsForPreset(
        words: List<CaptionWord>,
        preset: CaptionPreset
    ): List<CaptionGroup> {
        if (words.isEmpty()) return emptyList()
        val maxPerGroup = when (preset) {
            CaptionPreset.BOLD_BOUNCE -> 4
            CaptionPreset.LINE_BOX -> 3
            CaptionPreset.BIG_CENTER_POP -> 1
        }
        val groups = mutableListOf<CaptionGroup>()
        var current = mutableListOf<CaptionWord>()

        for (w in words) {
            val prev = current.lastOrNull()
            val gapTooBig = prev != null && (w.startMs - prev.endMs) > 650L
            if (current.size >= maxPerGroup || gapTooBig) {
                if (current.isNotEmpty()) {
                    groups.add(CaptionGroup(current.toList(), current.first().startMs, current.last().endMs))
                    current = mutableListOf()
                }
            }
            current.add(w)
        }
        if (current.isNotEmpty()) {
            groups.add(CaptionGroup(current.toList(), current.first().startMs, current.last().endMs))
        }
        return groups
    }

    fun findActiveGroup(groups: List<CaptionGroup>, positionMs: Long): CaptionGroup? {
        if (groups.isEmpty()) return null
        return groups.firstOrNull { positionMs in it.startMs..it.endMs }
    }

    fun drawCaptions(
        canvas: Canvas,
        width: Int,
        height: Int,
        positionMs: Long,
        groups: List<CaptionGroup>,
        style: CaptionStyleConfig
    ) {
        if (width <= 0 || height <= 0) return
        val group = findActiveGroup(groups, positionMs) ?: return
        val scale = (width / 360f).coerceAtLeast(0.5f)
        val baseSizePx = (if (style.preset == CaptionPreset.BIG_CENTER_POP) {
            style.fontSizeSp * 1.28f
        } else {
            style.fontSizeSp
        }) * scale

        val typeface = resolveTypeface(style.fontStyle)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = baseSizePx
            textAlign = Paint.Align.LEFT
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = baseSizePx
            textAlign = Paint.Align.LEFT
            this.style = Paint.Style.STROKE
            strokeWidth = (baseSizePx * 0.14f).coerceAtLeast(3f)
            strokeJoin = Paint.Join.ROUND
            color = Color.BLACK
            setShadowLayer(baseSizePx * 0.16f, 0f, baseSizePx * 0.08f, Color.argb(190, 0, 0, 0))
        }
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.boxColorHex.toInt()
            this.style = Paint.Style.FILL
        }

        val displayTokens = group.words.map { word ->
            val text = ChunkMerger.decorateWordForDisplay(word.word, style.emojiEnabled)
            val isActive = positionMs in word.startMs..word.endMs
            Triple(word, text, isActive)
        }

        val spacePx = fillPaint.measureText(" ")
        val tokenWidths = displayTokens.map { (_, text, _) -> fillPaint.measureText(text) }
        val maxLineWidth = width * 0.88f

        // Wrap into lines cleanly if total width exceeds 88% of video width
        val lines = mutableListOf<List<Int>>()
        var curLine = mutableListOf<Int>()
        var curWidth = 0f
        for (i in displayTokens.indices) {
            val w = tokenWidths[i]
            val extra = if (curLine.isEmpty()) w else w + spacePx
            if (curLine.isNotEmpty() && curWidth + extra > maxLineWidth) {
                lines.add(curLine)
                curLine = mutableListOf(i)
                curWidth = w
            } else {
                curLine.add(i)
                curWidth += extra
            }
        }
        if (curLine.isNotEmpty()) lines.add(curLine)

        val lineHeight = baseSizePx * 1.32f
        val totalBlockHeight = lines.size * lineHeight
        val centerY = height * style.position.verticalFraction
        var baselineY = (centerY - totalBlockHeight / 2f) + baseSizePx

        val padX = baseSizePx * 0.24f
        val padY = baseSizePx * 0.16f
        val rect = RectF()

        for (lineIndices in lines) {
            val lineW = lineIndices.sumOf { tokenWidths[it].toDouble() }.toFloat() +
                spacePx * (lineIndices.size - 1).coerceAtLeast(0)
            var cursorX = (width - lineW) / 2f

            for (idx in lineIndices) {
                val (wordObj, text, isActive) = displayTokens[idx]
                val wPx = tokenWidths[idx]

                val progress = if (isActive) {
                    ((positionMs - wordObj.startMs).toFloat() / wordObj.durationMs().toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                val wordScale = when {
                    !isActive -> 1.0f
                    style.preset == CaptionPreset.BIG_CENTER_POP -> 1.0f + 0.18f * sin(progress * Math.PI).toFloat()
                    style.preset == CaptionPreset.BOLD_BOUNCE -> 1.0f + 0.14f * sin(progress * Math.PI).toFloat()
                    else -> 1.04f
                }

                val wordCenterX = cursorX + wPx / 2f
                val wordCenterY = baselineY - baseSizePx * 0.32f

                canvas.save()
                canvas.scale(wordScale, wordScale, wordCenterX, wordCenterY)

                if (isActive && style.preset == CaptionPreset.LINE_BOX) {
                    rect.set(
                        cursorX - padX,
                        baselineY - baseSizePx * 0.92f - padY,
                        cursorX + wPx + padX,
                        baselineY + padY * 1.1f
                    )
                    val radius = baseSizePx * 0.26f
                    canvas.drawRoundRect(rect, radius, radius, boxPaint)
                }

                fillPaint.color = if (isActive) {
                    if (style.preset == CaptionPreset.LINE_BOX) Color.WHITE else style.highlightColorHex.toInt()
                } else {
                    style.primaryColorHex.toInt()
                }

                canvas.drawText(text, cursorX, baselineY, strokePaint)
                canvas.drawText(text, cursorX, baselineY, fillPaint)
                canvas.restore()

                cursorX += wPx + spacePx
            }
            baselineY += lineHeight
        }
    }

    private fun resolveTypeface(fontStyle: CaptionFontStyle): Typeface = when (fontStyle) {
        CaptionFontStyle.SANS_BOLD -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        CaptionFontStyle.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
        CaptionFontStyle.ROUNDED -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        CaptionFontStyle.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
}
