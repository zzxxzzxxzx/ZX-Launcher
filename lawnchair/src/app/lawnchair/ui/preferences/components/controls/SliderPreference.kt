/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.preferences.components.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.rememberTransformAdapter
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.ui.util.preview.PreferenceGroupPreviewContainer
import app.lawnchair.ui.util.preview.PreviewLawnchair
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import com.zzxxzzxxzx.zxlauncher.ui.motion.ExpressiveRollingValue
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlin.math.roundToInt

private enum class SliderThreshold {
    START,
    END,
}

@Composable
fun SliderPreference(
    label: String,
    adapter: PreferenceAdapter<Int>,
    valueRange: ClosedRange<Int>,
    step: Int,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
    defaultValue: Int? = null,
    icon: ImageVector? = null,
) {
    val transformedAdapter = rememberTransformAdapter(
        adapter = adapter,
        transformGet = { it.toFloat() },
        transformSet = { it.roundToInt() },
    )
    val start = valueRange.start.toFloat()
    val endInclusive = valueRange.endInclusive.toFloat()
    SliderPreference(
        label = label,
        adapter = transformedAdapter,
        valueRange = start..endInclusive,
        step = step.toFloat(),
        showAsPercentage = showAsPercentage,
        showUnit = showUnit,
        enabled = enabled,
        defaultValue = defaultValue?.toFloat(),
        icon = icon,
    )
}

@Composable
fun SliderPreference(
    label: String,
    adapter: PreferenceAdapter<Float>,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    modifier: Modifier = Modifier,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
    defaultValue: Float? = null,
    icon: ImageVector? = null,
) {
    var adapterValue by adapter

    SliderPreference(
        label = label,
        value = adapterValue,
        onValueChangeFinished = { newValue ->
            adapterValue = newValue
        },
        valueRange = valueRange,
        step = step,
        modifier = modifier,
        showAsPercentage = showAsPercentage,
        showUnit = showUnit,
        enabled = enabled,
        defaultValue = defaultValue,
        icon = icon,
    )
}

