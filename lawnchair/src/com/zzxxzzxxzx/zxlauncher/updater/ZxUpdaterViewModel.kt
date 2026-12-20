package com.zzxxzzxxzx.zxlauncher.updater

import android.app.Application
import androidx.annotation.Keep
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.launcher3.BuildConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Keep
class ZxUpdaterViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext

    private val _uiState = MutableStateFlow(
        UpdaterUiState(
            currentVersion = BuildConfig.VERSION_NAME,
            includePreReleases = UpdatePreferences.getIncludePreReleases(appContext),
            notificationsEnabled = UpdatePreferences.isNotificationsEnabled(appContext),
            lastCheckedMillis = UpdatePreferences.getLastCheckedMillis(appContext),
        ),
    )
    val uiState: StateFlow<UpdaterUiState> = _uiState.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    fun checkForUpdates() {
        if (_uiState.value.isChecking) return
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isChecking = true,
                    needsInstallPermission = false,
                )
            }

            val includePre = _uiState.value.includePreReleases
            val result = GitHubUpdateRepository.checkForUpdate(
                includePreReleases = includePre,
                currentVersion = BuildConfig.VERSION_NAME,
            )
            val checkedAt = System.currentTimeMillis()
            UpdatePreferences.setLastCheckedMillis(appContext, checkedAt)

            if (result is UpdateCheckResult.UpdateAvailable) {
                UpdateNotificationHelper.cancelNotification(appContext)
            }

            _uiState.update { current ->
                val resetDownload = current.downloadState !is DownloadState.Downloading &&
                    current.downloadState !is DownloadState.Verifying
                current.copy(
                    isChecking = false,
                    checkResult = result,
                    lastCheckedMillis = checkedAt,
                    showUpdateDialog = result is UpdateCheckResult.UpdateAvailable,
                    downloadState = if (resetDownload) DownloadState.Idle else current.downloadState,
                )
            }
        }
    }

    fun openUpdateDialog() {
        if (_uiState.value.checkResult is UpdateCheckResult.UpdateAvailable) {
            _uiState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update {
            it.copy(
                showUpdateDialog = false,
                needsInstallPermission = false,
            )
        }
    }

    fun startDownload() {
        val available = _uiState.value.checkResult as? UpdateCheckResult.UpdateAvailable ?: return
        val activeState = _uiState.value.downloadState
        if (activeState is DownloadState.Downloading || activeState is DownloadState.Verifying) return

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadState = DownloadState.Downloading(
                        progress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = available.release.apkSizeBytes,
                    ),
                    needsInstallPermission = false,
                )
            }

            val downloadResult = ApkDownloadInstaller.downloadApk(
                context = appContext,
                release = available.release,
                onProgress = { progress, downloaded, total ->
                    _uiState.update {
                        it.copy(
                            downloadState = DownloadState.Downloading(
                                progress = progress,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                            ),
                        )
                    }
                },
            )

            if (downloadResult is DownloadState.Verifying) {
                _uiState.update { it.copy(downloadState = downloadResult) }
                val verification = ApkVerifier.verifyApk(
                    context = appContext,
                    apkFile = downloadResult.file,
                )
                if (verification.isValid) {
                    _uiState.update {
                        it.copy(
                            downloadState = DownloadState.Downloaded(
                                file = downloadResult.file,
                                release = downloadResult.release,
                                verification = verification,
                            ),
                        )
                    }
                } else {
                    runCatching {
                        if (downloadResult.file.exists()) {
                            downloadResult.file.delete()
                        }
                    }
                    _uiState.update {
                        it.copy(
                            downloadState = DownloadState.Error(
                                error = UpdateError.VERIFICATION_FAILED,
                                verificationFailure = verification.failureReason,
                            ),
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(downloadState = downloadResult) }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update { it.copy(downloadState = DownloadState.Idle) }
    }

    fun installDownloadedApk() {
        val downloaded = _uiState.value.downloadState as? DownloadState.Downloaded ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(downloadState = DownloadState.Verifying(file = downloaded.file, release = downloaded.release))
            }
            val verification = ApkVerifier.verifyApk(appContext, downloaded.file)
            if (!verification.isValid) {
                runCatching {
                    if (downloaded.file.exists()) {
                        downloaded.file.delete()
                    }
                }
                _uiState.update {
                    it.copy(
                        needsInstallPermission = false,
                        downloadState = DownloadState.Error(
                            error = UpdateError.VERIFICATION_FAILED,
                            verificationFailure = verification.failureReason,
                        ),
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    downloadState = DownloadState.Downloaded(
                        file = downloaded.file,
                        release = downloaded.release,
                        verification = verification,
                    ),
                )
            }

            when (val result = ApkDownloadInstaller.installApk(appContext, downloaded.file)) {
                InstallApkResult.Launched -> {
                    _uiState.update { it.copy(needsInstallPermission = false) }
                }
                InstallApkResult.MissingPermission -> {
                    _uiState.update { it.copy(needsInstallPermission = true) }
                }
                is InstallApkResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            needsInstallPermission = false,
                            downloadState = DownloadState.Error(
                                error = UpdateError.DOWNLOAD_FAILED,
                                detail = result.detail,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun setIncludePreReleases(enabled: Boolean) {
        UpdatePreferences.setIncludePreReleases(appContext, enabled)
        _uiState.update { it.copy(includePreReleases = enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        UpdatePreferences.setNotificationsEnabled(appContext, enabled)
        if (enabled) {
            UpdateCheckScheduler.schedule(appContext)
        } else {
            UpdateCheckScheduler.cancel(appContext)
            UpdateNotificationHelper.cancelNotification(appContext)
        }
        _uiState.update { it.copy(notificationsEnabled = enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        checkJob?.cancel()
        downloadJob?.cancel()
    }
}
