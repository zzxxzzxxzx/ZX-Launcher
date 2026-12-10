package com.zzxxzzxxzx.zxlauncher.updater

import androidx.annotation.Keep
import java.io.File

@Keep
enum class UpdateImportance {
    RECOMMENDED,
    CRITICAL_FIX,
    PRE_RELEASE,
}

@Keep
data class ParsedReleaseNotes(
    val added: List<String> = emptyList(),
    val improved: List<String> = emptyList(),
    val fixed: List<String> = emptyList(),
    val other: List<String> = emptyList(),
) {
    val hasStructuredSections: Boolean
        get() = added.isNotEmpty() || improved.isNotEmpty() || fixed.isNotEmpty()

    val isEmpty: Boolean
        get() = !hasStructuredSections && other.isEmpty()
}

@Keep
enum class ApkVerificationFailure {
    FILE_MISSING,
    ARCHIVE_CORRUPT,
    PACKAGE_MISMATCH,
    VERSION_DOWNGRADE,
    SIGNATURE_MISSING,
    SIGNATURE_MISMATCH,
    DIGEST_ERROR,
}

@Keep
data class ApkVerificationResult(
    val isValid: Boolean,
    val packageName: String? = null,
    val versionName: String? = null,
    val versionCode: Long = 0L,
    val sha256Digest: String? = null,
    val signingCertSha256: String? = null,
    val failureReason: ApkVerificationFailure? = null,
) {
    val shortSha256: String
        get() {
            val digest = sha256Digest ?: return ""
            return if (digest.length >= 16) {
                "${digest.take(8)}…${digest.takeLast(8)}"
            } else {
                digest
            }
        }
}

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

@Keep
enum class UpdateError {
    NO_INTERNET,
    RATE_LIMITED,
    NO_APK_FOUND,
    HTTP_ERROR,
    PARSE_ERROR,
    DOWNLOAD_FAILED,
    VERIFICATION_FAILED,
    UNKNOWN,
}

@Keep
sealed interface UpdateCheckResult {
    @Keep
    data class UpToDate(
        val currentVersion: String,
        val latestTag: String? = null,
    ) : UpdateCheckResult

    @Keep
    data class UpdateAvailable(
        val currentVersion: String,
        val release: ReleaseInfo,
    ) : UpdateCheckResult

    @Keep
    data class Error(
        val error: UpdateError,
        val detail: String? = null,
    ) : UpdateCheckResult
}

@Keep
sealed interface DownloadState {
    @Keep
    data object Idle : DownloadState

    @Keep
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : DownloadState

    @Keep
    data class Verifying(
        val file: File,
        val release: ReleaseInfo,
    ) : DownloadState

    @Keep
    data class Downloaded(
        val file: File,
        val release: ReleaseInfo,
        val verification: ApkVerificationResult,
    ) : DownloadState

    @Keep
    data class Error(
        val error: UpdateError,
        val detail: String? = null,
        val verificationFailure: ApkVerificationFailure? = null,
    ) : DownloadState
}

@Keep
sealed interface InstallApkResult {
    @Keep
    data object Launched : InstallApkResult

    @Keep
    data object MissingPermission : InstallApkResult

    @Keep
    data class Failed(val detail: String? = null) : InstallApkResult
}

@Keep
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
