package com.habits.app.domain.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val htmlUrl: String,
    val assetSizeBytes: Long
)

object AppUpdateChecker {

    const val GITHUB_LATEST_RELEASE_URL =
        "https://api.github.com/repos/Debajit345/Habits/releases/latest"

    private val ALLOWED_RELEASE_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )
    private const val EXPECTED_APK_DOWNLOAD_PREFIX =
        "https://github.com/Debajit345/Habits/releases/download/"
    private const val MAX_APK_SIZE_BYTES = 100L * 1024L * 1024L

    fun isTrustedGitHubUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host in ALLOWED_RELEASE_HOSTS
    }

    fun sanitizeVersionForFile(versionName: String): String =
        normalizeVersion(versionName)
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "")
            .replace(Regex("[^0-9A-Za-z._-]"), "_")
            .trim('.', '_')
            .ifBlank { "update" }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')

    fun parseVersionParts(raw: String): List<Int> {
        val clean = normalizeVersion(raw)
        if (clean.isEmpty()) return emptyList()
        return clean.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    fun isNewerVersion(remoteRaw: String, currentRaw: String): Boolean {
        val remote = parseVersionParts(remoteRaw)
        val current = parseVersionParts(currentRaw)
        if (remote.isEmpty()) return false
        val len = maxOf(remote.size, current.size)
        for (i in 0 until len) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    fun parseLatestReleaseJson(jsonText: String, currentVersionName: String): AppUpdateInfo? {
        val root = JSONObject(jsonText)
        if (root.optBoolean("draft", false)) return null
        if (root.optBoolean("prerelease", false)) return null

        val tagName = root.optString("tag_name").trim()
        if (tagName.isEmpty() || !isNewerVersion(tagName, currentVersionName)) return null

        val assets = root.optJSONArray("assets") ?: return null
        var apkUrl = ""
        var apkSize = 0L
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            val candidateUrl = asset.optString("browser_download_url")
            if (name.endsWith(".apk", ignoreCase = true) &&
                isTrustedGitHubUrl(candidateUrl) &&
                candidateUrl.startsWith(EXPECTED_APK_DOWNLOAD_PREFIX)
            ) {
                apkUrl = candidateUrl
                apkSize = asset.optLong("size", 0L)
                break
            }
        }
        if (apkUrl.isEmpty() || apkSize > MAX_APK_SIZE_BYTES) return null

        val cleanVer = normalizeVersion(tagName)
        val title = root.optString("name").ifBlank { "Habits v$cleanVer" }
        val notes = root.optString("body").trim().ifBlank { "New Habits release available on GitHub." }
        val htmlUrlRaw = root.optString("html_url")
        val htmlUrl = if (isTrustedGitHubUrl(htmlUrlRaw)) {
            htmlUrlRaw
        } else {
            "https://github.com/Debajit345/Habits/releases/tag/$tagName"
        }

        return AppUpdateInfo(
            tagName = tagName,
            versionName = cleanVer,
            title = title,
            releaseNotes = notes,
            apkDownloadUrl = apkUrl,
            htmlUrl = htmlUrl,
            assetSizeBytes = apkSize
        )
    }

    suspend fun checkLatestRelease(currentVersionName: String): AppUpdateInfo? =
        withContext(Dispatchers.IO) {
            if (!isTrustedGitHubUrl(GITHUB_LATEST_RELEASE_URL)) return@withContext null
            val conn = (URL(GITHUB_LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Habits-Android/$currentVersionName")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext null
                val body = conn.inputStream.buffered().use { input ->
                    val buf = ByteArray(1_048_576 + 1)
                    var readTotal = 0
                    while (readTotal < buf.size) {
                        val n = input.read(buf, readTotal, buf.size - readTotal)
                        if (n <= 0) break
                        readTotal += n
                    }
                    if (readTotal > 1_048_576) return@withContext null
                    String(buf, 0, readTotal, Charsets.UTF_8)
                }
                parseLatestReleaseJson(body, currentVersionName)
            } finally {
                conn.disconnect()
            }
        }

    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (!isTrustedGitHubUrl(info.apkDownloadUrl) || !info.apkDownloadUrl.startsWith(EXPECTED_APK_DOWNLOAD_PREFIX)) {
            throw SecurityException("Untrusted APK download URL")
        }
        val safeVer = sanitizeVersionForFile(info.versionName)
        val targetFileName = "Habits-$safeVer.apk"
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Keep only the latest download in cache
        updatesDir.listFiles()?.forEach { old -> if (old.name != targetFileName) old.delete() }
        val outFile = File(updatesDir, targetFileName)
        val tmpFile = File(updatesDir, "$targetFileName.tmp")

        var currentUrl = info.apkDownloadUrl
        var redirects = 0
        var finalConn: HttpURLConnection? = null
        try {
            while (true) {
                if (!isTrustedGitHubUrl(currentUrl)) {
                    throw SecurityException("Untrusted update redirect host")
                }
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 10_000
                    readTimeout = 20_000
                    setRequestProperty("User-Agent", "Habits-Android/$safeVer")
                }
                val code = try {
                    conn.responseCode
                } catch (t: Throwable) {
                    conn.disconnect()
                    throw t
                }
                if (code in 300..399 && redirects < 5) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (loc.isNullOrBlank()) {
                        throw IllegalStateException("Redirect missing Location header")
                    }
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirects++
                } else {
                    finalConn = conn
                    break
                }
            }

            val conn = finalConn ?: throw IllegalStateException("No HTTP connection established")
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Download failed (HTTP ${conn.responseCode})")
            }
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: info.assetSizeBytes.coerceAtLeast(1L)
            if (total > MAX_APK_SIZE_BYTES) {
                throw SecurityException("APK size exceeds allowed maximum")
            }
            var downloaded = 0L
            var lastPct = -1
            conn.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_SIZE_BYTES) {
                            throw SecurityException("APK stream exceeded maximum allowed size")
                        }
                        output.write(buf, 0, read)
                        val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                    output.flush()
                }
            }
            if (!verifyApkMatchesCurrentSignature(context, tmpFile)) {
                tmpFile.delete()
                throw SecurityException("Downloaded APK failed package signature verification")
            }
            if (outFile.exists()) outFile.delete()
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            onProgress(100)
            outFile
        } catch (t: Throwable) {
            tmpFile.delete()
            throw t
        } finally {
            finalConn?.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    fun verifyApkMatchesCurrentSignature(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val installedInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(context.packageName, flags)
            }
        }.getOrNull() ?: return false

        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull() ?: return false

        val expectedPkg = context.packageName.removeSuffix(".debug")
        val archivePkg = archiveInfo.packageName?.removeSuffix(".debug") ?: return false
        if (archivePkg != expectedPkg) return false

        val installedHashes = extractCertSha256(installedInfo)
        val archiveHashes = extractCertSha256(archiveInfo)
        if (installedHashes.isEmpty() || archiveHashes.isEmpty()) return false
        return installedHashes == archiveHashes
    }

    @Suppress("DEPRECATION")
    private fun extractCertSha256(info: PackageInfo): Set<String> {
        val rawCerts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.let { si ->
                (si.apkContentsSigners ?: si.signingCertificateHistory)?.toList()
            }.orEmpty()
        } else {
            info.signatures?.toList().orEmpty()
        }
        val md = MessageDigest.getInstance("SHA-256")
        return rawCerts.map { sig ->
            md.reset()
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    fun canInstallApk(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun installPermissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!canInstallApk(context)) {
            runCatching { context.startActivity(installPermissionIntent(context)) }
            return false
        }
        if (!verifyApkMatchesCurrentSignature(context, apkFile)) {
            return false
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
