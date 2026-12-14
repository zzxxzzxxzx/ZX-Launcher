package com.zzxxzzxxzx.zxlauncher.effects

import androidx.annotation.Keep
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SliderControl
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import kotlin.math.roundToInt

@Keep
@Composable
fun BackgroundBlurPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs2 = preferenceManager2()

    val blurEnabledAdapter = prefs2.backgroundBlurEnabled.getAdapter()
    val blurIntensityAdapter = prefs2.backgroundBlurIntensity.getAdapter()

    val blurEnabled = blurEnabledAdapter.state.value
    val savedIntensity = blurIntensityAdapter.state.value.coerceIn(
        BackgroundBlurSupport.MIN_INTENSITY_PERCENT,
        BackgroundBlurSupport.MAX_INTENSITY_PERCENT,
    )
    var sliderIntensity by remember(savedIntensity) { mutableIntStateOf(savedIntensity) }

    var supportStatus by remember {
        mutableStateOf(BackgroundBlurSupport.checkSupport(context))
    }
    val smartBatterySaverActive by SmartBatterySaverManager.isSavingActive.collectAsState()

    LifecycleResumeEffect(Unit) {
        supportStatus = BackgroundBlurSupport.checkSupport(context)
        SmartBatterySaverManager.refreshState(context, resyncWidgets = false)
        onPauseOrDispose { }
    }

    val isSystemSupported = supportStatus == BlurSupportStatus.SUPPORTED
    val isDefault = blurEnabled == BackgroundBlurSupport.DEFAULT_ENABLED &&
        savedIntensity == BackgroundBlurSupport.DEFAULT_INTENSITY_PERCENT

    M3SettingsColumnScreen(
        title = stringResource(R.string.background_blur_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        when (supportStatus) {
            BlurSupportStatus.UNSUPPORTED_DEVICE -> {
                BlurStatusBanner(
                    icon = Icons.Rounded.BlurOff,
                    title = stringResource(R.string.background_blur_unsupported_title),
                    body = stringResource(R.string.background_blur_unsupported_desc),
                    isWarning = true,
                )
            }
            BlurSupportStatus.DISABLED_IN_SYSTEM -> {
                BlurStatusBanner(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.background_blur_system_disabled_title),
                    body = stringResource(R.string.background_blur_system_disabled_desc),
                    isWarning = true,
                )
            }
            BlurSupportStatus.SUPPORTED -> {
                if (smartBatterySaverActive && blurEnabled) {
                    BlurStatusBanner(
                        icon = Icons.Rounded.BatterySaver,
                        title = stringResource(R.string.background_blur_battery_saver_title),
                        body = stringResource(R.string.background_blur_battery_saver_desc),
                        isWarning = false,
                    )
                }
            }
        }

        M3PreferenceGroup(
            heading = stringResource(R.string.background_blur_section_controls),
            description = stringResource(R.string.background_blur_footer_desc),
        ) {
            M3SwitchPreference(
                title = stringResource(R.string.background_blur_enable_title),
                summary = stringResource(R.string.background_blur_enable_desc),
                icon = if (blurEnabled) Icons.Rounded.BlurOn else Icons.Rounded.BlurOff,
                emphasizedIcon = blurEnabled && isSystemSupported,
                checked = blurEnabled,
                enabled = isSystemSupported,
                onCheckedChange = { enabled ->
                    blurEnabledAdapter.onChange(enabled)
                },
            )

            M3GroupDivider()

            M3SliderControl(
                title = stringResource(R.string.background_blur_intensity_title),
                summary = stringResource(R.string.background_blur_intensity_desc),
                icon = Icons.Rounded.Tune,
                value = sliderIntensity.toFloat(),
                valueText = stringResource(R.string.background_blur_intensity_value, sliderIntensity),
                valueRange = BackgroundBlurSupport.MIN_INTENSITY_PERCENT.toFloat()..
                    BackgroundBlurSupport.MAX_INTENSITY_PERCENT.toFloat(),
                steps = 19,
                enabled = isSystemSupported && blurEnabled,
                onValueChange = { raw ->
                    val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(
                        BackgroundBlurSupport.MIN_INTENSITY_PERCENT,
                        BackgroundBlurSupport.MAX_INTENSITY_PERCENT,
                    )
                    if (snapped != sliderIntensity) {
                        sliderIntensity = snapped
                        blurIntensityAdapter.onChange(snapped)
                    }
                },
                onValueChangeFinished = {
                    ZXHaptics.clockTick(view)
                },
            )
        }

        OutlinedButton(
            onClick = {
                ZXHaptics.confirm(view)
                blurEnabledAdapter.onChange(BackgroundBlurSupport.DEFAULT_ENABLED)
                sliderIntensity = BackgroundBlurSupport.DEFAULT_INTENSITY_PERCENT
                blurIntensityAdapter.onChange(BackgroundBlurSupport.DEFAULT_INTENSITY_PERCENT)
            },
            enabled = isSystemSupported && !isDefault,
            shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.background_blur_reset_default))
        }
    }
}

@Composable
private fun BlurStatusBanner(
    icon: ImageVector,
    title: String,
    body: String,
    isWarning: Boolean,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isWarning) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isWarning) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            M3TonalIconContainer(
                icon = icon,
                containerColor = contentColor.copy(alpha = 0.14f),
                contentColor = contentColor,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.9f),
                )
            }
        }
    }
}
