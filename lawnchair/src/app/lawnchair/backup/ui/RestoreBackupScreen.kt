package app.lawnchair.backup.ui

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.lawnchair.backup.LawnchairBackup
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.DummyLauncherBox
import app.lawnchair.ui.preferences.components.controls.FlagSwitchPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.RestoreBackup
import app.lawnchair.util.BackHandler
import app.lawnchair.util.hasFlag
import app.lawnchair.util.restartLauncher
import com.android.launcher3.R
import java.text.DateFormat
import java.util.Base64
import java.util.Date
import kotlinx.coroutines.launch

internal fun decodeBackupUri(encoded: String): android.net.Uri? {
    val decodedBytes = runCatching {
        Base64.getUrlDecoder().decode(encoded)
    }.recoverCatching {
        Base64.getDecoder().decode(encoded)
    }.getOrNull() ?: return null
    return runCatching { String(decodedBytes).toUri() }.getOrNull()
}

internal fun encodeBackupUri(uri: android.net.Uri): String {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(uri.toString().toByteArray())
}

fun NavGraphBuilder.restoreBackupGraph() {
    composable<RestoreBackup> { backStackEntry ->
        val route: RestoreBackup = backStackEntry.toRoute()
        val backupUri = remember(route.base64Uri) { decodeBackupUri(route.base64Uri) }
        val viewModel: RestoreBackupViewModel = viewModel()
        if (backupUri == null) {
            val context = LocalContext.current
            val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            LaunchedEffect(Unit) {
                Toast.makeText(context, R.string.invalid_backup_file, Toast.LENGTH_SHORT).show()
                backDispatcher?.onBackPressed()
            }
            return@composable
        }
        DisposableEffect(backupUri) {
            viewModel.init(backupUri)
            onDispose { }
        }
        RestoreBackupScreen(viewModel = viewModel)
    }
}

@Composable
fun RestoreBackupScreen(
    modifier: Modifier = Modifier,
    viewModel: RestoreBackupViewModel = viewModel(),
) {
    val isPortrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    val scrollState = rememberScrollState()
    val uiState = viewModel.uiState.collectAsStateWithLifecycle().value

    PreferenceLayout(
        label = stringResource(id = R.string.restore_backup),
        modifier = modifier.imePadding(),
        backArrowVisible = !LocalIsExpandedScreen.current,
        scrollState = scrollState,
    ) {
        when (uiState) {
            is RestoreBackupUiState.Success -> RestoreBackupOptions(
                isPortrait = isPortrait,
                backup = uiState.backup,
                viewModel = viewModel,
            )

            is RestoreBackupUiState.PasswordRequired -> EncryptedBackupUnlockPanel(
                wrongPassword = uiState.wrongPassword,
                unlocking = uiState.unlocking,
                onPasswordChanged = viewModel::clearWrongPassword,
                onUnlock = viewModel::unlockWithPassword,
            )

            is RestoreBackupUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
            }

            is RestoreBackupUiState.Error -> {
                val context = LocalContext.current
                val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                LaunchedEffect(Unit) {
                    Toast.makeText(context, R.string.invalid_backup_file, Toast.LENGTH_SHORT).show()
                    backDispatcher?.onBackPressed()
                }
            }
        }
    }
}

@Composable
private fun EncryptedBackupUnlockPanel(
    wrongPassword: Boolean,
    unlocking: Boolean,
    onPasswordChanged: () -> Unit,
    onUnlock: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val togglePasswordDesc = stringResource(
        id = if (showPassword) R.string.zx_backup_hide_password else R.string.zx_backup_show_password,
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = stringResource(id = R.string.zx_backup_encrypted_prompt_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(id = R.string.zx_backup_encrypted_prompt_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    onPasswordChanged()
                },
                label = { Text(stringResource(id = R.string.zx_backup_password_label)) },
                singleLine = true,
                enabled = !unlocking,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (password.isNotEmpty() && !unlocking) {
                            onUnlock(password)
                        }
                    },
                ),
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = togglePasswordDesc,
                        )
                    }
                },
                isError = wrongPassword,
                supportingText = if (wrongPassword) {
                    { Text(stringResource(id = R.string.zx_backup_wrong_password)) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onUnlock(password) },
                enabled = password.isNotEmpty() && !unlocking,
                modifier = Modifier.fillMaxWidth(),
                shapes = ButtonDefaults.shapes(),
            ) {
                if (unlocking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                } else {
                    Text(text = stringResource(id = R.string.zx_backup_decrypt_button))
                }
            }
        }
    }
}

