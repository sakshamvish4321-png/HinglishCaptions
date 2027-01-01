package com.saksham.hinglishcaptions.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PorterDuff
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.google.gson.Gson
import com.saksham.hinglishcaptions.MainActivity
import com.saksham.hinglishcaptions.R
import com.saksham.hinglishcaptions.model.CaptionStyleConfig
import com.saksham.hinglishcaptions.model.CaptionWord
import com.saksham.hinglishcaptions.render.CaptionRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

enum class ExportPhase {
    IDLE,
    EXPORTING,
    COMPLETED,
    FAILED
}

data class ExportProgressState(
    val phase: ExportPhase = ExportPhase.IDLE,
    val progressPct: Int = 0,
    val message: String = "",
    val outputUriString: String = "",
    val elapsedMs: Long = 0L,
    val error: String = ""
)

private data class ExportJobPayload(
    val videoUri: String,
    val displayName: String,
    val words: List<CaptionWord>,
    val style: CaptionStyleConfig
)

/**
 * Background Foreground Service running Media3 Transformer with hardware encoding,
 * original resolution/FPS, audio pass-through, and CanvasOverlay captions.
 */
@OptIn(UnstableApi::class)
class CaptionExportService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var transformer: Transformer? = null
    private var progressJob: Job? = null
    private var tempOutputFile: File? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            cancelExport()
            return START_NOT_STICKY
        }

        val payloadFile = intent?.getStringExtra(EXTRA_PAYLOAD_PATH)?.let(::File)
        val payload = payloadFile?.takeIf { it.exists() }?.let { file ->
            runCatching { Gson().fromJson(file.readText(), ExportJobPayload::class.java) }.getOrNull()
        }

        if (payload == null) {
            _exportState.value = ExportProgressState(
                phase = ExportPhase.FAILED,
                error = "Export payload missing."
            )
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = buildNotification(0, "Video export shuru ho raha hai...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        startMedia3Export(payload)
        return START_NOT_STICKY
    }

    private fun startMedia3Export(payload: ExportJobPayload) {
        progressJob?.cancel()
        runCatching { transformer?.cancel() }

        val groups = CaptionRenderer.groupWordsForPreset(
            words = payload.words,
            preset = payload.style.preset,
            maxWordsOverride = payload.style.maxWordsOverride
        )
        val outFile = File(cacheDir, "export_${System.currentTimeMillis()}.mp4")
        if (outFile.exists()) outFile.delete()
        tempOutputFile = outFile
        val startedAtMs = System.currentTimeMillis()

        _exportState.value = ExportProgressState(
            phase = ExportPhase.EXPORTING,
            progressPct = 0,
            message = "Hardware encoder se export ho raha hai..."
        )

        val bitmapOverlay: TextureOverlay = object : BitmapOverlay() {
            private var videoW = 1080
            private var videoH = 1920
            private var reusableBitmap: Bitmap? = null
            private var reusableCanvas: Canvas? = null

            override fun configure(videoSize: androidx.media3.common.util.Size) {
                super.configure(videoSize)
                videoW = videoSize.width.coerceAtLeast(1)
                videoH = videoSize.height.coerceAtLeast(1)
                reusableBitmap?.recycle()
                val bmp = Bitmap.createBitmap(videoW, videoH, Bitmap.Config.ARGB_8888)
                reusableBitmap = bmp
                reusableCanvas = Canvas(bmp)
            }

            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val bmp = reusableBitmap ?: Bitmap.createBitmap(videoW, videoH, Bitmap.Config.ARGB_8888).also {
                    reusableBitmap = it
                    reusableCanvas = Canvas(it)
                }
                val canvas = reusableCanvas ?: Canvas(bmp).also { reusableCanvas = it }
                canvas.drawColor(0, PorterDuff.Mode.CLEAR)
                val posMs = (presentationTimeUs / 1_000L).coerceAtLeast(0L)
                CaptionRenderer.drawCaptions(
                    canvas = canvas,
                    width = videoW,
                    height = videoH,
                    positionMs = posMs,
                    groups = groups,
                    rawStyle = payload.style,
                    context = this@CaptionExportService
                )
                return bmp
            }

            override fun release() {
                super.release()
                reusableBitmap?.recycle()
                reusableBitmap = null
                reusableCanvas = null
            }
        }

        val videoEffects: List<Effect> = listOf(OverlayEffect(listOf(bitmapOverlay)))
        val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(payload.videoUri)))
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val builtTransformer = Transformer.Builder(this)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    progressJob?.cancel()
                    scope.launch(Dispatchers.IO) {
                        val savedUri = DeviceCheckHelper.saveVideoToGallery(
                            context = applicationContext,
                            sourceFile = outFile,
                            displayName = payload.displayName
                        )
                        runCatching { outFile.delete() }
                        if (savedUri != null) {
                            _exportState.value = ExportProgressState(
                                phase = ExportPhase.COMPLETED,
                                progressPct = 100,
                                message = "Gallery mein save ho gaya!",
                                outputUriString = savedUri.toString(),
                                elapsedMs = System.currentTimeMillis() - startedAtMs
                            )
                            updateNotification(100, "Export complete! Gallery mein saved.")
                        } else {
                            _exportState.value = ExportProgressState(
                                phase = ExportPhase.FAILED,
                                error = "Gallery mein save nahi ho paaya (storage permission check karo)."
                            )
                            updateNotification(0, "Save failed")
                        }
                        stopForeground(STOP_FOREGROUND_DETACH)
                        stopSelf()
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    progressJob?.cancel()
                    runCatching { outFile.delete() }
                    _exportState.value = ExportProgressState(
                        phase = ExportPhase.FAILED,
                        error = "Export fail hua: ${exportException.message ?: exportException.errorCodeName}"
                    )
                    updateNotification(0, "Export failed")
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                }
            })
            .build()

        transformer = builtTransformer
        builtTransformer.start(editedMediaItem, outFile.absolutePath)

        val holder = ProgressHolder()
        progressJob = scope.launch {
            while (isActive) {
                delay(250L)
                val state = builtTransformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = holder.progress.coerceIn(0, 99)
                    _exportState.value = _exportState.value.copy(
                        phase = ExportPhase.EXPORTING,
                        progressPct = pct,
                        elapsedMs = System.currentTimeMillis() - startedAtMs
                    )
                    updateNotification(pct, "Exporting $pct% (original quality)")
                } else if (state == Transformer.PROGRESS_STATE_NOT_STARTED) {
                    break
                }
            }
        }
    }

    private fun cancelExport() {
        progressJob?.cancel()
        runCatching { transformer?.cancel() }
        runCatching { tempOutputFile?.delete() }
        _exportState.value = ExportProgressState(
            phase = ExportPhase.IDLE,
            message = "Export cancelled"
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        progressJob?.cancel()
        runCatching { transformer?.cancel() }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Caption Video Export",
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(progressPct: Int, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, CaptionExportService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_caption_notif)
            .setContentTitle("Hinglish Captions Export")
            .setContentText(text)
            .setProgress(100, progressPct, progressPct == 0)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Cancel", cancelIntent)
            .build()
    }

    private fun updateNotification(progressPct: Int, text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(NOTIF_ID, buildNotification(progressPct, text)) }
    }

    companion object {
        private const val CHANNEL_ID = "caption_export_channel"
        private const val NOTIF_ID = 4101
        private const val EXTRA_PAYLOAD_PATH = "extra_payload_path"
        private const val ACTION_CANCEL = "com.saksham.hinglishcaptions.ACTION_CANCEL_EXPORT"

        private val _exportState = MutableStateFlow(ExportProgressState())
        val exportState: StateFlow<ExportProgressState> = _exportState.asStateFlow()

        fun startExport(
            context: Context,
            videoUri: String,
            displayName: String,
            words: List<CaptionWord>,
            style: CaptionStyleConfig
        ) {
            val payloadFile = File(context.cacheDir, "export_job_payload.json")
            payloadFile.writeText(
                Gson().toJson(ExportJobPayload(videoUri, displayName, words, style))
            )
            val intent = Intent(context, CaptionExportService::class.java).apply {
                putExtra(EXTRA_PAYLOAD_PATH, payloadFile.absolutePath)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, CaptionExportService::class.java).apply {
                action = ACTION_CANCEL
            }
            runCatching { context.startService(intent) }
        }

        fun resetState() {
            _exportState.value = ExportProgressState()
        }
    }
}
