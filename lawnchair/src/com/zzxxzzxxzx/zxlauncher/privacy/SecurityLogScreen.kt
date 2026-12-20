package com.zzxxzzxxzx.zxlauncher.privacy

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SecurityLogScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var authenticated by remember { mutableStateOf(false) }
    var promptLaunched by remember { mutableStateOf(false) }

    val authLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            authenticated = true
            SecurityLogStorage.markAllRead(context)
        }
    }

    ObserveSecurityLifecycle(enableFlagSecure = true) {
        authenticated = false
        promptLaunched = false
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            SecurityLogStorage.ensureLoaded(context)
        }
        if (!authenticated && !promptLaunched) {
            promptLaunched = true
            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
        }
    }

    val entries by SecurityLogStorage.entries.collectAsState()

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_security_log_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        if (!authenticated) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = stringResource(R.string.zx_security_log_locked_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.zx_security_log_locked_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                        },
                    ) {
                        Text(stringResource(R.string.zx_vault_snippet_unlock))
                    }
                }
            }
            return@M3SettingsColumnScreen
        }

        // Quick Panic Lock Action Card
        M3PreferenceGroup(
            heading = stringResource(R.string.zx_panic_lock_section),
            description = stringResource(R.string.zx_panic_lock_hint),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                M3TonalIconContainer(icon = Icons.Rounded.Lock, emphasized = true)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.zx_panic_lock_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.zx_panic_lock_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = {
                        ZXHaptics.confirm(view)
                        PanicLockManager.triggerPanicLock(context)
                    },
                ) {
                    Text(stringResource(R.string.zx_panic_lock_action_now))
                }
            }
        }

        M3PreferenceGroup(
            heading = stringResource(R.string.zx_security_log_events_section),
        ) {
            if (entries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GppGood,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = stringResource(R.string.zx_security_log_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                entries.forEachIndexed { index, entry ->
                    SecurityLogEntryRow(entry = entry)
                    if (index < entries.lastIndex) {
                        M3GroupDivider(insetStart = 72.dp)
                    }
                }
                M3GroupDivider(insetStart = 16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    FilledTonalButton(
                        onClick = {
                            ZXHaptics.contextClick(view)
                            SecurityLogStorage.clearAll(context)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.zx_security_log_clear_all))
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityLogEntryRow(entry: SecurityLogEntry) {
    val formattedTime = remember(entry.timestampMillis) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(entry.timestampMillis))
    }
    val (icon, title, isWarning) = when (entry.source) {
        SecurityEventSource.HIDDEN_SPACE_PIN -> Triple(
            Icons.Rounded.Key,
            stringResource(R.string.zx_security_event_hidden_pin),
            true,
        )
        SecurityEventSource.HIDDEN_SPACE_BIOMETRIC -> Triple(
            Icons.Rounded.Fingerprint,
            stringResource(R.string.zx_security_event_hidden_bio),
            true,
        )
        SecurityEventSource.APP_LOCK -> Triple(
            Icons.Rounded.GppMaybe,
            if (!entry.appLabel.isNullOrBlank()) {
                stringResource(R.string.zx_security_event_applock_app, entry.appLabel)
            } else {
                stringResource(R.string.zx_security_event_applock_generic)
            },
            true,
        )
        SecurityEventSource.PANIC_LOCK -> Triple(
            Icons.Rounded.Lock,
            stringResource(R.string.zx_security_event_panic_lock),
            false,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        M3TonalIconContainer(
            icon = icon,
            emphasized = isWarning,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            val detailText = if (entry.attemptCount > 1) {
                "$formattedTime • ${stringResource(R.string.zx_security_event_attempts, entry.attemptCount)}"
            } else {
                formattedTime
            }
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
