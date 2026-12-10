package com.zzxxzzxxzx.zxlauncher.sidebar

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalView
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.applock.AppLockManager
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceActivity
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.privacy.InstalledAppItem
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity

/**
 * Floating Glassmorphism Quick Launch Pad opened by swiping the Edge Sidebar Handle.
 * Strictly bound to MaterialTheme.colorScheme for 100% Material You & Day/Night adherence.
 */
@Keep
class QuickLaunchPadActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeSidebarStorage.ensureLoaded(this)
        HiddenSpaceStorage.ensureLoaded(this)

        setContent {
            LawnchairTheme {
                QuickLaunchPadOverlay(onDismiss = { finish() })
            }
        }
    }

    companion object {
        @Volatile
        private var torchEnabled: Boolean = false

        @JvmStatic
        fun launch(context: Context) {
            runCatching {
                val intent = Intent(context, QuickLaunchPadActivity::class.java).apply {
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
            }
        }

        fun toggleFlashlight(context: Context): Boolean? {
            val cameraManager = context.getSystemService(CameraManager::class.java) ?: return null
            val cameraId = try {
                cameraManager.cameraIdList.firstOrNull { id ->
                    val chars = cameraManager.getCameraCharacteristics(id)
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
            } catch (_: Exception) {
                null
            } ?: return null

            val nextState = !torchEnabled
            return try {
                cameraManager.setTorchMode(cameraId, nextState)
                torchEnabled = nextState
                nextState
            } catch (_: Exception) {
                null
            }
        }

        fun isTorchOn(): Boolean = torchEnabled
    }
}

@Composable
private fun QuickLaunchPadOverlay(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val config by EdgeSidebarStorage.state.collectAsState()
    val hiddenConfig by HiddenSpaceStorage.state.collectAsState()
    val favoriteApps by produceState(initialValue = emptyList<InstalledAppItem>(), config.favoritePackages, hiddenConfig) {
        value = withContext(Dispatchers.IO) {
            EdgeSidebarStorage.resolveFavoriteApps(context)
        }
    }
    var torchOn by remember { mutableStateOf(QuickLaunchPadActivity.isTorchOn()) }
    var panelVisible by remember { mutableStateOf(false) }
    val appBounds = remember { mutableStateMapOf<String, Rect>() }
    var lastHoveredPkg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        panelVisible = true
    }

    DisposableEffect(context) {
        val cameraManager = context.getSystemService(CameraManager::class.java)
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                torchOn = enabled
            }
        }
        val registered = runCatching {
            cameraManager?.registerTorchCallback(callback, null)
            cameraManager != null
        }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching { cameraManager?.unregisterTorchCallback(callback) }
            }
        }
    }

    val panelAlignment = if (config.side == EdgeSidebarSide.LEFT) {
        Alignment.CenterStart
    } else {
        Alignment.CenterEnd
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (panelVisible) 0.28f else 0f,
        animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
        label = "quick_launch_scrim_alpha",
    )

    val parentLayoutDirection = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            )
            .systemBarsPadding()
            .padding(horizontal = 12.dp, vertical = 20.dp),
        contentAlignment = panelAlignment,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides parentLayoutDirection) {
        AnimatedVisibility(
            visible = panelVisible,
            enter = slideInHorizontally(
                animationSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                initialOffsetX = { fullWidth ->
                    if (config.side == EdgeSidebarSide.LEFT) -fullWidth / 2 else fullWidth / 2
                },
            ) + scaleIn(
                initialScale = 0.88f,
                animationSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
            ) + fadeIn(
                animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
            ),
            exit = slideOutHorizontally(
                animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                targetOffsetX = { fullWidth ->
                    if (config.side == EdgeSidebarSide.LEFT) -fullWidth / 2 else fullWidth / 2
                },
            ) + scaleOut(
                targetScale = 0.92f,
                animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
            ) + fadeOut(
                animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
            ),
        ) {
        Surface(
            modifier = Modifier
                .width(232.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp).copy(alpha = 0.92f),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
            ),
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.zx_sidebar_pad_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                // Favorite apps (2-column grid, up to 8 apps) with scrub haptic feedback
                if (favoriteApps.isNotEmpty()) {
                    val rows = favoriteApps.chunked(2)
                    Column(
                        modifier = Modifier.pointerInput(favoriteApps) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull()
                                    if (change != null && change.pressed) {
                                        val pos = change.position
                                        val hitPkg = appBounds.entries.firstOrNull { (_, rect) ->
                                            rect.contains(pos)
                                        }?.key
                                        if (hitPkg != null && hitPkg != lastHoveredPkg) {
                                            lastHoveredPkg = hitPkg
                                            ZXHaptics.clockTick(view)
                                        }
                                    } else {
                                        lastHoveredPkg = null
                                    }
                                }
                            }
                        },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rows.forEach { rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowApps.forEach { app ->
                                    SidebarAppButton(
                                        app = app,
                                        modifier = Modifier
                                            .weight(1f)
                                            .onGloballyPositioned { coords ->
                                                val parentPos = coords.parentLayoutCoordinates?.positionInParent()
                                                val b = coords.boundsInParent()
                                                val offsetY = parentPos?.y ?: 0f
                                                val offsetX = parentPos?.x ?: 0f
                                                appBounds[app.packageName] = Rect(
                                                    left = b.left + offsetX,
                                                    top = b.top + offsetY,
                                                    right = b.right + offsetX,
                                                    bottom = b.bottom + offsetY,
                                                )
                                            },
                                        onClick = {
                                            ZXHaptics.clockTick(view)
                                            val appContext = context.applicationContext
                                            AppLockManager.launchWithAppLock(appContext, app.packageName) {
                                                val launchIntent = appContext.packageManager
                                                    .getLaunchIntentForPackage(app.packageName)
                                                if (launchIntent != null) {
                                                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    runCatching { appContext.startActivity(launchIntent) }
                                                }
                                            }
                                            onDismiss()
                                        },
                                    )
                                }
                                if (rowApps.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Text(
                    text = stringResource(R.string.zx_sidebar_shortcuts_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                // Quick action shortcuts (2x2 grid)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SidebarQuickActionTile(
                        icon = Icons.Rounded.Inventory2,
                        label = stringResource(R.string.zx_sidebar_action_smart_vault),
                        active = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            SmartVaultActivity.launch(context)
                            onDismiss()
                        },
                    )
                    SidebarQuickActionTile(
                        icon = Icons.Rounded.Memory,
                        label = stringResource(R.string.zx_sidebar_action_ram_booster),
                        active = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            RamBoosterActivity.launch(context)
                            onDismiss()
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SidebarQuickActionTile(
                        icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        label = stringResource(R.string.zx_sidebar_action_flashlight),
                        active = torchOn,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val result = QuickLaunchPadActivity.toggleFlashlight(context)
                            if (result == null) {
                                Toast.makeText(
                                    context,
                                    R.string.zx_sidebar_flashlight_unavailable,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                torchOn = result
                            }
                        },
                    )
                    SidebarQuickActionTile(
                        icon = Icons.Rounded.Notifications,
                        label = stringResource(R.string.zx_sidebar_action_notif_vault),
                        active = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val deepLink = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("zxlauncher://settings/notification-vault"),
                            ).apply {
                                setPackage(context.packageName)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(deepLink) }
                            onDismiss()
                        },
                    )
                }

                // Optional Hidden Space shortcut when enabled in Hidden Space settings
                if (hiddenConfig.enabled && hiddenConfig.accessByEdgeShortcut) {
                    SidebarQuickActionTile(
                        icon = Icons.Rounded.Lock,
                        label = stringResource(R.string.zx_hidden_space_title),
                        active = false,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            HiddenSpaceActivity.launch(context)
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
}

@Composable
private fun SidebarAppButton(
    app: InstalledAppItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bitmap = remember(app.packageName) {
        runCatching { app.icon?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
    }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .expressivePressScale(
                interactionSource = interactionSource,
                pressedScale = ZXMotionSpecs.PRESS_SCALE_TILE,
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            ),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp).copy(alpha = 0.78f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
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
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SidebarQuickActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
        },
        animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
        label = "sidebar_tile_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
        label = "sidebar_tile_fg",
    )

    Surface(
        modifier = modifier
            .expressivePressScale(
                interactionSource = interactionSource,
                pressedScale = ZXMotionSpecs.PRESS_SCALE_TILE,
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    ZXHaptics.contextClick(view)
                    onClick()
                },
            ),
        shape = RoundedCornerShape(16.dp),
        color = bg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
