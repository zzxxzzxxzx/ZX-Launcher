package com.zzxxzzxxzx.zxlauncher.onboarding

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.effects.PresetModeManager
import com.zzxxzzxxzx.zxlauncher.effects.ZxEffectsStorage
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesManager
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesStorage
import com.zzxxzzxxzx.zxlauncher.sidebar.EdgeSidebarStorage
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppUsageStatsHelper
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Switch
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionPreferences
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 30-second Material 3 Expressive First-Run Setup Wizard for ZX Launcher.
 * Can also be re-run anytime from Tools & Digital Wellbeing or the Command Palette (`setup`).
 */
@Keep
class ZxOnboardingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            LawnchairTheme {
                EdgeToEdge()
                OnboardingWizardContent(
                    onFinish = {
                        ZxOnboardingStorage.markCompleted(this)
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        @JvmStatic
        fun launch(context: Context) {
            runCatching {
                val intent = Intent(context, ZxOnboardingActivity::class.java).apply {
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(intent)
            }
        }
    }
}

@Composable
private fun OnboardingWizardContent(
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()

    var step by remember { mutableIntStateOf(0) }
    var previousStep by remember { mutableIntStateOf(0) }
    var selectedPresetId by remember { mutableStateOf(PresetModeManager.ID_BALANCED) }

    var edgeGlowEnabled by remember { mutableStateOf(true) }
    var backgroundBlurEnabled by remember { mutableStateOf(true) }
    var expressiveMotionEnabled by remember { mutableStateOf(true) }
    var smartBatterySaverEnabled by remember { mutableStateOf(true) }

    var edgeSidebarEnabled by remember { mutableStateOf(true) }
    var mindfulLaunchEnabled by remember { mutableStateOf(false) }
    var smartRoutinesEnabled by remember { mutableStateOf(false) }
    var isApplying by remember { mutableStateOf(false) }

    val progressTarget = (step + 1) / 4f
    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = ZXMotionSpecs.defaultSpatialSpec(expressiveEnabled, durationScale),
        label = "onboarding_progress",
    )

    fun applySelectedPresetDefaults(presetId: String) {
        selectedPresetId = presetId
        val preset = PresetModeManager.builtInPresets.firstOrNull { it.id == presetId } ?: return
        edgeGlowEnabled = preset.edgeGlowEnabled
        backgroundBlurEnabled = preset.backgroundBlurEnabled
        expressiveMotionEnabled = preset.expressiveMotionEnabled
        smartBatterySaverEnabled = preset.smartBatterySaverEnabled
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Header with Skip button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.zx_onboarding_step_label, step + 1, 4),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(onClick = onFinish) {
                    Text(stringResource(R.string.zx_onboarding_skip))
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            )

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    ZXMotionSpecs.expressiveTabTransform(
                        forward = targetState >= previousStep,
                        enabled = expressiveEnabled,
                        durationScale = durationScale,
                    )
                },
                label = "onboarding_step",
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (currentStep) {
                        0 -> {
                            StepHeader(
                                icon = Icons.Rounded.RocketLaunch,
                                title = stringResource(R.string.zx_onboarding_welcome_title),
                                subtitle = stringResource(R.string.zx_onboarding_welcome_desc),
                            )
                            PresetModeManager.builtInPresets.forEach { preset ->
                                val selected = selectedPresetId == preset.id
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable {
                                            ZXHaptics.clockTick(view)
                                            applySelectedPresetDefaults(preset.id)
                                        },
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        M3TonalIconContainer(
                                            icon = Icons.Rounded.Palette,
                                            emphasized = selected,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        RadioButton(
                                            selected = selected,
                                            onClick = { applySelectedPresetDefaults(preset.id) },
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            StepHeader(
                                icon = Icons.Rounded.AutoAwesome,
                                title = stringResource(R.string.zx_onboarding_visual_title),
                                subtitle = stringResource(R.string.zx_onboarding_visual_desc),
                            )
                            OnboardingToggleCard(
                                title = stringResource(R.string.zx_edge_glow_section),
                                subtitle = stringResource(R.string.zx_edge_glow_enable_desc),
                                icon = Icons.Rounded.AutoAwesome,
                                checked = edgeGlowEnabled,
                                onCheckedChange = { edgeGlowEnabled = it },
                            )
                            OnboardingToggleCard(
                                title = stringResource(R.string.glass_blur_label),
                                subtitle = stringResource(R.string.glass_blur_description),
                                icon = Icons.Rounded.BlurOn,
                                checked = backgroundBlurEnabled,
                                onCheckedChange = { backgroundBlurEnabled = it },
                            )
                            OnboardingToggleCard(
                                title = stringResource(R.string.expressive_motion_haptics_title),
                                subtitle = stringResource(R.string.expressive_motion_haptics_description),
                                icon = Icons.Rounded.AutoAwesome,
                                checked = expressiveMotionEnabled,
                                onCheckedChange = { expressiveMotionEnabled = it },
                            )
                            OnboardingToggleCard(
                                title = stringResource(R.string.smart_battery_saver_title),
                                subtitle = stringResource(R.string.smart_battery_saver_description),
                                icon = Icons.Rounded.BatterySaver,
                                checked = smartBatterySaverEnabled,
                                onCheckedChange = { smartBatterySaverEnabled = it },
                            )
                        }

                        2 -> {
                            StepHeader(
                                icon = Icons.Rounded.SelfImprovement,
                                title = stringResource(R.string.zx_onboarding_wellbeing_title),
                                subtitle = stringResource(R.string.zx_onboarding_wellbeing_desc),
                            )
                            OnboardingToggleCard(
                                title = stringResource(R.string.zx_sidebar_title),
                                subtitle = stringResource(R.string.zx_sidebar_description),
                                icon = Icons.Rounded.Dock,
                                checked = edgeSidebarEnabled,
                                onCheckedChange = { edgeSidebarEnabled = it },
                            )
                            OnboardingToggleCard(
                                title = stringResource(R.string.zx_mindful_title),
                                subtitle = stringResource(R.string.zx_mindful_description),
                                icon = Icons.Rounded.SelfImprovement,
                                checked = mindfulLaunchEnabled,
                                onCheckedChange = { mindfulLaunchEnabled = it },
                            )
                            OnboardingToggleCard(
                                title = stringResource(R.string.zx_routines_title),
                                subtitle = stringResource(R.string.zx_routines_description),
                                icon = Icons.Rounded.Schedule,
                                checked = smartRoutinesEnabled,
                                onCheckedChange = { smartRoutinesEnabled = it },
                            )
                        }

                        else -> {
                            StepHeader(
                                icon = Icons.Rounded.CheckCircle,
                                title = stringResource(R.string.zx_onboarding_ready_title),
                                subtitle = stringResource(R.string.zx_onboarding_ready_desc),
                            )
                            FilledTonalButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_HOME_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(stringResource(R.string.zx_onboarding_set_default_home))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = {
                            previousStep = step
                            step -= 1
                        },
                        enabled = !isApplying,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(stringResource(R.string.action_back))
                    }
                }

                Button(
                    onClick = {
                        if (step < 3) {
                            ZXHaptics.contextClick(view)
                            previousStep = step
                            step += 1
                        } else {
                            if (isApplying) return@Button
                            isApplying = true
                            ZXHaptics.confirm(view)
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    val appContext = context.applicationContext
                                    val preset = PresetModeManager.builtInPresets
                                        .firstOrNull { it.id == selectedPresetId }
                                    if (preset != null) {
                                        PresetModeManager.applyPreset(appContext, preset)
                                    }
                                    ZxEffectsStorage.updateEdgeGlow(appContext) {
                                        it.copy(enabled = edgeGlowEnabled)
                                    }
                                    val prefs = PreferenceManager.getInstance(appContext)
                                    withContext(Dispatchers.Main) {
                                        if (prefs.glassBlurEnabled.get() != backgroundBlurEnabled) {
                                            prefs.glassBlurEnabled.set(backgroundBlurEnabled)
                                        }
                                    }
                                    ZXMotionPreferences.setEnabled(appContext, expressiveMotionEnabled)
                                    SmartBatterySaverManager.setEnabled(appContext, smartBatterySaverEnabled)
                                    EdgeSidebarStorage.update(appContext) {
                                        it.copy(enabled = edgeSidebarEnabled)
                                    }
                                    if (mindfulLaunchEnabled) {
                                        AppWellbeingStorage.setMindfulLaunchEnabled(appContext, true)
                                        val detected = AppUsageStatsHelper.detectSocialAndGamePackages(appContext)
                                        if (detected.isNotEmpty()) {
                                            AppWellbeingStorage.addMindfulPackages(appContext, detected)
                                        }
                                    }
                                    if (smartRoutinesEnabled) {
                                        SmartRoutinesStorage.setMasterEnabled(appContext, true)
                                        SmartRoutinesStorage.toggleRoutine(appContext, "routine_work_focus", true)
                                        SmartRoutinesManager.syncAndEvaluate(appContext, force = true)
                                    }
                                }
                                onFinish()
                            }
                        }
                    },
                    enabled = !isApplying,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        stringResource(
                            if (step < 3) R.string.zx_onboarding_next else R.string.zx_onboarding_finish,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun StepHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OnboardingToggleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            M3TonalIconContainer(
                icon = icon,
                emphasized = checked,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            M3Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}
