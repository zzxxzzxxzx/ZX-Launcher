package com.zzxxzzxxzx.zxlauncher.updater

import androidx.annotation.Keep
import java.io.File

@Keep
data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val body: String,
    val isPreRelease: Boolean,
    val apkName: String,
    val downloadUrl: String,
    val apkSizeBytes: Long,
    val publishedAt: String,
    val htmlUrl: String,
) {
    val displayVersion: String
        get() = tagName.ifBlank { name }
}

enum class UpdateError {
    NO_INTERNET,
    RATE_LIMITED,
    NO_APK_FOUND,
    HTTP_ERROR,
    PARSE_ERROR,
    DOWNLOAD_FAILED,
    UNKNOWN,
}

sealed interface UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val latestTag: String? = null,
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val currentVersion: String,
        val release: ReleaseInfo,
    ) : UpdateCheckResult

    data class Error(
        val error: UpdateError,
        val detail: String? = null,
    ) : UpdateCheckResult
}

sealed interface DownloadState {
    data object Idle : DownloadState

    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : DownloadState

    data class Downloaded(
        val file: File,
        val release: ReleaseInfo,
    ) : DownloadState

    data class Error(
        val error: UpdateError,
        val detail: String? = null,
    ) : DownloadState
}

sealed interface InstallApkResult {
    data object Launched : InstallApkResult
    data object MissingPermission : InstallApkResult
    data class Failed(val detail: String? = null) : InstallApkResult
}

data class UpdaterUiState(
    val currentVersion: String = "",
    val includePreReleases: Boolean = true,
    val notificationsEnabled: Boolean = false,
    val isChecking: Boolean = false,
    val checkResult: UpdateCheckResult? = null,
    val downloadState: DownloadState = DownloadState.Idle,
    val showUpdateDialog: Boolean = false,
    val needsInstallPermission: Boolean = false,
    val lastCheckedMillis: Long = 0L,
)
