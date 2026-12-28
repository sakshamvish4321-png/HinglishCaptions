package com.saksham.hinglishcaptions.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import com.saksham.hinglishcaptions.model.AudioChunkInfo
import com.saksham.hinglishcaptions.model.VideoMetadata
import java.io.File
import java.nio.ByteBuffer

data class PlannedChunk(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val overlapMs: Long
)

/**
 * Extracts compressed audio from imported videos and splits long videos into
 * ~5-minute (300s) overlapping chunks so uploads stay small, fast, and resumable.
 */
object AudioExtractor {

    const val DEFAULT_CHUNK_DURATION_MS = 300_000L // 5 minutes
    const val DEFAULT_OVERLAP_MS = 3_000L         // 3 seconds overlap

    fun planChunks(
        totalDurationMs: Long,
        chunkDurationMs: Long = DEFAULT_CHUNK_DURATION_MS,
        overlapMs: Long = DEFAULT_OVERLAP_MS
    ): List<PlannedChunk> {
        if (totalDurationMs <= 0L) {
            return listOf(PlannedChunk(0, 0L, 0L, 0L))
        }
        if (totalDurationMs <= chunkDurationMs) {
            return listOf(PlannedChunk(0, 0L, totalDurationMs, 0L))
        }
        val chunks = mutableListOf<PlannedChunk>()
        var idx = 0
        var start = 0L
        while (start < totalDurationMs) {
            val end = minOf(totalDurationMs, start + chunkDurationMs)
            val actualOverlap = if (idx == 0) 0L else overlapMs
            chunks.add(
                PlannedChunk(
                    index = idx,
                    startMs = start,
                    endMs = end,
                    overlapMs = actualOverlap
                )
            )
            if (end >= totalDurationMs) break
            start = (end - overlapMs).coerceAtLeast(start + 1_000L)
            idx++
        }
        return chunks
    }

    fun readVideoMetadata(context: Context, uri: Uri): VideoMetadata {
        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 1080
        var height = 1920
        var fps = 30f
        var rotation = 0

        runCatching {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1080
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1920
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            fps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toFloatOrNull() ?: 30f
        }
        runCatching { retriever.release() }

        if (rotation == 90 || rotation == 270) {
            val tmp = width
            width = height
            height = tmp
        }

        var displayName = "video.mp4"
        var sizeBytes = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }

