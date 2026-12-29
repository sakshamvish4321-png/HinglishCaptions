package com.saksham.hinglishcaptions.ai

import com.saksham.hinglishcaptions.model.AudioChunkInfo
import com.saksham.hinglishcaptions.model.CaptionWord

/**
 * Merges word-level transcripts across overlapping ~5-minute audio chunks,
 * deduplicates overlap words, and normalizes monotonic timestamps.
 */
object ChunkMerger {

    fun mergeChunks(chunks: List<AudioChunkInfo>): List<CaptionWord> {
        val sortedChunks = chunks.sortedBy { it.index }
        val merged = mutableListOf<CaptionWord>()

        for (chunk in sortedChunks) {
            val offset = chunk.startOffsetMs
            val overlapCutoffMs = offset + chunk.overlapMs

            for (raw in chunk.words) {
                val wordText = raw.word.trim()
                if (wordText.isEmpty()) continue
                val absStart = (raw.startMs + offset).coerceAtLeast(0L)
                val absEnd = (raw.endMs + offset).coerceAtLeast(absStart + 80L)

                if (chunk.index > 0 && absStart < overlapCutoffMs && merged.isNotEmpty()) {
                    // Drop duplicate word inside overlap window if it already appeared near the end of previous chunk.
                    val tailMatches = merged.takeLast(8).any { prev ->
                        prev.word.equals(wordText, ignoreCase = true) &&
                            kotlin.math.abs(prev.startMs - absStart) <= chunk.overlapMs + 500L
                    }
                    if (tailMatches) continue
                }

                val prevEnd = merged.lastOrNull()?.endMs ?: 0L
                val safeStart = if (absStart < prevEnd && merged.isNotEmpty()) {
                    maxOf(absStart, prevEnd - 30L)
                } else {
                    absStart
                }
                val safeEnd = maxOf(absEnd, safeStart + 80L)
                merged.add(raw.copy(word = wordText, startMs = safeStart, endMs = safeEnd))
            }
        }
        return merged
    }

    private val emojiHints: Map<String, String> = mapOf(
        "video" to "🎬",
        "camera" to "📷",
        "aag" to "🔥",
        "fire" to "🔥",
        "mast" to "✨",
        "solid" to "💪",
        "paisa" to "💸",
        "money" to "💸",
        "love" to "❤️",
        "pyaar" to "❤️",
        "subscribe" to "🔔",
        "like" to "👍",
        "boom" to "💥",
        "dost" to "🤝",
        "bhai" to "🙌",
        "chai" to "☕",
        "music" to "🎵",
        "gaana" to "🎵",
        "fast" to "⚡",
        "jaldi" to "⚡"
    )

    fun emojiForWord(word: String): String? {
        val clean = word.lowercase().trim(',', '.', '!', '?', '"', '\'')
        return emojiHints[clean]
    }

    fun decorateWordForDisplay(word: String, emojiEnabled: Boolean): String {
        if (!emojiEnabled) return word
        val emoji = emojiForWord(word) ?: return word
        return "$word $emoji"
    }
}
