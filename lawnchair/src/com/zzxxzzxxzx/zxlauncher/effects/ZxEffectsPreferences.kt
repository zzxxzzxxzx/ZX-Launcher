package com.zzxxzzxxzx.zxlauncher.effects

import android.graphics.BlurMaskFilter
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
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
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R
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

    PreferenceLayout(
        label = screenTitle,
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        if (showEdgeGlow) {
            PreferenceGroup(
                heading = stringResource(R.string.zx_edge_glow_section),
            ) {
            EdgeGlowPreviewCard(
                config = edgeGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )

            EffectSwitchRow(
                title = stringResource(R.string.zx_edge_glow_enable_title),
                subtitle = stringResource(R.string.zx_edge_glow_enable_desc),
                checked = edgeGlow.enabled,
                onCheckedChange = { enabled ->
                    ZxEffectsStorage.updateEdgeGlow(context) { it.copy(enabled = enabled) }
                },
            )

            if (edgeGlow.enabled) {
                EffectSwitchRow(
                    title = stringResource(R.string.zx_edge_glow_trigger_charging),
                    subtitle = stringResource(R.string.zx_edge_glow_trigger_charging_desc),
                    checked = edgeGlow.triggerOnCharging,
                    onCheckedChange = { checked ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(triggerOnCharging = checked) }
                    },
                )

                EffectSwitchRow(
                    title = stringResource(R.string.zx_edge_glow_trigger_unlock),
                    subtitle = stringResource(R.string.zx_edge_glow_trigger_unlock_desc),
                    checked = edgeGlow.triggerOnUnlock,
                    onCheckedChange = { checked ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(triggerOnUnlock = checked) }
                    },
                )

                // Glow Style selector (7 styles)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.zx_edge_glow_style_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val styleOptions = listOf(
                            EdgeGlowStyle.AMBIENT_BLOOM to R.string.zx_edge_glow_style_ambient_bloom,
                            EdgeGlowStyle.AURORA_SWEEP to R.string.zx_edge_glow_style_aurora_sweep,
                            EdgeGlowStyle.DUAL_COMET_TRAIL to R.string.zx_edge_glow_style_dual_comet,
                            EdgeGlowStyle.HORIZON_GLOW to R.string.zx_edge_glow_style_horizon_glow,
                            EdgeGlowStyle.RIPPLE_PULSE to R.string.zx_edge_glow_style_ripple_pulse,
                            EdgeGlowStyle.CORNER_PRISM_BLOOM to R.string.zx_edge_glow_style_corner_prism_bloom,
                            EdgeGlowStyle.SIDE_WAVE_BREATHE to R.string.zx_edge_glow_style_side_wave_breathe,
                        )
                        styleOptions.forEach { (style, labelRes) ->
                            FilterChip(
                                selected = edgeGlow.style == style,
                                onClick = {
                                    ZxEffectsStorage.updateEdgeGlow(context) { it.copy(style = style) }
                                },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                    val styleDescRes = when (edgeGlow.style) {
                        EdgeGlowStyle.AMBIENT_BLOOM -> R.string.zx_edge_glow_style_ambient_bloom_desc
                        EdgeGlowStyle.AURORA_SWEEP -> R.string.zx_edge_glow_style_aurora_sweep_desc
                        EdgeGlowStyle.DUAL_COMET_TRAIL -> R.string.zx_edge_glow_style_dual_comet_desc
                        EdgeGlowStyle.HORIZON_GLOW -> R.string.zx_edge_glow_style_horizon_glow_desc
                        EdgeGlowStyle.RIPPLE_PULSE -> R.string.zx_edge_glow_style_ripple_pulse_desc
                        EdgeGlowStyle.CORNER_PRISM_BLOOM -> R.string.zx_edge_glow_style_corner_prism_bloom_desc
                        EdgeGlowStyle.SIDE_WAVE_BREATHE -> R.string.zx_edge_glow_style_side_wave_breathe_desc
                    }
                    Text(
                        text = stringResource(styleDescRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Color Mode selector
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.zx_edge_glow_color_mode_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val colorModeOptions = listOf(
                            EdgeGlowColorMode.SYSTEM_DYNAMIC to R.string.zx_edge_glow_color_mode_system,
                            EdgeGlowColorMode.PRESET to R.string.zx_edge_glow_color_mode_preset,
                            EdgeGlowColorMode.CUSTOM_SOLID to R.string.zx_edge_glow_color_mode_custom_solid,
                            EdgeGlowColorMode.CUSTOM_GRADIENT to R.string.zx_edge_glow_color_mode_custom_gradient,
                        )
                        colorModeOptions.forEach { (mode, labelRes) ->
                            FilterChip(
                                selected = edgeGlow.colorMode == mode,
                                onClick = {
                                    ZxEffectsStorage.updateEdgeGlow(context) { it.copy(colorMode = mode) }
                                },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }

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

                EffectSliderRow(
                    title = stringResource(R.string.zx_edge_glow_speed_label),
                    valueLabel = String.format("%.1fx", edgeGlow.speedMultiplier),
                    value = edgeGlow.speedMultiplier,
                    valueRange = 0.5f..2.5f,
                    onValueChange = { v ->
                        ZxEffectsStorage.updateEdgeGlow(context) { it.copy(speedMultiplier = v) }
                    },
                )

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
            PreferenceGroup(
                heading = stringResource(R.string.zx_shake_section),
            ) {
            EffectSwitchRow(
                title = stringResource(R.string.zx_shake_enable_title),
                subtitle = stringResource(R.string.zx_shake_enable_desc),
                checked = shakeAction.enabled,
                onCheckedChange = { enabled ->
                    ZxEffectsStorage.updateShakeAction(context) { it.copy(enabled = enabled) }
                },
            )

            if (shakeAction.enabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.zx_shake_action_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val options = listOf(
                            ShakeActionType.TOGGLE_FLASHLIGHT to R.string.zx_shake_action_flashlight,
                            ShakeActionType.OPEN_CAMERA to R.string.zx_shake_action_camera,
                            ShakeActionType.LOCK_SCREEN to R.string.zx_shake_action_lock_screen,
                            ShakeActionType.GO_TO_FIRST_HOME to R.string.zx_shake_action_first_home,
                            ShakeActionType.CIRCLE_TO_SEARCH to R.string.zx_shake_action_circle_to_search,
                        )
                        options.forEach { (type, labelRes) ->
                            FilterChip(
                                selected = shakeAction.action == type,
                                onClick = {
                                    ZxEffectsStorage.updateShakeAction(context) { it.copy(action = type) }
                                },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                }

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
        modifier = modifier.height(120.dp),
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
    val paletteColors = remember(paletteInts) { paletteInts.map { Color(it) } }
    val durationMillis = (2800f / config.speedMultiplier.coerceIn(0.5f, 2.5f)).roundToInt()
    val infiniteTransition = rememberInfiniteTransition(label = "edge_glow_preview")
    val animProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "edge_glow_preview_progress",
    )

    // Seamless 600ms Cubic Ease-In cross-fade whenever the user switches glow style
    val styleEnvelope = remember { Animatable(0f) }
    LaunchedEffect(config.style, config.enabled) {
        styleEnvelope.snapTo(0f)
        if (config.enabled) {
            styleEnvelope.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 600,
                    easing = CubicBezierEasing(0.32f, 0f, 0.67f, 0f),
                ),
            )
        }
    }

    val periodicRing = remember(paletteInts) {
        EdgeGlowMath.buildPeriodicSweepRing(paletteInts, sampleCount = 36)
    }
    val shaderMatrix = remember { Matrix() }
    val outerPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
            isDither = true
        }
    }
    val innerPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
            isDither = true
        }
    }
    val flarePaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.FILL
            isDither = true
        }
    }
    val softFeatherShader = remember {
        RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(
                AndroidColor.WHITE,
                EdgeGlowMath.withAlpha(AndroidColor.WHITE, 0.72f),
                EdgeGlowMath.withAlpha(AndroidColor.WHITE, 0.30f),
                EdgeGlowMath.withAlpha(AndroidColor.WHITE, 0.08f),
                AndroidColor.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.25f, 0.56f, 0.82f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    val reusableRect = remember { RectF() }
    val reusableCometPath = remember { AndroidPath() }
    val reusableSegPath = remember { AndroidPath() }
    val reusablePathMeasure = remember { PathMeasure() }
    val posPoint = remember { FloatArray(2) }
    val posTan = remember { FloatArray(2) }

    Canvas(modifier = modifier) {
        val envAlpha = styleEnvelope.value.coerceIn(0f, 1f)
        if (envAlpha <= 0.005f) return@Canvas

        val strokePx = config.strokeWidthDp.coerceIn(2f, 12f).dp.toPx()
        val cornerPx = 24.dp.toPx()

        when (config.style) {
            EdgeGlowStyle.HORIZON_GLOW -> {
                val breath = EdgeGlowMath.organicBreathWave(animProgress) * envAlpha
                val bandH = (strokePx * 5.4f).coerceIn(26.dp.toPx(), size.height * 0.50f)
                val c0 = paletteColors.first()
                val c1 = paletteColors.last()
                // Wide atmospheric wash (top & bottom)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            c0.copy(alpha = 0.78f * breath),
                            c1.copy(alpha = 0.30f * breath),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = bandH,
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, bandH),
                    blendMode = BlendMode.Screen,
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            c0.copy(alpha = 0.30f * breath),
                            c1.copy(alpha = 0.78f * breath),
                        ),
                        startY = size.height - bandH,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, size.height - bandH),
                    size = Size(size.width, bandH),
                    blendMode = BlendMode.Screen,
                )
                // Crisp luminous inner core rim (Dual-Layer Bloom)
                val coreH = (strokePx * 1.1f).coerceAtLeast(3.dp.toPx())
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(c0.copy(alpha = 0.85f * breath), c1.copy(alpha = 0.85f * breath), c0.copy(alpha = 0.85f * breath)),
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, coreH),
                    blendMode = BlendMode.Plus,
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(c1.copy(alpha = 0.85f * breath), c0.copy(alpha = 0.85f * breath), c1.copy(alpha = 0.85f * breath)),
                    ),
                    topLeft = Offset(0f, size.height - coreH),
                    size = Size(size.width, coreH),
                    blendMode = BlendMode.Plus,
                )
            }
            EdgeGlowStyle.RIPPLE_PULSE -> {
                val maxR = max(size.width, size.height) * 0.68f
                val c0 = paletteColors.first()
                val c1 = paletteColors[paletteColors.size / 2]
                val c2 = paletteColors.last()
                // Primary damped-spring wave + trailing harmonic echo
                listOf(animProgress to 1.0f, ((animProgress + 0.55f) % 1f) to 0.52f).forEach { (cycle, weight) ->
                    val eased = EdgeGlowMath.dampedSpringExpand(cycle)
                    val pulseAlpha = sin(cycle * PI).toFloat().coerceIn(0f, 1f) * envAlpha * weight
                    if (pulseAlpha > 0.01f) {
                        val radius = (maxR * (0.22f + 0.82f * eased)).coerceAtLeast(12f)
                        val radial = Brush.radialGradient(
                            0f to Color.Transparent,
                            0.50f to c0.copy(alpha = 0.24f * pulseAlpha),
                            0.76f to c1.copy(alpha = 0.82f * pulseAlpha),
                            0.91f to c2.copy(alpha = 0.60f * pulseAlpha),
                            1f to Color.Transparent,
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = radius,
                        )
                        drawRect(brush = radial, blendMode = BlendMode.Screen)
                    }
                }
            }
            EdgeGlowStyle.CORNER_PRISM_BLOOM -> {
                val baseR = (cornerPx * 1.45f + strokePx * 5.2f).coerceIn(38.dp.toPx(), size.height * 0.82f)
                val anchors = listOf(
                    Offset(cornerPx * 0.16f, cornerPx * 0.16f),
                    Offset(size.width - cornerPx * 0.16f, cornerPx * 0.16f),
                    Offset(size.width - cornerPx * 0.16f, size.height - cornerPx * 0.16f),
                    Offset(cornerPx * 0.16f, size.height - cornerPx * 0.16f),
                )
                anchors.forEachIndexed { idx, center ->
                    val pulse = EdgeGlowMath.cornerPrismPulse(animProgress - idx * 0.25f) * envAlpha
                    val outerR = (baseR * (0.72f + 0.36f * pulse)).coerceAtLeast(24.dp.toPx())
                    val colorPos = (animProgress + idx * 0.25f) % 1f
                    val primary = Color(EdgeGlowMath.samplePeriodicPalette(paletteInts, colorPos))
                    val halo = Color(EdgeGlowMath.samplePeriodicPalette(paletteInts, (colorPos + 0.16f) % 1f))
                    val core = Color(EdgeGlowMath.lerpColorArgb(primary.toArgb(), AndroidColor.WHITE, 0.28f))

                    // Layer 1: Wide outer prism bloom (Screen)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to halo.copy(alpha = 0.74f * pulse),
                            0.42f to primary.copy(alpha = 0.36f * pulse),
                            0.78f to halo.copy(alpha = 0.10f * pulse),
                            1f to Color.Transparent,
                            center = center,
                            radius = outerR,
                        ),
                        radius = outerR,
                        center = center,
                        blendMode = BlendMode.Screen,
                    )

                    // Layer 2: Additive luminous corner core (Plus)
                    val innerR = outerR * 0.54f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to core.copy(alpha = 0.72f * pulse),
                            0.48f to primary.copy(alpha = 0.28f * pulse),
                            1f to Color.Transparent,
                            center = center,
                            radius = innerR,
                        ),
                        radius = innerR,
                        center = center,
                        blendMode = BlendMode.Plus,
                    )
                }
            }
            EdgeGlowStyle.SIDE_WAVE_BREATHE -> {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val bandW = (strokePx * 6.5f).coerceIn(22.dp.toPx(), size.width * 0.26f)
                    val beamHalfH = (size.height * 0.42f).coerceAtLeast(28.dp.toPx())
                    val coreW = (strokePx * 1.4f).coerceAtLeast(4.dp.toPx())

                    flarePaint.shader = softFeatherShader
                    flarePaint.maskFilter = BlurMaskFilter(
                        (strokePx * 1.8f).coerceAtLeast(6.dp.toPx()),
                        BlurMaskFilter.Blur.NORMAL,
                    )

                    // Left edge (0f) & Right edge (0.5f, opposing direction)
                    for (side in 0 until 2) {
                        val isLeft = side == 0
                        val edgeX = if (isLeft) 0f else size.width
                        val phaseOffset = if (isLeft) 0f else 0.5f

                        val centerY = size.height * EdgeGlowMath.organicSideWaveCenter(animProgress, phaseOffset)
                        val breath = EdgeGlowMath.organicBreathWave(animProgress + phaseOffset * 0.9f) * envAlpha

                        val primaryInt = EdgeGlowMath.samplePeriodicPalette(paletteInts, (animProgress + phaseOffset) % 1f)
                        val haloInt = EdgeGlowMath.samplePeriodicPalette(paletteInts, (animProgress + phaseOffset + 0.22f) % 1f)
                        val coreInt = EdgeGlowMath.lerpColorArgb(primaryInt, AndroidColor.WHITE, 0.26f)

                        // Outer feathered veil
                        val outerRx = bandW * (1.02f + 0.20f * breath)
                        val outerRy = beamHalfH * (1.05f + 0.14f * breath)
                        shaderMatrix.setScale(outerRx, outerRy)
                        shaderMatrix.postTranslate(edgeX, centerY)
                        softFeatherShader.setLocalMatrix(shaderMatrix)
                        flarePaint.colorFilter = PorterDuffColorFilter(haloInt, PorterDuff.Mode.SRC_IN)
                        flarePaint.alpha = (breath * 185f).toInt().coerceIn(0, 255)
                        native.drawOval(edgeX - outerRx, centerY - outerRy, edgeX + outerRx, centerY + outerRy, flarePaint)

                        // Mid luminous wave
                        val midRx = bandW * 0.58f
                        val midRy = beamHalfH * 0.74f
                        shaderMatrix.setScale(midRx, midRy)
                        shaderMatrix.postTranslate(edgeX, centerY)
                        softFeatherShader.setLocalMatrix(shaderMatrix)
                        flarePaint.colorFilter = PorterDuffColorFilter(primaryInt, PorterDuff.Mode.SRC_IN)
                        flarePaint.alpha = (breath * 210f).toInt().coerceIn(0, 255)
                        native.drawOval(edgeX - midRx, centerY - midRy, edgeX + midRx, centerY + midRy, flarePaint)

                        // Inner core
                        val coreRy = beamHalfH * 0.44f
                        shaderMatrix.setScale(coreW, coreRy)
                        shaderMatrix.postTranslate(edgeX, centerY)
                        softFeatherShader.setLocalMatrix(shaderMatrix)
                        flarePaint.colorFilter = PorterDuffColorFilter(coreInt, PorterDuff.Mode.SRC_IN)
                        flarePaint.alpha = (breath * 220f).toInt().coerceIn(0, 255)
                        native.drawOval(edgeX - coreW, centerY - coreRy, edgeX + coreW, centerY + coreRy, flarePaint)
                    }

                    flarePaint.shader = null
                    flarePaint.colorFilter = null
                }
            }
            EdgeGlowStyle.AMBIENT_BLOOM,
            EdgeGlowStyle.AURORA_SWEEP,
            EdgeGlowStyle.DUAL_COMET_TRAIL,
            -> {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val (ringColors, ringPositions) = periodicRing
                    val shader = SweepGradient(
                        size.width / 2f,
                        size.height / 2f,
                        ringColors,
                        ringPositions,
                    )
                    val angle = when (config.style) {
                        EdgeGlowStyle.AMBIENT_BLOOM -> animProgress * 180f
                        EdgeGlowStyle.AURORA_SWEEP -> animProgress * 360f
                        else -> animProgress * 120f
                    }
                    shaderMatrix.setRotate(angle, size.width / 2f, size.height / 2f)
                    shader.setLocalMatrix(shaderMatrix)

                    outerPaint.strokeWidth = strokePx * 3.6f
                    outerPaint.shader = shader
                    outerPaint.maskFilter = BlurMaskFilter(
                        (strokePx * 3.0f).coerceAtLeast(9f),
                        BlurMaskFilter.Blur.NORMAL,
                    )
                    innerPaint.strokeWidth = strokePx * 1.0f
                    innerPaint.shader = shader
                    innerPaint.maskFilter = BlurMaskFilter(
                        (strokePx * 0.85f).coerceAtLeast(2.8f),
                        BlurMaskFilter.Blur.NORMAL,
                    )

                    reusableRect.set(0f, 0f, size.width, size.height)
                    if (config.style == EdgeGlowStyle.DUAL_COMET_TRAIL) {
                        reusableCometPath.reset()
                        reusableCometPath.moveTo(size.width / 2f, 0f)
                        reusableCometPath.lineTo(size.width - cornerPx, 0f)
                        reusableCometPath.arcTo(RectF(size.width - 2f * cornerPx, 0f, size.width, 2f * cornerPx), -90f, 90f, false)
                        reusableCometPath.lineTo(size.width, size.height - cornerPx)
                        reusableCometPath.arcTo(RectF(size.width - 2f * cornerPx, size.height - 2f * cornerPx, size.width, size.height), 0f, 90f, false)
                        reusableCometPath.lineTo(cornerPx, size.height)
                        reusableCometPath.arcTo(RectF(0f, size.height - 2f * cornerPx, 2f * cornerPx, size.height), 90f, 90f, false)
                        reusableCometPath.lineTo(0f, cornerPx)
                        reusableCometPath.arcTo(RectF(0f, 0f, 2f * cornerPx, 2f * cornerPx), 180f, 90f, false)
                        reusableCometPath.lineTo(size.width / 2f, 0f)
                        reusableCometPath.close()

                        reusablePathMeasure.setPath(reusableCometPath, true)
                        val total = reusablePathMeasure.length
                        val half = total * 0.5f
                        val cometLen = total * 0.30f
                        val head = animProgress * (half + cometLen)

                        val segments = 14
                        val overlap = cometLen / (segments * 3.5f)
                        for (i in 0 until segments) {
                            val uStart = i.toFloat() / segments
                            val uEnd = (i + 1).toFloat() / segments
                            val gauss = EdgeGlowMath.gaussianCometAlpha((uStart + uEnd) * 0.5f) * envAlpha
                            if (gauss <= 0.01f) continue

                            outerPaint.alpha = (gauss * 160f).toInt().coerceIn(0, 255)
                            innerPaint.alpha = (gauss * 235f).toInt().coerceIn(0, 255)

                            val rStart = (head - cometLen * (1f - uStart) - overlap).coerceIn(0f, half)
                            val rEnd = (head - cometLen * (1f - uEnd) + overlap).coerceIn(0f, half)
                            if (rEnd > rStart + 0.5f) {
                                reusableSegPath.reset()
                                reusablePathMeasure.getSegment(rStart, rEnd, reusableSegPath, true)
                                native.drawPath(reusableSegPath, outerPaint)
                                native.drawPath(reusableSegPath, innerPaint)
                            }

                            val lStart = (total - head + cometLen * (1f - uEnd) - overlap).coerceIn(half, total)
                            val lEnd = (total - head + cometLen * (1f - uStart) + overlap).coerceIn(half, total)
                            if (lEnd > lStart + 0.5f) {
                                reusableSegPath.reset()
                                reusablePathMeasure.getSegment(lStart, lEnd, reusableSegPath, true)
                                native.drawPath(reusableSegPath, outerPaint)
                                native.drawPath(reusableSegPath, innerPaint)
                            }
                        }

                        // Soft luminous head flare at peak
                        val peakDist = head - cometLen * 0.28f
                        val flareR = (strokePx * 2.2f).coerceAtLeast(6.dp.toPx())
                        flarePaint.color = EdgeGlowMath.withAlpha(AndroidColor.WHITE, 0.72f * envAlpha)
                        flarePaint.maskFilter = BlurMaskFilter(flareR, BlurMaskFilter.Blur.NORMAL)
                        if (peakDist in 1f..(half - 1f) && reusablePathMeasure.getPosTan(peakDist, posPoint, posTan)) {
                            native.drawCircle(posPoint[0], posPoint[1], flareR * 0.65f, flarePaint)
                        }
                        val leftPeak = total - peakDist
                        if (leftPeak in (half + 1f)..(total - 1f) && reusablePathMeasure.getPosTan(leftPeak, posPoint, posTan)) {
                            native.drawCircle(posPoint[0], posPoint[1], flareR * 0.65f, flarePaint)
                        }
                    } else {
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
    }
}

@Composable
private fun EffectSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
        )
    }
}
