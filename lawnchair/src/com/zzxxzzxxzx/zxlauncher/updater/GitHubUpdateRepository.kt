package com.zzxxzzxxzx.zxlauncher.updater

import com.android.launcher3.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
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

    suspend fun checkForUpdate(
        includePreReleases: Boolean,
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(RELEASES_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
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
                reader.readText()
            }

            parseReleases(
                jsonText = responseText,
                includePreReleases = includePreReleases,
                currentVersion = currentVersion,
            )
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
            var matchedReleaseObj: JSONObject? = null

            for (i in 0 until releasesArray.length()) {
                val releaseObj = releasesArray.optJSONObject(i) ?: continue
                if (releaseObj.optBoolean("draft", false)) continue
                val isPreRelease = releaseObj.optBoolean("prerelease", false)
                if (!includePreReleases && isPreRelease) continue

                matchedReleaseObj = releaseObj
                break
            }

            if (matchedReleaseObj == null) {
                return UpdateCheckResult.UpToDate(currentVersion = currentVersion)
            }

            val tagName = matchedReleaseObj.optString("tag_name", "").trim()
            val name = matchedReleaseObj.optString("name", "").trim()
            val body = matchedReleaseObj.optString("body", "").trim()
            val isPreRelease = matchedReleaseObj.optBoolean("prerelease", false)
            val publishedAt = matchedReleaseObj.optString("published_at", "").trim()
            val htmlUrl = matchedReleaseObj.optString("html_url", "").trim()

            if (!VersionComparator.isNewerVersion(currentVersion, tagName, name)) {
                return UpdateCheckResult.UpToDate(
                    currentVersion = currentVersion,
                    latestTag = tagName.ifBlank { name },
                )
            }

            val assets = matchedReleaseObj.optJSONArray("assets")
            val apkAsset = findApkAsset(assets)
                ?: return UpdateCheckResult.Error(UpdateError.NO_APK_FOUND)

            val apkName = apkAsset.optString("name", "ZX-Launcher.apk").trim()
            val downloadUrl = apkAsset.optString("browser_download_url", "").trim()
            val apkSize = apkAsset.optLong("size", 0L).coerceAtLeast(0L)

            if (downloadUrl.isBlank()) {
                return UpdateCheckResult.Error(UpdateError.NO_APK_FOUND)
            }

            UpdateCheckResult.UpdateAvailable(
                currentVersion = currentVersion,
                release = ReleaseInfo(
                    tagName = tagName,
                    name = name.ifBlank { tagName },
                    body = body,
                    isPreRelease = isPreRelease,
                    apkName = apkName,
                    downloadUrl = downloadUrl,
                    apkSizeBytes = apkSize,
                    publishedAt = publishedAt,
                    htmlUrl = htmlUrl,
                ),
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
            if (assetName.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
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
