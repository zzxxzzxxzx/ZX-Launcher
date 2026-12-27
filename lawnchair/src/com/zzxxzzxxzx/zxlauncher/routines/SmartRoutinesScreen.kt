package com.zzxxzzxxzx.zxlauncher.routines

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.backup.LayoutProfile
import com.zzxxzzxxzx.zxlauncher.backup.LayoutProfileManager
import com.zzxxzzxxzx.zxlauncher.effects.PresetModeManager
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Switch
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import java.util.UUID

@Composable
fun SmartRoutinesScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current

    var layoutProfiles by remember { mutableStateOf<List<LayoutProfile>>(emptyList()) }

    LaunchedEffect(Unit) {
        SmartRoutinesStorage.ensureLoaded(context)
        PresetModeManager.ensureLoaded(context)
        layoutProfiles = runCatching {
            LayoutProfileManager.loadRegistry(context).profiles
        }.getOrDefault(emptyList())
    }

    val state by SmartRoutinesStorage.state.collectAsState()
    val presetState by PresetModeManager.state.collectAsState()
    val allPresets = remember(presetState.customPresets) {
        PresetModeManager.builtInPresets + presetState.customPresets
    }

    var editingRoutine by remember { mutableStateOf<ZxRoutine?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val activeRoutine = remember(state.activeRoutineId, state.routines) {
        state.routines.firstOrNull { it.id == state.activeRoutineId }
    }

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_routines_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        // Active status banner
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (state.masterEnabled && activeRoutine != null) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                M3TonalIconContainer(
                    icon = if (activeRoutine != null && state.masterEnabled) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.Schedule
                    },
                    emphasized = state.masterEnabled && activeRoutine != null,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.masterEnabled && activeRoutine != null) {
                            stringResource(R.string.zx_routines_active_banner, activeRoutine.name)
                        } else if (state.masterEnabled) {
                            stringResource(R.string.zx_routines_idle_banner)
                        } else {
                            stringResource(R.string.zx_routines_disabled_banner)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.zx_routines_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        M3PreferenceGroup(heading = stringResource(R.string.zx_routines_controls_section)) {
            M3SwitchPreference(
                title = stringResource(R.string.zx_routines_master_title),
                summary = stringResource(R.string.zx_routines_master_desc),
                icon = Icons.Rounded.Schedule,
                emphasizedIcon = state.masterEnabled,
                checked = state.masterEnabled,
                onCheckedChange = { enabled ->
                    SmartRoutinesStorage.setMasterEnabled(context, enabled)
                    SmartRoutinesManager.syncAndEvaluate(context, force = true)
                },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3SwitchPreference(
                title = stringResource(R.string.zx_routines_restore_balanced_title),
                summary = stringResource(R.string.zx_routines_restore_balanced_desc),
                checked = state.restoreBalancedWhenIdle,
                onCheckedChange = { restore ->
                    SmartRoutinesStorage.setRestoreBalancedWhenIdle(context, restore)
                },
            )
            M3GroupDivider(insetStart = 16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                FilledTonalButton(
                    onClick = {
                        ZXHaptics.contextClick(view)
                        SmartRoutinesManager.syncAndEvaluate(context, force = true)
                        Toast.makeText(
                            context,
                            R.string.zx_routines_evaluated_toast,
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.zx_routines_evaluate_now))
                }
                Button(
                    onClick = {
                        ZXHaptics.clockTick(view)
                        editingRoutine = null
                        showEditor = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.zx_routines_add_btn))
                }
            }
        }

        M3PreferenceGroup(heading = stringResource(R.string.zx_routines_list_section)) {
            state.routines.forEachIndexed { index, routine ->
                val isActive = state.masterEnabled && state.activeRoutineId == routine.id
                val isManualRunning = state.manualActiveRoutineId == routine.id
                val presetName = allPresets.firstOrNull { it.id == routine.presetModeId }?.name
                    ?: routine.presetModeId
                val profileName = routine.layoutProfileId?.let { pid ->
                    layoutProfiles.firstOrNull { it.id == pid }?.name
                }
                val triggerText = when (routine.triggerType) {
                    RoutineTriggerType.TIME_WINDOW -> {
                        "${SmartRoutineEngine.formatMinutesOfDay(routine.startMinutesOfDay)} – " +
                            SmartRoutineEngine.formatMinutesOfDay(routine.endMinutesOfDay)
                    }
                    RoutineTriggerType.CHARGING -> stringResource(R.string.zx_routines_trigger_charging)
                    RoutineTriggerType.LOW_BATTERY -> stringResource(R.string.zx_routines_trigger_low_battery)
                    RoutineTriggerType.BLUETOOTH_AUDIO -> stringResource(R.string.zx_routines_trigger_audio)
                    RoutineTriggerType.MANUAL -> stringResource(R.string.zx_routines_trigger_manual)
                }
                val icon = when (routine.triggerType) {
                    RoutineTriggerType.TIME_WINDOW -> Icons.Rounded.Schedule
                    RoutineTriggerType.CHARGING -> Icons.Rounded.Bolt
                    RoutineTriggerType.LOW_BATTERY -> Icons.Rounded.BatterySaver
                    RoutineTriggerType.BLUETOOTH_AUDIO -> Icons.Rounded.Headphones
                    RoutineTriggerType.MANUAL -> Icons.Rounded.PlayArrow
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    M3TonalIconContainer(
                        icon = icon,
                        emphasized = isActive || routine.enabled,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isActive) {
                                "${routine.name} • ${stringResource(R.string.zx_routines_active_tag)}"
                            } else {
                                routine.name
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = buildString {
                                append("$triggerText • $presetName")
                                if (!profileName.isNullOrBlank()) append(" • $profileName")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (routine.triggerType == RoutineTriggerType.MANUAL) {
                        IconButton(
                            onClick = {
                                ZXHaptics.confirm(view)
                                if (isManualRunning) {
                                    SmartRoutinesManager.clearManualRoutine(context)
                                } else {
                                    SmartRoutinesManager.triggerManualRoutine(context, routine.id)
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (isManualRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(
                                    if (isManualRunning) R.string.zx_focus_session_stop else R.string.zx_routines_run_btn,
                                ),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            editingRoutine = routine
                            showEditor = true
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.zx_routines_edit_btn),
                        )
                    }
                    if (!routine.isBuiltIn) {
                        IconButton(
                            onClick = {
                                SmartRoutinesStorage.deleteCustomRoutine(context, routine.id)
                                SmartRoutinesManager.syncAndEvaluate(context, force = true)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                            )
                        }
                    }
                    M3Switch(
                        checked = routine.enabled,
                        onCheckedChange = { enabled ->
                            SmartRoutinesStorage.toggleRoutine(context, routine.id, enabled)
                            SmartRoutinesManager.syncAndEvaluate(context, force = true)
                        },
                    )
                }

                if (index < state.routines.lastIndex) {
                    M3GroupDivider(insetStart = 72.dp)
                }
            }
        }
    }

    if (showEditor) {
        RoutineEditorDialog(
            initial = editingRoutine,
            presetOptions = allPresets.map { it.id to it.name },
            profileOptions = layoutProfiles.map { it.id to it.name },
            onSave = { updated ->
                SmartRoutinesStorage.upsertRoutine(context, updated)
                SmartRoutinesManager.syncAndEvaluate(context, force = true)
                showEditor = false
                editingRoutine = null
            },
            onDismiss = {
                showEditor = false
                editingRoutine = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineEditorDialog(
    initial: ZxRoutine?,
    presetOptions: List<Pair<String, String>>,
    profileOptions: List<Pair<String, String>>,
    onSave: (ZxRoutine) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var triggerType by remember(initial) {
        mutableStateOf(initial?.triggerType ?: RoutineTriggerType.TIME_WINDOW)
    }
    var startHour by remember(initial) { mutableIntStateOf((initial?.startMinutesOfDay ?: 9 * 60) / 60) }
    var endHour by remember(initial) { mutableIntStateOf((initial?.endMinutesOfDay ?: 17 * 60) / 60) }
    var selectedDays by remember(initial) { mutableStateOf(initial?.daysOfWeek ?: emptySet()) }
    var selectedPresetId by remember(initial) {
        mutableStateOf(initial?.presetModeId ?: PresetModeManager.ID_BALANCED)
    }
    var selectedProfileId by remember(initial) { mutableStateOf(initial?.layoutProfileId) }
    var focusAction by remember(initial) {
        mutableStateOf(initial?.focusModeAction ?: RoutineToggleAction.UNCHANGED)
    }
    var mindfulAction by remember(initial) {
        mutableStateOf(initial?.mindfulLaunchAction ?: RoutineToggleAction.UNCHANGED)
    }

    val dayLabels = remember {
        listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.zx_routines_create_title else R.string.zx_routines_edit_btn,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.zx_routines_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.zx_routines_trigger_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = triggerType == RoutineTriggerType.TIME_WINDOW,
                        onClick = { triggerType = RoutineTriggerType.TIME_WINDOW },
                        label = { Text(stringResource(R.string.zx_routines_trigger_time)) },
                    )
                    FilterChip(
                        selected = triggerType == RoutineTriggerType.CHARGING,
                        onClick = { triggerType = RoutineTriggerType.CHARGING },
                        label = { Text(stringResource(R.string.zx_routines_trigger_charging)) },
                    )
                    FilterChip(
                        selected = triggerType == RoutineTriggerType.LOW_BATTERY,
                        onClick = { triggerType = RoutineTriggerType.LOW_BATTERY },
                        label = { Text(stringResource(R.string.zx_routines_trigger_low_battery)) },
                    )
                    FilterChip(
                        selected = triggerType == RoutineTriggerType.BLUETOOTH_AUDIO,
                        onClick = { triggerType = RoutineTriggerType.BLUETOOTH_AUDIO },
                        label = { Text(stringResource(R.string.zx_routines_trigger_audio)) },
                    )
                    FilterChip(
                        selected = triggerType == RoutineTriggerType.MANUAL,
                        onClick = { triggerType = RoutineTriggerType.MANUAL },
                        label = { Text(stringResource(R.string.zx_routines_trigger_manual)) },
                    )
                }

                if (triggerType == RoutineTriggerType.TIME_WINDOW) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.zx_routines_start_time, SmartRoutineEngine.formatMinutesOfDay(startHour * 60)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row {
                            TextButton(onClick = { startHour = (startHour + 23) % 24 }) { Text("-1h") }
                            TextButton(onClick = { startHour = (startHour + 1) % 24 }) { Text("+1h") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.zx_routines_end_time, SmartRoutineEngine.formatMinutesOfDay(endHour * 60)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row {
                            TextButton(onClick = { endHour = (endHour + 23) % 24 }) { Text("-1h") }
                            TextButton(onClick = { endHour = (endHour + 1) % 24 }) { Text("+1h") }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        dayLabels.forEach { (isoDay, label) ->
                            val selected = isoDay in selectedDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedDays = if (selected) {
                                        selectedDays - isoDay
                                    } else {
                                        selectedDays + isoDay
                                    }
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.zx_routines_preset_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presetOptions.forEach { (id, label) ->
                        FilterChip(
                            selected = selectedPresetId == id,
                            onClick = { selectedPresetId = id },
                            label = { Text(label) },
                        )
                    }
                }

                if (profileOptions.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.zx_routines_layout_profile_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedProfileId == null,
                            onClick = { selectedProfileId = null },
                            label = { Text(stringResource(R.string.zx_routines_action_unchanged)) },
                        )
                        profileOptions.forEach { (id, label) ->
                            FilterChip(
                                selected = selectedProfileId == id,
                                onClick = { selectedProfileId = id },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.zx_wellbeing_focus_mode_title),
                    style = MaterialTheme.typography.labelLarge,
                )
                ToggleActionChipRow(
                    selected = focusAction,
                    onSelect = { focusAction = it },
                )

                Text(
                    text = stringResource(R.string.zx_mindful_title),
                    style = MaterialTheme.typography.labelLarge,
                )
                ToggleActionChipRow(
                    selected = mindfulAction,
                    onSelect = { mindfulAction = it },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim().ifEmpty { "Routine" }
                    val updated = ZxRoutine(
                        id = initial?.id ?: "custom_routine_${UUID.randomUUID()}",
                        name = trimmed,
                        enabled = initial?.enabled ?: true,
                        isBuiltIn = initial?.isBuiltIn ?: false,
                        triggerType = triggerType,
                        startMinutesOfDay = startHour * 60,
                        endMinutesOfDay = endHour * 60,
                        daysOfWeek = selectedDays,
                        presetModeId = selectedPresetId,
                        focusModeAction = focusAction,
                        mindfulLaunchAction = mindfulAction,
                        layoutProfileId = selectedProfileId,
                        priority = initial?.priority ?: 25,
                    )
                    onSave(updated)
                },
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToggleActionChipRow(
    selected: RoutineToggleAction,
    onSelect: (RoutineToggleAction) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilterChip(
            selected = selected == RoutineToggleAction.UNCHANGED,
            onClick = { onSelect(RoutineToggleAction.UNCHANGED) },
            label = { Text(stringResource(R.string.zx_routines_action_unchanged)) },
        )
        FilterChip(
            selected = selected == RoutineToggleAction.ENABLE,
            onClick = { onSelect(RoutineToggleAction.ENABLE) },
            label = { Text(stringResource(R.string.qs_tile_state_on)) },
        )
        FilterChip(
            selected = selected == RoutineToggleAction.DISABLE,
            onClick = { onSelect(RoutineToggleAction.DISABLE) },
            label = { Text(stringResource(R.string.qs_tile_state_off)) },
        )
    }
}
