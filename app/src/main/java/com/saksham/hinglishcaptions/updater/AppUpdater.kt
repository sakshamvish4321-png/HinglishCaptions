package com.saksham.hinglishcaptions.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ReleaseUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String?,
    val hasUpdate: Boolean
)

sealed class UpdateCheckResult {
    data class Available(val info: ReleaseUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val info: ReleaseUpdateInfo) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed class UpdateDownloadResult {
    data class Ready(
        val apkFile: File,
        val actualSha256: String,
        val shaVerified: Boolean,
        val signatureMatches: Boolean,
        val certSha256: String?,
        val warning: String?
    ) : UpdateDownloadResult()

    data class Failed(val message: String) : UpdateDownloadResult()
}

/**
 * In-app updater powered by GitHub Releases.
 * Downloads APK directly into app cache, verifies SHA-256 checksum and signing
 * certificate against the installed app, and launches Android's package installer.
 */
object AppUpdater {

    const val REPO_OWNER = "sakshamvish4321-png"
    const val REPO_NAME = "HinglishCaptions"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun compareVersions(latest: String, current: String): Int {
        val a = parseVersionParts(latest)
        val b = parseVersionParts(current)
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        if (cleaned.isEmpty()) return listOf(0)
        return cleaned.split('.').map { part -> part.toIntOrNull() ?: 0 }
    }

    fun parseSha256Checksum(content: String): String? {
        val match = Regex("""\b([a-fA-F0-9]{64})\b""").find(content) ?: return null
        return match.groupValues[1].lowercase()
    }

    suspend fun checkForUpdates(currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url(LATEST_RELEASE_API)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "HinglishCaptions/$currentVersion")
                    .get()
                    .build()

