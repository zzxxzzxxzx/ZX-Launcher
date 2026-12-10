package com.zzxxzzxxzx.zxlauncher.dock

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Option
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SegmentedSelector
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SliderControl
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DockStyleSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs2 = preferenceManager2()
    val isLayoutLocked = prefs2.lockHomeScreen.getAdapter().state.value
    val maxSlots = remember {
        PreferenceManager.getInstance(context).hotseatColumns.get()
            .coerceIn(3, DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE)
    }

    val config by DockStylePreferences.observeConfig(context)
        .collectAsState(initial = DockStyleConfig())
    val extraPages by DockStylePreferences.observeExtraPages(context)
        .collectAsState(initial = DockExtraPagesState())
    val hiddenConfig by HiddenSpaceStorage.state.collectAsState()

    var pickerPageIndex by remember { mutableStateOf<Int?>(null) }
    var replaceTarget by remember { mutableStateOf<Pair<Int, DockShortcutItem>?>(null) }

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_dock_style_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        // Live visual preview card
        M3PreferenceGroup(heading = stringResource(R.string.preview_label)) {
            DockStyleLivePreview(config = config)
        }

        // Classic vs Floating Mode selector
        M3PreferenceGroup(
            heading = stringResource(R.string.zx_dock_style_mode_section),
            description = if (config.mode == DockStyleMode.CLASSIC) {
                stringResource(R.string.zx_dock_style_classic_desc)
            } else {
                stringResource(R.string.zx_dock_style_floating_desc)
            },
        ) {
            M3SegmentedSelector(
                title = stringResource(R.string.zx_dock_style_title),
                options = listOf(
                    M3Option(DockStyleMode.CLASSIC, stringResource(R.string.zx_dock_style_classic)),
                    M3Option(DockStyleMode.FLOATING, stringResource(R.string.zx_dock_style_floating)),
                ),
                selected = config.mode,
                onSelect = { mode ->
                    scope.launch { DockStylePreferences.setMode(context, mode) }
                },
            )
        }

        // Floating Pill Dock sub-options
        AnimatedVisibility(
            visible = config.mode == DockStyleMode.FLOATING,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                M3PreferenceGroup(heading = stringResource(R.string.zx_dock_style_appearance_section)) {
                    M3SegmentedSelector(
                        title = stringResource(R.string.zx_dock_page_count_title),
                        options = listOf(
                            M3Option(1, "1"),
                            M3Option(2, "2"),
                            M3Option(3, "3"),
                        ),
                        selected = config.pageCount,
                        onSelect = { count ->
                            scope.launch { DockStylePreferences.setPageCount(context, count) }
                        },
                    )

                    M3GroupDivider()
                    M3SliderControl(
                        title = stringResource(R.string.zx_dock_bg_opacity_title),
                        value = config.backgroundOpacity,
                        valueText = "${(config.backgroundOpacity * 100f).roundToInt()}%",
                        valueRange = DockStyleConfig.MIN_BG_OPACITY..DockStyleConfig.MAX_BG_OPACITY,
                        onValueChange = { opacity ->
                            scope.launch { DockStylePreferences.setBackgroundOpacity(context, opacity) }
                        },
                    )

                    M3GroupDivider()
                    M3SliderControl(
                        title = stringResource(R.string.zx_dock_corner_radius_title),
                        value = config.cornerRadiusDp,
                        valueText = "${config.cornerRadiusDp.roundToInt()} dp",
                        valueRange = DockStyleConfig.MIN_CORNER_RADIUS_DP..DockStyleConfig.MAX_CORNER_RADIUS_DP,
                        onValueChange = { radius ->
                            scope.launch { DockStylePreferences.setCornerRadiusDp(context, radius) }
                        },
                    )
                }

                // Multi-page management for Pages 2 and 3
                if (config.pageCount > 1) {
                    M3PreferenceGroup(
                        heading = stringResource(R.string.zx_dock_extra_pages_section),
                        description = if (isLayoutLocked) {
                            stringResource(R.string.home_screen_locked)
                        } else {
                            stringResource(R.string.zx_dock_extra_pages_desc)
                        },
                    ) {
                        for (pageIdx in 1 until config.pageCount) {
                            if (pageIdx > 1) {
                                M3GroupDivider()
                            }
                            val visibleItems = remember(extraPages, pageIdx, hiddenConfig) {
                                extraPages.itemsForPage(pageIdx).filterNot { item ->
                                    HiddenSpaceStorage.isHiddenPackage(
                                        context,
                                        DockStylePreferences.extractPackageName(item),
                                    )
                                }
                            }
                            ExtraDockPageEditorSection(
                                pageIndex = pageIdx,
                                items = visibleItems,
                                maxSlots = maxSlots,
                                isLayoutLocked = isLayoutLocked,
                                onAddClick = {
                                    if (isLayoutLocked) {
                                        Toast.makeText(context, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                                    } else {
                                        pickerPageIndex = pageIdx
                                    }
                                },
                                onReplaceClick = { item ->
                                    if (isLayoutLocked) {
                                        Toast.makeText(context, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                                    } else {
                                        replaceTarget = pageIdx to item
                                    }
                                },
                                onMoveLeft = { itemIdx ->
                                    if (isLayoutLocked) {
                                        Toast.makeText(context, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                                    } else {
                                        val currentItem = visibleItems.getOrNull(itemIdx)
                                        val prevItem = visibleItems.getOrNull(itemIdx - 1)
                                        if (currentItem != null && prevItem != null) {
                                            scope.launch {
                                                DockStylePreferences.swapShortcutsById(
                                                    context,
                                                    pageIdx,
                                                    currentItem.id,
                                                    prevItem.id,
                                                )
                                            }
                                        }
                                    }
                                },
                                onMoveRight = { itemIdx ->
                                    if (isLayoutLocked) {
                                        Toast.makeText(context, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                                    } else {
                                        val currentItem = visibleItems.getOrNull(itemIdx)
                                        val nextItem = visibleItems.getOrNull(itemIdx + 1)
                                        if (currentItem != null && nextItem != null) {
                                            scope.launch {
                                                DockStylePreferences.swapShortcutsById(
                                                    context,
                                                    pageIdx,
                                                    currentItem.id,
                                                    nextItem.id,
                                                )
                                            }
                                        }
                                    }
                                },
                                onRemove = { shortcutId ->
                                    if (isLayoutLocked) {
                                        Toast.makeText(context, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                                    } else {
                                        scope.launch {
                                            DockStylePreferences.removeShortcut(context, pageIdx, shortcutId)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    val activePickerPage = pickerPageIndex
    if (activePickerPage != null) {
        DockAppPickerDialog(
            title = stringResource(R.string.zx_dock_add_app_to_page, activePickerPage + 1),
            existingItems = extraPages.itemsForPage(activePickerPage),
            onDismiss = { pickerPageIndex = null },
            onSelect = { option ->
                scope.launch {
                    DockStylePreferences.addShortcut(context, activePickerPage, option, maxSlots)
                    pickerPageIndex = null
                }
            },
        )
    }

    val activeReplace = replaceTarget
    if (activeReplace != null) {
        val (pageIdx, targetItem) = activeReplace
        DockAppPickerDialog(
            title = stringResource(
                R.string.zx_dock_replace_app_title,
                targetItem.label.ifBlank { stringResource(R.string.zx_dock_page_title, pageIdx + 1) },
            ),
            existingItems = extraPages.itemsForPage(pageIdx).filterNot { it.id == targetItem.id },
            onDismiss = { replaceTarget = null },
            onSelect = { option ->
                scope.launch {
                    DockStylePreferences.replaceShortcut(context, pageIdx, targetItem.id, option)
                    replaceTarget = null
                }
            },
        )
    }
}

@Composable
private fun DockStyleLivePreview(config: DockStyleConfig) {
    val isFloating = config.mode == DockStyleMode.FLOATING
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                .padding(horizontal = if (isFloating) 16.dp else 0.dp, vertical = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = if (isFloating) {
                        RoundedCornerShape(config.cornerRadiusDp.dp)
                    } else {
                        RoundedCornerShape(0.dp)
                    },
                    color = if (isFloating) {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = config.backgroundOpacity)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                    },
                    border = if (isFloating) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    } else {
                        null
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(4) { index ->
                            val containerColor = when (index) {
                                0 -> MaterialTheme.colorScheme.primaryContainer
                                1 -> MaterialTheme.colorScheme.secondaryContainer
                                2 -> MaterialTheme.colorScheme.tertiaryContainer
                                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(containerColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                if (isFloating && config.pageCount > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(config.pageCount) { pageIdx ->
                            Box(
                                modifier = Modifier
                                    .width(if (pageIdx == 0) 14.dp else 5.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (pageIdx == 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        },
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtraDockPageEditorSection(
    pageIndex: Int,
    items: List<DockShortcutItem>,
    maxSlots: Int,
    isLayoutLocked: Boolean,
    onAddClick: () -> Unit,
    onReplaceClick: (DockShortcutItem) -> Unit,
    onMoveLeft: (Int) -> Unit,
    onMoveRight: (Int) -> Unit,
    onRemove: (String) -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.zx_dock_page_title, pageIndex + 1),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${items.size} / $maxSlots",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.zx_dock_extra_page_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            items.forEachIndexed { idx, shortcut ->
                val resolvedBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                    initialValue = null,
                    shortcut.id,
                    shortcut.componentName,
                ) {
                    value = withContext(Dispatchers.IO) {
                        val resolved = DockStylePreferences.resolveShortcut(context, shortcut)
                        runCatching { resolved.icon?.toBitmap(80, 80)?.asImageBitmap() }.getOrNull()
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (resolvedBitmap != null) {
                        Image(
                            bitmap = resolvedBitmap!!,
                            contentDescription = shortcut.label,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        M3TonalIconContainer(
                            icon = Icons.Rounded.Apps,
                            size = 40.dp,
                        )
                    }
                    Text(
                        text = shortcut.label.ifBlank { shortcut.componentName },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!isLayoutLocked) {
                        IconButton(
                            onClick = { onReplaceClick(shortcut) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = stringResource(R.string.zx_dock_replace_app),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (idx > 0) {
                            IconButton(
                                onClick = { onMoveLeft(idx) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.zx_dock_move_left),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (idx < items.lastIndex) {
                            IconButton(
                                onClick = { onMoveRight(idx) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowForward,
                                    contentDescription = stringResource(R.string.zx_dock_move_right),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemove(shortcut.id) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.zx_dock_remove_app),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.home_screen_locked),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        if (!isLayoutLocked && items.size < maxSlots) {
            M3PreferenceItem(
                title = stringResource(R.string.zx_dock_add_app),
                icon = Icons.Rounded.Add,
                onClick = onAddClick,
            )
        }
    }
}

@Composable
private fun DockAppPickerDialog(
    title: String,
    existingItems: List<DockShortcutItem>,
    onDismiss: () -> Unit,
    onSelect: (LaunchableDockAppOption) -> Unit,
) {
    val context = LocalContext.current
    val allApps by produceState(initialValue = emptyList<LaunchableDockAppOption>()) {
        value = withContext(Dispatchers.IO) {
            DockStylePreferences.loadAllLaunchableApps(context)
        }
    }
    val existingKeys = remember(existingItems) {
        existingItems.map { it.componentName to it.userSerialNumber }.toSet()
    }
    val available = remember(allApps, existingKeys) {
        allApps.filterNot { (it.componentName.flattenToShortString() to it.userSerialNumber) in existingKeys }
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
                items(
                    items = available,
                    key = { "${it.componentName.flattenToShortString()}_${it.userSerialNumber}" },
                ) { option ->
                    val bitmap = remember(option.componentName, option.userSerialNumber) {
                        runCatching { option.icon?.toBitmap(72, 72)?.asImageBitmap() }.getOrNull()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = option.label,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = option.label,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (option.isWorkProfile) {
                                Text(
                                    text = stringResource(R.string.zx_dock_work_profile_tag),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
