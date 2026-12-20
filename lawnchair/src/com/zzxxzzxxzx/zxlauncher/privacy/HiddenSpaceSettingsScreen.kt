package com.zzxxzzxxzx.zxlauncher.privacy

import android.app.Activity
import android.app.KeyguardManager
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenSpaceSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val initialConfig = remember(context) { HiddenSpaceStorage.ensureLoaded(context) }

    val config by HiddenSpaceStorage.state.collectAsState()
    val hasMasterPin = initialConfig.masterPinHash.isNotEmpty()
    val hasAnyPin = hasMasterPin || initialConfig.decoyPinHash.isNotEmpty()
    val requiresBiometric = initialConfig.requireBiometric
    val requiresGate = initialConfig.enabled && (requiresBiometric || hasAnyPin)
    var isAuthorized by remember(requiresGate) { mutableStateOf(!requiresGate) }
    var gateLaunched by remember { mutableStateOf(false) }
    var gatePinInput by remember { mutableStateOf("") }
    var gatePinError by remember { mutableStateOf(false) }
    var gateVerifying by remember { mutableStateOf(false) }
    var gateLockoutSec by remember {
        mutableIntStateOf(((HiddenSpaceStorage.getRemainingLockoutMs(context) + 999L) / 1000L).toInt())
    }
    val coroutineScope = rememberCoroutineScope()

    ObserveSecurityLifecycle(enableFlagSecure = true) {
        if (requiresGate) {
            isAuthorized = false
            gateLaunched = false
            gatePinInput = ""
            gatePinError = false
        }
    }

    LaunchedEffect(gateLockoutSec) {
        if (gateLockoutSec > 0) {
            delay(1000L)
            gateLockoutSec = ((HiddenSpaceStorage.getRemainingLockoutMs(context) + 999L) / 1000L).toInt()
        }
    }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            HiddenSpaceStorage.clearPinLockout(context)
            gateLockoutSec = 0
            isAuthorized = true
        }
    }

    LaunchedEffect(requiresGate, requiresBiometric, isAuthorized) {
        if (requiresGate && requiresBiometric && !isAuthorized && !gateLaunched) {
            val isDeviceSecure = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
            if (isDeviceSecure) {
                gateLaunched = true
                authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
            }
        }
    }

    var showSecretCodeDialog by remember { mutableStateOf(false) }
    var showHiddenAppsPicker by remember { mutableStateOf(false) }
    var showDecoyAppsPicker by remember { mutableStateOf(false) }
    var pinDialogMode by remember { mutableStateOf<PinDialogMode?>(null) }

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_hidden_space_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        if (!isAuthorized) {
            M3PreferenceGroup(heading = stringResource(R.string.zx_hidden_space_security_section)) {
                if (hasMasterPin) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val isGateLockedOut = gateLockoutSec > 0
                        OutlinedTextField(
                            value = gatePinInput,
                            onValueChange = {
                                if (!isGateLockedOut && !gateVerifying) {
                                    gatePinInput = it.filter(Char::isDigit).take(8)
                                    gatePinError = false
                                }
                            },
                            enabled = !isGateLockedOut && !gateVerifying,
                            label = { Text(stringResource(R.string.zx_hidden_space_master_pin_title)) },
                            singleLine = true,
                            isError = gatePinError || isGateLockedOut,
                            supportingText = when {
                                isGateLockedOut -> {
                                    {
                                        Text(
                                            stringResource(
                                                R.string.zx_hidden_space_pin_lockout,
                                                gateLockoutSec,
                                            ),
                                        )
                                    }
                                }
                                gatePinError -> {
                                    { Text(stringResource(R.string.zx_hidden_space_pin_invalid)) }
                                }
                                else -> null
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                if (gateVerifying || gatePinInput.length < 4) return@Button
                                val remaining = ((HiddenSpaceStorage.getRemainingLockoutMs(context) + 999L) / 1000L).toInt()
                                if (remaining > 0) {
                                    gateLockoutSec = remaining
                                    gatePinError = true
                                    return@Button
                                }
                                val submitted = gatePinInput
                                gateVerifying = true
                                coroutineScope.launch {
                                    val ok = withContext(Dispatchers.Default) {
                                        HiddenSpaceStorage.verifyMasterPin(context, submitted)
                                    }
                                    gateVerifying = false
                                    if (ok) {
                                        gateLockoutSec = 0
                                        gatePinError = false
                                        isAuthorized = true
                                    } else {
                                        gateLockoutSec = ((HiddenSpaceStorage.getRemainingLockoutMs(context) + 999L) / 1000L).toInt()
                                        gatePinInput = ""
                                        gatePinError = true
                                    }
                                }
                            },
                            enabled = !isGateLockedOut && !gateVerifying && gatePinInput.length >= 4,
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
                        icon = Icons.Rounded.Fingerprint,
                        onClick = {
                            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                        },
                    )
                }
            }
            return@M3SettingsColumnScreen
        }

        M3PreferenceGroup(heading = stringResource(R.string.zx_hidden_space_general_section)) {
            PrivacySwitchRow(
                title = stringResource(R.string.zx_hidden_space_enable_title),
                subtitle = stringResource(R.string.zx_hidden_space_enable_desc),
                icon = Icons.Rounded.VisibilityOff,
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
                    icon = Icons.Rounded.Apps,
                    onClick = { showHiddenAppsPicker = true },
                )

                ClickablePreference(
                    label = stringResource(R.string.zx_hidden_space_open_now_title),
                    subtitle = stringResource(R.string.zx_hidden_space_open_now_desc),
                    icon = Icons.Rounded.LockOpen,
                    onClick = { HiddenSpaceActivity.launch(context) },
                )
            }
        }

        if (config.enabled) {
            M3PreferenceGroup(heading = stringResource(R.string.zx_hidden_space_access_section)) {
                PrivacySwitchRow(
                    title = stringResource(R.string.zx_hidden_space_secret_code_toggle_title),
                    subtitle = stringResource(
                        R.string.zx_hidden_space_secret_code_toggle_desc,
                        config.secretCode,
                    ),
                    icon = Icons.Rounded.Dialpad,
                    checked = config.accessBySecretCode,
                    onCheckedChange = { enabled ->
                        HiddenSpaceStorage.update(context) { it.copy(accessBySecretCode = enabled) }
                    },
                )

                if (config.accessBySecretCode) {
                    ClickablePreference(
                        label = stringResource(R.string.zx_hidden_space_secret_code_edit_title),
                        subtitle = config.secretCode,
                        icon = Icons.Rounded.Key,
                        onClick = { showSecretCodeDialog = true },
                    )
                }

                PrivacySwitchRow(
                    title = stringResource(R.string.zx_hidden_space_edge_shortcut_title),
                    subtitle = stringResource(R.string.zx_hidden_space_edge_shortcut_desc),
                    icon = Icons.Rounded.ViewSidebar,
                    checked = config.accessByEdgeShortcut,
                    onCheckedChange = { enabled ->
                        HiddenSpaceStorage.update(context) { it.copy(accessByEdgeShortcut = enabled) }
                    },
                )
            }

            M3PreferenceGroup(heading = stringResource(R.string.zx_hidden_space_decoy_section)) {
                PrivacySwitchRow(
                    title = stringResource(R.string.zx_hidden_space_biometric_title),
                    subtitle = stringResource(R.string.zx_hidden_space_biometric_desc),
                    icon = Icons.Rounded.Fingerprint,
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
                    icon = Icons.Rounded.Password,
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
                    icon = Icons.Rounded.Pin,
                    onClick = { pinDialogMode = PinDialogMode.DECOY },
                )

                ClickablePreference(
                    label = stringResource(R.string.zx_hidden_space_decoy_apps_title),
                    subtitle = stringResource(
                        R.string.zx_hidden_space_decoy_apps_desc,
                        config.decoyPackages.size,
                    ),
                    icon = Icons.Rounded.Shield,
                    onClick = { showDecoyAppsPicker = true },
                )
            }
        }
    }

    if (showSecretCodeDialog) {
        var codeText by remember(config.secretCode) { mutableStateOf(config.secretCode) }
        AlertDialog(
            onDismissRequest = { showSecretCodeDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
        var savingPin by remember(activePinMode) { mutableStateOf(false) }
        val isMaster = activePinMode == PinDialogMode.MASTER
        val pinSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val hasExisting = if (isMaster) config.masterPinHash.isNotEmpty() else config.decoyPinHash.isNotEmpty()

        ModalBottomSheet(
            onDismissRequest = { pinDialogMode = null },
            sheetState = pinSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(
                        if (isMaster) {
                            R.string.zx_hidden_space_master_pin_title
                        } else {
                            R.string.zx_hidden_space_decoy_pin_title
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.zx_hidden_space_pin_rule_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pinText,
                    onValueChange = { pinText = it.filter(Char::isDigit).take(8) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    label = { Text(stringResource(R.string.zx_hidden_space_pin_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
                    FilledTonalButton(
                        onClick = { pinDialogMode = null },
                        shape = CircleShape,
                    ) {
                        Text(stringResource(android.R.string.cancel))
                    }
                    Button(
                        enabled = !savingPin && pinText.length >= 4,
                        shape = CircleShape,
                        onClick = {
                            if (savingPin) return@Button
                            val candidate = pinText
                            val otherHash = if (isMaster) config.decoyPinHash else config.masterPinHash
                            savingPin = true
                            coroutineScope.launch {
                                val (collides, newHash) = withContext(Dispatchers.Default) {
                                    val isCollision = otherHash.isNotEmpty() &&
                                        HiddenSpaceStorage.verifyPin(candidate, otherHash)
                                    if (isCollision) {
                                        true to ""
                                    } else {
                                        false to HiddenSpaceStorage.hashPin(candidate)
                                    }
                                }
                                savingPin = false
                                if (collides) {
                                    Toast.makeText(
                                        context,
                                        R.string.zx_hidden_space_pin_collision_error,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    return@launch
                                }
                                HiddenSpaceStorage.update(context) { current ->
                                    if (isMaster) {
                                        current.copy(masterPinHash = newHash)
                                    } else {
                                        current.copy(decoyPinHash = newHash)
                                    }
                                }
                                pinDialogMode = null
                            }
                        },
                    ) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            }
        }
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
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
            ) {
                items(
                    items = allApps,
                    key = { it.packageName },
                    contentType = { "hidden_space_app_item" },
                ) { app ->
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
    icon: ImageVector? = null,
) {
    M3SwitchPreference(
        title = title,
        summary = subtitle,
        icon = icon,
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}
