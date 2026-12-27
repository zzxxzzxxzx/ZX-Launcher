package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.m3.SettingsBackButton
import com.zzxxzzxxzx.zxlauncher.ui.motion.ExpressiveRollingValue
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs

@Keep
class FocusSessionActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        FocusSessionStorage.ensureLoaded(this)
        setContent {
            LawnchairTheme {
                EdgeToEdge()
                FocusSessionScreen(onClose = { finish() })
            }
        }
    }

    companion object {
        @JvmStatic
        fun launch(context: Context) {
            val intent = Intent(context, FocusSessionActivity::class.java).apply {
                if (context !is android.app.Activity) {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
            }
            context.startActivity(intent)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FocusSessionScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current

    val session by FocusSessionService.state.collectAsState()
    val history by FocusSessionStorage.history.collectAsState()
    val lastConfig by FocusSessionStorage.lastConfig.collectAsState()
    var draftConfig by remember { mutableStateOf(lastConfig) }

    LaunchedEffect(lastConfig, session.isActive) {
        if (!session.isActive) {
            draftConfig = lastConfig
        }
    }

    val streakDays = remember(history) { FocusSessionPolicy.computeStreakDays(history.days) }
    val weeklyMinutes = remember(history) { FocusSessionPolicy.lastSevenDaysMinutes(history.days) }
    val presets = remember { listOf(15, 25, 45, 60, 90) }

    val targetProgress = if (session.isActive && session.totalSeconds > 0L) {
        1f - (session.remainingSeconds.toFloat() / session.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = ZXMotionSpecs.defaultEffects(),
        label = "focus_progress",
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.zx_focus_session_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    SettingsBackButton(
                        onClick = onClose,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Streak & weekly focus summary pill
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = RoundedCornerShape(999.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.zx_focus_session_streak_summary, streakDays, weeklyMinutes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Expressive circular timer ring
            val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            val activeColor = if (session.isPaused) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.primary
            }

            Box(
                modifier = Modifier.size(236.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 16.dp.toPx()
                    val diameter = size.minDimension - strokePx
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    if (animatedProgress > 0.001f) {
                        drawArc(
                            color = activeColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val displayedTime = if (session.isActive) {
                        FocusSessionPolicy.formatRemainingMmSs(session.remainingSeconds)
                    } else {
                        FocusSessionPolicy.formatRemainingMmSs(draftConfig.durationMinutes * 60L)
                    }
                    ExpressiveRollingValue(
                        text = displayedTime,
                    ) { value ->
                        Text(
                            text = value,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when {
                            session.isPaused -> stringResource(R.string.zx_focus_session_state_paused)
                            session.isRunning -> stringResource(R.string.zx_focus_session_state_running)
                            else -> stringResource(R.string.zx_focus_session_state_ready)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (session.isActive && session.shieldedNotificationCount > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.zx_focus_session_notif_shielded,
                                session.shieldedNotificationCount,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Primary action buttons
            if (!session.isActive) {
                Button(
                    onClick = {
                        ZXHaptics.confirm(view)
                        FocusSessionService.startSession(context, draftConfig)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.zx_focus_session_start),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            ZXHaptics.contextClick(view)
                            if (session.isPaused) {
                                FocusSessionService.resumeSession(context)
                            } else {
                                FocusSessionService.pauseSession(context)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(
                            imageVector = if (session.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (session.isPaused) R.string.zx_focus_session_resume else R.string.zx_focus_session_pause,
                            ),
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            ZXHaptics.confirm(view)
                            FocusSessionService.stopSession(context)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(imageVector = Icons.Rounded.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.zx_focus_session_stop))
                    }
                }
            }

            if (!session.isActive) {
                M3PreferenceGroup(
                    heading = stringResource(R.string.zx_focus_session_duration_heading),
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        presets.forEach { mins ->
                            val selected = draftConfig.durationMinutes == mins
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    draftConfig = draftConfig.copy(durationMinutes = mins)
                                },
                                label = {
                                    Text(text = stringResource(R.string.zx_widget_duration_m, mins.toLong()))
                                },
                                shape = RoundedCornerShape(999.dp),
                            )
                        }
                    }
                }

                M3PreferenceGroup(
                    heading = stringResource(R.string.zx_focus_session_automations_heading),
                ) {
                    M3SwitchPreference(
                        title = stringResource(R.string.zx_wellbeing_focus_mode_title),
                        summary = stringResource(R.string.zx_focus_session_opt_focus_desc),
                        icon = Icons.Rounded.DoNotDisturbOn,
                        checked = draftConfig.enableFocusMode,
                        onCheckedChange = { draftConfig = draftConfig.copy(enableFocusMode = it) },
                    )
                    M3GroupDivider(insetStart = 72.dp)
                    M3SwitchPreference(
                        title = stringResource(R.string.zx_mindful_title),
                        summary = stringResource(R.string.zx_focus_session_opt_mindful_desc),
                        icon = Icons.Rounded.SelfImprovement,
                        checked = draftConfig.enableMindfulLaunch,
                        onCheckedChange = { draftConfig = draftConfig.copy(enableMindfulLaunch = it) },
                    )
                    M3GroupDivider(insetStart = 72.dp)
                    M3SwitchPreference(
                        title = stringResource(R.string.zx_focus_session_opt_silence_title),
                        summary = stringResource(R.string.zx_focus_session_opt_silence_desc),
                        icon = Icons.Rounded.NotificationsOff,
                        checked = draftConfig.silenceNotifications,
                        onCheckedChange = { draftConfig = draftConfig.copy(silenceNotifications = it) },
                    )
                    M3GroupDivider(insetStart = 72.dp)
                    M3SwitchPreference(
                        title = stringResource(R.string.qs_tile_caffeine_label),
                        summary = stringResource(R.string.zx_focus_session_opt_awake_desc),
                        icon = Icons.Rounded.Coffee,
                        checked = draftConfig.keepScreenAwake,
                        onCheckedChange = { draftConfig = draftConfig.copy(keepScreenAwake = it) },
                    )
                }
            }
        }
    }
}
