package com.zzxxzzxxzx.zxlauncher.effects

import android.graphics.BlurMaskFilter
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.media_notify.ZXNotificationService
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3FilterChipSelector
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Option
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SliderControl
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZxEffectsPreferences(
    modifier: Modifier = Modifier,
    showEdgeGlow: Boolean = true,
    showShakeAction: Boolean = true,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        ZxEffectsStorage.ensureLoaded(context)
    }

    val state by ZxEffectsStorage.state.collectAsState()
    val edgeGlow = state.edgeGlow
    val shakeAction = state.shakeAction

    val screenTitle = when {
        showEdgeGlow && !showShakeAction -> stringResource(R.string.zx_edge_glow_section)
        !showEdgeGlow && showShakeAction -> stringResource(R.string.zx_shake_section)
        else -> stringResource(R.string.zx_effects_title)
    }

    M3SettingsColumnScreen(
        title = screenTitle,
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        if (showEdgeGlow) {
            EdgeGlowPreviewCard(
                config = edgeGlow,
                modifier = Modifier.fillMaxWidth(),
            )

            M3PreferenceGroup(
                heading = stringResource(R.string.zx_edge_glow_section),
            ) {
            EffectSwitchRow(
                title = stringResource(R.string.zx_edge_glow_enable_title),
                subtitle = stringResource(R.string.zx_edge_glow_enable_desc),
                icon = Icons.Rounded.AutoAwesome,
                checked = edgeGlow.enabled,
                onCheckedChange = { enabled ->
                    ZxEffectsStorage.updateEdgeGlow(context) { it.copy(enabled = enabled) }
                    ZXNotificationService.syncServiceNeed(context)
                },
            )

            if (edgeGlow.enabled) {
                M3GroupDivider()
                EffectSwitchRow(
                    title = stringResource(R.string.zx_edge_glow_trigger_charging),
                    subtitle = stringResource(R.string.zx_edge_glow_trigger_charging_desc),
                    icon = Icons.Rounded.BatteryChargingFull,
                    checked = edgeGlow.triggerOnCharging,
                    onCheckedChange = { checked ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(triggerOnCharging = checked) }
                    },
                )

                if (edgeGlow.triggerOnCharging) {
                    M3GroupDivider()
                    EffectSwitchRow(
                        title = stringResource(R.string.zx_edge_glow_battery_reactive_title),
                        subtitle = stringResource(R.string.zx_edge_glow_battery_reactive_desc),
                        icon = Icons.Rounded.Bolt,
                        checked = edgeGlow.batteryReactiveChargingColor,
                        onCheckedChange = { checked ->
                            ZxEffectsStorage.updateEdgeGlow(context) {
                                it.copy(batteryReactiveChargingColor = checked)
                            }
                        },
                    )
                }

                M3GroupDivider()
                EffectSwitchRow(
                    title = stringResource(R.string.zx_edge_glow_trigger_unlock),
                    subtitle = stringResource(R.string.zx_edge_glow_trigger_unlock_desc),
                    icon = Icons.Rounded.LockOpen,
                    checked = edgeGlow.triggerOnUnlock,
                    onCheckedChange = { checked ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(triggerOnUnlock = checked) }
                    },
                )

                M3GroupDivider()
                EffectSwitchRow(
                    title = stringResource(R.string.zx_edge_glow_trigger_notification),
                    subtitle = stringResource(R.string.zx_edge_glow_trigger_notification_desc),
                    icon = Icons.Rounded.NotificationsActive,
                    checked = edgeGlow.triggerOnNotification,
                    onCheckedChange = { checked ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(triggerOnNotification = checked) }
                        ZXNotificationService.syncServiceNeed(context)
                        if (checked && !ZXNotificationService.isNotificationAccessGranted(context)) {
                            ZXNotificationService.openNotificationAccessSettings(context)
                        }
                    },
                )

                M3GroupDivider()
                // Glow Style selector (3 styles)
                val styleDescRes = when (edgeGlow.style) {
                    EdgeGlowStyle.AMBIENT_BLOOM -> R.string.zx_edge_glow_style_ambient_bloom_desc
                    EdgeGlowStyle.AURORA_SWEEP -> R.string.zx_edge_glow_style_aurora_sweep_desc
                    EdgeGlowStyle.RIPPLE_PULSE -> R.string.zx_edge_glow_style_ripple_pulse_desc
                }
                M3FilterChipSelector(
                    title = stringResource(R.string.zx_edge_glow_style_label),
                    summary = stringResource(styleDescRes),
                    options = listOf(
                        M3Option(EdgeGlowStyle.AMBIENT_BLOOM, stringResource(R.string.zx_edge_glow_style_ambient_bloom)),
                        M3Option(EdgeGlowStyle.AURORA_SWEEP, stringResource(R.string.zx_edge_glow_style_aurora_sweep)),
                        M3Option(EdgeGlowStyle.RIPPLE_PULSE, stringResource(R.string.zx_edge_glow_style_ripple_pulse)),
                    ),
                    selected = edgeGlow.style,
                    onSelect = { style ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(style = style) }
                    },
                )

                M3GroupDivider()
                // Color Mode selector
                M3FilterChipSelector(
                    title = stringResource(R.string.zx_edge_glow_color_mode_label),
                    options = listOf(
                        M3Option(EdgeGlowColorMode.SYSTEM_DYNAMIC, stringResource(R.string.zx_edge_glow_color_mode_system)),
                        M3Option(EdgeGlowColorMode.PRESET, stringResource(R.string.zx_edge_glow_color_mode_preset)),
                        M3Option(EdgeGlowColorMode.CUSTOM_SOLID, stringResource(R.string.zx_edge_glow_color_mode_custom_solid)),
                        M3Option(EdgeGlowColorMode.CUSTOM_GRADIENT, stringResource(R.string.zx_edge_glow_color_mode_custom_gradient)),
                    ),
                    selected = edgeGlow.colorMode,
                    onSelect = { mode ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(colorMode = mode) }
                    },
                )

                if (edgeGlow.colorMode != EdgeGlowColorMode.SYSTEM_DYNAMIC) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when (edgeGlow.colorMode) {
                            EdgeGlowColorMode.PRESET -> {
                                PresetColorSelector(
                                    selected = edgeGlow.colorPreset,
                                    onSelect = { preset ->
                                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(colorPreset = preset) }
                                    },
                                )
                            }
                            EdgeGlowColorMode.CUSTOM_SOLID -> {
                                ColorEditorPanel(
                                    colorInt = edgeGlow.customSolidColor,
                                    onColorChanged = { newColor ->
                                        ZxEffectsStorage.updateEdgeGlow(context) {
                                            it.copy(customSolidColor = newColor)
                                        }
                                    },
                                )
                            }
                            EdgeGlowColorMode.CUSTOM_GRADIENT -> {
                                CustomGradientEditor(
                                    colors = edgeGlow.customGradientColors,
                                    onColorsChanged = { updated ->
                                        ZxEffectsStorage.updateEdgeGlow(context) {
                                            it.copy(customGradientColors = updated)
                                        }
                                    },
                                )
                            }
                            EdgeGlowColorMode.SYSTEM_DYNAMIC -> Unit
                        }
                    }
                }

                M3GroupDivider(insetStart = 16.dp)
                EffectSliderRow(
                    title = stringResource(R.string.zx_edge_glow_thickness_label),
                    valueLabel = stringResource(
                        R.string.zx_edge_glow_thickness_value,
                        edgeGlow.strokeWidthDp.roundToInt(),
                    ),
                    value = edgeGlow.strokeWidthDp,
                    valueRange = 2f..12f,
                    onValueChange = { v ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(strokeWidthDp = v) }
                    },
                )

                M3GroupDivider(insetStart = 16.dp)
                EffectSliderRow(
                    title = stringResource(R.string.zx_edge_glow_speed_label),
                    valueLabel = String.format("%.1fx", edgeGlow.speedMultiplier),
                    value = edgeGlow.speedMultiplier,
                    valueRange = 0.5f..2.5f,
                    onValueChange = { v ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(speedMultiplier = v) }
                    },
                )

                M3GroupDivider(insetStart = 16.dp)
                EffectSliderRow(
                    title = stringResource(R.string.zx_edge_glow_duration_label),
                    valueLabel = stringResource(
                        R.string.zx_edge_glow_duration_value,
                        (edgeGlow.durationMs / 1000f),
                    ),
                    value = edgeGlow.durationMs / 1000f,
                    valueRange = 3f..5f,
                    steps = 3,
                    onValueChange = { sec ->
                        ZxEffectsStorage.updateEdgeGlow(context) {
                            it.copy(durationMs = (sec * 1000L).toLong().coerceIn(3000L, 5000L))
                        }
                    },
                )
            }
            }
        }

        if (showShakeAction) {
            M3PreferenceGroup(
                heading = stringResource(R.string.zx_shake_section),
            ) {
            EffectSwitchRow(
                title = stringResource(R.string.zx_shake_enable_title),
                subtitle = stringResource(R.string.zx_shake_enable_desc),
                icon = Icons.Rounded.Vibration,
                checked = shakeAction.enabled,
                onCheckedChange = { enabled ->
                    ZxEffectsStorage.updateShakeAction(context) { it.copy(enabled = enabled) }
                },
            )

            if (shakeAction.enabled) {
                M3GroupDivider()
                M3FilterChipSelector(
                    title = stringResource(R.string.zx_shake_action_label),
                    options = listOf(
                        M3Option(ShakeActionType.TOGGLE_FLASHLIGHT, stringResource(R.string.zx_shake_action_flashlight)),
                        M3Option(ShakeActionType.OPEN_CAMERA, stringResource(R.string.zx_shake_action_camera)),
                        M3Option(ShakeActionType.LOCK_SCREEN, stringResource(R.string.zx_shake_action_lock_screen)),
                        M3Option(ShakeActionType.GO_TO_FIRST_HOME, stringResource(R.string.zx_shake_action_first_home)),
                        M3Option(ShakeActionType.PANIC_LOCK, stringResource(R.string.zx_shake_action_panic_lock)),
                    ),
                    selected = shakeAction.action,
                    onSelect = { type ->
                        ZxEffectsStorage.updateShakeAction(context) { it.copy(action = type) }
                    },
                )

                M3GroupDivider()
                EffectSliderRow(
                    title = stringResource(R.string.zx_shake_sensitivity_label),
                    valueLabel = "${(shakeAction.sensitivity * 100).roundToInt()}%",
                    value = shakeAction.sensitivity,
                    valueRange = 0f..1f,
                    onValueChange = { v ->
                        ZxEffectsStorage.updateShakeAction(context) { it.copy(sensitivity = v) }
                    },
                )
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetColorSelector(
    selected: EdgeGlowColorPreset,
    onSelect: (EdgeGlowColorPreset) -> Unit,
) {
    val presets = listOf(
        EdgeGlowColorPreset.CYBER_BLUE to R.string.zx_edge_glow_preset_cyber_blue,
        EdgeGlowColorPreset.NEON_AURORA to R.string.zx_edge_glow_preset_neon_aurora,
        EdgeGlowColorPreset.SUNSET_GOLD to R.string.zx_edge_glow_preset_sunset_gold,
        EdgeGlowColorPreset.EMERALD_MIST to R.string.zx_edge_glow_preset_emerald_mist,
        EdgeGlowColorPreset.SAKURA_GLOW to R.string.zx_edge_glow_preset_sakura_glow,
        EdgeGlowColorPreset.RGB_RAINBOW to R.string.zx_edge_glow_preset_rgb_rainbow,
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        presets.forEach { (preset, labelRes) ->
            FilterChip(
                selected = selected == preset,
                onClick = { onSelect(preset) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = preset.colors.map { Color(it) },
                                ),
                            ),
                    )
                },
                label = { Text(stringResource(labelRes)) },
            )
        }
    }
}

