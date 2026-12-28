package com.saksham.hinglishcaptions.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import java.io.File

data class PreflightCheckResult(
    val ok: Boolean,
    val freeStorageMb: Long,
    val batteryPct: Int,
    val warnings: List<String>
)

/**
 * Checks device storage and battery before heavy export and saves the exported
 * MP4 cleanly into the Android Gallery (Movies/HinglishCaptions).
 */
object DeviceCheckHelper {

    fun runExportPreflight(context: Context, estimatedSizeBytes: Long): PreflightCheckResult {
        val warnings = mutableListOf<String>()
        val stat = StatFs(context.cacheDir.absolutePath)
        val freeBytes = stat.availableBytes
        val freeMb = freeBytes / (1024L * 1024L)
        val minRequiredMb = maxOf(150L, (estimatedSizeBytes * 2L) / (1024L * 1024L))
        if (freeMb < minRequiredMb) {
            warnings.add("Storage kam hai (${freeMb} MB free, ~${minRequiredMb} MB chahiye).")
        }

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        if (batteryPct in 1..14 && !charging) {
            warnings.add("Battery kam hai ($batteryPct%) — charger connect karna better rahega.")
        }

        return PreflightCheckResult(
            ok = freeMb >= 80L,
            freeStorageMb = freeMb,
            batteryPct = batteryPct,
            warnings = warnings
        )
    }

    fun saveVideoToGallery(context: Context, sourceFile: File, displayName: String): Uri? {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null
        val safeName = displayName.substringBeforeLast('.').ifBlank { "hinglish_caption" } +
            "_captions_${System.currentTimeMillis()}.mp4"

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/HinglishCaptions")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            uri
        }.getOrElse {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    fun createShareIntent(uri: Uri): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
}
