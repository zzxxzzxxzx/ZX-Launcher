package com.zzxxzzxxzx.zxlauncher.tools.vault

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.ui.theme.LawnchairTheme
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.media_notify.NotificationVaultContent
import com.zzxxzzxxzx.zxlauncher.privacy.ObserveSecurityLifecycle
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import com.zzxxzzxxzx.zxlauncher.webapps.PinShortcutResult
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppEditorDialog
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppIconHelper
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppPinManager
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppRepository
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppShortcut
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences

@Keep
class SmartVaultActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        activeInstances.add(WeakReference(this))
        SmartVaultRepository.ensureLoaded(this)
        WebAppRepository.ensureLoaded(this)
        val initialTab = intent?.getIntExtra(EXTRA_INITIAL_TAB, TAB_CLIPBOARD)
            ?.coerceIn(TAB_CLIPBOARD, TAB_SNIPPETS) ?: TAB_CLIPBOARD

        setContent {
            LawnchairTheme {
                SmartVaultBottomSheet(
                    initialTab = initialTab,
                    onDismiss = { finish() },
                )
            }
        }
    }

    override fun onDestroy() {
        activeInstances.removeAll { it.get() == null || it.get() === this }
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            SmartVaultRepository.captureCurrentClipboard(this)
        }
    }

    companion object {
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"
        const val TAB_CLIPBOARD = 0
        const val TAB_WEB_APPS = 1
        const val TAB_NOTES = 2
        const val TAB_NOTIFICATIONS = 3
        const val TAB_SNIPPETS = 4

        private val activeInstances = CopyOnWriteArrayList<WeakReference<SmartVaultActivity>>()

        @JvmStatic
        fun closeActiveInstance() {
            val iterator = activeInstances.iterator()
            while (iterator.hasNext()) {
                val ref = iterator.next()
                val activity = ref.get()
                if (activity == null) {
                    activeInstances.remove(ref)
                } else if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.runOnUiThread { activity.finish() }
                }
            }
        }

        @JvmStatic
        fun launch(context: Context, initialTab: Int = TAB_CLIPBOARD) {
            runCatching {
                val intent = Intent(context, SmartVaultActivity::class.java).apply {
                    putExtra(EXTRA_INITIAL_TAB, initialTab)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartVaultBottomSheet(
    initialTab: Int = SmartVaultActivity.TAB_CLIPBOARD,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val vaultData by SmartVaultRepository.data.collectAsState()
    val webApps by WebAppRepository.shortcuts.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var editingWebApp by remember { mutableStateOf<WebAppShortcut?>(null) }
    var creatingWebAppUrl by remember { mutableStateOf<String?>(null) }
    var pinnedWidgetNoteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var qrPayload by remember { mutableStateOf<Pair<String, String>?>(null) }
    var unlockedSnippetIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingUnlockSnippetId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteSnippetId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingSnippet by remember { mutableStateOf<PinnedSnippetEntry?>(null) }
    var showCreateSnippetDialog by remember { mutableStateOf(false) }

    ObserveSecurityLifecycle(enableFlagSecure = true) {
        unlockedSnippetIds = emptySet()
        pendingUnlockSnippetId = null
        pendingDeleteSnippetId = null
    }

    val snippetAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val unlockTargetId = pendingUnlockSnippetId
        val deleteTargetId = pendingDeleteSnippetId
        pendingUnlockSnippetId = null
        pendingDeleteSnippetId = null
        if (result.resultCode == Activity.RESULT_OK) {
            if (deleteTargetId != null) {
                SmartVaultRepository.deletePinnedSnippet(context, deleteTargetId)
                unlockedSnippetIds = unlockedSnippetIds - deleteTargetId
            } else if (unlockTargetId != null) {
                unlockedSnippetIds = unlockedSnippetIds + unlockTargetId
            }
        }
    }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        SmartVaultRepository.ensureLoaded(context)
        WebAppRepository.ensureLoaded(context)
        val activeIds = WidgetUpdateScheduler.getActiveQuickNoteWidgetIds(context)
        pinnedWidgetNoteIds = ZxWidgetPreferences.getAllLinkedVaultNoteIds(context, activeIds)
        ZXHaptics.gestureStart(view)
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
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.zx_vault_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.zx_vault_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selectedTab == 0 && vaultData.clipboardHistory.any { !it.isPinned }) {
                    TextButton(
                        onClick = {
                            ZXHaptics.contextClick(view)
                            SmartVaultRepository.clearUnpinnedClipboard(context)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(18.dp),
                        )
                        Text(stringResource(R.string.zx_vault_clear_unpinned))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                edgePadding = 12.dp,
            ) {
                Tab(
                    selected = selectedTab == SmartVaultActivity.TAB_CLIPBOARD,
                    onClick = {
                        if (selectedTab != SmartVaultActivity.TAB_CLIPBOARD) ZXHaptics.clockTick(view)
                        selectedTab = SmartVaultActivity.TAB_CLIPBOARD
                    },
                    text = { Text(stringResource(R.string.zx_vault_tab_clipboard), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null) },
                )
                Tab(
                    selected = selectedTab == SmartVaultActivity.TAB_WEB_APPS,
                    onClick = {
                        if (selectedTab != SmartVaultActivity.TAB_WEB_APPS) ZXHaptics.clockTick(view)
                        selectedTab = SmartVaultActivity.TAB_WEB_APPS
                    },
                    text = { Text(stringResource(R.string.webapp_vault_tab_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Language, contentDescription = null) },
                )
                Tab(
                    selected = selectedTab == SmartVaultActivity.TAB_NOTES,
                    onClick = {
                        if (selectedTab != SmartVaultActivity.TAB_NOTES) ZXHaptics.clockTick(view)
                        selectedTab = SmartVaultActivity.TAB_NOTES
                    },
                    text = { Text(stringResource(R.string.zx_vault_tab_notes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.NoteAlt, contentDescription = null) },
                )
                Tab(
                    selected = selectedTab == SmartVaultActivity.TAB_NOTIFICATIONS,
                    onClick = {
                        if (selectedTab != SmartVaultActivity.TAB_NOTIFICATIONS) ZXHaptics.clockTick(view)
                        selectedTab = SmartVaultActivity.TAB_NOTIFICATIONS
                    },
                    text = { Text(stringResource(R.string.zx_vault_tab_notifications), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                )
                Tab(
                    selected = selectedTab == SmartVaultActivity.TAB_SNIPPETS,
                    onClick = {
                        if (selectedTab != SmartVaultActivity.TAB_SNIPPETS) ZXHaptics.clockTick(view)
                        selectedTab = SmartVaultActivity.TAB_SNIPPETS
                    },
                    text = { Text(stringResource(R.string.zx_vault_tab_snippets), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.ShortText, contentDescription = null) },
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    ZXMotionSpecs.expressiveTabTransform(
                        forward = targetState >= initialState,
                        enabled = expressiveEnabled,
                        durationScale = durationScale,
                    )
                },
                label = "smart_vault_tab_content",
            ) { tabIndex ->
            when (tabIndex) {
                SmartVaultActivity.TAB_CLIPBOARD -> ClipboardHistoryTab(
                    entries = vaultData.clipboardHistory,
                    onCaptureClipboard = {
                        val added = SmartVaultRepository.captureCurrentClipboard(context)
                        if (added) ZXHaptics.confirm(view) else ZXHaptics.clockTick(view)
                        Toast.makeText(
                            context,
                            if (added) R.string.zx_vault_clipboard_captured else R.string.zx_vault_clipboard_unchanged,
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onCopy = {
                        ZXHaptics.confirm(view)
                        SmartVaultRepository.copyToClipboard(context, it.text)
                    },
                    onShare = {
                        ZXHaptics.contextClick(view)
                        SmartVaultRepository.shareText(context, it.text)
                    },
                    onShowQr = {
                        ZXHaptics.contextClick(view)
                        qrPayload = context.getString(R.string.zx_vault_tab_clipboard) to it.text
                    },
                    onOpenUrl = {
                        ZXHaptics.contextClick(view)
                        SmartVaultRepository.openUrl(context, it.text)
                    },
                    onPinAsWebApp = {
                        ZXHaptics.contextClick(view)
                        editingWebApp = null
                        creatingWebAppUrl = it.text
                    },
                    onTogglePin = {
                        ZXHaptics.contextClick(view)
                        SmartVaultRepository.togglePinClipboard(context, it.id)
                    },
                    onDelete = {
                        ZXHaptics.contextClick(view)
                        SmartVaultRepository.deleteClipboardEntry(context, it.id)
                    },
                )
                SmartVaultActivity.TAB_WEB_APPS -> WebAppsTab(
                    shortcuts = webApps,
                    onCreateNew = {
                        ZXHaptics.clockTick(view)
                        editingWebApp = null
                        creatingWebAppUrl = ""
                    },
                    onOpen = { shortcut, toolbarColor ->
                        ZXHaptics.contextClick(view)
                        if (!WebAppPinManager.openWebApp(context, shortcut, toolbarColor)) {
                            Toast.makeText(context, R.string.webapp_open_failed, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onPinToHome = { shortcut, fallbackColor ->
                        val result = WebAppPinManager.pinToHomeScreen(context, shortcut, fallbackColor)
                        if (result == PinShortcutResult.REQUESTED) {
                            ZXHaptics.confirm(view)
                            Toast.makeText(context, R.string.webapp_pin_requested_toast, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, R.string.webapp_pin_fallback_message, Toast.LENGTH_LONG).show()
                        }
                    },
                    onEdit = { shortcut ->
                        ZXHaptics.clockTick(view)
                        creatingWebAppUrl = null
                        editingWebApp = shortcut
                    },
                    onShowQr = { shortcut ->
                        ZXHaptics.contextClick(view)
                        qrPayload = shortcut.label to shortcut.url
                    },
                    onDelete = { shortcut ->
                        ZXHaptics.contextClick(view)
                        WebAppRepository.delete(context, shortcut.id)
                    },
                )
                SmartVaultActivity.TAB_NOTES -> QuickNotesTab(
                    notes = vaultData.quickNotes,
                    pinnedWidgetNoteIds = pinnedWidgetNoteIds,
                    onAddNote = { content, isTodo ->
                        ZXHaptics.confirm(view)
                        SmartVaultRepository.addQuickNote(context, content, isTodo)
                    },
                    onToggleDone = {
                        ZXHaptics.contextClick(view)
                        SmartVaultRepository.toggleNoteDone(context, it.id)
                    },
                    onTogglePinToWidget = { note ->
                        coroutineScope.launch {
                            val activeIds = WidgetUpdateScheduler.getActiveQuickNoteWidgetIds(context)
                            val currentlyPinned = note.id in pinnedWidgetNoteIds
                            if (currentlyPinned) {
                                ZxWidgetPreferences.unpinVaultNoteFromWidgets(context, note.id, activeIds)
                                ZXHaptics.contextClick(view)
                                Toast.makeText(
                                    context,
                                    R.string.zx_vault_unpinned_from_widget_toast,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                val linkedExisting = ZxWidgetPreferences.pinVaultNoteToWidgets(
                                    context,
                                    note.id,
                                    activeIds,
                                )
                                ZXHaptics.confirm(view)
                                Toast.makeText(
                                    context,
                                    if (linkedExisting) {
                                        R.string.zx_vault_pinned_to_widget_toast
                                    } else {
                                        R.string.zx_vault_pinned_for_next_widget_toast
                                    },
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            pinnedWidgetNoteIds = ZxWidgetPreferences.getAllLinkedVaultNoteIds(
                                context,
                                activeIds,
                            )
                            WidgetUpdateScheduler.refreshQuickNoteWidgetsAsync(context)
                        }
                    },
                    onCopy = {
                        ZXHaptics.confirm(view)
                        SmartVaultRepository.copyToClipboard(context, it.content)
                    },
                    onShare = {
                        ZXHaptics.contextClick(view)
                        SmartVaultRepository.shareText(context, it.content)
                    },
                    onShowQr = {
                        ZXHaptics.contextClick(view)
                        qrPayload = context.getString(R.string.zx_vault_tab_notes) to it.content
                    },
                    onDelete = {
                        ZXHaptics.contextClick(view)
                        if (it.id in pinnedWidgetNoteIds) {
                            coroutineScope.launch {
                                val activeIds = WidgetUpdateScheduler.getActiveQuickNoteWidgetIds(context)
                                ZxWidgetPreferences.unpinVaultNoteFromWidgets(context, it.id, activeIds)
                                SmartVaultRepository.deleteQuickNote(context, it.id)
                                pinnedWidgetNoteIds = ZxWidgetPreferences.getAllLinkedVaultNoteIds(
                                    context,
                                    activeIds,
                                )
                            }
                        } else {
                            SmartVaultRepository.deleteQuickNote(context, it.id)
                        }
                    },
                )
                SmartVaultActivity.TAB_SNIPPETS -> PinnedSnippetsTab(
                    snippets = vaultData.pinnedSnippets,
                    unlockedSnippetIds = unlockedSnippetIds,
                    onCreateNew = {
                        ZXHaptics.clockTick(view)
                        editingSnippet = null
                        showCreateSnippetDialog = true
                    },
                    onRequestUnlock = { snippet ->
                        ZXHaptics.contextClick(view)
                        pendingDeleteSnippetId = null
                        pendingUnlockSnippetId = snippet.id
                        snippetAuthLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                    },
                    onCopy = { snippet ->
                        ZXHaptics.confirm(view)
                        SmartVaultRepository.copyToClipboard(
                            context = context,
                            text = snippet.content,
                            isSensitive = snippet.requireBiometric,
                        )
                    },
                    onShowQr = { snippet ->
                        ZXHaptics.contextClick(view)
                        qrPayload = snippet.title to snippet.content
                    },
                    onEdit = { snippet ->
                        ZXHaptics.clockTick(view)
                        editingSnippet = snippet
                        showCreateSnippetDialog = true
                    },
                    onDelete = { snippet ->
                        ZXHaptics.contextClick(view)
                        val isLocked = snippet.requireBiometric && snippet.id !in unlockedSnippetIds
                        if (isLocked) {
                            pendingUnlockSnippetId = null
                            pendingDeleteSnippetId = snippet.id
                            snippetAuthLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                        } else {
                            SmartVaultRepository.deletePinnedSnippet(context, snippet.id)
                            unlockedSnippetIds = unlockedSnippetIds - snippet.id
                        }
                    },
                )
                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    NotificationVaultContent(modifier = Modifier.fillMaxWidth())
                }
            }
            }
        }
    }

    if (editingWebApp != null || creatingWebAppUrl != null) {
        WebAppEditorDialog(
            initialShortcut = editingWebApp,
            prefillUrl = creatingWebAppUrl.orEmpty(),
            onDismiss = {
                editingWebApp = null
                creatingWebAppUrl = null
            },
        )
    }

    qrPayload?.let { (qrTitle, qrContent) ->
        ZxQrShareDialog(
            title = qrTitle,
            content = qrContent,
            onDismiss = { qrPayload = null },
        )
    }

    if (showCreateSnippetDialog) {
        PinnedSnippetEditorDialog(
            initialSnippet = editingSnippet,
            onDismiss = {
                showCreateSnippetDialog = false
                editingSnippet = null
            },
            onSave = { title, content, requireBiometric ->
                val current = editingSnippet
                if (current == null) {
                    SmartVaultRepository.addPinnedSnippet(context, title, content, requireBiometric)
                } else {
                    SmartVaultRepository.updatePinnedSnippet(context, current.id, title, content, requireBiometric)
                    if (requireBiometric) {
                        unlockedSnippetIds = unlockedSnippetIds - current.id
                    }
                }
                ZXHaptics.confirm(view)
                showCreateSnippetDialog = false
                editingSnippet = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClipboardHistoryTab(
    entries: List<ClipboardEntry>,
    onCaptureClipboard: () -> Unit,
    onCopy: (ClipboardEntry) -> Unit,
    onShare: (ClipboardEntry) -> Unit,
    onShowQr: (ClipboardEntry) -> Unit,
    onOpenUrl: (ClipboardEntry) -> Unit,
    onPinAsWebApp: (ClipboardEntry) -> Unit,
    onTogglePin: (ClipboardEntry) -> Unit,
    onDelete: (ClipboardEntry) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilledTonalButton(
            onClick = onCaptureClipboard,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentPaste,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(18.dp),
            )
            Text(stringResource(R.string.zx_vault_paste_now))
        }

        if (entries.isEmpty()) {
            EmptyVaultMessage(text = stringResource(R.string.zx_vault_clipboard_empty))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(entries, key = { it.id }) { entry ->
                    val expressiveEnabled = rememberExpressiveMotionEnabled()
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                onDelete(entry)
                                true
                            } else {
                                false
                            }
                        },
                    )
                    val cardBg by animateColorAsState(
                        targetValue = if (entry.isPinned) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                        label = "clipboard_card_bg",
                    )
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        modifier = Modifier.animateItem(
                            placementSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                        ),
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.zx_vault_delete),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        },
                    ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (entry.isUrl) {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (entry.isPinned) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (entry.isUrl) {
                                    IconButton(onClick = { onPinAsWebApp(entry) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddToHomeScreen,
                                            contentDescription = stringResource(R.string.webapp_pin_as_webapp),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { onOpenUrl(entry) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInNew,
                                            contentDescription = stringResource(R.string.zx_vault_open_link),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                IconButton(onClick = { onTogglePin(entry) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = stringResource(R.string.zx_vault_pin),
                                        tint = if (entry.isPinned) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(onClick = { onCopy(entry) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.zx_vault_copy),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(onClick = { onShowQr(entry) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = stringResource(R.string.zx_qr_action_show),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(onClick = { onShare(entry) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.zx_vault_share),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(onClick = { onDelete(entry) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.zx_vault_delete),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickNotesTab(
    notes: List<QuickNoteEntry>,
    pinnedWidgetNoteIds: Set<String>,
    onAddNote: (content: String, isTodo: Boolean) -> Unit,
    onToggleDone: (QuickNoteEntry) -> Unit,
    onTogglePinToWidget: (QuickNoteEntry) -> Unit,
    onCopy: (QuickNoteEntry) -> Unit,
    onShare: (QuickNoteEntry) -> Unit,
    onShowQr: (QuickNoteEntry) -> Unit,
    onDelete: (QuickNoteEntry) -> Unit,
) {
    var draftText by rememberSaveable { mutableStateOf("") }
    var isTodoMode by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.zx_vault_note_input_hint)) },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
            )
            FilledTonalButton(
                onClick = {
                    if (draftText.isNotBlank()) {
                        onAddNote(draftText, isTodoMode)
                        draftText = ""
                    }
                },
                enabled = draftText.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.zx_vault_add_note))
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = isTodoMode,
                onClick = { isTodoMode = true },
                label = { Text(stringResource(R.string.zx_vault_type_todo)) },
            )
            FilterChip(
                selected = !isTodoMode,
                onClick = { isTodoMode = false },
                label = { Text(stringResource(R.string.zx_vault_type_note)) },
            )
        }

        if (notes.isEmpty()) {
            EmptyVaultMessage(text = stringResource(R.string.zx_vault_notes_empty))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(notes, key = { it.id }) { note ->
                    val expressiveEnabled = rememberExpressiveMotionEnabled()
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                onDelete(note)
                                true
                            } else {
                                false
                            }
                        },
                    )
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        modifier = Modifier.animateItem(
                            placementSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                        ),
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.zx_vault_delete),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        },
                    ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (note.isTodo) {
                                Checkbox(
                                    checked = note.isDone,
                                    onCheckedChange = { onToggleDone(note) },
                                )
                            } else {
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = note.content,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (note.isTodo && note.isDone) {
                                    TextDecoration.LineThrough
                                } else {
                                    TextDecoration.None
                                },
                                color = if (note.isTodo && note.isDone) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                            val isPinnedToWidget = note.id in pinnedWidgetNoteIds
                            IconButton(onClick = { onTogglePinToWidget(note) }) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = stringResource(
                                        if (isPinnedToWidget) {
                                            R.string.zx_vault_unpin_from_widget
                                        } else {
                                            R.string.zx_vault_pin_to_widget
                                        },
                                    ),
                                    tint = if (isPinnedToWidget) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onCopy(note) }) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.zx_vault_copy),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onShowQr(note) }) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = stringResource(R.string.zx_qr_action_show),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onShare(note) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.zx_vault_share),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onDelete(note) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.zx_vault_delete),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebAppsTab(
    shortcuts: List<WebAppShortcut>,
    onCreateNew: () -> Unit,
    onOpen: (WebAppShortcut, Int) -> Unit,
    onPinToHome: (WebAppShortcut, Int) -> Unit,
    onEdit: (WebAppShortcut) -> Unit,
    onShowQr: (WebAppShortcut) -> Unit,
    onDelete: (WebAppShortcut) -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilledTonalButton(
            onClick = onCreateNew,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(18.dp),
            )
            Text(stringResource(R.string.webapp_create_button))
        }

        if (shortcuts.isEmpty()) {
            EmptyVaultMessage(text = stringResource(R.string.webapp_list_empty))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(shortcuts, key = { it.id }) { shortcut ->
                    val expressiveEnabled = rememberExpressiveMotionEnabled()
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                onDelete(shortcut)
                                true
                            } else {
                                false
                            }
                        },
                    )
                    val imageBitmap by produceState<ImageBitmap?>(
                        initialValue = null,
                        key1 = shortcut.faviconBase64,
                    ) {
                        value = WebAppIconHelper.decodeFaviconImageBitmap(shortcut.faviconBase64)
                    }
                    val bgColor = if (shortcut.backgroundColorArgb != 0L) {
                        Color(shortcut.backgroundColorArgb)
                    } else {
                        primaryColor
                    }

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        modifier = Modifier.animateItem(
                            placementSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                        ),
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.zx_vault_delete),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        },
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpen(shortcut, primaryColor.toArgb()) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(bgColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val resolvedBitmap = imageBitmap
                                    if (resolvedBitmap != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                                .padding(3.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Image(
                                                bitmap = resolvedBitmap,
                                                contentDescription = shortcut.label,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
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
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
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

                                IconButton(
                                    onClick = { onPinToHome(shortcut, primaryColor.toArgb()) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddToHomeScreen,
                                        contentDescription = stringResource(R.string.webapp_pin_as_webapp),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onShowQr(shortcut) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = stringResource(R.string.zx_qr_action_show),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onEdit(shortcut) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.webapp_edit_title),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDelete(shortcut) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.zx_vault_delete),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultMessage(text: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinnedSnippetsTab(
    snippets: List<PinnedSnippetEntry>,
    unlockedSnippetIds: Set<String>,
    onCreateNew: () -> Unit,
    onRequestUnlock: (PinnedSnippetEntry) -> Unit,
    onCopy: (PinnedSnippetEntry) -> Unit,
    onShowQr: (PinnedSnippetEntry) -> Unit,
    onEdit: (PinnedSnippetEntry) -> Unit,
    onDelete: (PinnedSnippetEntry) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilledTonalButton(
            onClick = onCreateNew,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(18.dp),
            )
            Text(stringResource(R.string.zx_vault_snippet_add_button))
        }

        if (snippets.isEmpty()) {
            EmptyVaultMessage(text = stringResource(R.string.zx_vault_snippets_empty))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(snippets, key = { it.id }) { snippet ->
                    val expressiveEnabled = rememberExpressiveMotionEnabled()
                    val isLocked = snippet.requireBiometric && snippet.id !in unlockedSnippetIds
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                if (isLocked) {
                                    onDelete(snippet)
                                    false
                                } else {
                                    onDelete(snippet)
                                    true
                                }
                            } else {
                                false
                            }
                        },
                    )
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        modifier = Modifier.animateItem(
                            placementSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                        ),
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.zx_vault_delete),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        },
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (snippet.requireBiometric) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (isLocked) {
                                        onRequestUnlock(snippet)
                                    } else {
                                        onCopy(snippet)
                                    }
                                },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (snippet.requireBiometric) {
                                        Icon(
                                            imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = snippet.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (snippet.requireBiometric) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text(
                                    text = if (isLocked) {
                                        stringResource(R.string.zx_vault_snippet_locked_hint)
                                    } else {
                                        snippet.content
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (snippet.requireBiometric) {
                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (isLocked) {
                                        TextButton(onClick = { onRequestUnlock(snippet) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.LockOpen,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .padding(end = 4.dp)
                                                    .size(16.dp),
                                            )
                                            Text(stringResource(R.string.zx_vault_snippet_unlock))
                                        }
                                    } else {
                                        IconButton(onClick = { onCopy(snippet) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = stringResource(R.string.zx_vault_copy),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { onShowQr(snippet) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.QrCode2,
                                                contentDescription = stringResource(R.string.zx_qr_action_show),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { onEdit(snippet) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = stringResource(R.string.zx_vault_snippet_edit),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDelete(snippet) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.zx_vault_delete),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedSnippetEditorDialog(
    initialSnippet: PinnedSnippetEntry?,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, requireBiometric: Boolean) -> Unit,
) {
    var title by rememberSaveable(initialSnippet?.id) { mutableStateOf(initialSnippet?.title.orEmpty()) }
    var content by rememberSaveable(initialSnippet?.id) { mutableStateOf(initialSnippet?.content.orEmpty()) }
    var requireBiometric by rememberSaveable(initialSnippet?.id) {
        mutableStateOf(initialSnippet?.requireBiometric ?: false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(
                    if (initialSnippet == null) {
                        R.string.zx_vault_snippet_create_title
                    } else {
                        R.string.zx_vault_snippet_edit_title
                    },
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.zx_vault_snippet_title_label)) },
                    placeholder = { Text(stringResource(R.string.zx_vault_snippet_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.zx_vault_snippet_content_label)) },
                    placeholder = { Text(stringResource(R.string.zx_vault_snippet_content_hint)) },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.zx_vault_snippet_biometric_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.zx_vault_snippet_biometric_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = requireBiometric,
                        onCheckedChange = { requireBiometric = it },
                    )
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = { onSave(title, content, requireBiometric) },
                enabled = title.isNotBlank() && content.isNotBlank(),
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