@Composable
private fun CustomGradientEditor(
    colors: List<Int>,
    onColorsChanged: (List<Int>) -> Unit,
) {
    val safeColors = remember(colors) {
        when {
            colors.size >= 2 -> colors.take(3)
            colors.size == 1 -> listOf(colors[0], 0xFFD500F9.toInt())
            else -> listOf(0xFF00E5FF.toInt(), 0xFFD500F9.toInt())
        }
    }
    var selectedStopIndex by remember { mutableIntStateOf(0) }
    val activeIndex = selectedStopIndex.coerceIn(0, safeColors.lastIndex)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Gradient preview bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.horizontalGradient(safeColors.map { Color(it) }))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(11.dp)),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            safeColors.forEachIndexed { index, colorInt ->
                FilterChip(
                    selected = activeIndex == index,
                    onClick = { selectedStopIndex = index },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color(colorInt))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        )
                    },
                    label = {
                        Text(stringResource(R.string.zx_edge_glow_gradient_stop, index + 1))
                    },
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (safeColors.size < 3) {
                OutlinedButton(
                    onClick = {
                        val next = safeColors + 0xFFFFD740.toInt()
                        onColorsChanged(next)
                        selectedStopIndex = next.lastIndex
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.zx_edge_glow_gradient_add_stop),
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                OutlinedButton(
                    onClick = {
                        val next = safeColors.dropLast(1)
                        onColorsChanged(next)
                        selectedStopIndex = activeIndex.coerceAtMost(next.lastIndex)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.zx_edge_glow_gradient_remove_stop),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        ColorEditorPanel(
            colorInt = safeColors[activeIndex],
            onColorChanged = { updatedColor ->
                val updatedList = safeColors.toMutableList().apply {
                    set(activeIndex, updatedColor)
                }
                onColorsChanged(updatedList)
            },
        )
    }
}

@Composable
private fun ColorEditorPanel(
    colorInt: Int,
    onColorChanged: (Int) -> Unit,
) {
    val hsv = remember(colorInt) {
        FloatArray(3).also { AndroidColor.colorToHSV(colorInt, it) }
    }
    var hexInput by remember(colorInt) {
        mutableStateOf(String.format("#%06X", colorInt and 0xFFFFFF))
    }

    val quickSwatches = remember {
        listOf(
            0xFF00E5FF.toInt(),
            0xFF2979FF.toInt(),
            0xFF00E676.toInt(),
            0xFFFFD740.toInt(),
            0xFFFF5252.toInt(),
            0xFFFF80AB.toInt(),
            0xFFD500F9.toInt(),
            0xFFFFFFFF.toInt(),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Quick swatch dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            quickSwatches.forEach { swatch ->
                val isSelected = (swatch and 0xFFFFFF) == (colorInt and 0xFFFFFF)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(swatch))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape,
                        )
                        .clickable { onColorChanged(swatch) },
                )
            }
        }

        // Hue slider
        ColorChannelSlider(
            label = stringResource(R.string.zx_edge_glow_color_hue),
            value = hsv[0],
            valueRange = 0f..360f,
            valueText = "${hsv[0].roundToInt()}°",
            onValueChange = { newHue ->
                val next = floatArrayOf(newHue, hsv[1].coerceAtLeast(0.15f), hsv[2].coerceAtLeast(0.2f))
                onColorChanged(AndroidColor.HSVToColor(next))
            },
        )

        // Saturation slider
        ColorChannelSlider(
            label = stringResource(R.string.zx_edge_glow_color_saturation),
            value = hsv[1],
            valueRange = 0f..1f,
            valueText = "${(hsv[1] * 100).roundToInt()}%",
            onValueChange = { newSat ->
                val next = floatArrayOf(hsv[0], newSat, hsv[2])
                onColorChanged(AndroidColor.HSVToColor(next))
            },
        )

        // Brightness slider
        ColorChannelSlider(
            label = stringResource(R.string.zx_edge_glow_color_brightness),
            value = hsv[2],
            valueRange = 0.2f..1f,
            valueText = "${(hsv[2] * 100).roundToInt()}%",
            onValueChange = { newVal ->
                val next = floatArrayOf(hsv[0], hsv[1], newVal)
                onColorChanged(AndroidColor.HSVToColor(next))
            },
        )

        // Hex input + swatch preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(colorInt))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
            )
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val cleaned = raw.uppercase().take(7)
                    hexInput = cleaned
                    parseHexColorOrNull(cleaned)?.let { parsed ->
                        onColorChanged(parsed)
                    }
                },
                singleLine = true,
                label = { Text(stringResource(R.string.zx_edge_glow_color_hex_label)) },
                placeholder = { Text("#00E5FF") },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ColorChannelSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

