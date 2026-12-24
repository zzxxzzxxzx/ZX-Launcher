package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockManager
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.cache.rememberCachedAppIcon
import com.zzxxzzxxzx.zxlauncher.ui.motion.ExpressiveRollingValue
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import kotlinx.coroutines.delay

/**
 * Mindful Launch breathing pause screen displayed before opening user-selected distracting apps.
 * Runs a smooth GPU-only breathing ring + countdown with zero background overhead.
 */
@Keep
class MindfulLaunchActivity : ComponentActivity() {

    private var packageNameTarget: String = ""
    private var requestId: Long = INVALID_REQUEST_ID
    private var requiresBiometricAfter: Boolean = false
    private var completedLaunch: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        packageNameTarget = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        requestId = intent.getLongExtra(EXTRA_REQUEST_ID, INVALID_REQUEST_ID)
        requiresBiometricAfter = intent.getBooleanExtra(EXTRA_REQUIRES_BIOMETRIC, false)
        if (packageNameTarget.isEmpty() || requestId == INVALID_REQUEST_ID) {
            finish()
            return
        }

        val pauseSeconds = MindfulLaunchPolicy.clampDelaySeconds(
            intent.getIntExtra(EXTRA_PAUSE_SECONDS, MindfulLaunchPolicy.DEFAULT_DELAY_SECONDS),
        )
        val opensToday = intent.getIntExtra(EXTRA_OPENS_TODAY, 1).coerceAtLeast(1)
        val usedMinutes = intent.getIntExtra(EXTRA_USED_MINUTES, 0).coerceAtLeast(0)
        val appLabel = resolveAppLabel(packageNameTarget)

