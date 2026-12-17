package com.zzxxzzxxzx.zxlauncher.privacy

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.AppDrawerHiddenApps
import app.lawnchair.ui.preferences.navigation.AppLock
import app.lawnchair.ui.preferences.navigation.HiddenSpaceSettings
import app.lawnchair.ui.preferences.navigation.MediaNotifySettings
import app.lawnchair.ui.preferences.navigation.NotificationVault
import app.lawnchair.ui.preferences.navigation.PermissionAudit
import app.lawnchair.ui.preferences.navigation.ProtectedApps
import app.lawnchair.ui.preferences.navigation.SecurityLog
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.media_notify.MediaNotifyStorage
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen

@Composable
fun PrivacySecurityPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val resources = context.resources
    val prefs2 = preferenceManager2()
    val hiddenApps = prefs2.hiddenApps.getAdapter().state.value
    val lockedApps = prefs2.lockedApps.getAdapter().state.value

    LaunchedEffect(Unit) {
        HiddenSpaceStorage.ensureLoaded(context)
        MediaNotifyStorage.ensureLoaded(context)
        SecurityLogStorage.ensureLoaded(context)
    }

    val hiddenSpaceConfig by HiddenSpaceStorage.state.collectAsState()
    val mediaNotifyState by MediaNotifyStorage.state.collectAsState()
    val securityEntries by SecurityLogStorage.entries.collectAsState()
    val unreadSecurityAlerts = securityEntries.count {
        it.unread && it.source != SecurityEventSource.PANIC_LOCK
    }

    val totalProtectedApps = (
        lockedApps +
            hiddenSpaceConfig.hiddenPackages +
            mediaNotifyState.settings.protectedNotificationPackages
        ).size

    M3SettingsColumnScreen(
        title = stringResource(id = R.string.privacy_security_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        M3PreferenceGroup(heading = stringResource(id = R.string.protected_apps_section)) {
            M3PreferenceItem(
                title = stringResource(id = R.string.protected_apps_title),
                summary = if (totalProtectedApps > 0) {
                    stringResource(id = R.string.protected_apps_summary_count, totalProtectedApps)
                } else {
                    stringResource(id = R.string.protected_apps_description)
                },
                icon = Icons.Rounded.Shield,
                emphasizedIcon = totalProtectedApps > 0,
                onClick = { navController.navigate(ProtectedApps) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(id = R.string.zx_notif_vault_title),
                summary = if (mediaNotifyState.entries.isNotEmpty()) {
                    stringResource(id = R.string.zx_notif_vault_count_summary, mediaNotifyState.entries.size)
                } else {
                    stringResource(id = R.string.zx_notif_vault_description)
                },
                icon = Icons.Rounded.NotificationsOff,
                onClick = { navController.navigate(NotificationVault) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(id = R.string.protected_apps_secret_decoy_title),
                summary = if (hiddenSpaceConfig.hiddenPackages.isNotEmpty()) {
                    resources.getQuantityString(
                        R.plurals.apps_count,
                        hiddenSpaceConfig.hiddenPackages.size,
                        hiddenSpaceConfig.hiddenPackages.size,
                    )
                } else {
                    stringResource(id = R.string.zx_hidden_space_description)
                },
                icon = Icons.Rounded.Key,
                onClick = { navController.navigate(HiddenSpaceSettings) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(id = R.string.privacy_audit_title),
                summary = stringResource(id = R.string.privacy_audit_description),
                icon = Icons.Rounded.Security,
                onClick = { navController.navigate(PermissionAudit) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(id = R.string.zx_security_log_title),
                summary = if (unreadSecurityAlerts > 0) {
                    stringResource(id = R.string.zx_security_log_unread_banner, unreadSecurityAlerts)
                } else {
                    stringResource(id = R.string.zx_security_log_description)
                },
                icon = Icons.Rounded.GppGood,
                emphasizedIcon = unreadSecurityAlerts > 0,
                onClick = { navController.navigate(SecurityLog) },
            )
        }

        M3PreferenceGroup(heading = stringResource(id = R.string.privacy_security_apps_section)) {
            M3PreferenceItem(
                title = stringResource(id = R.string.app_lock_label),
                summary = if (lockedApps.isNotEmpty()) {
                    resources.getQuantityString(R.plurals.apps_count, lockedApps.size, lockedApps.size)
                } else {
                    stringResource(id = R.string.app_lock_description)
                },
                icon = Icons.Rounded.Lock,
                onClick = { navController.navigate(AppLock) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(id = R.string.hidden_apps_label),
                summary = if (hiddenApps.isEmpty()) {
                    stringResource(id = R.string.hidden_apps_summary)
                } else {
                    resources.getQuantityString(R.plurals.apps_count, hiddenApps.size, hiddenApps.size)
                },
                icon = Icons.Rounded.VisibilityOff,
                onClick = { navController.navigate(AppDrawerHiddenApps) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(id = R.string.zx_media_notify_title),
                summary = if (mediaNotifyState.settings.notificationVaultEnabled) {
                    stringResource(id = R.string.qs_tile_state_on)
                } else {
                    stringResource(id = R.string.zx_media_notify_description)
                },
                icon = Icons.Rounded.Notifications,
                onClick = { navController.navigate(MediaNotifySettings) },
            )
        }
    }
}
