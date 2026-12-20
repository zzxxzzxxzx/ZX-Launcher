package com.zzxxzzxxzx.zxlauncher.privacy

import android.widget.Toast
import androidx.annotation.Keep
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.cache.rememberCachedAppIcon
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.rememberIsHighContrastEnabled
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.rememberIsLargeFontScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

@Keep
@Composable
fun PermissionAuditScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val highContrast = rememberIsHighContrastEnabled()
    val largeFont = rememberIsLargeFontScale()

    val prefs2 = preferenceManager2()
    val lockedAppsAdapter = prefs2.lockedApps.getAdapter()
    val lockedApps = lockedAppsAdapter.state.value

    LaunchedEffect(Unit) {
        HiddenSpaceStorage.ensureLoaded(context)
    }

    val hiddenConfig by HiddenSpaceStorage.state.collectAsState()
    val hiddenPackages = hiddenConfig.hiddenPackages

    var includeSystemApps by rememberSaveable { mutableStateOf(false) }
    var scanTrigger by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(true) }
    var report by remember { mutableStateOf<PermissionAuditReport?>(null) }
    var expandedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(includeSystemApps, scanTrigger) {
        isScanning = true
        report = PermissionAuditScanner.scanInstalledApps(
            context = context,
            includeSystemApps = includeSystemApps,
        )
        isScanning = false
    }

    PreferenceLayout(
        label = stringResource(id = R.string.privacy_audit_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
        actions = {
            IconButton(
                onClick = {
                    ZXHaptics.clockTick(view)
                    scanTrigger++
                },
                enabled = !isScanning,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(id = R.string.privacy_audit_rescan),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Summary header card
            AuditSummaryCard(
                isScanning = isScanning,
                report = report,
                includeSystemApps = includeSystemApps,
                highContrast = highContrast,
                onToggleSystemApps = {
                    ZXHaptics.clockTick(view)
                    includeSystemApps = !includeSystemApps
                },
            )

            if (isScanning && report == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(id = R.string.privacy_audit_scanning),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val currentReport = report
                AuditPermissionCategory.entries.forEach { category ->
                    key(category) {
                    val apps = currentReport?.appsByCategory?.get(category).orEmpty()
                    val isExpanded = expandedCategoryName == category.name

                    PermissionCategoryCard(
                        category = category,
                        apps = apps,
                        isExpanded = isExpanded,
                        expressiveEnabled = expressiveEnabled,
                        durationScale = durationScale,
                        highContrast = highContrast,
                        largeFont = largeFont,
                        lockedApps = lockedApps,
                        hiddenPackages = hiddenPackages,
                        onToggleExpand = {
                            ZXHaptics.clockTick(view)
                            expandedCategoryName = if (isExpanded) null else category.name
                        },
                        onAddToProtected = { app ->
                            ZXHaptics.confirm(view)
                            if (app.packageName !in lockedApps) {
                                lockedAppsAdapter.onChange(lockedApps + app.packageName)
                            }
                            HiddenSpaceStorage.setPackageHidden(context, app.packageName, true)
                            Toast.makeText(
                                context,
                                context.getString(R.string.privacy_audit_added_to_protected_toast, app.label),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onManagePermissions = { app ->
                            ZXHaptics.contextClick(view)
                            PermissionAuditScanner.openAppDetailsSettings(context, app.packageName)
                        },
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditSummaryCard(
    isScanning: Boolean,
    report: PermissionAuditReport?,
    includeSystemApps: Boolean,
    highContrast: Boolean,
    onToggleSystemApps: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = highContrastBorderStroke(enabled = highContrast),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.privacy_audit_summary_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isScanning || report == null) {
                            stringResource(id = R.string.privacy_audit_scanning)
                        } else {
                            stringResource(
                                id = R.string.privacy_audit_summary_stats,
                                report.uniqueSensitiveAppCount,
                                report.totalScannedApps,
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FilterChip(
                selected = includeSystemApps,
                onClick = onToggleSystemApps,
                label = {
                    Text(text = stringResource(id = R.string.privacy_audit_include_system_apps))
                },
            )
        }
    }
}

@Composable
private fun PermissionCategoryCard(
    category: AuditPermissionCategory,
    apps: List<AuditedAppInfo>,
    isExpanded: Boolean,
    expressiveEnabled: Boolean,
    durationScale: Float,
    highContrast: Boolean,
    largeFont: Boolean,
    lockedApps: Set<String>,
    hiddenPackages: Set<String>,
    onToggleExpand: () -> Unit,
    onAddToProtected: (AuditedAppInfo) -> Unit,
    onManagePermissions: (AuditedAppInfo) -> Unit,
) {
    val (icon, titleRes, descRes) = categoryMetadata(category)
    val categoryTitle = stringResource(id = titleRes)
    val countText = stringResource(id = R.string.privacy_audit_app_count, apps.size)
    val expandActionCd = stringResource(
        id = if (isExpanded) R.string.privacy_audit_collapse_category else R.string.privacy_audit_expand_category,
        categoryTitle,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp),
        border = highContrastBorderStroke(enabled = highContrast),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (apps.isNotEmpty()) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (apps.isNotEmpty()) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = categoryTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(id = descRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (apps.isNotEmpty()) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                ) {
                    Text(
                        text = countText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (apps.isNotEmpty()) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = expandActionCd,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = ZXMotionSpecs.defaultSpatialSpec(expressiveEnabled, durationScale),
                ) + fadeIn(
                    animationSpec = ZXMotionSpecs.defaultEffectsSpec(expressiveEnabled, durationScale),
                ),
                exit = shrinkVertically(
                    animationSpec = ZXMotionSpecs.defaultSpatialSpec(expressiveEnabled, durationScale),
                ) + fadeOut(
                    animationSpec = ZXMotionSpecs.defaultEffectsSpec(expressiveEnabled, durationScale),
                ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = if (highContrast) {
                            MaterialTheme.colorScheme.outline
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    )
                    if (apps.isEmpty()) {
                        Text(
                            text = stringResource(id = R.string.privacy_audit_category_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            apps.forEach { app ->
                                key(app.packageName) {
                                val isProtected = app.packageName in lockedApps &&
                                    app.packageName in hiddenPackages
                                AuditedAppRow(
                                    app = app,
                                    isAlreadyProtected = isProtected,
                                    highContrast = highContrast,
                                    largeFont = largeFont,
                                    onAddToProtected = { onAddToProtected(app) },
                                    onManagePermissions = { onManagePermissions(app) },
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
private fun AuditedAppRow(
    app: AuditedAppInfo,
    isAlreadyProtected: Boolean,
    highContrast: Boolean,
    largeFont: Boolean,
    onAddToProtected: () -> Unit,
    onManagePermissions: () -> Unit,
) {
    val iconBitmap = rememberCachedAppIcon(
        packageName = app.packageName,
        drawable = app.icon,
        sizeDp = 40.dp,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = highContrastBorderStroke(enabled = highContrast),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = app.label,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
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

                if (isAlreadyProtected) {
                    val protectedCd = stringResource(id = R.string.privacy_audit_already_protected)
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = protectedCd,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(20.dp)
                            .semantics { contentDescription = protectedCd },
                    )
                }
            }

            if (largeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtectActionButton(
                        isAlreadyProtected = isAlreadyProtected,
                        onClick = onAddToProtected,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ManagePermissionsButton(
                        onClick = onManagePermissions,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProtectActionButton(
                        isAlreadyProtected = isAlreadyProtected,
                        onClick = onAddToProtected,
                        modifier = Modifier.weight(1f),
                    )
                    ManagePermissionsButton(
                        onClick = onManagePermissions,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtectActionButton(
    isAlreadyProtected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = !isAlreadyProtected,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(
                id = if (isAlreadyProtected) {
                    R.string.privacy_audit_already_protected
                } else {
                    R.string.privacy_audit_add_to_protected
                },
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ManagePermissionsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(id = R.string.privacy_audit_manage_permissions),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun categoryMetadata(category: AuditPermissionCategory): Triple<ImageVector, Int, Int> {
    return when (category) {
        AuditPermissionCategory.LOCATION -> Triple(
            Icons.Rounded.LocationOn,
            R.string.privacy_audit_cat_location,
            R.string.privacy_audit_cat_location_desc,
        )
        AuditPermissionCategory.CAMERA -> Triple(
            Icons.Rounded.PhotoCamera,
            R.string.privacy_audit_cat_camera,
            R.string.privacy_audit_cat_camera_desc,
        )
        AuditPermissionCategory.MICROPHONE -> Triple(
            Icons.Rounded.Mic,
            R.string.privacy_audit_cat_microphone,
            R.string.privacy_audit_cat_microphone_desc,
        )
        AuditPermissionCategory.CONTACTS -> Triple(
            Icons.Rounded.Contacts,
            R.string.privacy_audit_cat_contacts,
            R.string.privacy_audit_cat_contacts_desc,
        )
        AuditPermissionCategory.INSTALL_UNKNOWN_APPS -> Triple(
            Icons.Rounded.InstallMobile,
            R.string.privacy_audit_cat_install_unknown,
            R.string.privacy_audit_cat_install_unknown_desc,
        )
    }
}
