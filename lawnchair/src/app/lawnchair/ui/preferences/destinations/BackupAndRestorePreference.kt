package app.lawnchair.ui.preferences.destinations

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.lawnchair.backup.ui.restoreBackupOpener
import app.lawnchair.backup.ui.restoreNovaBackupOpener
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.CreateBackup
import app.lawnchair.ui.preferences.navigation.LayoutProfiles
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.backup.AutoBackupPreferenceSection
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen

@Composable
fun BackupAndRestorePreference(
    modifier: Modifier = Modifier,
) {
    val navController = LocalNavController.current
    val onRestoreBackup = restoreBackupOpener()
    val onRestoreNova = restoreNovaBackupOpener()

    M3SettingsColumnScreen(
        title = stringResource(R.string.backup_and_restore_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        M3PreferenceGroup {
            M3PreferenceItem(
                title = stringResource(R.string.zx_layout_profiles_title),
                summary = stringResource(R.string.zx_layout_profiles_subtitle),
                icon = Icons.Rounded.DashboardCustomize,
                emphasizedIcon = true,
                showChevron = true,
                onClick = { navController.navigate(LayoutProfiles) },
            )
        }
        M3PreferenceGroup {
            M3PreferenceItem(
                title = stringResource(R.string.create_backup),
                summary = stringResource(R.string.create_backup_description),
                icon = Icons.Rounded.Backup,
                showChevron = true,
                onClick = { navController.navigate(CreateBackup) },
            )
            M3GroupDivider()
            M3PreferenceItem(
                title = stringResource(R.string.restore_backup),
                summary = stringResource(R.string.restore_backup_description),
                icon = Icons.Rounded.Restore,
                showChevron = true,
                onClick = onRestoreBackup,
            )
        }
        AutoBackupPreferenceSection()
        M3PreferenceGroup {
            M3PreferenceItem(
                title = stringResource(R.string.restore_nova_backup),
                summary = stringResource(R.string.restore_nova_backup_description),
                icon = Icons.Rounded.ImportExport,
                showChevron = true,
                onClick = onRestoreNova,
            )
        }
    }
}
