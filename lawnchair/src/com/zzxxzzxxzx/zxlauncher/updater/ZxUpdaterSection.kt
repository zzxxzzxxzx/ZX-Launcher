package com.zzxxzzxxzx.zxlauncher.updater

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.rememberIsHighContrastEnabled
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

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

    M3PreferenceGroup(
        heading = stringResource(id = R.string.zx_updater_section_title),
        entranceIndex = 1,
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

        M3GroupDivider()

        // 2. Include Pre-releases switch
        M3SwitchPreference(
            title = stringResource(id = R.string.zx_updater_include_prereleases_title),
            summary = stringResource(id = R.string.zx_updater_include_prereleases_desc),
            checked = uiState.includePreReleases,
            onCheckedChange = { enabled ->
                viewModel.setIncludePreReleases(enabled)
            },
        )

        M3GroupDivider()

        // 3. Update Notifications switch
        M3SwitchPreference(
            title = stringResource(id = R.string.zx_updater_notifications_title),
            summary = stringResource(id = R.string.zx_updater_notifications_desc),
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CheckUpdatesRow(
    isChecking: Boolean,
    checkResult: UpdateCheckResult?,
    onClick: () -> Unit,
) {
    val highContrast = rememberIsHighContrastEnabled()
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val availableRelease = (checkResult as? UpdateCheckResult.UpdateAvailable)?.release
    val importance = remember(availableRelease) {
        availableRelease?.let { ReleaseNotesParser.detectImportance(it) }
    }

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
        checkResult is UpdateCheckResult.Error -> resolveErrorMessage(checkResult.error, null)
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
            .defaultMinSize(minHeight = 64.dp)
            .expressivePressScale(
                interactionSource = interactionSource,
                enabled = !isChecking && expressiveEnabled,
            )
            .clickable(
                enabled = !isChecking,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        M3TonalIconContainer(
            icon = Icons.Rounded.SystemUpdate,
            emphasized = checkResult is UpdateCheckResult.UpdateAvailable || isChecking,
            pressed = isPressed && !isChecking,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(id = R.string.zx_updater_check_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = statusColor,
            )
            if (importance != null && !isChecking) {
                Spacer(modifier = Modifier.height(6.dp))
                UpdateImportanceBadge(
                    importance = importance,
                    highContrast = highContrast,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        val statusKey = when {
            isChecking -> "checking"
            checkResult is UpdateCheckResult.UpdateAvailable -> "available"
            checkResult is UpdateCheckResult.UpToDate -> "uptodate"
            checkResult is UpdateCheckResult.Error -> "error"
            else -> "idle"
        }
        AnimatedContent(
            targetState = statusKey,
            transitionSpec = {
                ZXMotionSpecs.expressiveScaleFadeTransform(
                    enabled = expressiveEnabled,
                    durationScale = durationScale,
                )
            },
            label = "updater_status_icon",
        ) { key ->
            when (key) {
                "checking" -> {
                    ContainedLoadingIndicator(
                        modifier = Modifier.size(32.dp),
                    )
                }
                "available" -> {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(id = R.string.zx_updater_action_download),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                "uptodate" -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = stringResource(id = R.string.zx_updater_status_up_to_date_cd),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                "error" -> {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = stringResource(id = R.string.zx_updater_error_generic),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = stringResource(id = R.string.zx_updater_check_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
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
        com.zzxxzzxxzx.zxlauncher.ui.m3.M3Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    val highContrast = rememberIsHighContrastEnabled()
    val isBusy = downloadState is DownloadState.Downloading || downloadState is DownloadState.Verifying
    val formattedSize = remember(release.apkSizeBytes) {
        ApkDownloadInstaller.formatFileSize(release.apkSizeBytes)
    }
    val formattedDate = remember(release.publishedAt) {
        ReleaseNotesParser.formatPublishedDate(release.publishedAt)
    }
    val importance = remember(release) {
        ReleaseNotesParser.detectImportance(release)
    }
    val parsedNotes = remember(release.body) {
        ReleaseNotesParser.parse(release.body)
    }

    AlertDialog(
        onDismissRequest = {
            if (!isBusy) onDismiss()
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.zx_updater_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                UpdateImportanceBadge(
                    importance = importance,
                    highContrast = highContrast,
                )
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

                if (formattedSize.isNotBlank() || formattedDate.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (formattedSize.isNotBlank()) {
                            ReleaseMetaChip(
                                icon = Icons.Rounded.Storage,
                                text = stringResource(id = R.string.zx_updater_file_size, formattedSize),
                                highContrast = highContrast,
                            )
                        }
                        if (formattedDate.isNotBlank()) {
                            ReleaseMetaChip(
                                icon = Icons.Rounded.CalendarToday,
                                text = stringResource(id = R.string.zx_updater_release_date, formattedDate),
                                highContrast = highContrast,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(
                    color = if (highContrast) {
                        MaterialTheme.colorScheme.outline
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(id = R.string.zx_updater_release_notes_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (parsedNotes.isEmpty) {
                        Text(
                            text = stringResource(id = R.string.zx_updater_no_release_notes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (parsedNotes.hasStructuredSections) {
                        if (parsedNotes.added.isNotEmpty()) {
                            ReleaseNotesCategoryBlock(
                                title = stringResource(id = R.string.zx_updater_notes_added),
                                icon = Icons.Rounded.AddCircleOutline,
                                accentColor = MaterialTheme.colorScheme.primary,
                                items = parsedNotes.added,
                            )
                        }
                        if (parsedNotes.improved.isNotEmpty()) {
                            ReleaseNotesCategoryBlock(
                                title = stringResource(id = R.string.zx_updater_notes_improved),
                                icon = Icons.Rounded.AutoAwesome,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                items = parsedNotes.improved,
                            )
                        }
                        if (parsedNotes.fixed.isNotEmpty()) {
                            ReleaseNotesCategoryBlock(
                                title = stringResource(id = R.string.zx_updater_notes_fixed),
                                icon = Icons.Rounded.BugReport,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                items = parsedNotes.fixed,
                            )
                        }
                        if (parsedNotes.other.isNotEmpty()) {
                            ReleaseNotesBulletList(items = parsedNotes.other)
                        }
                    } else {
                        ReleaseNotesBulletList(items = parsedNotes.other)
                    }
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

                    is DownloadState.Verifying -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(id = R.string.zx_updater_verifying_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    is DownloadState.Downloaded -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = highContrastBorderStroke(
                                enabled = highContrast,
                                color = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = stringResource(id = R.string.zx_updater_verified_badge),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(id = R.string.zx_updater_verified_status),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    val shortHash = downloadState.verification.shortSha256
                                    if (shortHash.isNotEmpty()) {
                                        Text(
                                            text = stringResource(id = R.string.zx_updater_verified_sha256, shortHash),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                            }
                        }

                        if (needsInstallPermission) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(id = R.string.zx_updater_install_permission_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    is DownloadState.Error -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = highContrastBorderStroke(
                                enabled = highContrast,
                                color = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (downloadState.error == UpdateError.VERIFICATION_FAILED) {
                                        Icons.Rounded.GppBad
                                    } else {
                                        Icons.Rounded.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = resolveErrorMessage(
                                        downloadState.error,
                                        downloadState.verificationFailure,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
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
                is DownloadState.Verifying -> {
                    TextButton(onClick = {}, enabled = false) {
                        Text(text = stringResource(id = R.string.zx_updater_verifying_short))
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
            if (!isBusy) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(id = R.string.zx_updater_action_close))
                }
            }
        },
    )
}

@Composable
private fun UpdateImportanceBadge(
    importance: UpdateImportance,
    highContrast: Boolean,
) {
    val (labelRes, containerColor, contentColor) = when (importance) {
        UpdateImportance.RECOMMENDED -> Triple(
            R.string.zx_updater_badge_recommended,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        UpdateImportance.CRITICAL_FIX -> Triple(
            R.string.zx_updater_badge_critical_fix,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
        UpdateImportance.PRE_RELEASE -> Triple(
            R.string.zx_updater_prerelease_badge,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        border = highContrastBorderStroke(enabled = highContrast, color = contentColor),
    ) {
        Text(
            text = stringResource(id = labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ReleaseMetaChip(
    icon: ImageVector,
    text: String,
    highContrast: Boolean,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(10.dp),
        border = highContrastBorderStroke(enabled = highContrast),
    ) {
        Row(
            modifier = Modifier
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReleaseNotesCategoryBlock(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    items: List<String>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
            )
        }
        ReleaseNotesBulletList(items = items)
    }
}

@Composable
private fun ReleaseNotesBulletList(items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun resolveErrorMessage(
    error: UpdateError,
    verificationFailure: ApkVerificationFailure?,
): String {
    return when (error) {
        UpdateError.NO_INTERNET -> stringResource(id = R.string.zx_updater_error_no_internet)
        UpdateError.RATE_LIMITED -> stringResource(id = R.string.zx_updater_error_rate_limit)
        UpdateError.NO_APK_FOUND -> stringResource(id = R.string.zx_updater_error_no_apk)
        UpdateError.DOWNLOAD_FAILED -> stringResource(id = R.string.zx_updater_error_download_failed)
        UpdateError.VERIFICATION_FAILED -> when (verificationFailure) {
            ApkVerificationFailure.PACKAGE_MISMATCH ->
                stringResource(id = R.string.zx_updater_verify_error_package_mismatch)
            ApkVerificationFailure.SIGNATURE_MISMATCH,
            ApkVerificationFailure.SIGNATURE_MISSING,
            -> stringResource(id = R.string.zx_updater_verify_error_signature)
            ApkVerificationFailure.VERSION_DOWNGRADE ->
                stringResource(id = R.string.zx_updater_verify_error_version)
            else -> stringResource(id = R.string.zx_updater_verify_error_corrupt)
        }
        UpdateError.HTTP_ERROR,
        UpdateError.PARSE_ERROR,
        UpdateError.UNKNOWN,
        -> stringResource(id = R.string.zx_updater_error_generic)
    }
}
