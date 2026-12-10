package com.zzxxzzxxzx.zxlauncher.privacy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.AppDrawerHiddenApps
import app.lawnchair.ui.preferences.navigation.AppLock
import app.lawnchair.ui.preferences.navigation.HiddenSpaceSettings
import app.lawnchair.ui.preferences.navigation.MediaNotifySettings
import app.lawnchair.ui.preferences.navigation.NotificationVault
import app.lawnchair.ui.preferences.navigation.PermissionAudit
import app.lawnchair.ui.preferences.navigation.ProtectedApps
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.media_notify.MediaNotifyStorage

@Composable
fun PrivacySecurityPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = context.resources
    val prefs2 = preferenceManager2()
    val hiddenApps = prefs2.hiddenApps.getAdapter().state.value
    val lockedApps = prefs2.lockedApps.getAdapter().state.value

    LaunchedEffect(Unit) {
        HiddenSpaceStorage.ensureLoaded(context)
        MediaNotifyStorage.ensureLoaded(context)
    }

    val hiddenSpaceConfig by HiddenSpaceStorage.state.collectAsState()
    val mediaNotifyState by MediaNotifyStorage.state.collectAsState()

    val totalProtectedApps = (
        lockedApps +
            hiddenSpaceConfig.hiddenPackages +
            mediaNotifyState.settings.protectedNotificationPackages
        ).size

    PreferenceLayout(
        label = stringResource(id = R.string.privacy_security_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup(heading = stringResource(id = R.string.protected_apps_section)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.protected_apps_title),
                destination = ProtectedApps,
                subtitle = if (totalProtectedApps > 0) {
                    stringResource(id = R.string.protected_apps_summary_count, totalProtectedApps)
                } else {
                    stringResource(id = R.string.protected_apps_description)
                },
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.zx_notif_vault_title),
                destination = NotificationVault,
                subtitle = if (mediaNotifyState.entries.isNotEmpty()) {
                    stringResource(id = R.string.zx_notif_vault_count_summary, mediaNotifyState.entries.size)
                } else {
                    stringResource(id = R.string.zx_notif_vault_description)
                },
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.protected_apps_secret_decoy_title),
                destination = HiddenSpaceSettings,
                subtitle = stringResource(id = R.string.zx_hidden_space_description),
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.privacy_audit_title),
                destination = PermissionAudit,
                subtitle = stringResource(id = R.string.privacy_audit_description),
            )
        }

        PreferenceGroup(heading = stringResource(id = R.string.privacy_security_apps_section)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.app_lock_label),
                destination = AppLock,
                subtitle = stringResource(id = R.string.app_lock_description),
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.hidden_apps_label),
                destination = AppDrawerHiddenApps,
                subtitle = if (hiddenApps.isEmpty()) {
                    stringResource(id = R.string.hidden_apps_summary)
                } else {
                    resources.getQuantityString(R.plurals.apps_count, hiddenApps.size, hiddenApps.size)
                },
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.zx_media_notify_title),
                destination = MediaNotifySettings,
                subtitle = stringResource(id = R.string.zx_media_notify_description),
            )
        }
    }
}