private fun parseHexColorOrNull(input: String): Int? {
    val trimmed = input.trim().removePrefix("#")
    if (trimmed.length != 6) return null
    val rgb = trimmed.toLongOrNull(16) ?: return null
    return (0xFF000000L or rgb).toInt()
}

@Composable
private fun EdgeGlowPreviewCard(
    config: EdgeGlowConfig,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val paletteInts = remember(config, primary, tertiary) {
        when (config.colorMode) {
            EdgeGlowColorMode.SYSTEM_DYNAMIC -> intArrayOf(primary.toArgb(), tertiary.toArgb(), primary.toArgb())
            EdgeGlowColorMode.PRESET -> config.colorPreset.colors.toIntArray()
            EdgeGlowColorMode.CUSTOM_SOLID -> intArrayOf(config.customSolidColor or 0xFF000000.toInt())
            EdgeGlowColorMode.CUSTOM_GRADIENT -> {
                val list = config.customGradientColors.map { it or 0xFF000000.toInt() }
                when {
                    list.isEmpty() -> intArrayOf(0xFF00E5FF.toInt(), 0xFFD500F9.toInt())
                    list.size == 1 -> {
                        val hsv = FloatArray(3)
                        AndroidColor.colorToHSV(list[0], hsv)
                        hsv[0] = (hsv[0] + 60f) % 360f
                        intArrayOf(list[0], AndroidColor.HSVToColor(hsv))
                    }
                    else -> list.take(3).toIntArray()
                }
            }
        }
    }

    Card(
        modifier = modifier.height(136.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (config.enabled) {
                EdgeGlowPreviewCanvas(
                    config = config,
                    paletteInts = paletteInts,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.zx_edge_glow_preview_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        if (config.enabled) R.string.zx_edge_glow_preview_active else R.string.zx_edge_glow_preview_off,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EdgeGlowPreviewCanvas(
    config: EdgeGlowConfig,
    paletteInts: IntArray,
    modifier: Modifier = Modifier,
) {
    val durationScale = rememberAnimatorDurationScale()
    val durationMillis = remember(config.speedMultiplier, durationScale) {
        val base = (2800f / config.speedMultiplier.coerceIn(0.5f, 2.5f)).roundToInt()
        if (durationScale <= 0f) 2800 else (base * durationScale).roundToInt().coerceAtLeast(300)
    }

    // Keep State<Float> without `by` delegation so reading `.value` happens strictly in Draw phase
    val animProgressState = if (durationScale > 0f) {
        val infiniteTransition = rememberInfiniteTransition(label = "edge_glow_preview")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "edge_glow_preview_progress",
        )
    } else {
        remember { mutableStateOf(0.35f) }
    }

    // Seamless 600ms Cubic Ease-In cross-fade whenever the user switches glow style
    val styleEnvelope = remember { Animatable(0f) }
    LaunchedEffect(config.style, config.enabled, durationScale) {
        if (!config.enabled) {
            styleEnvelope.snapTo(0f)
        } else if (durationScale <= 0f) {
            styleEnvelope.snapTo(1f)
        } else {
            styleEnvelope.snapTo(0f)
            styleEnvelope.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (600 * durationScale).roundToInt().coerceAtLeast(100),
                    easing = CubicBezierEasing(0.32f, 0f, 0.67f, 0f),
                ),
            )
        }
    }

    val periodicRing = remember(paletteInts) {
        EdgeGlowMath.buildPeriodicSweepRing(paletteInts, sampleCount = 36)
    }
    val shaderMatrix = remember { Matrix() }
    val reusableRect = remember { RectF() }

    Box(
        modifier = modifier.drawWithCache {
            val strokePx = config.strokeWidthDp.coerceIn(2f, 12f).dp.toPx()
            val cornerPx = 24.dp.toPx()
            val (ringColors, ringPositions) = periodicRing
            val sweepShader = SweepGradient(
                size.width / 2f,
                size.height / 2f,
                ringColors,
                ringPositions,
            )

            val c0 = paletteInts.firstOrNull() ?: 0xFF00E5FF.toInt()
            val c1 = paletteInts.getOrElse(paletteInts.size / 2) { c0 }
            val c2 = paletteInts.lastOrNull() ?: c0
            val rippleShader = RadialGradient(
                0f,
                0f,
                1f,
                intArrayOf(
                    AndroidColor.TRANSPARENT,
                    EdgeGlowMath.withAlpha(c0, 0.24f),
                    EdgeGlowMath.withAlpha(c1, 0.86f),
                    EdgeGlowMath.withAlpha(c2, 0.62f),
                    AndroidColor.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.50f, 0.76f, 0.91f, 1f),
                Shader.TileMode.CLAMP,
            )

            val outerPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.STROKE
                strokeCap = AndroidPaint.Cap.ROUND
                strokeJoin = AndroidPaint.Join.ROUND
                isDither = true
                strokeWidth = strokePx * 3.6f
                shader = sweepShader
                maskFilter = BlurMaskFilter(
                    (strokePx * 3.0f).coerceAtLeast(9f),
                    BlurMaskFilter.Blur.NORMAL,
                )
            }
            val innerPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.STROKE
                strokeCap = AndroidPaint.Cap.ROUND
                strokeJoin = AndroidPaint.Join.ROUND
                isDither = true
                strokeWidth = strokePx * 1.0f
                shader = sweepShader
                maskFilter = BlurMaskFilter(
                    (strokePx * 0.85f).coerceAtLeast(2.8f),
                    BlurMaskFilter.Blur.NORMAL,
                )
            }
            val ripplePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.FILL
                isDither = true
                shader = rippleShader
            }

            onDrawBehind {
                val envAlpha = styleEnvelope.value.coerceIn(0f, 1f)
                if (envAlpha <= 0.005f) return@onDrawBehind

                val animProgress = animProgressState.value
                reusableRect.set(0f, 0f, size.width, size.height)

                when (config.style) {
                    EdgeGlowStyle.RIPPLE_PULSE -> {
                        val maxR = max(size.width, size.height) * 0.68f
                        drawIntoCanvas { canvas ->
                            val native = canvas.nativeCanvas
                            // Primary damped-spring wave
                            drawPreviewRippleWave(
                                native = native,
                                rect = reusableRect,
                                cornerPx = cornerPx,
                                shader = rippleShader,
                                matrix = shaderMatrix,
                                paint = ripplePaint,
                                maxR = maxR,
                                cycle = animProgress,
                                weight = 1.0f,
                                envAlpha = envAlpha,
                                width = size.width,
                                height = size.height,
                            )
                            // Trailing harmonic echo
                            drawPreviewRippleWave(
                                native = native,
                                rect = reusableRect,
                                cornerPx = cornerPx,
                                shader = rippleShader,
                                matrix = shaderMatrix,
                                paint = ripplePaint,
                                maxR = maxR,
                                cycle = (animProgress + 0.55f) % 1f,
                                weight = 0.52f,
                                envAlpha = envAlpha,
                                width = size.width,
                                height = size.height,
                            )
                        }
                    }
                    EdgeGlowStyle.AMBIENT_BLOOM,
                    EdgeGlowStyle.AURORA_SWEEP,
                    -> {
                        drawIntoCanvas { canvas ->
                            val native = canvas.nativeCanvas
                            val angle = when (config.style) {
                                EdgeGlowStyle.AMBIENT_BLOOM -> animProgress * 180f
                                else -> animProgress * 360f
                            }
                            shaderMatrix.setRotate(angle, size.width / 2f, size.height / 2f)
                            sweepShader.setLocalMatrix(shaderMatrix)

                            val breath = if (config.style == EdgeGlowStyle.AMBIENT_BLOOM) {
                                EdgeGlowMath.organicBreathWave(animProgress)
                            } else {
                                0.88f + 0.12f * EdgeGlowMath.organicBreathWave(animProgress * 1.5f)
                            }
                            outerPaint.alpha = (160f * breath * envAlpha).toInt().coerceIn(0, 255)
                            innerPaint.alpha = (225f * breath * envAlpha).toInt().coerceIn(0, 255)
                            native.drawRoundRect(reusableRect, cornerPx, cornerPx, outerPaint)
                            native.drawRoundRect(reusableRect, cornerPx, cornerPx, innerPaint)
                        }
                    }
                }
            }
        },
    )
}

