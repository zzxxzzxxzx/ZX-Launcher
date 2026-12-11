package com.zzxxzzxxzx.zxlauncher.webapps

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.allapps.tabs.DrawerTab
import app.lawnchair.preferences2.asState
import app.lawnchair.preferences2.preferenceManager2
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import java.util.UUID
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebAppEditorDialog(
    initialShortcut: WebAppShortcut? = null,
    prefillUrl: String = "",
    onDismiss: () -> Unit,
    onSaved: (WebAppShortcut) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val prefs2 = preferenceManager2()
    val drawerTabs by prefs2.appDrawerTabs.asState()

    val initialUrl = initialShortcut?.url ?: prefillUrl
    var url by remember(initialShortcut, prefillUrl) { mutableStateOf(initialUrl) }
    var label by remember(initialShortcut, prefillUrl) {
        mutableStateOf(
            initialShortcut?.label ?: if (prefillUrl.isNotBlank()) {
                WebAppRepository.suggestLabelFromUrl(prefillUrl)
            } else {
                ""
            },
        )
    }
    var selectedIconPresetId by remember(initialShortcut) {
        mutableStateOf(initialShortcut?.iconPresetId ?: WebAppIconPreset.GLOBE.id)
    }
    var selectedBgColorArgb by remember(initialShortcut) {
        mutableLongStateOf(initialShortcut?.backgroundColorArgb ?: 0L)
    }
    var faviconBase64 by remember(initialShortcut) {
        mutableStateOf(initialShortcut?.faviconBase64)
    }
    var isFetchingFavicon by remember { mutableStateOf(false) }
    var browserMode by remember(initialShortcut) {
        mutableStateOf(initialShortcut?.browserMode ?: WebAppShortcut.BROWSER_MODE_CUSTOM_TABS)
    }
    var browserPackage by remember(initialShortcut) {
        mutableStateOf(initialShortcut?.browserPackage)
    }
    var selectedDrawerTabIds by remember(initialShortcut) {
        mutableStateOf(initialShortcut?.drawerTabIds ?: emptySet())
    }
    var showPinFallbackDialog by remember { mutableStateOf(false) }

    val installedBrowsers = remember(context) { WebAppPinManager.getInstalledBrowsers(context) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    LaunchedEffect(prefillUrl) {
        if (initialShortcut == null && prefillUrl.isNotBlank() && faviconBase64 == null) {
            isFetchingFavicon = true
            faviconBase64 = WebAppIconHelper.fetchFaviconBase64(prefillUrl)
            isFetchingFavicon = false
        }
    }

    val buildShortcut: () -> WebAppShortcut = {
        WebAppShortcut(
            id = initialShortcut?.id ?: UUID.randomUUID().toString(),
            label = label.trim().ifBlank { WebAppRepository.suggestLabelFromUrl(url) },
            url = WebAppRepository.normalizeUrl(url),
            iconPresetId = selectedIconPresetId,
            backgroundColorArgb = selectedBgColorArgb,
            faviconBase64 = faviconBase64,
            browserMode = browserMode,
            browserPackage = if (browserMode == WebAppShortcut.BROWSER_MODE_SPECIFIC) browserPackage else null,
            drawerTabIds = selectedDrawerTabIds,
            createdAtMillis = initialShortcut?.createdAtMillis ?: System.currentTimeMillis(),
        )
    }

    val previewBitmap = remember(faviconBase64) { WebAppIconHelper.decodeFaviconBitmap(faviconBase64) }
    val previewBgColor = if (selectedBgColorArgb != 0L) Color(selectedBgColorArgb) else primaryColor

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(
                    if (initialShortcut == null) R.string.webapp_create_title else R.string.webapp_edit_title,
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Live icon preview + auto favicon button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(previewBgColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        } else {
                            Icon(
                                imageVector = WebAppIconHelper.presetImageVector(selectedIconPresetId),
                                contentDescription = null,
                                tint = onPrimaryColor,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label.trim().ifBlank {
                                if (url.isNotBlank()) WebAppRepository.suggestLabelFromUrl(url)
                                else stringResource(R.string.webapp_label_hint)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (url.isBlank()) return@OutlinedButton
                                    ZXHaptics.clockTick(view)
                                    scope.launch {
                                        isFetchingFavicon = true
                                        val fetched = WebAppIconHelper.fetchFaviconBase64(url)
                                        isFetchingFavicon = false
                                        if (fetched != null) {
                                            faviconBase64 = fetched
                                            ZXHaptics.confirm(view)
                                        } else {
                                            Toast.makeText(
                                                context,
                                                R.string.webapp_favicon_not_found,
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                },
                                enabled = url.isNotBlank() && !isFetchingFavicon,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                if (isFetchingFavicon) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.webapp_fetch_favicon),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            if (faviconBase64 != null) {
                                TextButton(
                                    onClick = { faviconBase64 = null },
                                ) {
                                    Text(
                                        text = stringResource(R.string.webapp_use_preset_icon),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = url,
                    onValueChange = { next ->
                        url = next
                        if (label.isBlank() && next.contains('.')) {
                            label = WebAppRepository.suggestLabelFromUrl(next)
                        }
                    },
                    label = { Text(stringResource(R.string.webapp_url_label)) },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.webapp_label_title)) },
                    placeholder = { Text(stringResource(R.string.webapp_label_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Icon presets
                Text(
                    text = stringResource(R.string.webapp_icon_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WebAppIconPreset.entries.forEach { preset ->
                        val selected = faviconBase64 == null && selectedIconPresetId == preset.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    ZXHaptics.clockTick(view)
                                    faviconBase64 = null
                                    selectedIconPresetId = preset.id
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = WebAppIconHelper.presetImageVector(preset.id),
                                    contentDescription = null,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                // Background color swatches
                Text(
                    text = stringResource(R.string.webapp_color_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WebAppIconHelper.backgroundSwatches.forEach { swatchArgb ->
                        val swatchColor = if (swatchArgb == 0L) primaryColor else Color(swatchArgb)
                        val selected = selectedBgColorArgb == swatchArgb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (selected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable {
                                    ZXHaptics.clockTick(view)
                                    selectedBgColorArgb = swatchArgb
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = onPrimaryColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else if (swatchArgb == 0L) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = onPrimaryColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Browser mode selection
                Text(
                    text = stringResource(R.string.webapp_browser_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = browserMode == WebAppShortcut.BROWSER_MODE_CUSTOM_TABS,
                        onClick = {
                            ZXHaptics.clockTick(view)
                            browserMode = WebAppShortcut.BROWSER_MODE_CUSTOM_TABS
                            browserPackage = null
                        },
                        label = { Text(stringResource(R.string.webapp_browser_custom_tabs)) },
                    )
                    FilterChip(
                        selected = browserMode == WebAppShortcut.BROWSER_MODE_DEFAULT,
                        onClick = {
                            ZXHaptics.clockTick(view)
                            browserMode = WebAppShortcut.BROWSER_MODE_DEFAULT
                            browserPackage = null
                        },
                        label = { Text(stringResource(R.string.webapp_browser_default)) },
                    )
                    installedBrowsers.forEach { browser ->
                        FilterChip(
                            selected = browserMode == WebAppShortcut.BROWSER_MODE_SPECIFIC &&
                                browserPackage == browser.packageName,
                            onClick = {
                                ZXHaptics.clockTick(view)
                                browserMode = WebAppShortcut.BROWSER_MODE_SPECIFIC
                                browserPackage = browser.packageName
                            },
                            label = { Text(browser.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }

                // App Drawer Custom Tab assignment
                if (drawerTabs.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.webapp_drawer_tabs_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        drawerTabs.forEach { tab: DrawerTab ->
                            val isSelected = tab.id in selectedDrawerTabIds
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    selectedDrawerTabIds = if (isSelected) {
                                        selectedDrawerTabIds - tab.id
                                    } else {
                                        selectedDrawerTabIds + tab.id
                                    }
                                },
                                label = { Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }

                // Direct Pin to Home Screen action
                FilledTonalButton(
                    onClick = {
                        if (url.isBlank()) return@FilledTonalButton
                        val saved = WebAppRepository.upsert(context, buildShortcut())
                        onSaved(saved)
                        val pinResult = WebAppPinManager.pinToHomeScreen(
                            context = context,
                            shortcut = saved,
                            fallbackPrimaryColor = primaryColor.toArgb(),
                        )
                        when (pinResult) {
                            PinShortcutResult.REQUESTED -> {
                                ZXHaptics.confirm(view)
                                Toast.makeText(
                                    context,
                                    R.string.webapp_pin_requested_toast,
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onDismiss()
                            }
                            PinShortcutResult.UNSUPPORTED,
                            PinShortcutResult.FAILED,
                            -> {
                                showPinFallbackDialog = true
                            }
                        }
                    },
                    enabled = url.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddToHomeScreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.webapp_save_and_pin))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    ZXHaptics.confirm(view)
                    val saved = WebAppRepository.upsert(context, buildShortcut())
                    onSaved(saved)
                    onDismiss()
                },
                enabled = url.isNotBlank(),
            ) {
                Text(stringResource(R.string.webapp_save_only))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )

    if (showPinFallbackDialog) {
        AlertDialog(
            onDismissRequest = { showPinFallbackDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.webapp_pin_fallback_title)) },
            text = { Text(stringResource(R.string.webapp_pin_fallback_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPinFallbackDialog = false
                        onDismiss()
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}