                val body = client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext UpdateCheckResult.Error(
                            "GitHub release check fail (HTTP ${resp.code})"
                        )
                    }
                    resp.body?.string().orEmpty()
                }

                val root = JsonParser.parseString(body).asJsonObject
                val tag = root.get("tag_name")?.asString.orEmpty()
                val latestVer = tag.removePrefix("v").removePrefix("V").ifBlank { "0.0.0" }
                val title = root.get("name")?.asString.orEmpty().ifBlank { "HinglishCaptions $tag" }
                val notes = root.get("body")?.asString.orEmpty().trim()
                val htmlUrl = root.get("html_url")?.asString.orEmpty()
                    .ifBlank { "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest" }
                val assets = root.getAsJsonArray("assets")

                var apkName = ""
                var apkUrl = ""
                var apkSize = 0L
                var shaUrl: String? = null

                if (assets != null) {
                    for (el in assets) {
                        val obj = el.asJsonObject
                        val name = obj.get("name")?.asString.orEmpty()
                        val url = obj.get("browser_download_url")?.asString.orEmpty()
                        val size = obj.get("size")?.asLong ?: 0L
                        when {
                            name.endsWith(".apk", ignoreCase = true) && apkUrl.isBlank() -> {
                                apkName = name
                                apkUrl = url
                                apkSize = size
                            }
                            name.endsWith(".sha256", ignoreCase = true) && shaUrl == null -> {
                                shaUrl = url
                            }
                        }
                    }
                }

                if (apkUrl.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Latest release mein koi APK file nahi mili.")
                }

                val expectedSha = shaUrl?.let { fetchSha256Text(it, currentVersion) }
                val hasUpdate = compareVersions(latestVer, currentVersion) > 0
                val info = ReleaseUpdateInfo(
                    currentVersion = currentVersion,
                    latestVersion = latestVer,
                    tagName = tag,
                    releaseTitle = title,
                    releaseNotes = notes,
                    releaseUrl = htmlUrl,
                    apkName = apkName,
                    apkUrl = apkUrl,
                    apkSizeBytes = apkSize,
                    expectedSha256 = expectedSha,
                    hasUpdate = hasUpdate
                )
                if (hasUpdate) UpdateCheckResult.Available(info) else UpdateCheckResult.UpToDate(info)
            } catch (e: Exception) {
                UpdateCheckResult.Error("Update check error: ${e.message ?: "internet check karein"}")
            }
        }

    private fun fetchSha256Text(url: String, currentVersion: String): String? =
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "HinglishCaptions/$currentVersion")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null
                else parseSha256Checksum(resp.body?.string().orEmpty())
            }
        }.getOrNull()

    suspend fun downloadAndVerifyApk(
        context: Context,
        info: ReleaseUpdateInfo,
        onProgress: (Int, Long, Long) -> Unit
    ): UpdateDownloadResult = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean stale APKs before downloading
        updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val targetFile = File(updatesDir, info.apkName.ifBlank { "HinglishCaptions-${info.tagName}.apk" })
        try {
            val req = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", "HinglishCaptions/${info.currentVersion}")
                .get()
                .build()

            val digest = MessageDigest.getInstance("SHA-256")
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateDownloadResult.Failed("APK download fail (HTTP ${resp.code})")
                }
                val body = resp.body ?: return@withContext UpdateDownloadResult.Failed("Empty APK response.")
                val totalBytes = if (body.contentLength() > 0L) body.contentLength() else info.apkSizeBytes
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            val pct = if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct, downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            val shaExpected = info.expectedSha256?.lowercase()
            if (shaExpected != null && actualSha != shaExpected) {
                runCatching { targetFile.delete() }
                return@withContext UpdateDownloadResult.Failed(
                    "SHA-256 verify FAIL! Downloaded file corrupt ya tampered ho sakti hai. Delete kar di gayi hai."
                )
            }

            val pkgCheck = verifyApkSignature(context, targetFile)
            if (pkgCheck.packageMismatch) {
                runCatching { targetFile.delete() }
                return@withContext UpdateDownloadResult.Failed(
                    "Package name mismatch — yeh APK HinglishCaptions ke liye nahi hai."
                )
            }

            val warning = if (!pkgCheck.matchesInstalled) {
                "Signing certificate installed app se alag hai (old v1.2.0 debug key -> new persistent key). Sirf ek baar purana app uninstall karke install karna padega; uske baad sab updates seedha in-place honge."
            } else {
                null
            }

            UpdateDownloadResult.Ready(
                apkFile = targetFile,
                actualSha256 = actualSha,
                shaVerified = shaExpected != null && actualSha == shaExpected,
                signatureMatches = pkgCheck.matchesInstalled,
                certSha256 = pkgCheck.apkCertSha256,
                warning = warning
            )
        } catch (e: Exception) {
            runCatching { targetFile.delete() }
            UpdateDownloadResult.Failed("Download error: ${e.message ?: "unknown error"}")
        }
    }

    private data class SignatureCheck(
        val matchesInstalled: Boolean,
        val packageMismatch: Boolean,
        val apkCertSha256: String?
    )

    @Suppress("DEPRECATION")
    private fun verifyApkSignature(context: Context, apkFile: File): SignatureCheck {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val installedPkg = pm.getPackageInfo(context.packageName, flags)
            val archivePkg = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                ?: return SignatureCheck(matchesInstalled = true, packageMismatch = false, apkCertSha256 = null)

            if (archivePkg.packageName != context.packageName) {
                return SignatureCheck(matchesInstalled = false, packageMismatch = true, apkCertSha256 = null)
            }

            val installedSigs = extractCertSha256List(installedPkg)
            val archiveSigs = extractCertSha256List(archivePkg)
            val firstArchive = archiveSigs.firstOrNull()
            val matches = installedSigs.isNotEmpty() && archiveSigs.isNotEmpty() &&
                installedSigs.intersect(archiveSigs.toSet()).isNotEmpty()
            SignatureCheck(
                matchesInstalled = matches,
                packageMismatch = false,
                apkCertSha256 = firstArchive
            )
        }.getOrElse {
            SignatureCheck(matchesInstalled = true, packageMismatch = false, apkCertSha256 = null)
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCertSha256List(pkgInfo: android.content.pm.PackageInfo): List<String> {
        val rawSigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pkgInfo.signingInfo ?: return emptyList()
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else {
            pkgInfo.signatures ?: return emptyList()
        }
        return rawSigs.map { sig ->
            val md = MessageDigest.getInstance("SHA-256")
            md.digest(sig.toByteArray()).joinToString(":") { "%02X".format(it) }
        }
    }

    fun canRequestInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        if (!canRequestInstallPackages(context)) {
            openInstallPermissionSettings(context)
            return false
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun getInstalledCertSha256(context: Context): String? = runCatching {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val pkg = context.packageManager.getPackageInfo(context.packageName, flags)
        extractCertSha256List(pkg).firstOrNull()
    }.getOrNull()
}
