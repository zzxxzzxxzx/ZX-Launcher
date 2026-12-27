package com.zzxxzzxxzx.zxlauncher.effects

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.SmartRoutines
import app.lawnchair.widget.zxglance.ZxMinimalGlancePrefs
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultRepository
import com.zzxxzzxxzx.zxlauncher.tools.vault.ZxQrCodeGenerator
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSurfaceStyle
import kotlinx.coroutines.launch

@Composable
fun PresetModesScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        PresetModeManager.ensureLoaded(context)
    }

    val storeState by PresetModeManager.state.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var sharePreset by remember { mutableStateOf<ZxPresetMode?>(null) }

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_presets_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        M3PreferenceGroup(
            heading = stringResource(R.string.zx_presets_builtin_section),
            description = stringResource(R.string.zx_presets_description),
        ) {
            PresetModeManager.builtInPresets.forEachIndexed { index, preset ->
                val isActive = storeState.activePresetId == preset.id
                val (label, desc, icon) = builtInPresetCopy(preset.id)
                PresetModeRow(
                    title = label,
                    summary = desc,
                    icon = icon,
                    isActive = isActive,
                    onApply = {
                        scope.launch {
                            PresetModeManager.applyPreset(context, preset)
                            ZXHaptics.confirm(view)
                            Toast.makeText(
                                context,
                                context.getString(R.string.zx_presets_applied_toast, label),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    onShare = {
                        ZXHaptics.clockTick(view)
                        sharePreset = preset.copy(name = label)
                    },
                    onDelete = null,
                )
                if (index < PresetModeManager.builtInPresets.lastIndex) {
                    M3GroupDivider(insetStart = 72.dp)
                }
            }
        }

        M3PreferenceGroup(
            heading = stringResource(R.string.zx_presets_custom_section),
        ) {
            if (storeState.customPresets.isEmpty()) {
                Text(
                    text = stringResource(R.string.zx_presets_custom_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            } else {
                storeState.customPresets.forEachIndexed { index, preset ->
                    val isActive = storeState.activePresetId == preset.id
                    val blurLabel = if (preset.backgroundBlurEnabled) {
                        "${preset.backgroundBlurIntensity}%"
                    } else {
                        stringResource(R.string.qs_tile_state_off)
                    }
                    val glowLabel = if (preset.edgeGlowEnabled) {
                        stringResource(R.string.qs_tile_state_on)
                    } else {
                        stringResource(R.string.qs_tile_state_off)
                    }
                    val summary = stringResource(R.string.zx_presets_custom_summary, glowLabel, blurLabel)
                    PresetModeRow(
                        title = preset.name,
                        summary = summary,
                        icon = Icons.Rounded.Palette,
                        isActive = isActive,
                        onApply = {
                            scope.launch {
                                PresetModeManager.applyPreset(context, preset)
                                ZXHaptics.confirm(view)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.zx_presets_applied_toast, preset.name),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onShare = {
                            ZXHaptics.clockTick(view)
                            sharePreset = preset
                        },
                        onDelete = {
                            ZXHaptics.contextClick(view)
                            PresetModeManager.deleteCustomPreset(context, preset.id)
                        },
                    )
                    if (index < storeState.customPresets.lastIndex) {
                        M3GroupDivider(insetStart = 72.dp)
                    }
                }
            }

            M3GroupDivider(insetStart = 16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                OutlinedButton(
                    onClick = {
                        ZXHaptics.clockTick(view)
                        PresetRecipeImportActivity.launch(context)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.zx_preset_import_btn))
                }
                FilledTonalButton(
                    onClick = {
                        ZXHaptics.clockTick(view)
                        showCreateDialog = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.zx_presets_save_current))
                }
            }
        }

        M3PreferenceGroup(heading = stringResource(R.string.zx_routines_controls_section)) {
            M3PreferenceItem(
                title = stringResource(R.string.zx_routines_title),
                summary = stringResource(R.string.zx_routines_description),
                icon = Icons.Rounded.Schedule,
                onClick = { navController.navigate(SmartRoutines) },
            )
        }
    }

    if (showCreateDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.zx_presets_save_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text(stringResource(R.string.zx_presets_name_label)) },
                    placeholder = { Text(stringResource(R.string.zx_presets_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        val name = presetName.trim()
                        if (name.isNotEmpty()) {
                            scope.launch {
                                PresetModeManager.captureCurrentAsCustomPreset(context, name)
                                ZXHaptics.confirm(view)
                                showCreateDialog = false
                            }
                        }
                    },
                    enabled = presetName.isNotBlank(),
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    sharePreset?.let { target ->
        val fallbackSurface = remember(context) {
            ZxMinimalGlancePrefs.getGlobalSurfaceStyleKey(context) ?: ZxWidgetSurfaceStyle.DEFAULT.key
        }
        val recipe = remember(target, fallbackSurface) {
            PresetRecipeCodec.fromPresetMode(target, fallbackSurface)
        }
        val deepLink = remember(recipe) { PresetRecipeCodec.encodeToDeepLink(recipe) }
        val qrMatrix = remember(deepLink) { ZxQrCodeGenerator.encode(deepLink) }

        AlertDialog(
            onDismissRequest = { sharePreset = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.zx_preset_share_dialog_title, target.name)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (qrMatrix != null) {
                        // High-contrast monochrome QR surface for reliable scanning across Light/Dark themes
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .background(Color.White, RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(192.dp)) {
                                val count = qrMatrix.size
                                val modulePx = size.width / count.toFloat()
                                for (y in 0 until count) {
                                    for (x in 0 until count) {
                                        if (qrMatrix.get(x, y)) {
                                            drawRect(
                                                color = Color.Black,
                                                topLeft = Offset(x * modulePx, y * modulePx),
                                                size = Size(modulePx + 0.35f, modulePx + 0.35f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.zx_preset_share_qr_too_long),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    Text(
                        text = deepLink,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                SmartVaultRepository.copyToClipboard(context, deepLink)
                                ZXHaptics.confirm(view)
                                Toast.makeText(
                                    context,
                                    R.string.zx_preset_share_copied_toast,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.zx_vault_copy))
                        }
                        FilledTonalButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, deepLink)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, target.name))
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.zx_preset_share_btn))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { sharePreset = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}

@Composable
private fun builtInPresetCopy(id: String): Triple<String, String, ImageVector> = when (id) {
    PresetModeManager.ID_BALANCED -> Triple(
        stringResource(R.string.zx_preset_balanced_title),
        stringResource(R.string.zx_preset_balanced_desc),
        Icons.Rounded.Tune,
    )
    PresetModeManager.ID_MINIMALIST -> Triple(
        stringResource(R.string.zx_preset_minimalist_title),
        stringResource(R.string.zx_preset_minimalist_desc),
        Icons.Rounded.SelfImprovement,
    )
    PresetModeManager.ID_EXPRESSIVE_NEON -> Triple(
        stringResource(R.string.zx_preset_neon_title),
        stringResource(R.string.zx_preset_neon_desc),
        Icons.Rounded.AutoAwesome,
    )
    else -> Triple(
        stringResource(R.string.zx_preset_ultra_battery_title),
        stringResource(R.string.zx_preset_ultra_battery_desc),
        Icons.Rounded.BatterySaver,
    )
}

@Composable
private fun PresetModeRow(
    title: String,
    summary: String,
    icon: ImageVector,
    isActive: Boolean,
    onApply: () -> Unit,
    onShare: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        M3TonalIconContainer(
            icon = icon,
            emphasized = isActive,
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isActive) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onShare) {
            Icon(
                imageVector = Icons.Rounded.QrCode2,
                contentDescription = stringResource(R.string.zx_preset_share_btn),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.zx_vault_delete),
                )
            }
        }
        FilledTonalButton(onClick = onApply) {
            Text(
                stringResource(
                    if (isActive) R.string.zx_presets_reapply else R.string.zx_presets_apply,
                ),
            )
        }
    }
}
