package com.zzxxzzxxzx.zxlauncher.palette

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockManager
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.backup.LayoutProfileManager
import com.zzxxzzxxzx.zxlauncher.effects.PresetModeManager
import com.zzxxzzxxzx.zxlauncher.effects.PresetRecipeImportActivity
import com.zzxxzzxxzx.zxlauncher.onboarding.ZxOnboardingActivity
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceActivity
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.privacy.InstalledAppItem
import com.zzxxzzxxzx.zxlauncher.privacy.PanicLockManager
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesManager
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesStorage
import com.zzxxzzxxzx.zxlauncher.sidebar.QuickLaunchPadActivity
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.vault.ClipboardEntry
import com.zzxxzzxxzx.zxlauncher.tools.vault.PinnedSnippetEntry
import com.zzxxzzxxzx.zxlauncher.tools.vault.QuickNoteEntry
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultRepository
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionConfig
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionService
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionStorage
import com.zzxxzzxxzx.zxlauncher.ui.cache.rememberCachedAppIcon
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppIconHelper
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppPinManager
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppRepository
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppShortcut
import com.zzxxzzxxzx.zxlauncher.widgets.core.HabitCountdownStorage
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxHabitCountdownWidgetProvider
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Keep
class QuickCommandPaletteActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SmartVaultRepository.ensureLoaded(this)
        WebAppRepository.ensureLoaded(this)
        HiddenSpaceStorage.ensureLoaded(this)
        AppWellbeingStorage.ensureLoaded(this)
        QuickCommandPaletteStorage.ensureLoaded(this)
        PresetModeManager.ensureLoaded(this)
        SmartRoutinesStorage.ensureLoaded(this)
        FocusSessionStorage.ensureLoaded(this)

        setContent {
            LawnchairTheme {
                QuickCommandPaletteSheet(
                    onDismiss = { finish() },
                )
            }
        }
    }

    companion object {
        @JvmStatic
        fun launch(context: Context) {
            runCatching {
                val intent = Intent(context, QuickCommandPaletteActivity::class.java).apply {
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                context.startActivity(intent)
            }
        }
    }
}