        setContent {
            LawnchairTheme {
                BackHandler { cancelAndFinish() }
                MindfulLaunchOverlay(
                    packageName = packageNameTarget,
                    appLabel = appLabel,
                    pauseSeconds = pauseSeconds,
                    opensToday = opensToday,
                    usedMinutes = usedMinutes,
                    onStayMindful = { cancelAndFinish() },
                    onOpenWithDuration = { durationMs -> proceedWithPass(durationMs) },
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !completedLaunch && requestId != INVALID_REQUEST_ID) {
            AppLockManager.cancelPendingLaunch(requestId)
        }
    }

    private fun proceedWithPass(durationMs: Long) {
        if (completedLaunch) return
        completedLaunch = true
        val handedOff = AppLockManager.completeMindfulLaunch(
            context = this,
            requestId = requestId,
            packageName = packageNameTarget,
            durationMs = durationMs,
            requiresBiometricAfter = requiresBiometricAfter,
        )
        if (!handedOff) {
            completedLaunch = false
            requestId = INVALID_REQUEST_ID
        }
        finish()
    }

    private fun cancelAndFinish() {
        if (!completedLaunch && requestId != INVALID_REQUEST_ID) {
            AppLockManager.cancelPendingLaunch(requestId)
            requestId = INVALID_REQUEST_ID
        }
        finish()
    }

    private fun resolveAppLabel(pkg: String): String {
        if (pkg.isEmpty()) return getString(R.string.derived_app_name)
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    companion object {
        private const val EXTRA_PACKAGE_NAME = "zx.mindful.EXTRA_PACKAGE_NAME"
        private const val EXTRA_REQUEST_ID = "zx.mindful.EXTRA_REQUEST_ID"
        private const val EXTRA_PAUSE_SECONDS = "zx.mindful.EXTRA_PAUSE_SECONDS"
        private const val EXTRA_OPENS_TODAY = "zx.mindful.EXTRA_OPENS_TODAY"
        private const val EXTRA_USED_MINUTES = "zx.mindful.EXTRA_USED_MINUTES"
        private const val EXTRA_REQUIRES_BIOMETRIC = "zx.mindful.EXTRA_REQUIRES_BIOMETRIC"
        private const val INVALID_REQUEST_ID = -1L

        @JvmStatic
        fun start(
            context: Context,
            packageName: String,
            requestId: Long,
            result: WellbeingCheckResult,
            requiresBiometricAfter: Boolean,
        ): Boolean {
            val intent = Intent(context, MindfulLaunchActivity::class.java).apply {
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_REQUEST_ID, requestId)
                putExtra(EXTRA_PAUSE_SECONDS, result.pauseSeconds)
                putExtra(EXTRA_OPENS_TODAY, result.opensToday)
                putExtra(EXTRA_USED_MINUTES, result.usedMinutesToday)
                putExtra(EXTRA_REQUIRES_BIOMETRIC, requiresBiometricAfter)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}

@Composable
private fun MindfulLaunchOverlay(
    packageName: String,
    appLabel: String,
    pauseSeconds: Int,
    opensToday: Int,
    usedMinutes: Int,
    onStayMindful: () -> Unit,
    onOpenWithDuration: (Long) -> Unit,
) {
    val view = LocalView.current
    val durationScale = rememberAnimatorDurationScale()
    val appIcon = rememberCachedAppIcon(packageName = packageName, sizeDp = 44.dp)

    var remainingSeconds by remember(pauseSeconds) { mutableIntStateOf(pauseSeconds) }
    val ringProgress = remember(pauseSeconds) { Animatable(0f) }
    val breathScale = remember(pauseSeconds) { Animatable(0.84f) }

    val isReady = remainingSeconds <= 0
    val isInhaling = remainingSeconds > pauseSeconds / 2

    LaunchedEffect(pauseSeconds) {
        ZXHaptics.gestureStart(view)
        if (durationScale > 0f) {
            ringProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = pauseSeconds * 1000,
                    easing = LinearEasing,
                ),
            )
        } else {
            ringProgress.snapTo(1f)
        }
    }

    LaunchedEffect(pauseSeconds) {
        val halfMs = ((pauseSeconds * 1000L) / 2L).coerceAtLeast(1000L)
        if (durationScale > 0f) {
            breathScale.animateTo(
                targetValue = 1.08f,
                animationSpec = tween(durationMillis = halfMs.toInt(), easing = FastOutSlowInEasing),
            )
            breathScale.animateTo(
                targetValue = 0.88f,
                animationSpec = tween(durationMillis = halfMs.toInt(), easing = FastOutSlowInEasing),
            )
        } else {
            breathScale.snapTo(1f)
        }
    }

    LaunchedEffect(pauseSeconds) {
        for (sec in pauseSeconds downTo 1) {
            remainingSeconds = sec
            delay(1000L)
        }
        remainingSeconds = 0
        ZXHaptics.confirm(view)
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onStayMindful,
            )
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Breathing ring with app icon inside (draw-phase animations only)
                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .graphicsLayer {
                                val s = breathScale.value
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .background(primaryContainer.copy(alpha = 0.55f)),
                    )
                    Canvas(modifier = Modifier.size(132.dp)) {
                        val strokePx = 7.dp.toPx()
                        drawCircle(
                            color = trackColor,
                            style = Stroke(width = strokePx),
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = 360f * ringProgress.value,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                    if (appIcon != null) {
                        Image(
                            bitmap = appIcon,
                            contentDescription = appLabel,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.SelfImprovement,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }

                ExpressiveRollingValue(
                    text = if (isReady) {
                        stringResource(R.string.zx_mindful_ready_label)
                    } else {
                        "${remainingSeconds}s"
                    },
                ) { value ->
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor,
                    )
                }

                Text(
                    text = when {
                        isReady -> stringResource(R.string.zx_mindful_prompt_ready, appLabel)
                        isInhaling -> stringResource(R.string.zx_mindful_breathe_in)
                        else -> stringResource(R.string.zx_mindful_breathe_out)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = if (usedMinutes > 0) {
                        stringResource(
                            R.string.zx_mindful_stats_with_time,
                            appLabel,
                            opensToday,
                            usedMinutes,
                        )
                    } else {
                        stringResource(
                            R.string.zx_mindful_stats_opens_only,
                            appLabel,
                            opensToday,
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        ZXHaptics.confirm(view)
                        onStayMindful()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(text = stringResource(R.string.zx_mindful_stay_close))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            ZXHaptics.contextClick(view)
                            onOpenWithDuration(MindfulLaunchPolicy.PASS_DURATION_5_MIN_MS)
                        },
                        enabled = isReady,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(text = stringResource(R.string.zx_mindful_open_5m))
                    }
                    OutlinedButton(
                        onClick = {
                            ZXHaptics.contextClick(view)
                            onOpenWithDuration(MindfulLaunchPolicy.PASS_DURATION_15_MIN_MS)
                        },
                        enabled = isReady,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(text = stringResource(R.string.zx_mindful_open_15m))
                    }
                }
            }
        }
    }
}
