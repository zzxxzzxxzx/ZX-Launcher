package com.zzxxzzxxzx.zxlauncher.media_notify

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.NotificationVault
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference

@Composable
fun MediaNotifySettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        MediaNotifyStorage.ensureLoaded(context)
    }

    val persisted by MediaNotifyStorage.state.collectAsState()
    val settings = persisted.settings
    var hasNotificationAccess by remember {
        mutableStateOf(ZXNotificationService.isNotificationAccessGranted(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationAccess = ZXNotificationService.isNotificationAccessGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_media_notify_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        NotificationAccessStatusCard(
            granted = hasNotificationAccess,
            onOpenSettings = {
                ZXNotificationService.syncComponentState(context, true)
                ZXNotificationService.openNotificationAccessSettings(context)
            },
            modifier = Modifier.fillMaxWidth(),
        )

        M3PreferenceGroup(
            heading = stringResource(R.string.zx_notif_vault_section),
        ) {
            M3SwitchPreference(
                title = stringResource(R.string.zx_notif_vault_enable_title),
                summary = stringResource(R.string.zx_notif_vault_enable_desc),
                icon = Icons.Rounded.NotificationsOff,
                checked = settings.notificationVaultEnabled,
                onCheckedChange = { enabled ->
                    MediaNotifyStorage.updateSettings(context) {
                        it.copy(notificationVaultEnabled = enabled)
                    }
                    ZXNotificationService.syncComponentState(context, enabled)
                },
            )

            if (settings.notificationVaultEnabled) {
                M3GroupDivider(insetStart = 72.dp)
                M3SwitchPreference(
                    title = stringResource(R.string.zx_notif_vault_quiet_silence_title),
                    summary = stringResource(R.string.zx_notif_vault_quiet_silence_desc),
                    icon = Icons.Rounded.DoNotDisturbOn,
                    checked = settings.quietModeAutoSilence,
                    onCheckedChange = { enabled ->
                        MediaNotifyStorage.updateSettings(context) {
                            it.copy(quietModeAutoSilence = enabled)
                        }
                    },
                )
            }

            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.zx_notif_vault_open_title),
                summary = stringResource(
                    R.string.zx_notif_vault_open_desc,
                    persisted.entries.size,
                ),
                icon = Icons.Rounded.NotificationsActive,
                onClick = { navController.navigate(NotificationVault) },
            )
        }
    }
}

@Composable
private fun NotificationAccessStatusCard(
    granted: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (granted) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (granted) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(
                        if (granted) {
                            R.string.zx_media_notify_permission_granted
                        } else {
                            R.string.zx_media_notify_permission_required
                        },
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.zx_media_notify_permission_desc),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
            if (!granted) {
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.zx_media_notify_permission_grant_btn))
                }
            }
        }
    }
}

@Composable
private fun MediaNotifySwitchRow(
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
