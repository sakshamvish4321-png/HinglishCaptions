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
        "jaldi" to "⚡",
        "bro" to "😎",
        "yaar" to "😄",
        "dil" to "❤️",
        "mood" to "✨",
        "hack" to "💻",
        "code" to "💻",
        "ai" to "🤖",
        "phone" to "📱",
        "reel" to "🎞️",
        "shorts" to "🎞️",
        "viral" to "🚀",
        "rocket" to "🚀",
        "dream" to "🌙",
        "raat" to "🌙",
        "subah" to "☀️",
        "barish" to "🌧️",
        "laugh" to "😂",
        "hasi" to "😂",
        "shock" to "😱",
        "secret" to "🤫",
        "warning" to "⚠️",
        "stop" to "🛑",
        "win" to "🏆",
        "jeet" to "🏆",
        "king" to "👑",
        "queen" to "👑",
        "car" to "🚗",
        "gym" to "💪",
        "coffee" to "☕",
        "food" to "🍕",
        "khana" to "🍕",
        "time" to "⏰"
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

    fun buildSrtTranscript(
        words: List<CaptionWord>,
        maxWordsPerLine: Int = 4
    ): String {
        if (words.isEmpty()) return ""
        val chunkSize = maxWordsPerLine.coerceIn(1, 8)
        val sb = StringBuilder()
        var seq = 1
        var i = 0
        while (i < words.size) {
            val end = minOf(words.size, i + chunkSize)
            val slice = words.subList(i, end)
            val startMs = slice.first().startMs.coerceAtLeast(0L)
            val endMs = maxOf(slice.last().endMs, startMs + 250L)
            sb.append(seq++).append('\n')
            sb.append(formatSrtTime(startMs)).append(" --> ").append(formatSrtTime(endMs)).append('\n')
            sb.append(slice.joinToString(" ") { it.word.trim() }).append("\n\n")
            i = end
        }
        return sb.toString().trim() + "\n"
    }

    private fun formatSrtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hrs = safe / 3_600_000L
        val mins = (safe % 3_600_000L) / 60_000L
        val secs = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return "%02d:%02d:%02d,%03d".format(hrs, mins, secs, millis)
    }
}
