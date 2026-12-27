package com.zzxxzzxxzx.zxlauncher.sidebar

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.zzxxzzxxzx.zxlauncher.ui.cache.rememberCachedAppIcon
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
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
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.applock.AppLockManager
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.palette.QuickCommandPaletteActivity
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceActivity
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.privacy.InstalledAppItem
import com.zzxxzzxxzx.zxlauncher.privacy.PanicLockManager
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionPolicy
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionService

/**
 * Floating Glassmorphism Quick Launch Pad opened by swiping the Edge Sidebar Handle.
 * Strictly bound to MaterialTheme.colorScheme for 100% Material You & Day/Night adherence.
 */
@Keep
class QuickLaunchPadActivity : ComponentActivity() {

    private var screenOffReceiverRegistered = false
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && !isFinishing) {
                finish()
                disableSystemTransition()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        disableSystemTransition()
        EdgeSidebarStorage.ensureLoaded(this)
        HiddenSpaceStorage.ensureLoaded(this)
        SmartBatterySaverManager.initialize(this)
        registerScreenOffReceiver()
        val initialVelocityPx = intent?.getFloatExtra(EXTRA_INITIAL_VELOCITY_PX_PER_SEC, 0f) ?: 0f

        setContent {
            LawnchairTheme {
                QuickLaunchPadOverlay(
                    initialSwipeVelocityPxPerSec = initialVelocityPx,
                    onDismissComplete = {
                        finish()
                        disableSystemTransition()
                    },
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Stop animations and dismiss cleanly when leaving the Launcher / turning off screen
        if (!isFinishing) {
            finish()
            disableSystemTransition()
        }
    }

    override fun onDestroy() {
        unregisterScreenOffReceiver()
        super.onDestroy()
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenOffReceiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenOffReceiverRegistered = true
        }
    }

    private fun unregisterScreenOffReceiver() {
        if (!screenOffReceiverRegistered) return
        runCatching { unregisterReceiver(screenOffReceiver) }
        screenOffReceiverRegistered = false
    }

    private fun disableSystemTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        private const val EXTRA_INITIAL_VELOCITY_PX_PER_SEC = "zx_sidebar_initial_velocity_px"

        @Volatile
        private var torchEnabled: Boolean = false

        @JvmStatic
        @JvmOverloads
        fun launch(context: Context, initialVelocityPxPerSec: Float = 0f) {
            runCatching {
                val intent = Intent(context, QuickLaunchPadActivity::class.java).apply {
                    putExtra(EXTRA_INITIAL_VELOCITY_PX_PER_SEC, initialVelocityPxPerSec)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
                if (context is Activity && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    @Suppress("DEPRECATION")
                    context.overridePendingTransition(0, 0)
                }
            }
        }

        internal fun findRearFlashCameraId(cameraManager: CameraManager): String? {
            return try {
                val ids = cameraManager.cameraIdList
                ids.firstOrNull { id ->
                    val chars = cameraManager.getCameraCharacteristics(id)
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                        chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                } ?: ids.firstOrNull { id ->
                    cameraManager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
            } catch (_: Exception) {
                null
            }
        }

        internal fun syncTorchState(enabled: Boolean) {
            torchEnabled = enabled
        }

        fun toggleFlashlight(context: Context): Boolean? {
            val cameraManager = context.getSystemService(CameraManager::class.java) ?: return null
            val cameraId = findRearFlashCameraId(cameraManager) ?: return null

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

private const val STAGGER_STEP_MS = 30L
private const val ITEM_INITIAL_SCALE = 0.85f
private const val ITEM_CLOSE_DURATION_MS = 100

@Composable
private fun QuickLaunchPadOverlay(
    initialSwipeVelocityPxPerSec: Float,
    onDismissComplete: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val scrimColor = MaterialTheme.colorScheme.scrim
    val batterySavingFlow by SmartBatterySaverManager.isSavingActive.collectAsState()
    val isLowPowerMode = remember(batterySavingFlow) {
        batterySavingFlow || SmartBatterySaverManager.isPowerSavingActive(context)
    }
    val useFullSpringMotion = expressiveEnabled && !isLowPowerMode && durationScale > 0f
    val config by EdgeSidebarStorage.state.collectAsState()
    val hiddenConfig by HiddenSpaceStorage.state.collectAsState()
    val focusState by FocusSessionService.state.collectAsState()
    val favoriteApps by produceState(initialValue = emptyList<InstalledAppItem>(), config.favoritePackages, hiddenConfig) {
        value = withContext(Dispatchers.IO) {
            EdgeSidebarStorage.resolveFavoriteApps(context)
        }
    }
    var torchOn by remember { mutableStateOf(QuickLaunchPadActivity.isTorchOn()) }
    var panelVisible by remember { mutableStateOf(false) }
    var isDismissing by remember { mutableStateOf(false) }
    val appBounds = remember { mutableStateMapOf<String, Rect>() }
    var gridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var lastHoveredPkg by remember { mutableStateOf<String?>(null) }

    val isLeft = config.side == EdgeSidebarSide.LEFT
    val travelDistancePx = with(density) { 264.dp.toPx() }
    val closedOffsetPx = if (isLeft) -travelDistancePx else travelDistancePx
    val drawerOffsetX = remember(isLeft) { Animatable(if (isLowPowerMode) 0f else closedOffsetPx) }
    val simpleFadeAlpha = remember { Animatable(0f) }

    val drawerSpringSpec = remember(durationScale) {
        ZXMotionSpecs.defaultSpatial<Float>(durationScale = durationScale)
    }

    fun dismissWithSpring(exitVelocityPxPerSec: Float = 0f) {
        if (isDismissing) return
        isDismissing = true
        panelVisible = false
        scope.launch {
            if (useFullSpringMotion) {
                drawerOffsetX.animateTo(
                    targetValue = closedOffsetPx,
                    animationSpec = drawerSpringSpec,
                    initialVelocity = exitVelocityPxPerSec,
                )
            } else if (isLowPowerMode) {
                simpleFadeAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 100),
                )
            } else {
                drawerOffsetX.snapTo(closedOffsetPx)
            }
            onDismissComplete()
        }
    }

    BackHandler(enabled = !isDismissing) {
        dismissWithSpring()
    }

    LaunchedEffect(isLeft, useFullSpringMotion, isLowPowerMode) {
        panelVisible = true
        if (useFullSpringMotion) {
            simpleFadeAlpha.snapTo(1f)
            // Convert inward swipe speed into signed velocity toward 0f
            val clampedSpeed = initialSwipeVelocityPxPerSec.coerceIn(0f, 5500f)
            val signedInitialVelocity = if (isLeft) clampedSpeed else -clampedSpeed
            drawerOffsetX.animateTo(
                targetValue = 0f,
                animationSpec = drawerSpringSpec,
                initialVelocity = signedInitialVelocity,
            )
        } else if (isLowPowerMode) {
            drawerOffsetX.snapTo(0f)
            simpleFadeAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 140),
            )
        } else {
            drawerOffsetX.snapTo(0f)
            simpleFadeAlpha.snapTo(1f)
        }
    }

    DisposableEffect(context) {
        val cameraManager = context.getSystemService(CameraManager::class.java)
        val rearFlashId = cameraManager?.let { QuickLaunchPadActivity.findRearFlashCameraId(it) }
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (rearFlashId == null || cameraId == rearFlashId) {
                    QuickLaunchPadActivity.syncTorchState(enabled)
                    torchOn = enabled
                }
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

    val panelAlignment = if (isLeft) {
        Alignment.CenterStart
    } else {
        Alignment.CenterEnd
    }

    val parentLayoutDirection = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val progress = if (isLowPowerMode) {
                    simpleFadeAlpha.value.coerceIn(0f, 1f)
                } else {
                    (1f - (abs(drawerOffsetX.value) / travelDistancePx)).coerceIn(0f, 1f)
                }
                drawRect(scrimColor.copy(alpha = 0.30f * progress))
            }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { dismissWithSpring() },
            )
            .systemBarsPadding()
            .padding(horizontal = 12.dp, vertical = 20.dp),
        contentAlignment = panelAlignment,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides parentLayoutDirection) {
        Surface(
            modifier = Modifier
                .width(232.dp)
                .graphicsLayer {
                    val currentOffset = drawerOffsetX.value
                    translationX = currentOffset
                    alpha = if (isLowPowerMode) {
                        simpleFadeAlpha.value.coerceIn(0f, 1f)
                    } else {
                        val progress = (1f - (abs(currentOffset) / travelDistancePx)).coerceIn(0f, 1f)
                        (0.25f + 0.75f * progress).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(isLeft, useFullSpringMotion) {
                    val velocityTracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            velocityTracker.resetTracking()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val nextOffset = if (isLeft) {
                                (drawerOffsetX.value + dragAmount).coerceIn(closedOffsetPx, 18f)
                            } else {
                                (drawerOffsetX.value + dragAmount).coerceIn(-18f, closedOffsetPx)
                            }
                            scope.launch {
                                drawerOffsetX.snapTo(nextOffset)
                            }
                        },
                        onDragEnd = {
                            val vx = velocityTracker.calculateVelocity().x
                            val outwardDistance = if (isLeft) -drawerOffsetX.value else drawerOffsetX.value
                            val outwardVelocity = if (isLeft) -vx else vx
                            val shouldDismiss = outwardDistance > travelDistancePx * 0.32f || outwardVelocity > 900f
                            if (shouldDismiss) {
                                ZXHaptics.gestureEnd(view)
                                dismissWithSpring(exitVelocityPxPerSec = vx)
                            } else {
                                scope.launch {
                                    if (useFullSpringMotion) {
                                        drawerOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = drawerSpringSpec,
                                            initialVelocity = vx,
                                        )
                                    } else {
                                        drawerOffsetX.snapTo(0f)
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                if (useFullSpringMotion) {
                                    drawerOffsetX.animateTo(0f, animationSpec = drawerSpringSpec)
                                } else {
                                    drawerOffsetX.snapTo(0f)
                                }
                            }
                        },
                    )
                }
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            ),
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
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

                // Favorite apps (2-column grid, up to 8 apps) with staggered entrance & scrub haptic feedback
                if (favoriteApps.isNotEmpty()) {
                    val rows = favoriteApps.chunked(2)
                    Column(
                        modifier = Modifier
                            .onGloballyPositioned { gridCoords = it }
                            .pointerInput(favoriteApps) {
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
                        rows.forEachIndexed { rowIndex, rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowApps.forEachIndexed { colIndex, app ->
                                    val staggerIndex = rowIndex * 2 + colIndex
                                    StaggeredPadItem(
                                        visible = panelVisible,
                                        staggerIndex = staggerIndex,
                                        expressiveEnabled = expressiveEnabled,
                                        lowPowerMode = isLowPowerMode,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        SidebarAppButton(
                                            app = app,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned { coords ->
                                                    val root = gridCoords
                                                    if (root != null && root.isAttached && coords.isAttached) {
                                                        appBounds[app.packageName] = root.localBoundingBoxOf(
                                                            coords,
                                                            clipBounds = false,
                                                        )
                                                    }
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
                                                dismissWithSpring()
                                            },
                                        )
                                    }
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

                val shortcutBaseIndex = favoriteApps.size.coerceAtMost(8)

                // Quick action shortcuts (2x2 grid) with staggered entrance
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StaggeredPadItem(
                        visible = panelVisible,
                        staggerIndex = shortcutBaseIndex,
                        expressiveEnabled = expressiveEnabled,
                        lowPowerMode = isLowPowerMode,
                        modifier = Modifier.weight(1f),
                    ) {
                        SidebarQuickActionTile(
                            icon = Icons.Rounded.Inventory2,
                            label = stringResource(R.string.zx_sidebar_action_smart_vault),
                            active = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                SmartVaultActivity.launch(context)
                                dismissWithSpring()
                            },
                        )
                    }
                    StaggeredPadItem(
                        visible = panelVisible,
                        staggerIndex = shortcutBaseIndex + 1,
                        expressiveEnabled = expressiveEnabled,
                        lowPowerMode = isLowPowerMode,
                        modifier = Modifier.weight(1f),
                    ) {
                        SidebarQuickActionTile(
                            icon = Icons.Rounded.Memory,
                            label = stringResource(R.string.zx_sidebar_action_ram_booster),
                            active = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                RamBoosterActivity.launch(context)
                                dismissWithSpring()
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StaggeredPadItem(
                        visible = panelVisible,
                        staggerIndex = shortcutBaseIndex + 2,
                        expressiveEnabled = expressiveEnabled,
                        lowPowerMode = isLowPowerMode,
                        modifier = Modifier.weight(1f),
                    ) {
                        SidebarQuickActionTile(
                            icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            label = stringResource(R.string.zx_sidebar_action_flashlight),
                            active = torchOn,
                            modifier = Modifier.fillMaxWidth(),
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
                    }
                    StaggeredPadItem(
                        visible = panelVisible,
                        staggerIndex = shortcutBaseIndex + 3,
                        expressiveEnabled = expressiveEnabled,
                        lowPowerMode = isLowPowerMode,
                        modifier = Modifier.weight(1f),
                    ) {
                        SidebarQuickActionTile(
                            icon = Icons.Rounded.Notifications,
                            label = stringResource(R.string.zx_sidebar_action_notif_vault),
                            active = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val deepLink = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("zxlauncher://settings/notification-vault"),
                                ).apply {
                                    setPackage(context.packageName)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(deepLink) }
                                dismissWithSpring()
                            },
                        )
                    }
                }

                // Quick Command Palette & Panic Lock row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StaggeredPadItem(
                        visible = panelVisible,
                        staggerIndex = shortcutBaseIndex + 4,
                        expressiveEnabled = expressiveEnabled,
                        lowPowerMode = isLowPowerMode,
                        modifier = Modifier.weight(1f),
                    ) {
                        SidebarQuickActionTile(
                            icon = Icons.Rounded.Search,
                            label = stringResource(R.string.zx_sidebar_action_palette),
                            active = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                QuickCommandPaletteActivity.launch(context)
                                dismissWithSpring()
                            },
                        )
                    }
                    StaggeredPadItem(
                        visible = panelVisible,
                        staggerIndex = shortcutBaseIndex + 5,
                        expressiveEnabled = expressiveEnabled,
                        lowPowerMode = isLowPowerMode,
                        modifier = Modifier.weight(1f),
                    ) {
                        SidebarQuickActionTile(
                            icon = Icons.Rounded.Shield,
                            label = stringResource(R.string.zx_sidebar_action_panic_lock),
                            active = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                PanicLockManager.triggerPanicLock(context)
                                dismissWithSpring()
                            },
                        )
                    }
                }

                // Focus Session quick action tile
                StaggeredPadItem(
                    visible = panelVisible,
                    staggerIndex = shortcutBaseIndex + 6,
                    expressiveEnabled = expressiveEnabled,
                    lowPowerMode = isLowPowerMode,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SidebarQuickActionTile(
                        icon = Icons.Rounded.Timer,
                        label = if (focusState.isActive) {
                            FocusSessionPolicy.formatRemainingMmSs(focusState.remainingSeconds)
                        } else {
                            stringResource(R.string.zx_focus_session_title)
                        },
                        active = focusState.isActive,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            FocusSessionActivity.launch(context)
                            dismissWithSpring()
                        },
                    )
                }

                // Optional Hidden Space shortcut when enabled in Hidden Space settings
                if (hiddenConfig.enabled && hiddenConfig.accessByEdgeShortcut) {
                    StaggeredPadItem(
                        visible = panelVisible,
                        staggerIndex = shortcutBaseIndex + 7,
                        expressiveEnabled = expressiveEnabled,
                        lowPowerMode = isLowPowerMode,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SidebarQuickActionTile(
                            icon = Icons.Rounded.Lock,
                            label = stringResource(R.string.zx_hidden_space_title),
                            active = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                HiddenSpaceActivity.launch(context)
                                dismissWithSpring()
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
private fun StaggeredPadItem(
    visible: Boolean,
    staggerIndex: Int,
    expressiveEnabled: Boolean,
    lowPowerMode: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val useStaggeredScale = expressiveEnabled && !lowPowerMode
    val scale = remember { Animatable(if (useStaggeredScale) ITEM_INITIAL_SCALE else 1f) }
    val alpha = remember { Animatable(if (expressiveEnabled || lowPowerMode) 0f else 1f) }

    LaunchedEffect(visible, expressiveEnabled, lowPowerMode) {
        if (lowPowerMode) {
            // Smart Battery Saver: reduce staggered spring animation to a lightweight Simple Fade
            scale.snapTo(1f)
            alpha.animateTo(
                targetValue = if (visible) 1f else 0f,
                animationSpec = tween(durationMillis = if (visible) 140 else 90),
            )
            return@LaunchedEffect
        }
        if (!expressiveEnabled) {
            scale.snapTo(if (visible) 1f else ITEM_INITIAL_SCALE)
            alpha.snapTo(if (visible) 1f else 0f)
            return@LaunchedEffect
        }
        if (visible) {
            delay(staggerIndex * STAGGER_STEP_MS)
            launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            launch {
                alpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 170),
                )
            }
        } else {
            launch {
                scale.animateTo(
                    targetValue = ITEM_INITIAL_SCALE,
                    animationSpec = tween(
                        durationMillis = ITEM_CLOSE_DURATION_MS,
                        easing = FastOutLinearInEasing,
                    ),
                )
            }
            launch {
                alpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = ITEM_CLOSE_DURATION_MS,
                        easing = FastOutLinearInEasing,
                    ),
                )
            }
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            this.alpha = alpha.value
        },
    ) {
        content()
    }
}