@Composable
private fun SliderPreference(
    label: String,
    value: Float,
    onValueChangeFinished: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    modifier: Modifier = Modifier,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
    defaultValue: Float? = null,
    icon: ImageVector? = null,
) {
    var sliderValue by remember { mutableFloatStateOf(value) }
    var thresholdReached by remember { mutableStateOf<SliderThreshold?>(null) }
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val sliderInteractionSource = remember { MutableInteractionSource() }
    val isDragged by sliderInteractionSource.collectIsDraggedAsState()
    val isPressed by sliderInteractionSource.collectIsPressedAsState()
    val isActive = isDragged || isPressed

    val getAppropriateHaptic = if (step == 0f) {
        MSDLToken.DRAG_INDICATOR_CONTINUOUS
    } else {
        MSDLToken.DRAG_INDICATOR_DISCRETE
    }

    LaunchedEffect(value) {
        sliderValue = value
        thresholdReached = null
    }

    val badgeScaleState = animateFloatAsState(
        targetValue = if (isActive && expressiveEnabled) 1.09f else 1f,
        animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
        label = "slider_pref_badge_scale",
    )
    val badgeBg by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "slider_pref_badge_bg",
    )
    val badgeFg by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
        label = "slider_pref_badge_fg",
    )

    PreferenceTemplate(
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                )
                val snappedValue = snapSliderValue(valueRange.start, sliderValue, step)
                val formattedValue = if (showAsPercentage) {
                    val base = stringResource(
                        id = R.string.n_percent,
                        (snappedValue * 100).roundToInt(),
                    )
                    if (showUnit.isNotBlank()) "$base $showUnit" else base
                } else {
                    val base = snappedValue.roundToInt().toString()
                    if (showUnit.isNotBlank()) "$base $showUnit" else base
                }
                val showReset = defaultValue != null &&
                    kotlin.math.abs(snappedValue - defaultValue) > 0.001f &&
                    enabled

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AnimatedVisibility(
                        visible = showReset,
                        enter = scaleIn(
                            initialScale = 0.6f,
                            animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                        ) + fadeIn(
                            animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                        ) + expandHorizontally(
                            animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
                        ),
                        exit = scaleOut(
                            targetScale = 0.6f,
                            animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                        ) + fadeOut(
                            animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                        ) + shrinkHorizontally(
                            animationSpec = ZXMotionSpecs.fastSpatialSpec(expressiveEnabled, durationScale),
                        ),
                    ) {
                        val resetInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = {
                                if (defaultValue != null) {
                                    mMSDLPlayerWrapper.playToken(MSDLToken.TAP_LOW_EMPHASIS)
                                    sliderValue = defaultValue
                                    onValueChangeFinished(defaultValue)
                                }
                            },
                            interactionSource = resetInteraction,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .expressivePressScale(
                                    interactionSource = resetInteraction,
                                    pressedScale = ZXMotionSpecs.PRESS_SCALE_ICON,
                                ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = stringResource(id = R.string.action_reset),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                        modifier = Modifier.graphicsLayer {
                            val s = badgeScaleState.value
                            scaleX = s
                            scaleY = s
                        },
                    ) {
                        ExpressiveRollingValue(
                            text = formattedValue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) { valueLabel ->
                            Text(
                                text = valueLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = badgeFg,
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier,
        icon = icon,
        defaultIcon = Icons.Rounded.Tune,
        emphasizedIcon = isActive,
        description = {
            Slider(
                value = sliderValue,
                onValueChange = { newValue ->
                    sliderValue = newValue
                    val threshold = when {
                        newValue <= valueRange.start -> SliderThreshold.START
                        newValue >= valueRange.endInclusive -> SliderThreshold.END
                        else -> null
                    }
                    if (threshold != null) {
                        if (threshold != thresholdReached) {
                            thresholdReached = threshold
                            mMSDLPlayerWrapper.playToken(
                                MSDLToken.DRAG_THRESHOLD_INDICATOR_LIMIT,
                            )
                        }
                    } else {
                        thresholdReached = null
                        val range = valueRange.endInclusive - valueRange.start
                        val scale = if (range == 0f) {
                            1f
                        } else {
                            ((newValue - valueRange.start) / range).coerceIn(0f, 1f)
                        }
                        if (Utilities.ATLEAST_S) {
                            playScaledSliderHaptic(
                                mMSDLPlayerWrapper,
                                getAppropriateHaptic,
                                scale,
                            )
                        } else {
                            mMSDLPlayerWrapper.playToken(getAppropriateHaptic)
                        }
                    }
                },
                onValueChangeFinished = { onValueChangeFinished(sliderValue) },
                valueRange = valueRange,
                steps = getSteps(valueRange, step),
                interactionSource = sliderInteractionSource,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                enabled = enabled,
            )
        },
    )
}

fun getSteps(valueRange: ClosedFloatingPointRange<Float>, step: Float): Int {
    if (step == 0f) return 0
    val start = valueRange.start.toString().toBigDecimal()
    val end = valueRange.endInclusive.toString().toBigDecimal()
    val decimalSteps = (end - start) / step.toString().toBigDecimal()
    val steps = decimalSteps.toInt()
    require(decimalSteps.compareTo(steps.toBigDecimal()) == 0) {
        "value range must be a multiple of step"
    }
    return steps - 1
}

fun snapSliderValue(start: Float, value: Float, step: Float): Float {
    if (step == 0f) return value
    val distance = value - start
    val stepsFromStart = (distance / step).roundToInt()
    val snappedDistance = stepsFromStart * step
    return start + snappedDistance
}

@PreviewLawnchair
@Composable
private fun SliderPreferencePreview(
    @PreviewParameter(SliderPreferencePreviewParameterProvider::class) sliderValue: Float,
) {
    LawnchairTheme {
        PreferenceGroupPreviewContainer {
            SliderPreference(
                label = "Label",
                value = sliderValue,
                onValueChangeFinished = {},
                valueRange = 0f..1f,
                step = 0.1f,
                showAsPercentage = true,
            )
        }
    }
}

private class SliderPreferencePreviewParameterProvider : PreviewParameterProvider<Float> {
    override val values = sequenceOf(0f, 0.25f, 0.5f, 0.75f, 1f)
}
