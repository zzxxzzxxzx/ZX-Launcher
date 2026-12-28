package app.lawnchair.backup.ui

import android.app.Activity
import android.app.WallpaperManager
import android.content.Intent
import android.content.res.Configuration
import android.provider.DocumentsContract
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lawnchair.backup.LawnchairBackup
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.DummyLauncherBox
import app.lawnchair.ui.preferences.components.WallpaperAccessPermissionDialog
import app.lawnchair.ui.preferences.components.WallpaperPreview
import app.lawnchair.ui.preferences.components.WithWallpaper
import app.lawnchair.ui.preferences.components.controls.FlagSwitchPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.util.BackHandler
import app.lawnchair.util.FileAccessState
import app.lawnchair.util.hasFlag
import app.lawnchair.util.removeFlag
import com.android.launcher3.R
import kotlinx.coroutines.launch

@Composable
fun CreateBackupScreen(
    viewModel: CreateBackupViewModel,
    modifier: Modifier = Modifier,
) {
    val contents by viewModel.backupContents.collectAsStateWithLifecycle()
    val screenshot by viewModel.screenshot.collectAsStateWithLifecycle()
    val screenshotDone by viewModel.screenshotDone.collectAsStateWithLifecycle()

    val isPortrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    val scrollState = rememberScrollState()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val hasLiveWallpaper = remember { WallpaperManager.getInstance(context).wallpaperInfo != null }
    val allFilesAccessState by viewModel.allFilesAccessState.collectAsStateWithLifecycle()
    val wallpaperAccessState by viewModel.wallpaperAccessState.collectAsStateWithLifecycle()
    val hasWallpaperPermission = wallpaperAccessState == FileAccessState.Full

    var showPermissionDialog by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshFilePermissionStates()
        onPauseOrDispose { }
    }
    var encryptBackup by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val passwordValid = !encryptBackup || (backupPassword.length >= 4 && backupPassword == confirmPassword)

    val scope = rememberCoroutineScope()
    var creatingBackup by remember { mutableStateOf(false) }
    if (creatingBackup) {
        BackHandler {}
    }

    val navController = LocalNavController.current
    val request = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = it.data?.data ?: return@rememberLauncherForActivityResult
        if (creatingBackup) return@rememberLauncherForActivityResult
        scope.launch {
            creatingBackup = true
            try {
                val activePassword = if (encryptBackup) backupPassword else null
                LawnchairBackup.create(context, contents, screenshot, uri, password = activePassword)
                navController.popBackStack()
                Toast.makeText(context, R.string.backup_create_success, Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Log.e("CreateBackupScreen", "failed to create backup", t)
                Toast.makeText(context, R.string.backup_create_error, Toast.LENGTH_SHORT).show()
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
            } finally {
                creatingBackup = false
            }
        }
    }

    fun launchPicker() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        intent.putExtra(Intent.EXTRA_TITLE, LawnchairBackup.generateBackupFileName())
        request.launch(intent)
    }

    PreferenceLayout(
        label = stringResource(id = R.string.create_backup),
        modifier = modifier.imePadding(),
        isExpandedScreen = LocalIsExpandedScreen.current,
        backArrowVisible = !LocalIsExpandedScreen.current,
        scrollState = scrollState,
    ) {
        DisposableEffect(contents, hasLiveWallpaper, hasWallpaperPermission) {
            val cannotBackupWallpaper = hasLiveWallpaper || !hasWallpaperPermission
            if (contents.hasFlag(LawnchairBackup.INCLUDE_WALLPAPER) && cannotBackupWallpaper) {
                viewModel.setBackupContents(contents.removeFlag(LawnchairBackup.INCLUDE_WALLPAPER))
            }
            onDispose { }
        }

        if (isPortrait) {
            WithWallpaper(
                displayWallpaperButton = false,
            ) { wallpaper ->
                DummyLauncherBox(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .height(240.dp)
                        .align(Alignment.CenterHorizontally)
                        .clip(MaterialTheme.shapes.large),
                ) {
                    if (contents.hasFlag(LawnchairBackup.INCLUDE_WALLPAPER)) {
                        WallpaperPreview(
                            wallpaper = wallpaper,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (contents.hasFlag(LawnchairBackup.INCLUDE_LAYOUT_AND_SETTINGS)) {
                        Image(
                            bitmap = screenshot.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillHeight,
                        )
                    }
                }
            }
        }

        PreferenceGroup(heading = stringResource(id = R.string.what_to_backup)) {
            FlagSwitchPreference(
                flags = contents,
                setFlags = viewModel::setBackupContents,
                mask = LawnchairBackup.INCLUDE_LAYOUT_AND_SETTINGS,
                label = stringResource(id = R.string.backup_content_layout_and_settings),
            )
            FlagSwitchPreference(
                flags = contents,
                setFlags = viewModel::setBackupContents,
                mask = LawnchairBackup.INCLUDE_DRAWER_TABS,
                label = stringResource(id = R.string.backup_content_drawer_tabs),
            )
            FlagSwitchPreference(
                flags = contents,
                setFlags = viewModel::setBackupContents,
                mask = LawnchairBackup.INCLUDE_APP_LOCK,
                label = stringResource(id = R.string.backup_content_app_lock),
            )
            FlagSwitchPreference(
                flags = contents,
                setFlags = {
                    if (it.hasFlag(LawnchairBackup.INCLUDE_WALLPAPER) && !hasWallpaperPermission) {
                        showPermissionDialog = true
                    } else {
                        viewModel.setBackupContents(it)
                    }
                },
                mask = LawnchairBackup.INCLUDE_WALLPAPER,
                label = stringResource(id = R.string.backup_content_wallpaper),
                description = if (hasLiveWallpaper) {
                    stringResource(id = R.string.zx_backup_live_wallpaper_unavailable)
                } else {
                    null
                },
                enabled = !hasLiveWallpaper,
            )
        }

        PreferenceGroup(heading = stringResource(id = R.string.zx_backup_encryption_section)) {
            SwitchPreference(
                checked = encryptBackup,
                onCheckedChange = {
                    encryptBackup = it
                    if (!it) {
                        backupPassword = ""
                        confirmPassword = ""
                    }
                },
                label = stringResource(id = R.string.zx_backup_encrypt_toggle_title),
                description = stringResource(id = R.string.zx_backup_encrypt_toggle_desc),
                icon = Icons.Rounded.Lock,
            )
            if (encryptBackup) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val visual = if (showPassword) VisualTransformation.None else PasswordVisualTransformation()
                    val togglePasswordDesc = stringResource(
                        id = if (showPassword) R.string.zx_backup_hide_password else R.string.zx_backup_show_password,
                    )
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it },
                        label = { Text(stringResource(id = R.string.zx_backup_password_label)) },
                        singleLine = true,
                        visualTransformation = visual,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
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
                        isError = backupPassword.isNotEmpty() && backupPassword.length < 4,
                        supportingText = if (backupPassword.isNotEmpty() && backupPassword.length < 4) {
                            { Text(stringResource(id = R.string.zx_backup_password_min_length)) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text(stringResource(id = R.string.zx_backup_password_confirm_label)) },
                        singleLine = true,
                        visualTransformation = visual,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() },
                        ),
                        shape = RoundedCornerShape(14.dp),
                        isError = confirmPassword.isNotEmpty() && confirmPassword != backupPassword,
                        supportingText = if (confirmPassword.isNotEmpty() && confirmPassword != backupPassword) {
                            { Text(stringResource(id = R.string.zx_backup_password_mismatch)) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .padding(horizontal = 16.dp),
        ) {
            Button(
                onClick = { launchPicker() },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(),
                enabled = contents != 0 && screenshotDone && !creatingBackup && passwordValid,
                shapes = ButtonDefaults.shapes(),
            ) {
                if (creatingBackup) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                } else {
                    Text(text = stringResource(id = R.string.action_create))
                }
            }
        }

        if (showPermissionDialog) {
            WallpaperAccessPermissionDialog(
                managedFilesChecked = allFilesAccessState != FileAccessState.Denied,
                onDismiss = {
                    showPermissionDialog = false
                },
                onPermissionRequest = {
                    viewModel.refreshFilePermissionStates()
                },
            )
        }
    }
}
