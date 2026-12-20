package com.zzxxzzxxzx.zxlauncher.widgets.ui

import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultRepository
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import kotlinx.coroutines.launch

@Keep
class ZxQuickNoteEditorActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        SmartVaultRepository.ensureLoaded(this)

        setContent {
            LawnchairTheme {
                val scope = rememberCoroutineScope()
                val vaultData by SmartVaultRepository.data.collectAsState()
                var initialized by rememberSaveable { mutableStateOf(false) }
                var noteText by rememberSaveable { mutableStateOf("") }
                var linkedVaultNoteId by rememberSaveable { mutableStateOf<String?>(null) }
                var syncToVault by rememberSaveable { mutableStateOf(true) }
                var isTodoMode by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(appWidgetId) {
                    if (initialized) return@LaunchedEffect
                    val standaloneText = ZxWidgetPreferences.getQuickNote(
                        this@ZxQuickNoteEditorActivity,
                        appWidgetId,
                    )
                    val explicitLinkedId = ZxWidgetPreferences.getLinkedVaultNoteId(
                        this@ZxQuickNoteEditorActivity,
                        appWidgetId,
                    )
                    val effectiveLinkedId = explicitLinkedId ?: if (standaloneText.isBlank()) {
                        ZxWidgetPreferences.getDefaultPinnedVaultNoteId(this@ZxQuickNoteEditorActivity)
                    } else {
                        null
                    }
                    val linkedEntry = effectiveLinkedId?.let {
                        SmartVaultRepository.getQuickNoteById(this@ZxQuickNoteEditorActivity, it)
                    }
                    if (linkedEntry != null) {
                        linkedVaultNoteId = linkedEntry.id
                        noteText = linkedEntry.content
                        isTodoMode = linkedEntry.isTodo
                        syncToVault = true
                    } else {
                        linkedVaultNoteId = null
                        noteText = standaloneText
                        isTodoMode = false
                        syncToVault = standaloneText.isBlank()
                    }
                    initialized = true
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { finish() },
                        )
                        .imePadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(22.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.zx_widget_quick_note_editor_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        SmartVaultActivity.launch(
                                            this@ZxQuickNoteEditorActivity,
                                            initialTab = SmartVaultActivity.TAB_NOTES,
                                        )
                                        finish()
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = stringResource(R.string.zx_widget_quick_note_open_vault))
                                }
                            }

                            if (linkedVaultNoteId != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Link,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.zx_widget_quick_note_vault_linked_badge),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                linkedVaultNoteId = null
                                                syncToVault = false
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LinkOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(text = stringResource(R.string.zx_widget_quick_note_vault_unlink))
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = noteText,
                                onValueChange = { noteText = it },
                                placeholder = {
                                    Text(text = stringResource(R.string.zx_widget_quick_note_placeholder))
                                },
                                minLines = 3,
                                maxLines = 7,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (linkedVaultNoteId == null) {
                                    FilterChip(
                                        selected = syncToVault,
                                        onClick = { syncToVault = !syncToVault },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.NoteAlt,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.zx_widget_quick_note_vault_sync_chip),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                    )
                                }
                                if (syncToVault || linkedVaultNoteId != null) {
                                    FilterChip(
                                        selected = isTodoMode,
                                        onClick = { isTodoMode = !isTodoMode },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isTodoMode) {
                                                    Icons.Rounded.CheckBox
                                                } else {
                                                    Icons.Rounded.CheckBoxOutlineBlank
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = {
                                            Text(text = stringResource(R.string.zx_vault_type_todo))
                                        },
                                    )
                                }
                            }

                            if (vaultData.quickNotes.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.zx_widget_quick_note_vault_pick_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    items(
                                        items = vaultData.quickNotes.take(8),
                                        key = { it.id },
                                    ) { entry ->
                                        val isSelected = linkedVaultNoteId == entry.id
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                linkedVaultNoteId = entry.id
                                                noteText = entry.content
                                                isTodoMode = entry.isTodo
                                                syncToVault = true
                                            },
                                            leadingIcon = if (entry.isTodo) {
                                                {
                                                    Icon(
                                                        imageVector = if (entry.isDone) {
                                                            Icons.Rounded.CheckBox
                                                        } else {
                                                            Icons.Rounded.CheckBoxOutlineBlank
                                                        },
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            label = {
                                                Text(
                                                    text = entry.content.lineSequence().firstOrNull().orEmpty(),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (noteText.isNotEmpty() || linkedVaultNoteId != null) {
                                    TextButton(
                                        onClick = {
                                            noteText = ""
                                            linkedVaultNoteId = null
                                            syncToVault = false
                                            isTodoMode = false
                                        },
                                    ) {
                                        Text(text = stringResource(R.string.zx_widget_quick_note_clear))
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                TextButton(onClick = { finish() }) {
                                    Text(text = stringResource(android.R.string.cancel))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val trimmed = noteText.trim()
                                            val currentLinkedId = linkedVaultNoteId
                                            when {
                                                trimmed.isEmpty() -> {
                                                    ZxWidgetPreferences.setQuickNote(
                                                        this@ZxQuickNoteEditorActivity,
                                                        appWidgetId,
                                                        "",
                                                    )
                                                    ZxWidgetPreferences.setLinkedVaultNoteId(
                                                        this@ZxQuickNoteEditorActivity,
                                                        appWidgetId,
                                                        null,
                                                    )
                                                    if (currentLinkedId != null &&
                                                        ZxWidgetPreferences.getDefaultPinnedVaultNoteId(
                                                            this@ZxQuickNoteEditorActivity,
                                                        ) == currentLinkedId
                                                    ) {
                                                        ZxWidgetPreferences.setDefaultPinnedVaultNoteId(
                                                            this@ZxQuickNoteEditorActivity,
                                                            null,
                                                        )
                                                    }
                                                }
                                                currentLinkedId != null -> {
                                                    val updated = SmartVaultRepository.updateQuickNote(
                                                        this@ZxQuickNoteEditorActivity,
                                                        currentLinkedId,
                                                        trimmed,
                                                        isTodo = isTodoMode,
                                                    ) ?: SmartVaultRepository.addQuickNoteReturning(
                                                        this@ZxQuickNoteEditorActivity,
                                                        trimmed,
                                                        isTodo = isTodoMode,
                                                    )
                                                    ZxWidgetPreferences.setLinkedVaultNoteId(
                                                        this@ZxQuickNoteEditorActivity,
                                                        appWidgetId,
                                                        updated?.id,
                                                    )
                                                    ZxWidgetPreferences.setQuickNote(
                                                        this@ZxQuickNoteEditorActivity,
                                                        appWidgetId,
                                                        "",
                                                    )
                                                }
                                                syncToVault -> {
                                                    val created = SmartVaultRepository.addQuickNoteReturning(
                                                        this@ZxQuickNoteEditorActivity,
                                                        trimmed,
                                                        isTodo = isTodoMode,
                                                    )
                                                    ZxWidgetPreferences.setLinkedVaultNoteId(
                                                        this@ZxQuickNoteEditorActivity,
                                                        appWidgetId,
                                                        created?.id,
                                                    )
                                                    ZxWidgetPreferences.setQuickNote(
                                                        this@ZxQuickNoteEditorActivity,
                                                        appWidgetId,
                                                        "",
                                                    )
                                                }
                                                else -> {
                                                    ZxWidgetPreferences.setLinkedVaultNoteId(
                                                        this@ZxQuickNoteEditorActivity,
                                                        appWidgetId,
                                                        null,
                                                    )
                                                    ZxWidgetPreferences.setQuickNote(
                                                        this@ZxQuickNoteEditorActivity,
                                                        appWidgetId,
                                                        trimmed,
                                                    )
                                                }
                                            }
                                            WidgetUpdateScheduler.refreshSingleWidgetSuspend(
                                                this@ZxQuickNoteEditorActivity,
                                                appWidgetId,
                                            )
                                            finish()
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text(text = stringResource(R.string.zx_widget_quick_note_save))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