private data class PaletteCommand(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val icon: ImageVector,
    val keywords: List<String>,
    val action: (Context) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuickCommandPaletteSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    var query by remember { mutableStateOf("") }
    var showAliasDialog by remember { mutableStateOf(false) }
    val vaultData by SmartVaultRepository.data.collectAsState()
    val webApps by WebAppRepository.shortcuts.collectAsState()
    val wellbeingState by AppWellbeingStorage.state.collectAsState()
    val palettePrefs by QuickCommandPaletteStorage.state.collectAsState()

    val visibleApps by produceState<List<InstalledAppItem>>(initialValue = emptyList(), context) {
        value = withContext(Dispatchers.IO) {
            HiddenSpaceStorage.loadLaunchableApps(context).filter { app ->
                !HiddenSpaceStorage.isHiddenPackage(context, app.packageName) &&
                    !AppLockManager.shouldHideFromSearch(context, app.packageName)
            }
        }
    }

    val commands = remember(wellbeingState.focusModeEnabled) {
        listOf(
            PaletteCommand(
                id = "focus_session",
                titleRes = R.string.zx_focus_session_title,
                subtitleRes = R.string.zx_focus_session_desc,
                icon = Icons.Rounded.Timer,
                keywords = listOf("deep work", "pomodoro", "timer", "focus session", "โฟกัส", "จับเวลาโฟกัส"),
                action = { ctx -> FocusSessionActivity.launch(ctx) },
            ),
            PaletteCommand(
                id = "focus",
                titleRes = if (wellbeingState.focusModeEnabled) {
                    R.string.zx_palette_cmd_focus_off
                } else {
                    R.string.zx_palette_cmd_focus_on
                },
                subtitleRes = R.string.zx_palette_cmd_focus_desc,
                icon = Icons.Rounded.SelfImprovement,
                keywords = listOf("focus", "wellbeing", "โฟกัส", "สมาธิ"),
                action = { ctx ->
                    val next = !AppWellbeingStorage.ensureLoaded(ctx).focusModeEnabled
                    AppWellbeingStorage.setFocusModeEnabled(ctx, next)
                    Toast.makeText(
                        ctx,
                        if (next) R.string.zx_widget_focus_on_pill else R.string.zx_widget_focus_off_pill,
                        Toast.LENGTH_SHORT,
                    ).show()
                },
            ),
            PaletteCommand(
                id = "import_recipe",
                titleRes = R.string.zx_preset_import_title,
                subtitleRes = R.string.zx_preset_import_desc,
                icon = Icons.Rounded.QrCodeScanner,
                keywords = listOf("import", "recipe", "qr", "preset", "นำเข้า", "พรีเซต"),
                action = { ctx -> PresetRecipeImportActivity.launch(ctx) },
            ),
            PaletteCommand(
                id = "boost",
                titleRes = R.string.zx_booster_title,
                subtitleRes = R.string.zx_booster_description,
                icon = Icons.Rounded.Bolt,
                keywords = listOf("ram", "boost", "booster", "memory", "clean", "แรม", "เร่งความเร็ว"),
                action = { ctx -> RamBoosterActivity.launch(ctx) },
            ),
            PaletteCommand(
                id = "vault",
                titleRes = R.string.zx_vault_title,
                subtitleRes = R.string.zx_vault_description,
                icon = Icons.Rounded.Inventory2,
                keywords = listOf("vault", "clipboard", "snippet", "note", "qr", "คลิปบอร์ด", "โน้ต", "ข้อความ"),
                action = { ctx -> SmartVaultActivity.launch(ctx) },
            ),
            PaletteCommand(
                id = "panic",
                titleRes = R.string.zx_panic_lock_title,
                subtitleRes = R.string.zx_panic_lock_desc,
                icon = Icons.Rounded.Lock,
                keywords = listOf("panic", "lock", "secure", "privacy", "ล็อกด่วน", "ล็อก"),
                action = { ctx -> PanicLockManager.triggerPanicLock(ctx) },
            ),
            PaletteCommand(
                id = "hidden",
                titleRes = R.string.zx_hidden_space_title,
                subtitleRes = R.string.zx_hidden_space_description,
                icon = Icons.Rounded.Key,
                keywords = listOf("hidden", "secret", "space", "พื้นที่ลับ", "ซ่อนแอป"),
                action = { ctx -> HiddenSpaceActivity.launch(ctx) },
            ),
            PaletteCommand(
                id = "flashlight",
                titleRes = R.string.zx_shake_action_flashlight,
                subtitleRes = R.string.zx_palette_cmd_flashlight_desc,
                icon = Icons.Rounded.FlashlightOn,
                keywords = listOf("flash", "flashlight", "torch", "light", "ไฟฉาย"),
                action = { ctx ->
                    val state = QuickLaunchPadActivity.toggleFlashlight(ctx)
                    val msg = when (state) {
                        true -> R.string.zx_shake_flashlight_on
                        false -> R.string.zx_shake_flashlight_off
                        null -> R.string.zx_shake_flashlight_unavailable
                    }
                    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                },
            ),
            PaletteCommand(
                id = "presets",
                titleRes = R.string.zx_presets_title,
                subtitleRes = R.string.zx_presets_description,
                icon = Icons.Rounded.Palette,
                keywords = listOf("preset", "theme", "mood", "mode", "โปรไฟล์", "ธีม", "โหมด"),
                action = { ctx -> openSettingsDeepLink(ctx, "zxlauncher://settings/preset-modes") },
            ),
            PaletteCommand(
                id = "blur",
                titleRes = R.string.glass_blur_label,
                subtitleRes = R.string.glass_blur_description,
                icon = Icons.Rounded.BlurOn,
                keywords = listOf("blur", "glass", "liquid", "background", "เบลอ", "กระจก", "พื้นหลัง"),
                action = { ctx -> openSettingsDeepLink(ctx, "zxlauncher://settings/glass-blur") },
            ),
            PaletteCommand(
                id = "edge_glow",
                titleRes = R.string.zx_edge_glow_section,
                subtitleRes = R.string.zx_edge_glow_enable_desc,
                icon = Icons.Rounded.AutoAwesome,
                keywords = listOf("edge", "glow", "aura", "แสงขอบจอ", "เอฟเฟกต์"),
                action = { ctx -> openSettingsDeepLink(ctx, "zxlauncher://settings/zx-effects") },
            ),
            PaletteCommand(
                id = "security_log",
                titleRes = R.string.zx_security_log_title,
                subtitleRes = R.string.zx_security_log_description,
                icon = Icons.Rounded.GppGood,
                keywords = listOf("security", "log", "intruder", "ประวัติความปลอดภัย", "ความปลอดภัย"),
                action = { ctx -> openSettingsDeepLink(ctx, "zxlauncher://settings/security-log") },
            ),
            PaletteCommand(
                id = "backup",
                titleRes = R.string.backup_and_restore_label,
                subtitleRes = R.string.backup_and_restore_description,
                icon = Icons.Rounded.Backup,
                keywords = listOf("backup", "restore", "สำรองข้อมูล", "กู้คืน"),
                action = { ctx -> openSettingsDeepLink(ctx, "zxlauncher://settings/backup-restore") },
            ),
            PaletteCommand(
                id = "routines",
                titleRes = R.string.zx_routines_title,
                subtitleRes = R.string.zx_routines_description,
                icon = Icons.Rounded.Schedule,
                keywords = listOf("routine", "routines", "auto", "schedule", "กิจวัตร", "อัตโนมัติ", "เวลา"),
                action = { ctx -> openSettingsDeepLink(ctx, "zxlauncher://settings/smart-routines") },
            ),
            PaletteCommand(
                id = "mindful",
                titleRes = R.string.zx_mindful_title,
                subtitleRes = R.string.zx_mindful_description,
                icon = Icons.Rounded.SelfImprovement,
                keywords = listOf("mindful", "breathe", "pause", "ชะลอ", "หายใจ", "โฟกัส"),
                action = { ctx -> openSettingsDeepLink(ctx, "zxlauncher://settings/app-wellbeing") },
            ),
            PaletteCommand(
                id = "setup",
                titleRes = R.string.zx_onboarding_title,
                subtitleRes = R.string.zx_onboarding_subtitle,
                icon = Icons.Rounded.RocketLaunch,
                keywords = listOf("setup", "wizard", "onboarding", "start", "ตั้งค่าเริ่มต้น", "วิซาร์ด"),
                action = { ctx -> ZxOnboardingActivity.launch(ctx) },
            ),
            PaletteCommand(
                id = "settings",
                titleRes = R.string.settings_button_text,
                subtitleRes = R.string.zx_palette_cmd_settings_desc,
                icon = Icons.Rounded.Settings,
                keywords = listOf("settings", "preferences", "ตั้งค่า"),
                action = { ctx -> openSettingsDeepLink(ctx, "zxlauncher://settings") },
            ),
        )
    }

    val evalResult by remember(query) {
        derivedStateOf { QuickMathAndUnitEngine.evaluate(query) }
    }
    val parsedAction by remember(query, palettePrefs.aliases) {
        derivedStateOf { QuickPaletteActionParser.parseWithAliases(query, palettePrefs.aliases) }
    }

    val trimmedQuery = query.trim()
    val lowerQuery = trimmedQuery.lowercase(Locale.ROOT)

    val matchedCommands by remember(lowerQuery, commands) {
        derivedStateOf {
            if (lowerQuery.isEmpty()) {
                emptyList()
            } else {
                commands.filter { cmd ->
                    context.getString(cmd.titleRes).lowercase(Locale.ROOT).contains(lowerQuery) ||
                        cmd.keywords.any { it.contains(lowerQuery) }
                }.take(5)
            }
        }
    }

    val matchedApps by remember(lowerQuery, visibleApps) {
        derivedStateOf {
            if (lowerQuery.isEmpty()) {
                emptyList()
            } else {
                visibleApps.filter {
                    it.label.lowercase(Locale.ROOT).contains(lowerQuery) ||
                        it.packageName.lowercase(Locale.ROOT).contains(lowerQuery)
                }.take(8)
            }
        }
    }

    val matchedWebApps by remember(lowerQuery, webApps) {
        derivedStateOf {
            if (lowerQuery.isEmpty()) {
                emptyList()
            } else {
                webApps.filter {
                    it.label.lowercase(Locale.ROOT).contains(lowerQuery) ||
                        it.url.lowercase(Locale.ROOT).contains(lowerQuery)
                }.take(5)
            }
        }
    }

    val matchedNotes by remember(lowerQuery, vaultData.quickNotes) {
        derivedStateOf {
            if (lowerQuery.isEmpty()) {
                emptyList()
            } else {
                vaultData.quickNotes.filter {
                    it.content.lowercase(Locale.ROOT).contains(lowerQuery)
                }.take(4)
            }
        }
    }

    val matchedSnippets by remember(lowerQuery, vaultData.pinnedSnippets) {
        derivedStateOf {
            if (lowerQuery.isEmpty()) {
                emptyList()
            } else {
                vaultData.pinnedSnippets.filter { snippet ->
                    snippet.title.lowercase(Locale.ROOT).contains(lowerQuery) ||
                        (!snippet.requireBiometric && snippet.content.lowercase(Locale.ROOT).contains(lowerQuery))
                }.take(4)
            }
        }
    }

    val matchedClipboard by remember(lowerQuery, vaultData.clipboardHistory) {
        derivedStateOf {
            if (lowerQuery.isEmpty()) {
                emptyList()
            } else {
                vaultData.clipboardHistory.filter { entry ->
                    entry.text.lowercase(Locale.ROOT).contains(lowerQuery)
                }.take(4)
            }
        }
    }

    val matchedShortcuts by produceState<List<ShortcutInfo>>(initialValue = emptyList(), lowerQuery) {
        value = if (lowerQuery.length < 2) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val launcherApps = appContext.getSystemService(LauncherApps::class.java)
                        ?: return@runCatching emptyList()
                    if (!launcherApps.hasShortcutHostPermission()) return@runCatching emptyList()
                    val sq = LauncherApps.ShortcutQuery().apply {
                        setQueryFlags(
                            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                        )
                    }
                    launcherApps.getShortcuts(sq, android.os.Process.myUserHandle())
                        .orEmpty()
                        .filter { info ->
                            !HiddenSpaceStorage.isHiddenPackage(appContext, info.`package`) &&
                                !AppLockManager.shouldHideFromSearch(appContext, info.`package`) &&
                                (
                                    info.shortLabel?.toString()?.lowercase(Locale.ROOT)?.contains(lowerQuery) == true ||
                                        info.longLabel?.toString()?.lowercase(Locale.ROOT)?.contains(lowerQuery) == true
                                    )
                        }
                        .take(5)
                }.getOrDefault(emptyList())
            }
        }
    }

    LaunchedEffect(Unit) {
        ZXHaptics.gestureStart(view)
        runCatching { focusRequester.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Search capsule input
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(android.R.string.cancel),
                            )
                        }
                    }
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.zx_palette_search_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )

            // Instant Math / Unit Converter Card
            AnimatedVisibility(
                visible = evalResult != null,
                enter = fadeIn(ZXMotionSpecs.effectsSpec(expressiveEnabled)) + expandVertically(),
                exit = fadeOut(ZXMotionSpecs.effectsSpec(expressiveEnabled)) + shrinkVertically(),
            ) {
                evalResult?.let { calc ->
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                ZXHaptics.confirm(view)
                                SmartVaultRepository.copyToClipboard(context, calc.rawCopyValue)
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (calc.isUnitConversion) {
                                        Icons.Rounded.SwapHoriz
                                    } else {
                                        Icons.Rounded.Calculate
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = calc.expression,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = calc.formattedValue,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.zx_vault_copy),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Instant System / Clock Quick Action Card
            AnimatedVisibility(
                visible = parsedAction != null,
                enter = fadeIn(ZXMotionSpecs.effectsSpec(expressiveEnabled)) + expandVertically(),
                exit = fadeOut(ZXMotionSpecs.effectsSpec(expressiveEnabled)) + shrinkVertically(),
            ) {
                parsedAction?.let { parsed ->
                    val actionIcon = when (parsed.type) {
                        PaletteQuickActionType.SET_TIMER -> Icons.Rounded.Timer
                        PaletteQuickActionType.SET_ALARM -> Icons.Rounded.Alarm
                        PaletteQuickActionType.OPEN_WIFI -> Icons.Rounded.Wifi
                        PaletteQuickActionType.OPEN_BLUETOOTH -> Icons.Rounded.Bluetooth
                        PaletteQuickActionType.OPEN_DND -> Icons.Rounded.DoNotDisturbOn
                        PaletteQuickActionType.OPEN_BATTERY -> Icons.Rounded.BatterySaver
                        PaletteQuickActionType.OPEN_DISPLAY -> Icons.Rounded.Settings
                        PaletteQuickActionType.OPEN_ROUTINES -> Icons.Rounded.Schedule
                        PaletteQuickActionType.OPEN_MINDFUL -> Icons.Rounded.SelfImprovement
                        PaletteQuickActionType.OPEN_ONBOARDING -> Icons.Rounded.RocketLaunch
                        PaletteQuickActionType.QUICK_NOTE -> Icons.Rounded.NoteAlt
                        PaletteQuickActionType.QUICK_TODO -> Icons.Rounded.TaskAlt
                        PaletteQuickActionType.START_FOCUS -> Icons.Rounded.Timer
                        PaletteQuickActionType.APPLY_PRESET_MODE -> Icons.Rounded.Palette
                        PaletteQuickActionType.APPLY_LAYOUT_PROFILE -> Icons.Rounded.Backup
                        PaletteQuickActionType.RUN_ROUTINE -> Icons.Rounded.Schedule
                        PaletteQuickActionType.HABIT_CHECKIN -> Icons.Rounded.CheckCircle
                        PaletteQuickActionType.IMPORT_PRESET_RECIPE -> Icons.Rounded.QrCodeScanner
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                ZXHaptics.confirm(view)
                                executeParsedPaletteAction(appContext, scope, parsed)
                                onDismiss()
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = actionIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.zx_palette_quick_action_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                )
                                Text(
                                    text = parsed.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            if (trimmedQuery.isEmpty()) {
                val pinnedCommands = remember(commands, palettePrefs.pinnedIds) {
                    commands.filter { it.id in palettePrefs.pinnedIds }
                }
                val recentCommands = remember(commands, palettePrefs.recentIds, palettePrefs.pinnedIds) {
                    palettePrefs.recentIds
                        .filterNot { it in palettePrefs.pinnedIds }
                        .mapNotNull { id -> commands.firstOrNull { it.id == id } }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (pinnedCommands.isNotEmpty() || recentCommands.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.zx_palette_pinned_recent_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            (pinnedCommands + recentCommands).forEach { cmd ->
                                val isPinned = cmd.id in palettePrefs.pinnedIds
                                AssistChip(
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        QuickCommandPaletteStorage.recordRecent(appContext, cmd.id)
                                        cmd.action(appContext)
                                        onDismiss()
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isPinned) Icons.Rounded.PushPin else cmd.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    label = { Text(stringResource(cmd.titleRes)) },
                                )
                            }
                        }
                    }
                    // Custom Aliases / Macros section
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.zx_palette_aliases_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        AssistChip(
                            onClick = {
                                ZXHaptics.clockTick(view)
                                showAliasDialog = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(stringResource(R.string.zx_palette_aliases_manage)) },
                        )
                    }
                    if (palettePrefs.aliases.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            palettePrefs.aliases.forEach { alias ->
                                AssistChip(
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        val parsed = QuickPaletteActionParser.parse(alias.commandQuery)
                                        if (parsed != null) {
                                            executeParsedPaletteAction(appContext, scope, parsed)
                                            onDismiss()
                                        } else {
                                            query = alias.commandQuery
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Shortcut,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = {
                                        Text(alias.label.ifBlank { alias.trigger })
                                    },
                                )
                            }
                        }
                    }

                    // Quick-action chips & helpful examples
                    Text(
                        text = stringResource(R.string.zx_palette_quick_actions_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        commands.take(9).forEach { cmd ->
                            AssistChip(
                                onClick = {
                                    ZXHaptics.contextClick(view)
                                    QuickCommandPaletteStorage.recordRecent(appContext, cmd.id)
                                    cmd.action(appContext)
                                    onDismiss()
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = cmd.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                label = { Text(stringResource(cmd.titleRes)) },
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.zx_palette_tips_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.zx_palette_tips_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                val hasResults = evalResult != null ||
                    parsedAction != null ||
                    matchedCommands.isNotEmpty() ||
                    matchedApps.isNotEmpty() ||
                    matchedShortcuts.isNotEmpty() ||
                    matchedWebApps.isNotEmpty() ||
                    matchedClipboard.isNotEmpty() ||
                    matchedSnippets.isNotEmpty() ||
                    matchedNotes.isNotEmpty()

                if (!hasResults) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.zx_palette_no_results, trimmedQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                    ) {
                        if (matchedCommands.isNotEmpty()) {
                            item(key = "header_cmds") {
                                PaletteSectionHeader(stringResource(R.string.zx_palette_section_commands))
                            }
                            items(matchedCommands, key = { "cmd_${it.id}" }) { cmd ->
                                val isPinned = cmd.id in palettePrefs.pinnedIds
                                PaletteActionRow(
                                    title = stringResource(cmd.titleRes),
                                    subtitle = stringResource(cmd.subtitleRes),
                                    icon = cmd.icon,
                                    trailingIcon = Icons.Rounded.PushPin,
                                    trailingActive = isPinned,
                                    onTrailingClick = {
                                        ZXHaptics.clockTick(view)
                                        QuickCommandPaletteStorage.togglePin(appContext, cmd.id)
                                    },
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        QuickCommandPaletteStorage.recordRecent(appContext, cmd.id)
                                        cmd.action(appContext)
                                        onDismiss()
                                    },
                                )
                            }
                        }

                        if (matchedApps.isNotEmpty()) {
                            item(key = "header_apps") {
                                PaletteSectionHeader(stringResource(R.string.zx_palette_section_apps))
                            }
                            items(matchedApps, key = { "app_${it.packageName}" }) { app ->
                                PaletteAppRow(
                                    app = app,
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        val launchIntent = appContext.packageManager
                                            .getLaunchIntentForPackage(app.packageName)
                                        if (launchIntent != null) {
                                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            AppLockManager.launchWithAppLock(appContext, app.packageName) {
                                                runCatching { appContext.startActivity(launchIntent) }
                                            }
                                        }
                                        onDismiss()
                                    },
                                )
                            }
                        }

                        if (matchedShortcuts.isNotEmpty()) {
                            item(key = "header_shortcuts") {
                                PaletteSectionHeader(stringResource(R.string.zx_palette_section_shortcuts))
                            }
                            items(matchedShortcuts, key = { "sc_${it.`package`}_${it.id}" }) { shortcut ->
                                val label = (shortcut.shortLabel ?: shortcut.longLabel ?: shortcut.id).toString()
                                val appLabel = remember(shortcut.`package`) {
                                    runCatching {
                                        val pm = appContext.packageManager
                                        pm.getApplicationLabel(pm.getApplicationInfo(shortcut.`package`, 0)).toString()
                                    }.getOrDefault(shortcut.`package`)
                                }
                                PaletteActionRow(
                                    title = label,
                                    subtitle = appLabel,
                                    icon = Icons.Rounded.Shortcut,
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        AppLockManager.launchWithAppLock(appContext, shortcut.`package`) {
                                            runCatching {
                                                val la = appContext.getSystemService(LauncherApps::class.java)
                                                la?.startShortcut(shortcut, null, null)
                                            }
                                        }
                                        onDismiss()
                                    },
                                )
                            }
                        }

                        if (matchedWebApps.isNotEmpty()) {
                            item(key = "header_webapps") {
                                PaletteSectionHeader(stringResource(R.string.webapp_vault_tab_title))
                            }
                            items(matchedWebApps, key = { "web_${it.id}" }) { shortcut ->
                                PaletteWebAppRow(
                                    shortcut = shortcut,
                                    primaryColor = primaryColor,
                                    onPrimaryColor = onPrimaryColor,
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        WebAppPinManager.openWebApp(appContext, shortcut, primaryColor.toArgb())
                                        onDismiss()
                                    },
                                )
                            }
                        }

                        if (matchedClipboard.isNotEmpty()) {
                            item(key = "header_clipboard") {
                                PaletteSectionHeader(stringResource(R.string.zx_palette_section_clipboard))
                            }
                            items(matchedClipboard, key = { "clip_${it.id}" }) { entry ->
                                PaletteClipboardRow(
                                    entry = entry,
                                    onClick = {
                                        ZXHaptics.confirm(view)
                                        SmartVaultRepository.copyToClipboard(appContext, entry.text)
                                        onDismiss()
                                    },
                                )
                            }
                        }

                        if (matchedSnippets.isNotEmpty()) {
                            item(key = "header_snippets") {
                                PaletteSectionHeader(stringResource(R.string.zx_vault_tab_snippets))
                            }
                            items(matchedSnippets, key = { "snip_${it.id}" }) { snippet ->
                                PaletteSnippetRow(
                                    snippet = snippet,
                                    onClick = {
                                        if (snippet.requireBiometric) {
                                            ZXHaptics.contextClick(view)
                                            SmartVaultActivity.launch(appContext, SmartVaultActivity.TAB_SNIPPETS)
                                        } else {
                                            ZXHaptics.confirm(view)
                                            SmartVaultRepository.copyToClipboard(appContext, snippet.content)
                                        }
                                        onDismiss()
                                    },
                                )
                            }
                        }

                        if (matchedNotes.isNotEmpty()) {
                            item(key = "header_notes") {
                                PaletteSectionHeader(stringResource(R.string.zx_vault_tab_notes))
                            }
                            items(matchedNotes, key = { "note_${it.id}" }) { note ->
                                PaletteNoteRow(
                                    note = note,
                                    onClick = {
                                        ZXHaptics.confirm(view)
                                        SmartVaultRepository.copyToClipboard(appContext, note.content)
                                        onDismiss()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAliasDialog) {
        PaletteAliasesDialog(
            aliases = palettePrefs.aliases,
            onDismiss = { showAliasDialog = false },
            onAddAlias = { trigger, targetQuery ->
                QuickCommandPaletteStorage.upsertAlias(
                    appContext,
                    PaletteAlias(
                        id = UUID.randomUUID().toString(),
                        trigger = trigger,
                        commandQuery = targetQuery,
                        label = trigger,
                    ),
                )
                ZXHaptics.confirm(view)
            },
            onDeleteAlias = { aliasId ->
                QuickCommandPaletteStorage.deleteAlias(appContext, aliasId)
                ZXHaptics.contextClick(view)
            },
        )
    }
}

@Composable
private fun PaletteSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun PaletteActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    trailingIcon: ImageVector? = null,
    trailingActive: Boolean = false,
    onTrailingClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingIcon != null && onTrailingClick != null) {
                IconButton(onClick = onTrailingClick) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = stringResource(R.string.zx_palette_pin_toggle_desc),
                        tint = if (trailingActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PaletteAppRow(
    app: InstalledAppItem,
    onClick: () -> Unit,
) {
    val iconBitmap = rememberCachedAppIcon(app.packageName)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                )
            }
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PaletteWebAppRow(
    shortcut: WebAppShortcut,
    primaryColor: Color,
    onPrimaryColor: Color,
    onClick: () -> Unit,
) {
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, shortcut.faviconBase64) {
        value = WebAppIconHelper.decodeFaviconImageBitmap(shortcut.faviconBase64)
    }
    val bgColor = if (shortcut.backgroundColorArgb != 0L) Color(shortcut.backgroundColorArgb) else primaryColor
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = iconBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = shortcut.label,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Icon(
                        imageVector = WebAppIconHelper.presetImageVector(shortcut.iconPresetId),
                        contentDescription = shortcut.label,
                        tint = onPrimaryColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shortcut.label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = shortcut.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PaletteSnippetRow(
    snippet: PinnedSnippetEntry,
    onClick: () -> Unit,
) {
    PaletteActionRow(
        title = snippet.title,
        subtitle = if (snippet.requireBiometric) {
            stringResource(R.string.zx_vault_snippet_locked_hint)
        } else {
            snippet.content
        },
        icon = if (snippet.requireBiometric) Icons.Rounded.Lock else Icons.Rounded.ShortText,
        onClick = onClick,
    )
}

@Composable
private fun PaletteNoteRow(
    note: QuickNoteEntry,
    onClick: () -> Unit,
) {
    PaletteActionRow(
        title = note.content,
        subtitle = stringResource(R.string.zx_palette_tap_to_copy),
        icon = Icons.Rounded.NoteAlt,
        onClick = onClick,
    )
}

@Composable
private fun PaletteClipboardRow(
    entry: ClipboardEntry,
    onClick: () -> Unit,
) {
    PaletteActionRow(
        title = entry.text,
        subtitle = stringResource(R.string.zx_palette_tap_to_copy),
        icon = Icons.Rounded.ContentPaste,
        onClick = onClick,
    )
}

@Composable
private fun PaletteAliasesDialog(
    aliases: List<PaletteAlias>,
    onDismiss: () -> Unit,
    onAddAlias: (trigger: String, targetQuery: String) -> Unit,
    onDeleteAlias: (String) -> Unit,
) {
    var triggerText by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.zx_palette_aliases_manage)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = triggerText,
                    onValueChange = { triggerText = it },
                    label = { Text(stringResource(R.string.zx_palette_alias_trigger_label)) },
                    placeholder = { Text(stringResource(R.string.zx_palette_alias_trigger_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text(stringResource(R.string.zx_palette_alias_command_label)) },
                    placeholder = { Text(stringResource(R.string.zx_palette_alias_command_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                FilledTonalButton(
                    onClick = {
                        val t = triggerText.trim()
                        val c = targetText.trim()
                        if (t.isNotEmpty() && c.isNotEmpty()) {
                            onAddAlias(t, c)
                            triggerText = ""
                            targetText = ""
                        }
                    },
                    enabled = triggerText.isNotBlank() && targetText.isNotBlank(),
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(R.string.zx_palette_alias_add_btn))
                }
                if (aliases.isEmpty()) {
                    Text(
                        text = stringResource(R.string.zx_palette_aliases_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    aliases.forEach { alias ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = alias.trigger,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = alias.commandQuery,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onDeleteAlias(alias.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.zx_vault_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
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

private fun executeParsedPaletteAction(
    context: Context,
    scope: CoroutineScope,
    action: ParsedPaletteAction,
) {
    val appContext = context.applicationContext
    val started = runCatching {
        when (action.type) {
            PaletteQuickActionType.SET_TIMER -> {
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, action.arg1)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
            }
            PaletteQuickActionType.SET_ALARM -> {
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, action.arg1)
                    putExtra(AlarmClock.EXTRA_MINUTES, action.arg2)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
            }
            PaletteQuickActionType.OPEN_WIFI -> {
                appContext.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PaletteQuickActionType.OPEN_BLUETOOTH -> {
                appContext.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PaletteQuickActionType.OPEN_DND -> {
                val startedZen = runCatching {
                    appContext.startActivity(
                        Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.isSuccess
                if (!startedZen) {
                    appContext.startActivity(
                        Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
            PaletteQuickActionType.OPEN_BATTERY -> {
                appContext.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PaletteQuickActionType.OPEN_DISPLAY -> {
                appContext.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PaletteQuickActionType.OPEN_ROUTINES -> {
                openSettingsDeepLink(appContext, "zxlauncher://settings/smart-routines")
            }
            PaletteQuickActionType.OPEN_MINDFUL -> {
                openSettingsDeepLink(appContext, "zxlauncher://settings/app-wellbeing")
            }
            PaletteQuickActionType.OPEN_ONBOARDING -> {
                ZxOnboardingActivity.launch(appContext)
            }
            PaletteQuickActionType.QUICK_NOTE,
            PaletteQuickActionType.QUICK_TODO,
            -> {
                val isTodo = action.type == PaletteQuickActionType.QUICK_TODO
                SmartVaultRepository.addQuickNote(appContext, action.textArg, isTodo = isTodo)
                WidgetUpdateScheduler.refreshQuickNoteWidgetsAsync(appContext)
                Toast.makeText(
                    appContext,
                    if (isTodo) R.string.zx_palette_captured_todo_toast else R.string.zx_palette_captured_note_toast,
                    Toast.LENGTH_SHORT,
                ).show()
            }
            PaletteQuickActionType.START_FOCUS -> {
                if (action.arg2 == 1) {
                    FocusSessionService.startSession(
                        appContext,
                        FocusSessionConfig(durationMinutes = action.arg1),
                    )
                    Toast.makeText(
                        appContext,
                        appContext.getString(R.string.zx_focus_session_started_toast, action.arg1),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    FocusSessionActivity.launch(appContext)
                }
            }
            PaletteQuickActionType.APPLY_PRESET_MODE -> {
                val queryLower = action.textArg.trim().lowercase(Locale.ROOT)
                val allPresets = PresetModeManager.builtInPresets + PresetModeManager.ensureLoaded(appContext).customPresets
                val targetId = when {
                    queryLower.contains("balanced") || queryLower.contains("สมดุล") -> PresetModeManager.ID_BALANCED
                    queryLower.contains("minimal") || queryLower.contains("มินิมอล") -> PresetModeManager.ID_MINIMALIST
                    queryLower.contains("neon") || queryLower.contains("นีออน") -> PresetModeManager.ID_EXPRESSIVE_NEON
                    queryLower.contains("battery") || queryLower.contains("ประหยัด") || queryLower.contains("แบต") ->
                        PresetModeManager.ID_ULTRA_BATTERY
                    else -> null
                }
                val target = (targetId?.let { id -> allPresets.firstOrNull { it.id == id } })
                    ?: allPresets.firstOrNull { it.name.lowercase(Locale.ROOT).contains(queryLower) }
                if (target != null) {
                    scope.launch {
                        PresetModeManager.applyPreset(appContext, target)
                        Toast.makeText(
                            appContext,
                            appContext.getString(R.string.zx_presets_applied_toast, target.name),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                } else {
                    openSettingsDeepLink(appContext, "zxlauncher://settings/preset-modes")
                }
            }
            PaletteQuickActionType.APPLY_LAYOUT_PROFILE -> {
                val queryLower = action.textArg.trim().lowercase(Locale.ROOT)
                scope.launch {
                    val registry = withContext(Dispatchers.IO) {
                        LayoutProfileManager.loadRegistry(appContext)
                    }
                    val target = registry.profiles.firstOrNull {
                        it.name.lowercase(Locale.ROOT).contains(queryLower)
                    }
                    if (target != null) {
                        val ok = LayoutProfileManager.switchProfile(appContext, target.id)
                        Toast.makeText(
                            appContext,
                            if (ok) {
                                appContext.getString(R.string.zx_layout_profile_switched_toast, target.name)
                            } else {
                                appContext.getString(R.string.zx_no_app_found_action)
                            },
                            Toast.LENGTH_SHORT,
                        ).show()
                    } else {
                        openSettingsDeepLink(appContext, "zxlauncher://settings/layout-profiles")
                    }
                }
            }
            PaletteQuickActionType.RUN_ROUTINE -> {
                val queryLower = action.textArg.trim().lowercase(Locale.ROOT)
                val target = SmartRoutinesStorage.ensureLoaded(appContext).routines.firstOrNull {
                    it.id.equals(queryLower, ignoreCase = true) ||
                        it.name.lowercase(Locale.ROOT).contains(queryLower)
                }
                if (target != null) {
                    SmartRoutinesManager.triggerManualRoutine(appContext, target.id)
                    Toast.makeText(
                        appContext,
                        appContext.getString(R.string.zx_routines_triggered_toast, target.name),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    openSettingsDeepLink(appContext, "zxlauncher://settings/smart-routines")
                }
            }
            PaletteQuickActionType.HABIT_CHECKIN -> {
                val widgetIds = runCatching {
                    AppWidgetManager.getInstance(appContext)?.getAppWidgetIds(
                        ComponentName(appContext, ZxHabitCountdownWidgetProvider::class.java),
                    )
                }.getOrNull() ?: IntArray(0)
                val firstId = widgetIds.firstOrNull()
                if (firstId != null) {
                    scope.launch(Dispatchers.IO) {
                        HabitCountdownStorage.toggleHabitCheckInToday(appContext, firstId)
                        WidgetUpdateScheduler.refreshSingleWidgetSuspend(appContext, firstId)
                        WidgetUpdateScheduler.refreshSmartStackWidgetsSuspend(appContext)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                appContext,
                                R.string.zx_palette_habit_checked_toast,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                } else {
                    openSettingsDeepLink(appContext, "zxlauncher://settings/widgets")
                }
            }
            PaletteQuickActionType.IMPORT_PRESET_RECIPE -> {
                PresetRecipeImportActivity.launch(appContext)
            }
        }
    }.isSuccess
    if (!started) {
        Toast.makeText(appContext, R.string.zx_no_app_found_action, Toast.LENGTH_SHORT).show()
    }
}

private fun openSettingsDeepLink(context: Context, uriString: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
        `package` = context.packageName
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
