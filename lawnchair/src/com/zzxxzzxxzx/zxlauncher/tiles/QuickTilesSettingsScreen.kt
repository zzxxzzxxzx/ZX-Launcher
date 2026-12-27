package com.zzxxzzxxzx.zxlauncher.tiles

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import kotlinx.coroutines.launch

@Keep
@Immutable
private data class QuickTileDescriptor(
    val serviceClass: Class<*>,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
    @DrawableRes val tileIconRes: Int,
    val settingsIcon: ImageVector,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickTilesSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val caffeineConfig by remember(context) {
        QuickTilesDataStore.configFlow(context)
    }.collectAsState(initial = CaffeineConfig())

    val tiles = remember {
        listOf(
            QuickTileDescriptor(
                serviceClass = CaffeineTileService::class.java,
                labelRes = R.string.qs_tile_caffeine_label,
                descriptionRes = R.string.qs_tile_caffeine_description,
                tileIconRes = R.drawable.ic_qs_caffeine,
                settingsIcon = Icons.Rounded.Coffee,
            ),
            QuickTileDescriptor(
                serviceClass = FocusModeTileService::class.java,
                labelRes = R.string.qs_tile_focus_mode_label,
                descriptionRes = R.string.qs_tile_focus_mode_description,
                tileIconRes = R.drawable.ic_qs_focus_mode,
                settingsIcon = Icons.Rounded.SelfImprovement,
            ),
            QuickTileDescriptor(
                serviceClass = SmartVaultTileService::class.java,
                labelRes = R.string.qs_tile_smart_vault_label,
                descriptionRes = R.string.qs_tile_smart_vault_description,
                tileIconRes = R.drawable.ic_qs_smart_vault,
                settingsIcon = Icons.Rounded.Inventory2,
            ),
            QuickTileDescriptor(
                serviceClass = RamBoosterTileService::class.java,
                labelRes = R.string.qs_tile_ram_booster_label,
                descriptionRes = R.string.qs_tile_ram_booster_description,
                tileIconRes = R.drawable.ic_qs_ram_booster,
                settingsIcon = Icons.Rounded.Bolt,
            ),
            QuickTileDescriptor(
                serviceClass = CommandPaletteTileService::class.java,
                labelRes = R.string.qs_tile_palette_label,
                descriptionRes = R.string.qs_tile_palette_description,
                tileIconRes = R.drawable.ic_qs_command_palette,
                settingsIcon = Icons.Rounded.Search,
            ),
            QuickTileDescriptor(
                serviceClass = PanicLockTileService::class.java,
                labelRes = R.string.qs_tile_panic_lock_label,
                descriptionRes = R.string.qs_tile_panic_lock_description,
                tileIconRes = R.drawable.ic_qs_panic_lock,
                settingsIcon = Icons.Rounded.Shield,
            ),
            QuickTileDescriptor(
                serviceClass = FocusSessionTileService::class.java,
                labelRes = R.string.qs_tile_focus_session_label,
                descriptionRes = R.string.qs_tile_focus_session_description,
                tileIconRes = R.drawable.ic_qs_focus_session,
                settingsIcon = Icons.Rounded.SelfImprovement,
            ),
            QuickTileDescriptor(
                serviceClass = SmartRoutineTileService::class.java,
                labelRes = R.string.qs_tile_smart_routine_label,
                descriptionRes = R.string.qs_tile_smart_routine_description,
                tileIconRes = R.drawable.ic_qs_smart_routine,
                settingsIcon = Icons.Rounded.Schedule,
            ),
        )
    }

    val supportsOneTapAdd = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    M3SettingsColumnScreen(
        title = stringResource(R.string.qs_tiles_settings_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        M3PreferenceGroup(
            heading = stringResource(R.string.qs_tiles_section_available),
            description = if (!supportsOneTapAdd) {
                stringResource(R.string.qs_tiles_legacy_add_hint)
            } else {
                null
            },
        ) {
            tiles.forEachIndexed { index, tile ->
                QuickTileRow(
                    tile = tile,
                    supportsOneTapAdd = supportsOneTapAdd,
                    onAddClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            requestAddQuickTile(context, tile)
                        }
                    },
                )
                if (index < tiles.lastIndex) {
                    M3GroupDivider(insetStart = 72.dp)
                }
            }
        }

        M3PreferenceGroup(
            heading = stringResource(R.string.qs_caffeine_settings_section),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Text(
                    text = stringResource(R.string.qs_caffeine_durations_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.qs_caffeine_durations_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    QuickTilesDataStore.ALL_DURATION_OPTIONS.forEach { duration ->
                        val selected = duration in caffeineConfig.selectedDurationsMinutes
                        val chipLabel = QuickTilesDataStore.formatDurationChipLabel(context, duration)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                coroutineScope.launch {
                                    QuickTilesDataStore.toggleDurationOption(context, duration)
                                }
                            },
                            label = { Text(text = chipLabel) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            M3GroupDivider(insetStart = 72.dp)

            M3SwitchPreference(
                title = stringResource(R.string.qs_caffeine_auto_off_title),
                summary = stringResource(R.string.qs_caffeine_auto_off_description),
                icon = Icons.Rounded.ScreenLockPortrait,
                checked = caffeineConfig.autoOffOnScreenOff,
                onCheckedChange = { enabled ->
                    coroutineScope.launch {
                        QuickTilesDataStore.setAutoOffOnScreenOff(context, enabled)
                    }
                },
            )
        }
    }
}

@Composable
private fun QuickTileRow(
    tile: QuickTileDescriptor,
    supportsOneTapAdd: Boolean,
    onAddClick: () -> Unit,
) {
    val view = LocalView.current
    val addInteractionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        M3TonalIconContainer(
            icon = tile.settingsIcon,
            emphasized = false,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = stringResource(tile.labelRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(tile.descriptionRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (supportsOneTapAdd) {
            Spacer(modifier = Modifier.width(12.dp))
            FilledTonalButton(
                onClick = {
                    ZXHaptics.contextClick(view)
                    onAddClick()
                },
                interactionSource = addInteractionSource,
                modifier = Modifier.expressivePressScale(addInteractionSource),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.qs_tiles_action_add))
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun requestAddQuickTile(
    context: Context,
    tile: QuickTileDescriptor,
) {
    val statusBarManager = context.getSystemService(StatusBarManager::class.java) ?: return
    val componentName = ComponentName(context, tile.serviceClass)
    val label = context.getString(tile.labelRes)
    val icon = Icon.createWithResource(context, tile.tileIconRes)

    runCatching {
        statusBarManager.requestAddTileService(
            componentName,
            label,
            icon,
            context.mainExecutor,
        ) { resultCode ->
            when (resultCode) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.qs_tiles_toast_added, label),
                        Toast.LENGTH_SHORT,
                    ).show()
                }

                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.qs_tiles_toast_already_added, label),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }
}
