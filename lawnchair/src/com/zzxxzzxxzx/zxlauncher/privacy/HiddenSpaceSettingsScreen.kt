package com.zzxxzzxxzx.zxlauncher.privacy

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R

@Composable
fun HiddenSpaceSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val initialConfig = remember(context) { HiddenSpaceStorage.ensureLoaded(context) }

    val config by HiddenSpaceStorage.state.collectAsState()
    val hasMasterPin = initialConfig.masterPinHash.isNotEmpty()
    val requiresBiometric = initialConfig.requireBiometric
    val requiresGate = initialConfig.enabled && (requiresBiometric || hasMasterPin)
    var isAuthorized by remember(requiresGate) { mutableStateOf(!requiresGate) }
    var gateLaunched by remember { mutableStateOf(false) }
    var gatePinInput by remember { mutableStateOf("") }
    var gatePinError by remember { mutableStateOf(false) }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isAuthorized = true
        }
    }

    LaunchedEffect(requiresGate, requiresBiometric, isAuthorized) {
        if (requiresGate && requiresBiometric && !isAuthorized && !gateLaunched) {
            gateLaunched = true
            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
        }
    }

    var showSecretCodeDialog by remember { mutableStateOf(false) }
    var showHiddenAppsPicker by remember { mutableStateOf(false) }
    var showDecoyAppsPicker by remember { mutableStateOf(false) }
    var pinDialogMode by remember { mutableStateOf<PinDialogMode?>(null) }

    PreferenceLayout(
        label = stringResource(R.string.zx_hidden_space_title),
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        if (!isAuthorized) {
            PreferenceGroup(heading = stringResource(R.string.zx_hidden_space_security_section)) {
                if (hasMasterPin) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = gatePinInput,
                            onValueChange = {
                                gatePinInput = it.filter(Char::isDigit).take(8)
                                gatePinError = false
                            },
                            label = { Text(stringResource(R.string.zx_hidden_space_master_pin_title)) },
                            singleLine = true,
                            isError = gatePinError,
                            supportingText = if (gatePinError) {
                                { Text(stringResource(R.string.zx_hidden_space_pin_invalid)) }
                            } else {
                                null
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                if (HiddenSpaceStorage.hashPin(gatePinInput) == config.masterPinHash) {
                                    gatePinError = false
                                    isAuthorized = true
                                } else {
                                    gatePinError = true
                                }
                            },
                            enabled = gatePinInput.length >= 4,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.zx_hidden_space_unlock_pin_btn))
                        }
                    }
                }
                if (requiresBiometric) {
                    ClickablePreference(
                        label = stringResource(R.string.zx_hidden_space_unlock_biometric_btn),
                        subtitle = stringResource(R.string.zx_hidden_space_unlock_desc),
                        onClick = {
                            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                        },
                    )
                }
            }
            return@PreferenceLayout
        }

        PreferenceGroup(heading = stringResource(R.string.zx_hidden_space_general_section)) {
            PrivacySwitchRow(
                title = stringResource(R.string.zx_hidden_space_enable_title),
                subtitle = stringResource(R.string.zx_hidden_space_enable_desc),
                checked = config.enabled,
                onCheckedChange = { enabled ->
                    HiddenSpaceStorage.update(context) { it.copy(enabled = enabled) }
                },
            )

            if (config.enabled) {
                ClickablePreference(
                    label = stringResource(R.string.zx_hidden_space_manage_apps_title),
                    subtitle = stringResource(
                        R.string.zx_hidden_space_manage_apps_desc,
                        config.hiddenPackages.size,
                    ),
                    onClick = { showHiddenAppsPicker = true },
                )

                ClickablePreference(
                    label = stringResource(R.string.zx_hidden_space_open_now_title),
                    subtitle = stringResource(R.string.zx_hidden_space_open_now_desc),
                    onClick = { HiddenSpaceActivity.launch(context) },
                )
            }
        }

        if (config.enabled) {
            PreferenceGroup(heading = stringResource(R.string.zx_hidden_space_access_section)) {
                PrivacySwitchRow(
                    title = stringResource(R.string.zx_hidden_space_secret_code_toggle_title),
                    subtitle = stringResource(
                        R.string.zx_hidden_space_secret_code_toggle_desc,
                        config.secretCode,
                    ),
                    checked = config.accessBySecretCode,
                    onCheckedChange = { enabled ->
                        HiddenSpaceStorage.update(context) { it.copy(accessBySecretCode = enabled) }
                    },
                )

                if (config.accessBySecretCode) {
                    ClickablePreference(
                        label = stringResource(R.string.zx_hidden_space_secret_code_edit_title),
                        subtitle = config.secretCode,
                        onClick = { showSecretCodeDialog = true },
                    )
                }

                PrivacySwitchRow(
                    title = stringResource(R.string.zx_hidden_space_edge_shortcut_title),
                    subtitle = stringResource(R.string.zx_hidden_space_edge_shortcut_desc),
                    checked = config.accessByEdgeShortcut,
                    onCheckedChange = { enabled ->
                        HiddenSpaceStorage.update(context) { it.copy(accessByEdgeShortcut = enabled) }
                    },
                )
            }

            PreferenceGroup(heading = stringResource(R.string.zx_hidden_space_decoy_section)) {
                PrivacySwitchRow(
                    title = stringResource(R.string.zx_hidden_space_biometric_title),
                    subtitle = stringResource(R.string.zx_hidden_space_biometric_desc),
                    checked = config.requireBiometric,
                    onCheckedChange = { enabled ->
                        HiddenSpaceStorage.update(context) { it.copy(requireBiometric = enabled) }
                    },
                )

                ClickablePreference(
                    label = stringResource(R.string.zx_hidden_space_master_pin_title),
                    subtitle = stringResource(
                        if (config.masterPinHash.isNotEmpty()) {
                            R.string.zx_hidden_space_pin_set
                        } else {
                            R.string.zx_hidden_space_pin_not_set
                        },
                    ),
                    onClick = { pinDialogMode = PinDialogMode.MASTER },
                )

                ClickablePreference(
                    label = stringResource(R.string.zx_hidden_space_decoy_pin_title),
                    subtitle = stringResource(
                        if (config.decoyPinHash.isNotEmpty()) {
                            R.string.zx_hidden_space_pin_set
                        } else {
                            R.string.zx_hidden_space_decoy_pin_desc
                        },
                    ),
                    onClick = { pinDialogMode = PinDialogMode.DECOY },
                )

                ClickablePreference(
                    label = stringResource(R.string.zx_hidden_space_decoy_apps_title),
                    subtitle = stringResource(
                        R.string.zx_hidden_space_decoy_apps_desc,
                        config.decoyPackages.size,
                    ),
                    onClick = { showDecoyAppsPicker = true },
                )
            }
        }
    }

    if (showSecretCodeDialog) {
        var codeText by remember(config.secretCode) { mutableStateOf(config.secretCode) }
        AlertDialog(
            onDismissRequest = { showSecretCodeDialog = false },
            title = { Text(stringResource(R.string.zx_hidden_space_secret_code_edit_title)) },
            text = {
                OutlinedTextField(
                    value = codeText,
                    onValueChange = { codeText = it.take(16) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.zx_hidden_space_secret_code_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = codeText.trim()
                        if (cleaned.length >= 2) {
                            HiddenSpaceStorage.update(context) { it.copy(secretCode = cleaned) }
                            showSecretCodeDialog = false
                        }
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSecretCodeDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    val activePinMode = pinDialogMode
    if (activePinMode != null) {
        var pinText by remember(activePinMode) { mutableStateOf("") }
        val isMaster = activePinMode == PinDialogMode.MASTER
        AlertDialog(
            onDismissRequest = { pinDialogMode = null },
            title = {
                Text(
                    stringResource(
                        if (isMaster) {
                            R.string.zx_hidden_space_master_pin_title
                        } else {
                            R.string.zx_hidden_space_decoy_pin_title
                        },
                    ),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.zx_hidden_space_pin_rule_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = { pinText = it.filter(Char::isDigit).take(8) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        label = { Text(stringResource(R.string.zx_hidden_space_pin_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pinText.length < 4) return@TextButton
                        val newHash = HiddenSpaceStorage.hashPin(pinText)
                        val collides = if (isMaster) {
                            config.decoyPinHash.isNotEmpty() && newHash == config.decoyPinHash
                        } else {
                            config.masterPinHash.isNotEmpty() && newHash == config.masterPinHash
                        }
                        if (collides) {
                            Toast.makeText(
                                context,
                                R.string.zx_hidden_space_pin_collision_error,
                                Toast.LENGTH_SHORT,
                            ).show()
                            return@TextButton
                        }
                        HiddenSpaceStorage.update(context) { current ->
                            if (isMaster) {
                                current.copy(masterPinHash = newHash)
                            } else {
                                current.copy(decoyPinHash = newHash)
                            }
                        }
                        pinDialogMode = null
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                Row {
                    val hasExisting = if (isMaster) config.masterPinHash.isNotEmpty() else config.decoyPinHash.isNotEmpty()
                    if (hasExisting) {
                        TextButton(
                            onClick = {
                                HiddenSpaceStorage.update(context) { current ->
                                    if (isMaster) {
                                        current.copy(masterPinHash = "")
                                    } else {
                                        current.copy(decoyPinHash = "")
                                    }
                                }
                                pinDialogMode = null
                            },
                        ) {
                            Text(stringResource(R.string.zx_hidden_space_pin_clear))
                        }
                    }
                    TextButton(onClick = { pinDialogMode = null }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            },
        )
    }

    if (showHiddenAppsPicker) {
        AppMultiSelectDialog(
            title = stringResource(R.string.zx_hidden_space_manage_apps_title),
            selectedPackages = config.hiddenPackages,
            onToggle = { pkg -> HiddenSpaceStorage.toggleHiddenPackage(context, pkg) },
            onDismiss = { showHiddenAppsPicker = false },
        )
    }

    if (showDecoyAppsPicker) {
        AppMultiSelectDialog(
            title = stringResource(R.string.zx_hidden_space_decoy_apps_title),
            selectedPackages = config.decoyPackages,
            excludedPackages = config.hiddenPackages,
            onToggle = { pkg -> HiddenSpaceStorage.toggleDecoyPackage(context, pkg) },
            onDismiss = { showDecoyAppsPicker = false },
        )
    }
}

private enum class PinDialogMode {
    MASTER,
    DECOY,
}

@Composable
private fun AppMultiSelectDialog(
    title: String,
    selectedPackages: Set<String>,
    excludedPackages: Set<String> = emptySet(),
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val allApps by produceState(initialValue = emptyList<InstalledAppItem>(), context, excludedPackages) {
        value = withContext(Dispatchers.IO) {
            HiddenSpaceStorage.loadLaunchableApps(context)
                .filterNot { it.packageName in excludedPackages }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
            ) {
                items(allApps, key = { it.packageName }) { app ->
                    val checked = app.packageName in selectedPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(app.packageName) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggle(app.packageName) },
                        )
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        },
    )
}

@Composable
private fun PrivacySwitchRow(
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
