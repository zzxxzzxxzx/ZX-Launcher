package com.zzxxzzxxzx.zxlauncher.tools.booster

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ExpressiveRollingValue
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Keep
class RamBoosterActivity : ComponentActivity() {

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
        registerScreenOffReceiver()

        setContent {
            LawnchairTheme {
                RamBoosterPopup(
                    onDismiss = {
                        finish()
                        disableSystemTransition()
                    },
                )
            }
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
        @JvmStatic
        fun launch(context: Context) {
            runCatching {
                val intent = Intent(context, RamBoosterActivity::class.java).apply {
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RamBoosterPopup(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val scrimColor = MaterialTheme.colorScheme.scrim

    var snapshot by remember {
        mutableStateOf(
            SystemHealthSnapshot(
                usedRamBytes = 0L,
                totalRamBytes = 1L,
                availRamBytes = 0L,
                lowMemory = false,
                usedStorageBytes = 0L,
                totalStorageBytes = 1L,
                availStorageBytes = 0L,
                batteryTempCelsius = 0f,
                batteryLevelPercent = 0,
            ),
        )
    }
    var isBoosting by remember { mutableStateOf(false) }
    var lastBoostResult by remember { mutableStateOf<RamBoostResult?>(null) }
    var isDismissing by remember { mutableStateOf(false) }

    val openProgress = remember { Animatable(0f) }

    fun dismissAnimated() {
        if (isDismissing) return
        isDismissing = true
        coroutineScope.launch {
            if (expressiveEnabled && durationScale > 0f) {
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = ZXMotionSpecs.fastEffects(durationScale = durationScale),
                )
            } else {
                openProgress.snapTo(0f)
            }
            onDismiss()
        }
    }

    BackHandler(enabled = !isDismissing) {
        dismissAnimated()
    }

    LaunchedEffect(expressiveEnabled, durationScale) {
        if (expressiveEnabled && durationScale > 0f) {
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = ZXMotionSpecs.defaultSpatial(durationScale = durationScale),
            )
        } else {
            openProgress.snapTo(1f)
        }
    }

    // On-demand snapshot capture only (zero background polling loop)
    LaunchedEffect(Unit) {
        snapshot = withContext(Dispatchers.IO) {
            runCatching { SystemHealthMonitor.captureSnapshot(context) }.getOrDefault(snapshot)
        }
    }

    val animatedRam by animateFloatAsState(
        targetValue = snapshot.ramUsageFraction,
        animationSpec = ZXMotionSpecs.defaultSpatialSpec(expressiveEnabled, durationScale),
        label = "ram_fraction",
    )
    val animatedStorage by animateFloatAsState(
        targetValue = snapshot.storageUsageFraction,
        animationSpec = ZXMotionSpecs.defaultSpatialSpec(expressiveEnabled, durationScale),
        label = "storage_fraction",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val progress = openProgress.value.coerceIn(0f, 1f)
                drawRect(scrimColor.copy(alpha = 0.52f * progress))
            }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { dismissAnimated() },
            )
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val p = openProgress.value
                    val clampedAlpha = p.coerceIn(0f, 1f)
                    val s = 0.92f + 0.08f * p
                    scaleX = s
                    scaleY = s
                    alpha = clampedAlpha
                }
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            val refreshSpin = remember { Animatable(0f) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .expressiveBreathe(
                                minScale = if (isBoosting) 0.92f else 0.97f,
                                maxScale = if (isBoosting) 1.09f else 1.04f,
                                durationMs = if (isBoosting) 650 else 2400,
                                enabled = expressiveEnabled,
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.zx_booster_title),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.zx_booster_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconButton(
                        enabled = !isBoosting,
                        shapes = IconButtonDefaults.shapes(),
                        onClick = {
                            ZXHaptics.clockTick(view)
                            coroutineScope.launch {
                                if (expressiveEnabled && durationScale > 0f) {
                                    launch {
                                        refreshSpin.snapTo(0f)
                                        refreshSpin.animateTo(
                                            targetValue = 360f,
                                            animationSpec = ZXMotionSpecs.defaultSpatial(durationScale = durationScale),
                                        )
                                    }
                                }
                                snapshot = withContext(Dispatchers.IO) {
                                    runCatching { SystemHealthMonitor.captureSnapshot(context) }
                                        .getOrDefault(snapshot)
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            modifier = Modifier.graphicsLayer { rotationZ = refreshSpin.value },
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    FilledTonalIconButton(
                        shapes = IconButtonDefaults.shapes(),
                        onClick = { dismissAnimated() },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(android.R.string.cancel),
                        )
                    }
                }

                MetricProgressCard(
                    icon = Icons.Rounded.Memory,
                    title = stringResource(R.string.zx_booster_ram_label),
                    valueText = stringResource(
                        R.string.zx_booster_ram_value,
                        SystemHealthMonitor.formatBytesGb(snapshot.usedRamBytes),
                        SystemHealthMonitor.formatBytesGb(snapshot.totalRamBytes),
                    ),
                    subText = stringResource(
                        R.string.zx_booster_ram_free,
                        SystemHealthMonitor.formatBytesGb(snapshot.availRamBytes),
                    ),
                    progress = animatedRam,
                    modifier = Modifier.expressiveEntrance(index = 1, slideDistanceDp = 12.dp),
                )

                MetricProgressCard(
                    icon = Icons.Rounded.SdStorage,
                    title = stringResource(R.string.zx_booster_storage_label),
                    valueText = stringResource(
                        R.string.zx_booster_storage_value,
                        SystemHealthMonitor.formatBytesGb(snapshot.availStorageBytes),
                        SystemHealthMonitor.formatBytesGb(snapshot.totalStorageBytes),
                    ),
                    subText = null,
                    progress = animatedStorage,
                    modifier = Modifier.expressiveEntrance(index = 2, slideDistanceDp = 12.dp),
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressiveEntrance(index = 3, slideDistanceDp = 12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BatteryStd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.zx_booster_battery_label),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        ExpressiveRollingValue(
                            text = stringResource(
                                R.string.zx_booster_battery_value,
                                String.format(Locale.getDefault(), "%.1f", snapshot.batteryTempCelsius),
                                snapshot.batteryLevelPercent,
                            ),
                        ) { batteryText ->
                            Text(
                                text = batteryText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = lastBoostResult != null,
                    enter = expandVertically(
                        animationSpec = ZXMotionSpecs.defaultSpatialSpec(expressiveEnabled, durationScale),
                    ) + scaleIn(
                        initialScale = 0.92f,
                        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                    ) + fadeIn(
                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                    ),
                    exit = shrinkVertically(
                        animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
                    ) + fadeOut(
                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                    ),
                ) {
                    lastBoostResult?.let { result ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (result.freedBytes > 0L) {
                                    stringResource(
                                        R.string.zx_booster_result_freed,
                                        SystemHealthMonitor.formatBytesMb(result.freedBytes),
                                        result.clearedProcessCount,
                                    )
                                } else {
                                    stringResource(
                                        R.string.zx_booster_result_optimized,
                                        result.clearedProcessCount,
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                val boostInteractionSource = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        if (isBoosting) return@Button
                        ZXHaptics.contextClick(view)
                        isBoosting = true
                        coroutineScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                SystemHealthMonitor.boostRam(context)
                            }
                            snapshot = result.afterSnapshot
                            lastBoostResult = result
                            isBoosting = false
                            ZXHaptics.confirm(view)
                        }
                    },
                    enabled = !isBoosting,
                    interactionSource = boostInteractionSource,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .expressivePressScale(
                            interactionSource = boostInteractionSource,
                            enabled = expressiveEnabled,
                        ),
                ) {
                    AnimatedContent(
                        targetState = isBoosting,
                        transitionSpec = {
                            ZXMotionSpecs.expressiveScaleFadeTransform(
                                enabled = expressiveEnabled,
                                durationScale = durationScale,
                            )
                        },
                        label = "boost_btn_content",
                    ) { boosting ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (boosting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(stringResource(R.string.zx_booster_boosting))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.zx_booster_action_button),
                                    fontWeight = FontWeight.SemiBold,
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
private fun MetricProgressCard(
    icon: ImageVector,
    title: String,
    valueText: String,
    subText: String?,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                ExpressiveRollingValue(text = valueText) { v ->
                    Text(
                        text = v,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape),
                strokeCap = StrokeCap.Round,
            )
            if (subText != null) {
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
