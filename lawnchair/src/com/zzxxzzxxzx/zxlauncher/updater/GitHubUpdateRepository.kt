package com.zzxxzzxxzx.zxlauncher.updater

import com.android.launcher3.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object GitHubUpdateRepository {

    private const val RELEASES_API_URL =
        "https://api.github.com/repos/zzxxzzxxzx/ZX-Launcher/releases?per_page=20"
    private const val USER_AGENT = "ZX-Launcher"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_RESPONSE_CHARS = 4 * 1024 * 1024

    suspend fun checkForUpdate(
        includePreReleases: Boolean,
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(RELEASES_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                defaultUseCaches = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Pragma", "no-cache")
            }

            val responseCode = connection.responseCode
            if (responseCode == 403 || responseCode == 429) {
                val remaining = connection.getHeaderField("X-RateLimit-Remaining")
                if (responseCode == 429 || remaining == "0") {
                    return@withContext UpdateCheckResult.Error(UpdateError.RATE_LIMITED)
                }
            }

            if (responseCode !in 200..299) {
                return@withContext UpdateCheckResult.Error(
                    error = UpdateError.HTTP_ERROR,
                    detail = "HTTP $responseCode",
                )
            }

            val responseText = BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                val sb = StringBuilder()
                val buf = CharArray(8192)
                var total = 0
                while (true) {
                    val read = reader.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_RESPONSE_CHARS) {
                        throw IllegalStateException("GitHub releases response too large")
                    }
                    sb.append(buf, 0, read)
                }
                sb.toString()
            }

            parseReleases(
                jsonText = responseText,
                includePreReleases = includePreReleases,
                currentVersion = currentVersion,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Error(UpdateError.NO_INTERNET)
        } catch (_: ConnectException) {
            UpdateCheckResult.Error(UpdateError.NO_INTERNET)
        } catch (_: SocketTimeoutException) {
            UpdateCheckResult.Error(UpdateError.NO_INTERNET)
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                error = UpdateError.UNKNOWN,
                detail = e.localizedMessage,
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseReleases(
        jsonText: String,
        includePreReleases: Boolean,
        currentVersion: String,
    ): UpdateCheckResult {
        return try {
            val releasesArray = JSONArray(jsonText)
            var latestEligibleTag: String? = null
            var bestNewerRelease: ReleaseInfo? = null
            var foundNewerWithoutApk = false

            for (i in 0 until releasesArray.length()) {
                val releaseObj = releasesArray.optJSONObject(i) ?: continue
                if (releaseObj.optBoolean("draft", false)) continue
                val isPreRelease = releaseObj.optBoolean("prerelease", false)
                if (!includePreReleases && isPreRelease) continue

                val tagName = releaseObj.optString("tag_name", "").trim()
                val name = releaseObj.optString("name", "").trim()
                if (latestEligibleTag == null) {
                    latestEligibleTag = tagName.ifBlank { name }
                }

                if (!VersionComparator.isNewerVersion(
                        currentVersion = currentVersion,
                        remoteTag = tagName,
                        remoteName = name,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        isRemotePreRelease = isPreRelease,
                    )
                ) {
                    continue
                }

                val assets = releaseObj.optJSONArray("assets")
                val apkAsset = findApkAsset(assets)
                val downloadUrl = apkAsset?.optString("browser_download_url", "")?.trim().orEmpty()
                if (apkAsset == null || downloadUrl.isBlank() || !ApkDownloadInstaller.isAllowedGitHubUrl(downloadUrl)) {
                    foundNewerWithoutApk = true
                    continue
                }

                val candidate = ReleaseInfo(
                    tagName = tagName,
                    name = name.ifBlank { tagName },
                    body = releaseObj.optString("body", "").trim(),
                    isPreRelease = isPreRelease,
                    apkName = apkAsset.optString("name", "ZX-Launcher.apk").trim(),
                    downloadUrl = downloadUrl,
                    apkSizeBytes = apkAsset.optLong("size", 0L).coerceAtLeast(0L),
                    publishedAt = releaseObj.optString("published_at", "").trim(),
                    htmlUrl = releaseObj.optString("html_url", "").trim(),
                )

                val currentBest = bestNewerRelease
                if (currentBest == null ||
                    VersionComparator.compareRemoteReleases(
                        candidate.tagName,
                        candidate.name,
                        currentBest.tagName,
                        currentBest.name,
                    ) > 0
                ) {
                    bestNewerRelease = candidate
                }
            }

            if (bestNewerRelease != null) {
                return UpdateCheckResult.UpdateAvailable(
                    currentVersion = currentVersion,
                    release = bestNewerRelease,
                )
            }

            if (foundNewerWithoutApk) {
                return UpdateCheckResult.Error(UpdateError.NO_APK_FOUND)
            }

            UpdateCheckResult.UpToDate(
                currentVersion = currentVersion,
                latestTag = latestEligibleTag,
            )
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                error = UpdateError.PARSE_ERROR,
                detail = e.localizedMessage,
            )
        }
    }

    private fun findApkAsset(assets: JSONArray?): JSONObject? {
        if (assets == null) return null
        var fallbackApk: JSONObject? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val assetName = asset.optString("name", "").trim()
            val url = asset.optString("browser_download_url", "").trim()
            if (assetName.endsWith(".apk", ignoreCase = true) && ApkDownloadInstaller.isAllowedGitHubUrl(url)) {
                if (assetName.contains("zx", ignoreCase = true)) {
                    return asset
                }
                if (fallbackApk == null) {
                    fallbackApk = asset
                }
            }
        }
        return fallbackApk
    }
}