private fun drawPreviewRippleWave(
    native: android.graphics.Canvas,
    rect: RectF,
    cornerPx: Float,
    shader: RadialGradient,
    matrix: Matrix,
    paint: AndroidPaint,
    maxR: Float,
    cycle: Float,
    weight: Float,
    envAlpha: Float,
    width: Float,
    height: Float,
) {
    val eased = EdgeGlowMath.dampedSpringExpand(cycle)
    val pulseAlpha = sin(cycle * PI).toFloat().coerceIn(0f, 1f) * envAlpha * weight
    if (pulseAlpha <= 0.01f) return

    val radius = (maxR * (0.22f + 0.82f * eased)).coerceAtLeast(12f)
    matrix.setScale(radius, radius)
    matrix.postTranslate(width / 2f, height / 2f)
    shader.setLocalMatrix(matrix)
    paint.alpha = (pulseAlpha * 255f).toInt().coerceIn(0, 255)
    native.drawRoundRect(rect, cornerPx, cornerPx, paint)
}

@Composable
private fun EffectSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    M3SwitchPreference(
        title = title,
        summary = subtitle,
        icon = icon,
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}

@Composable
private fun EffectSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    M3SliderControl(
        title = title,
        value = value,
        valueText = valueLabel,
        valueRange = valueRange,
        steps = steps,
        onValueChange = onValueChange,
    )
}