        return VideoMetadata(
            uriString = uri.toString(),
            displayName = displayName,
            durationMs = durationMs,
            width = width,
            height = height,
            fps = fps,
            sizeBytes = sizeBytes
        )
    }

    /**
     * Demuxes the video's audio track into compressed ~5-minute M4A chunks.
     * Falls back to AAC transcoding if the source audio track isn't directly MP4-muxable.
     */
    fun extractChunks(
        context: Context,
        videoUri: Uri,
        projectId: String,
        durationMs: Long,
        onProgress: (Int, String) -> Unit
    ): List<AudioChunkInfo> {
        val workDir = File(context.cacheDir, "caption_chunks_$projectId").apply { mkdirs() }
        val planned = planChunks(durationMs)
        val extractor = MediaExtractor()
        extractor.setDataSource(context, videoUri, null)

        var audioTrackIndex = -1
        var audioFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                audioTrackIndex = i
                audioFormat = fmt
                break
            }
        }
        if (audioTrackIndex < 0 || audioFormat == null) {
            extractor.release()
            throw IllegalStateException("Is video mein koi audio track nahi mila.")
        }

        val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
        val directMuxable = mime == MediaFormat.MIMETYPE_AUDIO_AAC ||
            mime == "audio/mp4a-latm"

        val results = mutableListOf<AudioChunkInfo>()
        try {
            extractor.selectTrack(audioTrackIndex)
            for (chunk in planned) {
                val outFile = File(workDir, "chunk_${chunk.index}.m4a")
                onProgress(
                    ((chunk.index * 100) / planned.size.coerceAtLeast(1)).coerceIn(5, 95),
                    "Audio chunk ${chunk.index + 1}/${planned.size} nikal rahe hain..."
                )
                if (directMuxable) {
                    writeMuxedAudioChunk(extractor, audioFormat, chunk, outFile)
                } else {
                    transcodeAudioChunkToAac(context, videoUri, audioTrackIndex, audioFormat, chunk, outFile)
                }
                results.add(
                    AudioChunkInfo(
                        index = chunk.index,
                        filePath = outFile.absolutePath,
                        startOffsetMs = chunk.startMs,
                        endOffsetMs = chunk.endMs,
                        overlapMs = chunk.overlapMs
                    )
                )
            }
        } finally {
            runCatching { extractor.release() }
        }
        onProgress(100, "Audio ready (${results.size} chunk)")
        return results
    }

    private fun writeMuxedAudioChunk(
        extractor: MediaExtractor,
        format: MediaFormat,
        chunk: PlannedChunk,
        outFile: File
    ) {
        if (outFile.exists()) outFile.delete()
        val startUs = chunk.startMs * 1_000L
        val endUs = if (chunk.endMs > 0L) chunk.endMs * 1_000L else Long.MAX_VALUE
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val muxTrack = muxer.addTrack(format)
        muxer.start()

        val maxBuf = runCatching { format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }
            .getOrDefault(256 * 1024).coerceAtLeast(64 * 1024)
        val buffer = ByteBuffer.allocate(maxBuf)
        val info = MediaCodec.BufferInfo()
        var firstPtsUs = -1L

        try {
            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val ptsUs = extractor.sampleTime
                if (ptsUs > endUs) break
                if (firstPtsUs < 0L) firstPtsUs = ptsUs

                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = (ptsUs - firstPtsUs).coerceAtLeast(0L)
                @Suppress("DEPRECATION")
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(muxTrack, buffer, info)
                extractor.advance()
            }
        } finally {
            runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun transcodeAudioChunkToAac(
        context: Context,
        videoUri: Uri,
        trackIndex: Int,
        inputFormat: MediaFormat,
        chunk: PlannedChunk,
        outFile: File
    ) {
        if (outFile.exists()) outFile.delete()
        val sampleRate = runCatching { inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrDefault(44_100)
        val channelCount = runCatching { inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(1).coerceIn(1, 2)
        val inputMime = inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()

        val extractor = MediaExtractor()
        extractor.setDataSource(context, videoUri, null)
        extractor.selectTrack(trackIndex)
        extractor.seekTo(chunk.startMs * 1_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val decoder = MediaCodec.createDecoderByType(inputMime)
        decoder.configure(inputFormat, null, null, 0)
        decoder.start()

        val encFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 64_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxTrack = -1
        var muxStarted = false
        val endUs = if (chunk.endMs > 0L) chunk.endMs * 1_000L else Long.MAX_VALUE
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var decDone = false
        var encDone = false

        try {
            while (!encDone) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)!!
                        val sz = extractor.readSampleData(buf, 0)
                        val pts = extractor.sampleTime
                        if (sz < 0 || pts > endUs) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sz, pts, 0)
                            extractor.advance()
                        }
                    }
                }

                if (!decDone) {
                    val outIdx = decoder.dequeueOutputBuffer(info, 5_000L)
                    if (outIdx >= 0) {
                        val pcmBuf = decoder.getOutputBuffer(outIdx)
                        val encInIdx = encoder.dequeueInputBuffer(10_000L)
                        if (encInIdx >= 0) {
                            val encBuf = encoder.getInputBuffer(encInIdx)!!
                            encBuf.clear()
                            if (pcmBuf != null && info.size > 0) {
                                encBuf.put(pcmBuf)
                            }
                            val flags = if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                decDone = true
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            } else {
                                0
                            }
                            encoder.queueInputBuffer(encInIdx, 0, info.size, info.presentationTimeUs, flags)
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                    }
                }

                val encOutIdx = encoder.dequeueOutputBuffer(info, 5_000L)
                when {
                    encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxStarted) {
                            muxTrack = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxStarted = true
                        }
                    }
                    encOutIdx >= 0 -> {
                        val encoded = encoder.getOutputBuffer(encOutIdx)
                        if (encoded != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxStarted) {
                            encoded.position(info.offset)
                            encoded.limit(info.offset + info.size)
                            muxer.writeSampleData(muxTrack, encoded, info)
                        }
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            encDone = true
                        }
                        encoder.releaseOutputBuffer(encOutIdx, false)
                    }
                }
            }
        } finally {
            runCatching { decoder.stop(); decoder.release() }
            runCatching { encoder.stop(); encoder.release() }
            runCatching { if (muxStarted) muxer.stop(); muxer.release() }
            runCatching { extractor.release() }
        }
    }
}
