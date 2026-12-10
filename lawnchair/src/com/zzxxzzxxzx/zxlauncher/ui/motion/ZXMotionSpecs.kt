package com.zzxxzzxxzx.zxlauncher.ui.motion

import androidx.annotation.Keep
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

/**
 * Standard Material 3 Expressive spring physics tokens for ZX Launcher UI components.
 * - Spatial springs carry a subtle, natural overshoot for physical movement/scaling.
 * - Effects springs are critically damped (no bounce) for smooth color and alpha transitions.
 */
@Keep
object ZXMotionSpecs {

    /** Primary Material 3 Expressive spatial spring for expanding/collapsing sheets, panels, and pill indicators. */
    fun <T> expressiveSpatialSpring(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = spring(
        dampingRatio = 0.75f,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = visibilityThreshold,
    )

    /** Snappier expressive spatial spring for button press-scale and micro-interactions. */
    fun <T> expressiveSpatialFastSpring(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = visibilityThreshold,
    )

    /** Critically damped spring for colors, elevation, and opacity (zero overshoot). */
    fun <T> expressiveEffectsSpring(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = visibilityThreshold,
    )

    /** Dedicated spring spec for App Drawer Custom Tab pill indicator transitions. */
    fun <T> tabPillSpring(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = spring(
        dampingRatio = 0.75f,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = visibilityThreshold,
    )

    /** High-energy bouncy spring for horizontal wrong-PIN shake feedback. */
    fun expressiveShakeSpring(): SpringSpec<Float> = spring(
        dampingRatio = 0.32f,
        stiffness = 1400f,
    )

    /** Returns an expressive spatial spring when enabled, or instant snap when disabled. */
    fun <T> spatialSpec(
        enabled: Boolean,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled) {
        expressiveSpatialSpring(visibilityThreshold)
    } else {
        snap()
    }

    /** Returns an expressive effects spring when enabled, or instant snap when disabled. */
    fun <T> effectsSpec(
        enabled: Boolean,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled) {
        expressiveEffectsSpring(visibilityThreshold)
    } else {
        snap()
    }

    const val PRESS_SCALE_SUBTLE = 0.96f
    const val PRESS_SCALE_TILE = 0.94f
}

/**
 * Observes the Expressive Motion & Haptics user preference inside Compose.
 */
@Composable
fun rememberExpressiveMotionEnabled(): Boolean {
    val context = LocalContext.current
    ZXMotionPreferences.ensureLoaded(context)
    val enabled by ZXMotionPreferences.expressiveEnabled.collectAsState()
    return enabled
}

/**
 * Applies a subtle Material 3 Expressive press scale (default 0.96f) driven by an [InteractionSource].
 */
@Composable
fun Modifier.expressivePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = ZXMotionSpecs.PRESS_SCALE_SUBTLE,
    enabled: Boolean = rememberExpressiveMotionEnabled(),
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = if (enabled) ZXMotionSpecs.expressiveSpatialFastSpring() else snap(),
        label = "expressive_press_scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
