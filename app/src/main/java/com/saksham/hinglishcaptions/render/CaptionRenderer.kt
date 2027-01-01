package com.saksham.hinglishcaptions.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.saksham.hinglishcaptions.ai.ChunkMerger
import com.saksham.hinglishcaptions.model.CaptionFontStyle
import com.saksham.hinglishcaptions.model.CaptionPreset
import com.saksham.hinglishcaptions.model.CaptionStyleConfig
import com.saksham.hinglishcaptions.model.CaptionTextAlign
import com.saksham.hinglishcaptions.model.CaptionTextCase
import com.saksham.hinglishcaptions.model.CaptionWord
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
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

    private val fontCache = ConcurrentHashMap<CaptionFontStyle, Typeface>()

    fun groupWordsForPreset(
        words: List<CaptionWord>,
        preset: CaptionPreset,
        maxWordsOverride: Int = 0
    ): List<CaptionGroup> {
        if (words.isEmpty()) return emptyList()
        val maxPerGroup = if (maxWordsOverride in 1..6) maxWordsOverride else preset.maxWordsPerGroup.coerceAtLeast(1)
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

    fun applyTextCase(
        word: String,
        textCase: CaptionTextCase,
        isFirstInGroup: Boolean
    ): String = when (textCase) {
        CaptionTextCase.ORIGINAL -> word
        CaptionTextCase.UPPERCASE -> word.uppercase(Locale.ROOT)
        CaptionTextCase.LOWERCASE -> word.lowercase(Locale.ROOT)
        CaptionTextCase.TITLE_CASE -> word.lowercase(Locale.ROOT).replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
        }
        CaptionTextCase.SENTENCE_CASE -> {
            val lower = word.lowercase(Locale.ROOT)
            if (isFirstInGroup) {
                lower.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                }
            } else {
                lower
            }
        }
    }

    fun formatWordForDisplay(
        word: String,
        textCase: CaptionTextCase,
        isFirstInGroup: Boolean,
        emojiEnabled: Boolean
    ): String {
        val cased = applyTextCase(word, textCase, isFirstInGroup)
        if (!emojiEnabled) return cased
        val emoji = ChunkMerger.emojiForWord(word) ?: return cased
        return "$cased $emoji"
    }

    fun resolveTypeface(fontStyle: CaptionFontStyle, context: Context? = null): Typeface {
        fontCache[fontStyle]?.let { return it }

        val loaded = if (context != null && fontStyle.assetFile != null) {
            runCatching {
                val builder = Typeface.Builder(context.assets, "fonts/${fontStyle.assetFile}")
                fontStyle.variationWeight?.let { weight ->
                    builder.setFontVariationSettings("'wght' $weight")
                }
                builder.build()
            }.getOrElse {
                runCatching {
                    Typeface.createFromAsset(context.assets, "fonts/${fontStyle.assetFile}")
                }.getOrNull()
            }
        } else {
            null
        }

        val resolved = loaded ?: fallbackSystemTypeface(fontStyle)
        if (loaded != null) {
            fontCache[fontStyle] = resolved
        }
        return resolved
    }

    private fun fallbackSystemTypeface(fontStyle: CaptionFontStyle): Typeface = when (fontStyle) {
        CaptionFontStyle.SANS_BOLD -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        CaptionFontStyle.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
        CaptionFontStyle.ROUNDED -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        CaptionFontStyle.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
        CaptionFontStyle.MONO_TYPE -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        else -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    fun computeLineStartX(
        canvasWidth: Float,
        blockWidth: Float,
        lineWidth: Float,
        positionX: Float,
        textAlign: CaptionTextAlign,
        clampToCanvas: Boolean = false
    ): Float {
        val anchorX = canvasWidth * positionX.coerceIn(0.05f, 0.95f)
        val rawBlockLeftX = anchorX - blockWidth / 2f
        val blockLeftX = if (clampToCanvas && blockWidth < canvasWidth) {
            val margin = canvasWidth * 0.03f
            rawBlockLeftX.coerceIn(margin, maxOf(margin, canvasWidth - blockWidth - margin))
        } else {
            rawBlockLeftX
        }
        return when (textAlign) {
            CaptionTextAlign.LEFT -> blockLeftX
            CaptionTextAlign.CENTER -> blockLeftX + (blockWidth - lineWidth) / 2f
            CaptionTextAlign.RIGHT -> blockLeftX + (blockWidth - lineWidth)
        }
    }

    fun drawCaptions(
        canvas: Canvas,
        width: Int,
        height: Int,
        positionMs: Long,
        groups: List<CaptionGroup>,
        rawStyle: CaptionStyleConfig,
        context: Context? = null
    ) {
        if (width <= 0 || height <= 0) return
        val style = rawStyle.sanitized()
        val group = findActiveGroup(groups, positionMs) ?: return
        val scale = (width / 360f).coerceAtLeast(0.5f)
        val sizeMultiplier = when (style.preset) {
            CaptionPreset.BIG_CENTER_POP -> 1.28f
            CaptionPreset.DOUBLE_STACK -> 1.12f
            CaptionPreset.SUBTITLE_CINEMA -> 0.86f
            else -> 1.0f
        }
        val baseSizePx = (style.fontSizeSp * sizeMultiplier) * scale
        val typeface = resolveTypeface(style.fontStyle, context)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = baseSizePx
            textAlign = Paint.Align.LEFT
            letterSpacing = style.letterSpacingEm
            if (style.shadowEnabled && !style.glowEnabled && !style.strokeEnabled) {
                setShadowLayer(baseSizePx * 0.14f, 0f, baseSizePx * 0.07f, Color.argb(190, 0, 0, 0))
            }
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = baseSizePx
            textAlign = Paint.Align.LEFT
            letterSpacing = style.letterSpacingEm
            this.style = Paint.Style.STROKE
            strokeWidth = if (style.preset == CaptionPreset.NEON_OUTLINE) {
                (baseSizePx * 0.12f).coerceAtLeast(3f)
            } else {
                (baseSizePx * 0.14f).coerceAtLeast(3f)
            }
            strokeJoin = Paint.Join.ROUND
            color = style.strokeColorHex.toInt()
            if (style.shadowEnabled && !style.glowEnabled) {
                setShadowLayer(baseSizePx * 0.16f, 0f, baseSizePx * 0.08f, Color.argb(190, 0, 0, 0))
            }
        }

        val glowOuterPaint = if (style.glowEnabled) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = baseSizePx
                textAlign = Paint.Align.LEFT
                letterSpacing = style.letterSpacingEm
                val glowPx = (style.glowRadius * scale * 0.95f).coerceAtLeast(4f)
                val glowInt = style.glowColorHex.toInt()
                color = withAlpha(glowInt, 200)
                setShadowLayer(glowPx * 1.45f, 0f, 0f, withAlpha(glowInt, 235))
            }
        } else null

        val glowInnerPaint = if (style.glowEnabled) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = baseSizePx
                textAlign = Paint.Align.LEFT
                letterSpacing = style.letterSpacingEm
                val glowPx = (style.glowRadius * scale * 0.55f).coerceAtLeast(2f)
                val glowInt = style.glowColorHex.toInt()
                color = withAlpha(glowInt, 235)
                setShadowLayer(glowPx, 0f, 0f, withAlpha(glowInt, 255))
            }
        } else null

        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.boxColorHex.toInt()
            this.style = Paint.Style.FILL
        }

        val underlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.FILL
            color = style.highlightColorHex.toInt()
            if (style.glowEnabled) {
                setShadowLayer(
                    (style.glowRadius * scale * 0.6f).coerceAtLeast(3f),
                    0f,
                    0f,
                    withAlpha(style.glowColorHex.toInt(), 240)
                )
            }
        }

        val displayTokens = group.words.mapIndexed { idx, word ->
            val text = formatWordForDisplay(
                word = word.word,
                textCase = style.textCase,
                isFirstInGroup = idx == 0,
                emojiEnabled = style.emojiEnabled
            )
            val isActive = positionMs in word.startMs..word.endMs
            val isSpoken = positionMs >= word.startMs
            TokenRenderInfo(word, text, isActive, isSpoken)
        }

        val spacePx = fillPaint.measureText(" ")
        val tokenWidths = displayTokens.map { fillPaint.measureText(it.text) }
        val maxLineWidth = width * 0.88f

        val lines = mutableListOf<List<Int>>()
        var curLine = mutableListOf<Int>()
        var curWidth = 0f
        for (i in displayTokens.indices) {
            val w = tokenWidths[i]
            val extra = if (curLine.isEmpty()) w else w + spacePx
            val forceBreak = style.preset == CaptionPreset.DOUBLE_STACK && curLine.size >= 2
            if (curLine.isNotEmpty() && (curWidth + extra > maxLineWidth || forceBreak)) {
                lines.add(curLine)
                curLine = mutableListOf(i)
                curWidth = w
            } else {
                curLine.add(i)
                curWidth += extra
            }
        }
        if (curLine.isNotEmpty()) lines.add(curLine)

        val lineWidths = lines.map { lineIndices ->
            lineIndices.sumOf { tokenWidths[it].toDouble() }.toFloat() +
                spacePx * (lineIndices.size - 1).coerceAtLeast(0)
        }
        val blockWidth = lineWidths.maxOrNull() ?: 0f

        val lineHeight = baseSizePx * style.lineHeightMult
        val totalBlockHeight = lines.size * lineHeight
        val centerY = height * style.positionY
        var baselineY = (centerY - totalBlockHeight / 2f) + baseSizePx

        val padX = baseSizePx * 0.26f
        val padY = baseSizePx * 0.16f
        val rect = RectF()

        for ((lineIdx, lineIndices) in lines.withIndex()) {
            val lineW = lineWidths[lineIdx]
            var cursorX = computeLineStartX(
                canvasWidth = width.toFloat(),
                blockWidth = blockWidth,
                lineWidth = lineW,
                positionX = style.positionX,
                textAlign = style.textAlign,
                clampToCanvas = true
            )

            // Draw full-line pill/cinema strip behind the entire line if requested
            if (style.preset == CaptionPreset.FULL_PILL_BAR || style.preset == CaptionPreset.SUBTITLE_CINEMA) {
                val stripPadX = baseSizePx * 0.42f
                val stripPadY = baseSizePx * 0.22f
                rect.set(
                    cursorX - stripPadX,
                    baselineY - baseSizePx * 0.92f - stripPadY,
                    cursorX + lineW + stripPadX,
                    baselineY + stripPadY * 1.15f
                )
                val stripColor = if (style.preset == CaptionPreset.SUBTITLE_CINEMA) {
                    if (style.boxColorHex == 0xFFE11D48L) 0xB8000000.toInt() else style.boxColorHex.toInt()
                } else {
                    style.boxColorHex.toInt()
                }
                val baseAlpha = Color.alpha(stripColor)
                boxPaint.color = withAlpha(stripColor, (baseAlpha * style.boxOpacity).toInt())
                val radius = if (style.preset == CaptionPreset.FULL_PILL_BAR) baseSizePx * 0.34f else baseSizePx * 0.18f
                canvas.drawRoundRect(rect, radius, radius, boxPaint)
            }

            for (idx in lineIndices) {
                val token = displayTokens[idx]
                val wordObj = token.word
                val text = token.text
                val isActive = token.isActive
                val isSpoken = token.isSpoken
                val wPx = tokenWidths[idx]

                val progress = if (isActive) {
                    ((positionMs - wordObj.startMs).toFloat() / wordObj.durationMs().toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                val wordScale = when {
                    !isActive -> 1.0f
                    style.preset == CaptionPreset.BIG_CENTER_POP -> 1.0f + 0.18f * sin(progress * Math.PI).toFloat()
                    style.preset == CaptionPreset.DOUBLE_STACK -> 1.0f + 0.16f * sin(progress * Math.PI).toFloat()
                    style.preset == CaptionPreset.BOLD_BOUNCE -> 1.0f + 0.14f * sin(progress * Math.PI).toFloat()
                    style.preset == CaptionPreset.WORD_SPOTLIGHT -> 1.0f + 0.13f * sin(progress * Math.PI).toFloat()
                    style.preset == CaptionPreset.KARAOKE_FLOW -> 1.0f + 0.09f * sin(progress * Math.PI).toFloat()
                    else -> 1.05f
                }

                val wordCenterX = cursorX + wPx / 2f
                val wordCenterY = baselineY - baseSizePx * 0.32f

                canvas.save()
                canvas.scale(wordScale, wordScale, wordCenterX, wordCenterY)

                if (isActive && style.preset == CaptionPreset.LINE_BOX) {
                    val baseAlpha = Color.alpha(style.boxColorHex.toInt())
                    boxPaint.color = withAlpha(style.boxColorHex.toInt(), (baseAlpha * style.boxOpacity).toInt())
                    rect.set(
                        cursorX - padX,
                        baselineY - baseSizePx * 0.92f - padY,
                        cursorX + wPx + padX,
                        baselineY + padY * 1.1f
                    )
                    val radius = baseSizePx * 0.26f
                    canvas.drawRoundRect(rect, radius, radius, boxPaint)
                }

                val fillColor = resolveFillColor(style, isActive, isSpoken)
                fillPaint.color = fillColor

                // 1. Glow layer (if enabled)
                if (glowOuterPaint != null && glowInnerPaint != null) {
                    val glowStrengthAlpha = if (isActive) 255 else 175
                    glowOuterPaint.alpha = glowStrengthAlpha
                    glowInnerPaint.alpha = glowStrengthAlpha
                    canvas.drawText(text, cursorX, baselineY, glowOuterPaint)
                    canvas.drawText(text, cursorX, baselineY, glowInnerPaint)
                }

                // 2. Stroke layer
                if (style.preset == CaptionPreset.NEON_OUTLINE) {
                    strokePaint.color = if (isActive) style.highlightColorHex.toInt() else style.primaryColorHex.toInt()
                    canvas.drawText(text, cursorX, baselineY, strokePaint)
                } else if (style.strokeEnabled) {
                    strokePaint.color = style.strokeColorHex.toInt()
                    if (style.preset == CaptionPreset.WORD_SPOTLIGHT && !isActive) {
                        strokePaint.alpha = 140
                    } else {
                        strokePaint.alpha = 255
                    }
                    canvas.drawText(text, cursorX, baselineY, strokePaint)
                }

                // 3. Fill layer
                canvas.drawText(text, cursorX, baselineY, fillPaint)

                // 4. Active underline bar
                if (isActive && style.preset == CaptionPreset.UNDERLINE_ACCENT) {
                    val barHeight = (baseSizePx * 0.11f).coerceAtLeast(3f)
                    val barTop = baselineY + baseSizePx * 0.14f
                    rect.set(cursorX, barTop, cursorX + wPx, barTop + barHeight)
                    underlinePaint.color = style.highlightColorHex.toInt()
                    canvas.drawRoundRect(rect, barHeight / 2f, barHeight / 2f, underlinePaint)
                }

                canvas.restore()

                cursorX += wPx + spacePx
            }
            baselineY += lineHeight
        }
    }

    private fun resolveFillColor(
        style: CaptionStyleConfig,
        isActive: Boolean,
        isSpoken: Boolean
    ): Int = when (style.preset) {
        CaptionPreset.LINE_BOX -> if (isActive) Color.WHITE else style.primaryColorHex.toInt()
        CaptionPreset.NEON_OUTLINE -> Color.argb(210, 10, 12, 18)
        CaptionPreset.KARAOKE_FLOW -> when {
            isActive -> style.highlightColorHex.toInt()
            isSpoken -> withAlpha(style.highlightColorHex.toInt(), 220)
            else -> withAlpha(style.primaryColorHex.toInt(), 165)
        }
        CaptionPreset.WORD_SPOTLIGHT -> if (isActive) {
            style.highlightColorHex.toInt()
        } else {
            withAlpha(style.primaryColorHex.toInt(), 145)
        }
        else -> if (isActive) style.highlightColorHex.toInt() else style.primaryColorHex.toInt()
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        val clamped = alpha.coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (clamped shl 24)
    }

    private data class TokenRenderInfo(
        val word: CaptionWord,
        val text: String,
        val isActive: Boolean,
        val isSpoken: Boolean
    )
}
