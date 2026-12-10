package com.zzxxzzxxzx.zxlauncher.backup

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Option
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SegmentedSelector
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoBackupPreferenceSection() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        AutoBackupStorage.ensureLoaded(context)
    }

    val config by AutoBackupStorage.state.collectAsState()
    var isRunningNow by remember { mutableStateOf(false) }

    val lastBackupText = remember(config.lastBackupMillis, config.lastBackupFileName) {
        if (config.lastBackupMillis > 0L) {
            val formatted = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(config.lastBackupMillis))
            if (config.lastBackupFileName.isNotBlank()) {
                "$formatted (${config.lastBackupFileName})"
            } else {
                formatted
            }
        } else {
            null
        }
    }

    M3PreferenceGroup(
        heading = stringResource(R.string.zx_auto_backup_section),
    ) {
        M3SwitchPreference(
            title = stringResource(R.string.zx_auto_backup_enable_title),
            summary = stringResource(R.string.zx_auto_backup_enable_desc),
            icon = Icons.Rounded.Backup,
            checked = config.enabled,
            onCheckedChange = { enabled ->
                AutoBackupStorage.setEnabled(context, enabled)
            },
        )

        if (config.enabled) {
            M3GroupDivider()
            M3SegmentedSelector(
                title = stringResource(R.string.zx_auto_backup_frequency_label),
                options = listOf(
                    M3Option(AutoBackupFrequency.DAILY, stringResource(R.string.zx_auto_backup_freq_daily)),
                    M3Option(AutoBackupFrequency.WEEKLY, stringResource(R.string.zx_auto_backup_freq_weekly)),
                ),
                selected = config.frequency,
                onSelect = { freq -> AutoBackupStorage.setFrequency(context, freq) },
            )
        }

        M3GroupDivider(insetStart = 16.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.zx_auto_backup_last_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = lastBackupText ?: stringResource(R.string.zx_auto_backup_never),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            FilledTonalButton(
                enabled = !isRunningNow,
                shape = CircleShape,
                onClick = {
                    isRunningNow = true
                    coroutineScope.launch {
                        val result = AutoBackupExecutor.performAutoBackup(context)
                        isRunningNow = false
                        val message = if (result.success) {
                            context.getString(R.string.zx_auto_backup_now_success, result.fileName)
                        } else {
                            context.getString(R.string.zx_auto_backup_now_failed)
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                if (isRunningNow) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.zx_auto_backup_now_btn))
            }
        }
    }
}