@Composable
private fun SidebarAppButton(
    app: InstalledAppItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bitmap = rememberCachedAppIcon(
        packageName = app.packageName,
        drawable = app.icon,
        sizeDp = 40.dp,
    )
    val interactionSource = remember { MutableInteractionSource() }
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val isPressed by interactionSource.collectIsPressedAsState()
    val tileCorner by animateDpAsState(
        targetValue = if (isPressed && expressiveEnabled) 10.dp else 18.dp,
        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
        label = "sidebar_app_corner",
    )

    Surface(
        modifier = modifier
            .expressivePressScale(
                interactionSource = interactionSource,
                pressedScale = ZXMotionSpecs.PRESS_SCALE_TILE,
            )
            .clip(RoundedCornerShape(tileCorner))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            ),
        shape = RoundedCornerShape(tileCorner),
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
    val durationScale = rememberAnimatorDurationScale()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val tileCorner by animateDpAsState(
        targetValue = when {
            isPressed && expressiveEnabled -> 10.dp
            active -> 24.dp
            else -> 18.dp
        },
        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
        label = "sidebar_quick_corner",
    )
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
            .clip(RoundedCornerShape(tileCorner))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    ZXHaptics.contextClick(view)
                    onClick()
                },
            ),
        shape = RoundedCornerShape(tileCorner),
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
