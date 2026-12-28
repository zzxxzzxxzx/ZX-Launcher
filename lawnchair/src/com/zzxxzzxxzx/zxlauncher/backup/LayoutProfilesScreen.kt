package com.zzxxzzxxzx.zxlauncher.backup

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.util.restartLauncher
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LayoutProfilesScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    var registry by remember { mutableStateOf(LayoutProfileRegistry()) }
    var isLoading by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var profileToSwitch by remember { mutableStateOf<LayoutProfile?>(null) }
    var profileToRename by remember { mutableStateOf<LayoutProfile?>(null) }
    var profileToDelete by remember { mutableStateOf<LayoutProfile?>(null) }

    LaunchedEffect(Unit) {
        registry = LayoutProfileManager.loadRegistry(context)
        isLoading = false
    }

    M3SettingsColumnScreen(
        title = stringResource(id = R.string.zx_layout_profiles_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        M3PreferenceGroup(
            heading = stringResource(id = R.string.zx_layout_profiles_current_heading),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.zx_layout_profiles_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                val saveBtnInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = { showCreateDialog = true },
                    enabled = !isBusy,
                    interactionSource = saveBtnInteraction,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressivePressScale(interactionSource = saveBtnInteraction),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(id = R.string.zx_layout_profiles_save_current))
                }
            }
        }

        M3PreferenceGroup(
            heading = stringResource(id = R.string.zx_layout_profiles_saved_heading),
            entranceIndex = 1,
        ) {
            val stateKey = when {
                isLoading -> "loading"
                registry.profiles.isEmpty() -> "empty"
                else -> "list"
            }
            AnimatedContent(
                targetState = stateKey,
                transitionSpec = {
                    ZXMotionSpecs.expressiveScaleFadeTransform(
                        enabled = expressiveEnabled,
                        durationScale = durationScale,
                    )
                },
                label = "layout_profiles_state",
            ) { state ->
                when (state) {
                    "loading" -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ContainedLoadingIndicator(modifier = Modifier.size(56.dp))
                        }
                    }

                    "empty" -> {
                        Text(
                            text = stringResource(id = R.string.zx_layout_profiles_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                        )
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            registry.profiles.forEachIndexed { idx, profile ->
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier.expressiveEntrance(index = idx, staggerDelayMs = 28L),
                                ) {
                                    LayoutProfileCard(
                                        profile = profile,
                                        isActive = profile.id == registry.activeProfileId,
                                        enabled = !isBusy,
                                        onSwitch = { profileToSwitch = profile },
                                        onRename = { profileToRename = profile },
                                        onDelete = { profileToDelete = profile },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        SaveLayoutProfileDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name ->
                showCreateDialog = false
                scope.launch {
                    isBusy = true
                    try {
                        runCatching {
                            LayoutProfileManager.saveCurrentLayoutAsProfile(context, name)
                        }.onSuccess { saved ->
                            registry = LayoutProfileManager.loadRegistry(context)
                            Toast.makeText(
                                context,
                                context.getString(R.string.zx_layout_profiles_saved_toast, saved.name),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }.onFailure {
                            Toast.makeText(
                                context,
                                R.string.zx_layout_profiles_save_error,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    } finally {
                        isBusy = false
                    }
                }
            },
        )
    }

    profileToSwitch?.let { target ->
        AlertDialog(
            onDismissRequest = { profileToSwitch = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(text = stringResource(id = R.string.zx_layout_profiles_switch_title)) },
            text = {
                Text(
                    text = stringResource(
                        id = R.string.zx_layout_profiles_switch_confirm,
                        target.name,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        profileToSwitch = null
                        scope.launch {
                            isBusy = true
                            try {
                                val success = runCatching {
                                    LayoutProfileManager.switchProfile(context, target.id)
                                }.getOrDefault(false)
                                if (success) {
                                    Toast.makeText(
                                        context,
                                        context.getString(
                                            R.string.zx_layout_profiles_switched_toast,
                                            target.name,
                                        ),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    restartLauncher(context)
                                } else {
                                    Toast.makeText(
                                        context,
                                        R.string.zx_layout_profiles_switch_error,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            } finally {
                                isBusy = false
                            }
                        }
                    },
                ) {
                    Text(text = stringResource(id = R.string.zx_layout_profiles_switch_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { profileToSwitch = null }) {
                    Text(text = stringResource(id = android.R.string.cancel))
                }
            },
        )
    }

    profileToRename?.let { target ->
        RenameLayoutProfileDialog(
            initialName = target.name,
            onDismiss = { profileToRename = null },
            onConfirm = { newName ->
                profileToRename = null
                scope.launch {
                    isBusy = true
                    try {
                        runCatching {
                            LayoutProfileManager.renameProfile(context, target.id, newName)
                        }.onSuccess { updated ->
                            registry = updated
                        }.onFailure {
                            Toast.makeText(
                                context,
                                R.string.zx_layout_profiles_action_error,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    } finally {
                        isBusy = false
                    }
                }
            },
        )
    }

    profileToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(text = stringResource(id = R.string.zx_layout_profiles_delete_title)) },
            text = {
                Text(
                    text = stringResource(
                        id = R.string.zx_layout_profiles_delete_confirm,
                        target.name,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        profileToDelete = null
                        scope.launch {
                            isBusy = true
                            try {
                                runCatching {
                                    LayoutProfileManager.deleteProfile(context, target.id)
                                }.onSuccess { updated ->
                                    registry = updated
                                    Toast.makeText(
                                        context,
                                        context.getString(
                                            R.string.zx_layout_profiles_deleted_toast,
                                            target.name,
                                        ),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        R.string.zx_layout_profiles_action_error,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            } finally {
                                isBusy = false
                            }
                        }
                    },
                ) {
                    Text(text = stringResource(id = R.string.zx_layout_profiles_delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) {
                    Text(text = stringResource(id = android.R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun LayoutProfileCard(
    profile: LayoutProfile,
    isActive: Boolean,
    enabled: Boolean,
    onSwitch: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val formattedDate = remember(profile.updatedAtMillis) {
        dateFormatter.format(Date(profile.updatedAtMillis))
    }

    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isActive) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(id = R.string.zx_layout_profiles_active_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            id = R.string.zx_layout_profiles_meta_format,
                            formattedDate,
                            profile.gridColumns,
                            profile.gridRows,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilledTonalButton(
                    onClick = onSwitch,
                    enabled = enabled,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(id = R.string.zx_layout_profiles_switch_action))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onRename, enabled = enabled) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(id = R.string.zx_layout_profiles_rename_action),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDelete, enabled = enabled) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(id = R.string.zx_layout_profiles_delete_action),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveLayoutProfileDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val presetWork = stringResource(id = R.string.zx_layout_profiles_preset_work)
    val presetWeekend = stringResource(id = R.string.zx_layout_profiles_preset_weekend)
    val presetMinimal = stringResource(id = R.string.zx_layout_profiles_preset_minimal)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(text = stringResource(id = R.string.zx_layout_profiles_save_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(text = stringResource(id = R.string.zx_layout_profiles_name_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(presetWork, presetWeekend, presetMinimal).forEach { preset ->
                        AssistChip(
                            onClick = { name = preset },
                            label = { Text(text = preset) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                enabled = name.trim().isNotEmpty(),
            ) {
                Text(text = stringResource(id = R.string.zx_layout_profiles_save_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun RenameLayoutProfileDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(text = stringResource(id = R.string.zx_layout_profiles_rename_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(text = stringResource(id = R.string.zx_layout_profiles_name_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.trim().isNotEmpty(),
            ) {
                Text(text = stringResource(id = R.string.zx_layout_profiles_save_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = android.R.string.cancel))
            }
        },
    )
}