@Composable
fun ColumnScope.RestoreBackupOptions(
    isPortrait: Boolean,
    backup: LawnchairBackup,
    modifier: Modifier = Modifier,
    viewModel: RestoreBackupViewModel = viewModel(),
) {
    val backupContents = backup.info.contents
    val contents by viewModel.backupContents.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var restoringBackup by remember { mutableStateOf(false) }
    if (restoringBackup) {
        BackHandler {}
    }

    fun restoreBackup() {
        if (restoringBackup) return
        scope.launch {
            restoringBackup = true
            try {
                backup.restore(contents)
                Toast.makeText(context, R.string.backup_restore_success, Toast.LENGTH_SHORT).show()
                restartLauncher(context)
            } catch (t: Throwable) {
                Log.e("RestoreBackupScreen", "failed to restore backup", t)
                Toast.makeText(context, R.string.backup_restore_error, Toast.LENGTH_SHORT).show()
            } finally {
                restoringBackup = false
            }
        }
    }

    val wallpaper = backup.wallpaper
    val screenshot = backup.screenshot?.takeIf { it.width > 1 && it.height > 1 }
    val hasPreview = (contents.hasFlag(LawnchairBackup.INCLUDE_WALLPAPER) && wallpaper != null) ||
        (contents.hasFlag(LawnchairBackup.INCLUDE_LAYOUT_AND_SETTINGS) && screenshot != null)

    if (isPortrait && hasPreview) {
        DummyLauncherBox(
            modifier = Modifier
                .padding(top = 8.dp)
                .height(240.dp)
                .align(Alignment.CenterHorizontally)
                .clip(MaterialTheme.shapes.large),
            darkText = backup.info.previewDarkText,
        ) {
            if (contents.hasFlag(LawnchairBackup.INCLUDE_WALLPAPER) && wallpaper != null) {
                Image(
                    bitmap = wallpaper.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillHeight,
                )
            }
            if (contents.hasFlag(LawnchairBackup.INCLUDE_LAYOUT_AND_SETTINGS) && screenshot != null) {
                Image(
                    bitmap = screenshot.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillHeight,
                )
            }
        }
    }

    BackupSummaryCard(backup)

    PreferenceGroup(
        modifier = modifier,
        heading = stringResource(id = R.string.what_to_restore),
    ) {
        FlagSwitchPreference(
            flags = contents,
            setFlags = viewModel::setBackupContents,
            mask = LawnchairBackup.INCLUDE_LAYOUT_AND_SETTINGS,
            label = stringResource(id = R.string.backup_content_layout_and_settings),
            enabled = backupContents.hasFlag(LawnchairBackup.INCLUDE_LAYOUT_AND_SETTINGS),
        )
        FlagSwitchPreference(
            flags = contents,
            setFlags = viewModel::setBackupContents,
            mask = LawnchairBackup.INCLUDE_DRAWER_TABS,
            label = stringResource(id = R.string.backup_content_drawer_tabs),
            enabled = backupContents.hasFlag(LawnchairBackup.INCLUDE_DRAWER_TABS),
        )
        FlagSwitchPreference(
            flags = contents,
            setFlags = viewModel::setBackupContents,
            mask = LawnchairBackup.INCLUDE_APP_LOCK,
            label = stringResource(id = R.string.backup_content_app_lock),
            enabled = backupContents.hasFlag(LawnchairBackup.INCLUDE_APP_LOCK),
        )
        FlagSwitchPreference(
            flags = contents,
            setFlags = viewModel::setBackupContents,
            mask = LawnchairBackup.INCLUDE_WALLPAPER,
            label = stringResource(id = R.string.backup_content_wallpaper),
            enabled = backupContents.hasFlag(LawnchairBackup.INCLUDE_WALLPAPER),
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .padding(horizontal = 16.dp),
    ) {
        Button(
            onClick = { restoreBackup() },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(),
            enabled = contents != 0 && !restoringBackup,
            shapes = ButtonDefaults.shapes(),
        ) {
            if (restoringBackup) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current,
                )
            } else {
                Text(text = stringResource(id = R.string.action_restore))
            }
        }
    }
}

@Composable
fun restoreBackupOpener(): () -> Unit {
    val navController = LocalNavController.current

    val request = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = it.data?.data ?: return@rememberLauncherForActivityResult

        navController.navigate(RestoreBackup(encodeBackupUri(uri)))
    }

    return {
        Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, LawnchairBackup.EXTRA_MIME_TYPES)
            .let { request.launch(it) }
    }
}

@Composable
private fun BackupSummaryCard(backup: LawnchairBackup, modifier: Modifier = Modifier) {
    val info = backup.info
    val unknown = stringResource(id = R.string.backup_summary_unknown)
    val version = info.versionName.ifEmpty { info.lawnchairVersion.takeIf { it > 0 }?.toString() ?: unknown }
    val date = if (info.hasCreatedAt()) {
        DateFormat.getDateTimeInstance().format(Date(info.createdAt.seconds * 1000))
    } else {
        unknown
    }
    val itemLabels = LawnchairBackup.contentOptions
        .filter { info.contents.hasFlag(it.first) }
        .map { stringResource(id = it.second) }
    val items = itemLabels.joinToString(", ").ifEmpty { unknown }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(id = R.string.backup_summary_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(bottom = 2.dp),
            )
            Text(
                text = stringResource(id = R.string.backup_summary_version, version),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(id = R.string.backup_summary_date, date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(id = R.string.backup_summary_items, items),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            backup.zxMetadata?.let { meta ->
                if (meta.gridColumns > 0 && meta.gridRows > 0) {
                    Text(
                        text = stringResource(id = R.string.backup_summary_grid, meta.gridColumns, meta.gridRows),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                meta.drawerTabs?.let { tabs ->
                    Text(
                        text = stringResource(id = R.string.backup_summary_drawer_tabs, tabs.tabs.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                meta.appLock?.let { lock ->
                    Text(
                        text = stringResource(id = R.string.backup_summary_app_lock, lock.lockedPackages.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text(
                text = stringResource(id = R.string.backup_summary_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
