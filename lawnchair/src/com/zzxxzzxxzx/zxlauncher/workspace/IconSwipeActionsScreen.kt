package com.zzxxzzxxzx.zxlauncher.workspace

import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.gestures.type.GestureType
import app.lawnchair.gestures.config.GestureHandlerConfig
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.AppGesturePreference
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey
import com.zzxxzzxxzx.zxlauncher.ui.cache.rememberCachedAppIcon
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3BadgePill
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3CapsuleSearchBar
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
private data class IconSwipeAppItem(
    val componentKey: ComponentKey,
    val label: String,
    val packageName: String,
)

/**
 * Centralized Material 3 Expressive hub for per-icon Swipe Up / Swipe Down actions.
 * Reuses Lawnchair's native PreferenceManager2.getGestureForApp/setGestureForApp
 * and AppGesturePreference so zero duplicate touch hooks are introduced.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IconSwipeActionsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = preferenceManager2()
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var showConfiguredOnly by remember { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf<IconSwipeAppItem?>(null) }

    val apps by produceState<List<IconSwipeAppItem>>(initialValue = emptyList(), context) {
        value = withContext(Dispatchers.IO) {
            val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
            runCatching {
                launcherApps.getActivityList(null, Process.myUserHandle())
                    .map { info ->
                        IconSwipeAppItem(
                            componentKey = ComponentKey(info.componentName, info.user),
                            label = info.label.toString(),
                            packageName = info.applicationInfo.packageName,
                        )
                    }
                    .sortedBy { it.label.lowercase(Locale.ROOT) }
            }.getOrDefault(emptyList())
        }
    }

    val filteredApps = remember(apps, searchQuery, showConfiguredOnly) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        apps.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.label.lowercase(Locale.ROOT).contains(q) ||
                item.packageName.lowercase(Locale.ROOT).contains(q)
            val matchesFilter = if (showConfiguredOnly) {
                val up = prefs.getGestureForAppCached(item.componentKey, GestureType.SWIPE_UP)
                val down = prefs.getGestureForAppCached(item.componentKey, GestureType.SWIPE_DOWN)
                up != GestureHandlerConfig.NoOp || down != GestureHandlerConfig.NoOp
            } else {
                true
            }
            matchesQuery && matchesFilter
        }
    }

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_icon_swipe_actions_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.zx_icon_swipe_actions_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        M3CapsuleSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = stringResource(R.string.zx_icon_swipe_search_hint),
            modifier = Modifier.fillMaxWidth(),
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = !showConfiguredOnly,
                onClick = {
                    ZXHaptics.clockTick(view)
                    showConfiguredOnly = false
                },
                label = { Text(stringResource(R.string.zx_icon_swipe_filter_all)) },
                shape = RoundedCornerShape(999.dp),
            )
            FilterChip(
                selected = showConfiguredOnly,
                onClick = {
                    ZXHaptics.clockTick(view)
                    showConfiguredOnly = true
                },
                label = { Text(stringResource(R.string.zx_icon_swipe_filter_configured)) },
                shape = RoundedCornerShape(999.dp),
            )
        }

        M3PreferenceGroup(
            heading = stringResource(R.string.zx_icon_swipe_apps_section, filteredApps.size),
        ) {
            if (filteredApps.isEmpty()) {
                Text(
                    text = stringResource(
                        if (showConfiguredOnly) {
                            R.string.zx_icon_swipe_empty_configured
                        } else {
                            R.string.zx_icon_swipe_empty_search
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                filteredApps.forEachIndexed { index, app ->
                    val swipeUp by remember(app.componentKey) {
                        prefs.getGestureForApp(app.componentKey, GestureType.SWIPE_UP)
                    }.collectAsState(initial = GestureHandlerConfig.NoOp)
                    val swipeDown by remember(app.componentKey) {
                        prefs.getGestureForApp(app.componentKey, GestureType.SWIPE_DOWN)
                    }.collectAsState(initial = GestureHandlerConfig.NoOp)

                    IconSwipeAppRow(
                        app = app,
                        swipeUp = swipeUp,
                        swipeDown = swipeDown,
                        onClick = {
                            ZXHaptics.clockTick(view)
                            selectedApp = app
                        },
                    )
                    if (index < filteredApps.lastIndex) {
                        M3GroupDivider(insetStart = 68.dp)
                    }
                }
            }
        }
    }

    selectedApp?.let { app ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedApp = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val iconBitmap = rememberCachedAppIcon(app.packageName)
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = app.label,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        AppGesturePreference(
                            cmp = app.componentKey,
                            gestureType = GestureType.SWIPE_UP,
                            label = stringResource(R.string.gesture_swipe_up),
                            icon = Icons.Rounded.SwipeUp,
                        )
                        M3GroupDivider(insetStart = 56.dp)
                        AppGesturePreference(
                            cmp = app.componentKey,
                            gestureType = GestureType.SWIPE_DOWN,
                            label = stringResource(R.string.gesture_swipe_down),
                            icon = Icons.Rounded.SwipeDown,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                prefs.setGestureForApp(app.componentKey, GestureType.SWIPE_UP, GestureHandlerConfig.NoOp)
                                prefs.setGestureForApp(app.componentKey, GestureType.SWIPE_DOWN, GestureHandlerConfig.NoOp)
                                ZXHaptics.contextClick(view)
                                selectedApp = null
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(18.dp),
                        )
                        Text(stringResource(R.string.zx_icon_swipe_clear_btn))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconSwipeAppRow(
    app: IconSwipeAppItem,
    swipeUp: GestureHandlerConfig,
    swipeDown: GestureHandlerConfig,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val iconBitmap = rememberCachedAppIcon(app.packageName)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = app.label,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (swipeUp != GestureHandlerConfig.NoOp || swipeDown != GestureHandlerConfig.NoOp) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (swipeUp != GestureHandlerConfig.NoOp) {
                        M3BadgePill(text = "↑ ${swipeUp.getDisplayLabel(context)}")
                    }
                    if (swipeDown != GestureHandlerConfig.NoOp) {
                        M3BadgePill(text = "↓ ${swipeDown.getDisplayLabel(context)}")
                    }
                }
            } else {
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
