package com.zzxxzzxxzx.zxlauncher.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

object ApkDownloadInstaller {

    private const val USER_AGENT = "ZX-Launcher"
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_REDIRECTS = 5
    private const val BUFFER_SIZE = 16 * 1024
    private const val APK_PREFIX = "ZX-Launcher-"
    private const val MAX_APK_SIZE_BYTES = 512L * 1024L * 1024L

    internal fun isAllowedGitHubUrl(rawUrl: String): Boolean {
        val url = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        if (!url.protocol.equals("https", ignoreCase = true)) return false
        val host = url.host.lowercase(Locale.ROOT)
        return host == "github.com" ||
            host == "api.github.com" ||
            host.endsWith(".github.com") ||
            host.endsWith(".githubusercontent.com")
    }

    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): DownloadState = withContext(Dispatchers.IO) {
        val downloadsDir = File(context.cacheDir, "updates")

        if (!downloadsDir.exists() && !downloadsDir.mkdirs()) {
            return@withContext DownloadState.Error(
                error = UpdateError.DOWNLOAD_FAILED,
                detail = "Updates cache directory unavailable",
            )
        }

        // Clean up any stale APK or temporary files before starting a fresh download.
        cleanOldApks(downloadsDir)

        val safeTag = release.displayVersion
            .replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            .ifBlank { "update" }
        val finalFile = File(downloadsDir, "$APK_PREFIX$safeTag.apk")
        val tempFile = File(downloadsDir, "$APK_PREFIX$safeTag.apk.tmp")

        var connection: HttpURLConnection? = null
        try {
            connection = openConnectionFollowingRedirects(release.downloadUrl)
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                return@withContext DownloadState.Error(
                    error = UpdateError.HTTP_ERROR,
                    detail = "HTTP $responseCode",
                )
            }

            val contentLength = connection.contentLengthLong.takeIf { it > 0L }
                ?: release.apkSizeBytes
            if (contentLength > MAX_APK_SIZE_BYTES) {
                return@withContext DownloadState.Error(
                    error = UpdateError.DOWNLOAD_FAILED,
                    detail = "APK exceeds maximum allowed size",
                )
            }

            var downloadedBytes = 0L
            var lastReportedPercent = -1
            var lastReportTime = 0L

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val bytesRead = input.read(buffer)
                        if (bytesRead == -1) break
                        downloadedBytes += bytesRead
                        if (downloadedBytes > MAX_APK_SIZE_BYTES) {
                            throw IllegalStateException("APK exceeds maximum allowed size")
                        }
                        output.write(buffer, 0, bytesRead)

                        val progress = if (contentLength > 0L) {
                            (downloadedBytes.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val percent = (progress * 100).toInt()
                        val now = System.currentTimeMillis()
                        if (percent != lastReportedPercent || now - lastReportTime >= 150L) {
                            lastReportedPercent = percent
                            lastReportTime = now
                            onProgress(progress, downloadedBytes, contentLength)
                        }
                    }
                    output.flush()
                }
            }

            if (contentLength > 0L && downloadedBytes != contentLength) {
                tempFile.delete()
                return@withContext DownloadState.Error(
                    error = UpdateError.DOWNLOAD_FAILED,
                    detail = "Incomplete download ($downloadedBytes / $contentLength bytes)",
                )
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                try {
                    tempFile.copyTo(finalFile, overwrite = true)
                } catch (e: Exception) {
                    runCatching { finalFile.delete() }
                    throw e
                } finally {
                    tempFile.delete()
                }
            }

            onProgress(1f, downloadedBytes, contentLength.coerceAtLeast(downloadedBytes))
            DownloadState.Verifying(file = finalFile, release = release)
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (_: UnknownHostException) {
            tempFile.delete()
            DownloadState.Error(UpdateError.NO_INTERNET)
        } catch (_: ConnectException) {
            tempFile.delete()
            DownloadState.Error(UpdateError.NO_INTERNET)
        } catch (_: SocketTimeoutException) {
            tempFile.delete()
            DownloadState.Error(UpdateError.NO_INTERNET)
        } catch (e: Exception) {
            tempFile.delete()
            DownloadState.Error(
                error = UpdateError.DOWNLOAD_FAILED,
                detail = e.localizedMessage,
            )
        } finally {
            connection?.disconnect()
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return runCatching {
            context.packageManager.canRequestPackageInstalls()
        }.getOrDefault(false)
    }

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Launches the Android package installer for [apkFile].
     * Returns [InstallApkResult.Launched] if the installer started,
     * [InstallApkResult.MissingPermission] if unknown-sources permission was requested,
     * or [InstallApkResult.Failed] if launching failed for another reason.
     */
    fun installApk(context: Context, apkFile: File): InstallApkResult {
        if (!apkFile.exists()) return InstallApkResult.Failed("APK file not found")

        if (!canRequestPackageInstalls(context)) {
            openInstallPermissionSettings(context)
            return InstallApkResult.MissingPermission
        }

        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallApkResult.Launched
        }.getOrElse { error ->
            InstallApkResult.Failed(error.localizedMessage ?: error.javaClass.simpleName)
        }
    }

    private fun cleanOldApks(downloadsDir: File) {
        downloadsDir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.endsWith(".apk", ignoreCase = true) || file.name.endsWith(".apk.tmp", ignoreCase = true))) {
                runCatching { file.delete() }
            }
        }
    }

    private fun openConnectionFollowingRedirects(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            if (!isAllowedGitHubUrl(currentUrl)) {
                throw SecurityException("Disallowed update URL host or non-HTTPS scheme")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                useCaches = false
                defaultUseCaches = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Pragma", "no-cache")
            }
            val code = conn.responseCode
            if (code in REDIRECT_CODES) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect without Location header")
                }
                val resolved = URL(URL(currentUrl), location).toString()
                if (!isAllowedGitHubUrl(resolved)) {
                    throw SecurityException("Disallowed redirect URL host or non-HTTPS scheme")
                }
                currentUrl = resolved
                redirects++
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

    fun formatFileSize(context: Context, bytes: Long): String {
        if (bytes <= 0L) return ""
        return Formatter.formatShortFileSize(context, bytes)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        val locale = Locale.getDefault()
        return when {
            bytes >= gb -> String.format(locale, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(locale, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(locale, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}
