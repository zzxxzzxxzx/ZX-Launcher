package com.zzxxzzxxzx.zxlauncher.updater

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import com.android.launcher3.R

@Composable
fun ZxUpdaterSection(
    modifier: Modifier = Modifier,
    viewModel: ZxUpdaterViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.setNotificationsEnabled(true)
        } else {
            viewModel.setNotificationsEnabled(false)
            Toast.makeText(
                context,
                R.string.zx_updater_notification_permission_denied,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    if (uiState.showUpdateDialog) {
        val available = uiState.checkResult as? UpdateCheckResult.UpdateAvailable
        if (available != null) {
            ZxUpdateReleaseDialog(
                currentVersion = available.currentVersion,
                release = available.release,
                downloadState = uiState.downloadState,
                needsInstallPermission = uiState.needsInstallPermission,
                onDownload = { viewModel.startDownload() },
                onCancelDownload = { viewModel.cancelDownload() },
                onInstall = { viewModel.installDownloadedApk() },
                onDismiss = { viewModel.dismissUpdateDialog() },
            )
        }
    }

    PreferenceGroup(
        heading = stringResource(id = R.string.zx_updater_section_title),
        modifier = modifier,
    ) {
        // 1. Check for Updates row
        CheckUpdatesRow(
            isChecking = uiState.isChecking,
            checkResult = uiState.checkResult,
            onClick = {
                if (uiState.checkResult is UpdateCheckResult.UpdateAvailable && !uiState.isChecking) {
                    viewModel.openUpdateDialog()
                } else {
                    viewModel.checkForUpdates()
                }
            },
        )

        // 2. Include Pre-releases switch
        UpdaterSwitchRow(
            title = stringResource(id = R.string.zx_updater_include_prereleases_title),
            subtitle = stringResource(id = R.string.zx_updater_include_prereleases_desc),
            checked = uiState.includePreReleases,
            onCheckedChange = { enabled ->
                viewModel.setIncludePreReleases(enabled)
            },
        )

        // 3. Update Notifications switch
        UpdaterSwitchRow(
            title = stringResource(id = R.string.zx_updater_notifications_title),
            subtitle = stringResource(id = R.string.zx_updater_notifications_desc),
            checked = uiState.notificationsEnabled,
            onCheckedChange = { enabled ->
                if (!enabled) {
                    viewModel.setNotificationsEnabled(false)
                } else if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !UpdateNotificationHelper.hasNotificationPermission(context)
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.setNotificationsEnabled(true)
                }
            },
        )
    }
}

@Composable
private fun CheckUpdatesRow(
    isChecking: Boolean,
    checkResult: UpdateCheckResult?,
    onClick: () -> Unit,
) {
    val statusText = when {
        isChecking -> stringResource(id = R.string.zx_updater_status_checking)
        checkResult is UpdateCheckResult.UpToDate -> stringResource(
            id = R.string.zx_updater_status_up_to_date,
            checkResult.currentVersion,
        )
        checkResult is UpdateCheckResult.UpdateAvailable -> stringResource(
            id = R.string.zx_updater_status_available,
            checkResult.release.displayVersion,
        )
        checkResult is UpdateCheckResult.Error -> resolveErrorMessage(checkResult.error)
        else -> stringResource(id = R.string.zx_updater_check_desc)
    }

    val statusColor = when {
        isChecking -> MaterialTheme.colorScheme.onSurfaceVariant
        checkResult is UpdateCheckResult.UpdateAvailable -> MaterialTheme.colorScheme.primary
        checkResult is UpdateCheckResult.Error -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isChecking, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(id = R.string.zx_updater_check_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = statusColor,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        when {
            isChecking -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            checkResult is UpdateCheckResult.UpdateAvailable -> {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            checkResult is UpdateCheckResult.UpToDate -> {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            checkResult is UpdateCheckResult.Error -> {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpdaterSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun ZxUpdateReleaseDialog(
    currentVersion: String,
    release: ReleaseInfo,
    downloadState: DownloadState,
    needsInstallPermission: Boolean,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDownloading = downloadState is DownloadState.Downloading
    val formattedSize = ApkDownloadInstaller.formatFileSize(release.apkSizeBytes)

    AlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(id = R.string.zx_updater_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (release.isPreRelease) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = stringResource(id = R.string.zx_updater_prerelease_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        id = R.string.zx_updater_version_comparison,
                        currentVersion,
                        release.displayVersion,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )

                if (formattedSize.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(id = R.string.zx_updater_file_size, formattedSize),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(id = R.string.zx_updater_release_notes_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = release.body.ifBlank {
                            stringResource(id = R.string.zx_updater_no_release_notes)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                when (downloadState) {
                    is DownloadState.Downloading -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        val percent = (downloadState.progress * 100).toInt().coerceIn(0, 100)
                        if (downloadState.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { downloadState.progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(id = R.string.zx_updater_downloading_label),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$percent%",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    is DownloadState.Downloaded -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (needsInstallPermission) {
                                stringResource(id = R.string.zx_updater_install_permission_hint)
                            } else {
                                stringResource(id = R.string.zx_updater_download_complete)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (needsInstallPermission) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }

                    is DownloadState.Error -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = resolveErrorMessage(downloadState.error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    DownloadState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is DownloadState.Downloaded -> {
                    Button(onClick = onInstall) {
                        Text(text = stringResource(id = R.string.zx_updater_action_install))
                    }
                }
                is DownloadState.Downloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text(text = stringResource(id = R.string.zx_updater_action_cancel))
                    }
                }
                is DownloadState.Error -> {
                    Button(onClick = onDownload) {
                        Text(text = stringResource(id = R.string.zx_updater_action_retry))
                    }
                }
                DownloadState.Idle -> {
                    Button(onClick = onDownload) {
                        Text(text = stringResource(id = R.string.zx_updater_action_download))
                    }
                }
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(id = R.string.zx_updater_action_close))
                }
            }
        },
    )
}

@Composable
private fun resolveErrorMessage(error: UpdateError): String {
    return when (error) {
        UpdateError.NO_INTERNET -> stringResource(id = R.string.zx_updater_error_no_internet)
        UpdateError.RATE_LIMITED -> stringResource(id = R.string.zx_updater_error_rate_limit)
        UpdateError.NO_APK_FOUND -> stringResource(id = R.string.zx_updater_error_no_apk)
        UpdateError.DOWNLOAD_FAILED -> stringResource(id = R.string.zx_updater_error_download_failed)
        UpdateError.HTTP_ERROR,
        UpdateError.PARSE_ERROR,
        UpdateError.UNKNOWN,
        -> stringResource(id = R.string.zx_updater_error_generic)
    }
}
