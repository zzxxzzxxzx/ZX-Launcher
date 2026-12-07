package com.zzxxzzxxzx.zxlauncher.effects

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZxEffectsPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        ZxEffectsStorage.ensureLoaded(context)
    }

    val state by ZxEffectsStorage.state.collectAsState()
    val edgeGlow = state.edgeGlow
    val shakeAction = state.shakeAction

    PreferenceLayout(
        label = stringResource(R.string.zx_effects_title),
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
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

@Composable
private fun EdgeGlowPreviewCard(
    config: EdgeGlowConfig,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val durationMillis = (2600f / config.speedMultiplier.coerceIn(0.5f, 2.5f)).roundToInt()

    val infiniteTransition = rememberInfiniteTransition(label = "edge_glow_preview")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "edge_glow_preview_angle",
    )

    Card(
        modifier = modifier.height(104.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (config.enabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = config.strokeWidthDp.coerceIn(2f, 12f).dp.toPx()
                    val inset = strokePx / 2f
                    val sweep = Brush.sweepGradient(
                        0.0f to primary,
                        0.25f to tertiary,
                        0.50f to primary.copy(alpha = 0.15f),
                        0.75f to primary,
                        1.0f to primary,
                        center = Offset(size.width / 2f, size.height / 2f),
                    )
                    rotate(degrees = angle) {
                        drawRoundRect(
                            brush = sweep,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                            style = Stroke(width = strokePx),
                        )
                    }
                }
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
