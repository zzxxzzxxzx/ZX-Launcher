package com.zzxxzzxxzx.zxlauncher.ui.motion

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.annotation.Keep
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

/**
 * Unified Material 3 Expressive motion physics tokens for ZX Launcher.
 *
 * Token taxonomy:
 * - **Spatial Springs** (`FastSpatial`, `DefaultSpatial`, `SlowSpatial`): physical movement,
 *   scaling, panels, sheets, and shared-axis transitions.
 * - **Effects Springs** (`FastEffects`, `DefaultEffects`): critically damped (`dampingRatio = 1.0f`,
 *   zero overshoot) for color, opacity, scrims, switches, icons, and press feedback.
 *
 * All helpers honor both the user's Expressive Motion preference and Android's system
 * [Settings.Global.ANIMATOR_DURATION_SCALE] (Developer Options / Accessibility "Remove animations").
 */
@Keep
object ZXMotionSpecs {

    // ── Material 3 Expressive Spring Constants ────────────────────────────────
    const val FAST_SPATIAL_DAMPING = 0.85f
    const val FAST_SPATIAL_STIFFNESS = 800f

    const val DEFAULT_SPATIAL_DAMPING = 0.85f
    const val DEFAULT_SPATIAL_STIFFNESS = 380f

    const val SLOW_SPATIAL_DAMPING = 0.88f
    const val SLOW_SPATIAL_STIFFNESS = 200f

    const val FAST_EFFECTS_DAMPING = 1.0f
    const val FAST_EFFECTS_STIFFNESS = 1400f

    const val DEFAULT_EFFECTS_DAMPING = 1.0f
    const val DEFAULT_EFFECTS_STIFFNESS = 800f

    const val PRESS_SCALE_SUBTLE = 0.97f
    const val PRESS_SCALE_TILE = 0.95f

    /** Standard Shared-Axis X horizontal travel fraction (12% of screen width). */
    const val SHARED_AXIS_X_SLIDE_FRACTION = 0.12f

    // ── System Animator Duration Scale ────────────────────────────────────────

    /**
     * Reads [Settings.Global.ANIMATOR_DURATION_SCALE] safely.
     * Returns `1f` if unavailable; `0f` means system animations are disabled.
     */
    @JvmStatic
    fun animatorDurationScale(context: Context): Float = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ).coerceIn(0f, 10f)
    }.getOrDefault(1f)

    @JvmStatic
    fun isSystemMotionEnabled(context: Context): Boolean = animatorDurationScale(context) > 0f

    /**
     * Scales a base duration in milliseconds by [durationScale].
     * Returns `0` when [durationScale] <= 0f.
     */
    @JvmStatic
    fun scaledDurationMs(baseDurationMs: Int, durationScale: Float = 1f): Int {
        if (durationScale <= 0f) return 0
        return (baseDurationMs * durationScale).roundToInt().coerceAtLeast(1)
    }

    /**
     * Scales a spring's stiffness so its natural period scales linearly with [durationScale].
     * Since T ∝ 1 / sqrt(k), scaling duration by `s` corresponds to k' = k / s^2.
     */
    private fun scaledStiffness(baseStiffness: Float, durationScale: Float): Float {
        if (durationScale <= 0f || durationScale == 1f) return baseStiffness
        val clamped = durationScale.coerceIn(0.15f, 5f)
        return (baseStiffness / (clamped * clamped)).coerceIn(30f, 10_000f)
    }

    // ── Spatial Springs ───────────────────────────────────────────────────────

    fun <T> fastSpatial(
        visibilityThreshold: T? = null,
        durationScale: Float = 1f,
    ): SpringSpec<T> = spring(
        dampingRatio = FAST_SPATIAL_DAMPING,
        stiffness = scaledStiffness(FAST_SPATIAL_STIFFNESS, durationScale),
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> defaultSpatial(
        visibilityThreshold: T? = null,
        durationScale: Float = 1f,
    ): SpringSpec<T> = spring(
        dampingRatio = DEFAULT_SPATIAL_DAMPING,
        stiffness = scaledStiffness(DEFAULT_SPATIAL_STIFFNESS, durationScale),
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> slowSpatial(
        visibilityThreshold: T? = null,
        durationScale: Float = 1f,
    ): SpringSpec<T> = spring(
        dampingRatio = SLOW_SPATIAL_DAMPING,
        stiffness = scaledStiffness(SLOW_SPATIAL_STIFFNESS, durationScale),
        visibilityThreshold = visibilityThreshold,
    )

    // ── Effects Springs (No Overshoot) ────────────────────────────────────────

    fun <T> fastEffects(
        visibilityThreshold: T? = null,
        durationScale: Float = 1f,
    ): SpringSpec<T> = spring(
        dampingRatio = FAST_EFFECTS_DAMPING,
        stiffness = scaledStiffness(FAST_EFFECTS_STIFFNESS, durationScale),
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> defaultEffects(
        visibilityThreshold: T? = null,
        durationScale: Float = 1f,
    ): SpringSpec<T> = spring(
        dampingRatio = DEFAULT_EFFECTS_DAMPING,
        stiffness = scaledStiffness(DEFAULT_EFFECTS_STIFFNESS, durationScale),
        visibilityThreshold = visibilityThreshold,
    )

    // ── Finite Spec Helpers (Respect enabled & durationScale) ─────────────────

    fun <T> fastSpatialSpec(
        enabled: Boolean,
        durationScale: Float = 1f,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled && durationScale > 0f) {
        fastSpatial(visibilityThreshold, durationScale)
    } else {
        snap()
    }

    fun <T> defaultSpatialSpec(
        enabled: Boolean,
        durationScale: Float = 1f,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled && durationScale > 0f) {
        defaultSpatial(visibilityThreshold, durationScale)
    } else {
        snap()
    }

    fun <T> slowSpatialSpec(
        enabled: Boolean,
        durationScale: Float = 1f,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled && durationScale > 0f) {
        slowSpatial(visibilityThreshold, durationScale)
    } else {
        snap()
    }

    fun <T> fastEffectsSpec(
        enabled: Boolean,
        durationScale: Float = 1f,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled && durationScale > 0f) {
        fastEffects(visibilityThreshold, durationScale)
    } else {
        snap()
    }

    fun <T> defaultEffectsSpec(
        enabled: Boolean,
        durationScale: Float = 1f,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled && durationScale > 0f) {
        defaultEffects(visibilityThreshold, durationScale)
    } else {
        snap()
    }

    // ── Legacy-Compatible Aliases (Delegated to M3 Expressive Tokens) ─────────

    /** Primary Material 3 Expressive spatial spring for sheets, panels, and pill indicators. */
    fun <T> expressiveSpatialSpring(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = defaultSpatial(visibilityThreshold)

    /** Snappier expressive spatial spring for quick transitions. */
    fun <T> expressiveSpatialFastSpring(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = fastSpatial(visibilityThreshold)

    /** Critically damped spring for colors, elevation, and opacity (zero overshoot). */
    fun <T> expressiveEffectsSpring(
        visibilityThreshold: T? = null,
    ): SpringSpec<T> = defaultEffects(visibilityThreshold)

    /** Dedicated spring spec for App Drawer Custom Tab pill indicator transitions. */
    fun <T> tabPillSpring(
        visibilityThreshold: T? = null,
        durationScale: Float = 1f,
    ): SpringSpec<T> = defaultSpatial(visibilityThreshold, durationScale)

    /** High-energy bouncy spring for horizontal wrong-PIN shake feedback. */
    fun expressiveShakeSpring(): SpringSpec<Float> = spring(
        dampingRatio = 0.32f,
        stiffness = 1400f,
    )

    /** Returns an expressive spatial spring when enabled, or instant snap when disabled. */
    fun <T> spatialSpec(
        enabled: Boolean,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = defaultSpatialSpec(enabled, visibilityThreshold = visibilityThreshold)

    /** Returns an expressive effects spring when enabled, or instant snap when disabled. */
    fun <T> effectsSpec(
        enabled: Boolean,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = defaultEffectsSpec(enabled, visibilityThreshold = visibilityThreshold)

    // ── Material Shared-Axis X Transitions for Settings NavHost ───────────────

    /**
     * Material 3 Shared-Axis X enter transition (12% horizontal travel + frame-synced fade).
     * Automatically collapses to [EnterTransition.None] when [durationScale] <= 0f.
     */
    fun sharedAxisXEnter(
        forward: Boolean,
        durationScale: Float = 1f,
    ): EnterTransition {
        if (durationScale <= 0f) return EnterTransition.None
        val slideDuration = scaledDurationMs(300, durationScale)
        val fadeDuration = scaledDurationMs(210, durationScale)
        val fadeDelay = scaledDurationMs(75, durationScale)
        return slideInHorizontally(
            animationSpec = tween(durationMillis = slideDuration, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth ->
                val distance = (fullWidth * SHARED_AXIS_X_SLIDE_FRACTION).roundToInt()
                if (forward) distance else -distance
            },
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = fadeDuration,
                delayMillis = fadeDelay,
                easing = FastOutSlowInEasing,
            ),
        )
    }

    /**
     * Material 3 Shared-Axis X exit transition (12% horizontal travel + frame-synced fade).
     * Automatically collapses to [ExitTransition.None] when [durationScale] <= 0f.
     */
    fun sharedAxisXExit(
        forward: Boolean,
        durationScale: Float = 1f,
    ): ExitTransition {
        if (durationScale <= 0f) return ExitTransition.None
        val slideDuration = scaledDurationMs(300, durationScale)
        val fadeDuration = scaledDurationMs(120, durationScale)
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = slideDuration, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth ->
                val distance = (fullWidth * SHARED_AXIS_X_SLIDE_FRACTION).roundToInt()
                if (forward) -distance else distance
            },
        ) + fadeOut(
            animationSpec = tween(durationMillis = fadeDuration, easing = FastOutSlowInEasing),
        )
    }
}

/**
 * Observes Android's [Settings.Global.ANIMATOR_DURATION_SCALE] reactively in Compose.
 */
@Composable
fun rememberAnimatorDurationScale(): Float {
    val context = LocalContext.current
    var scale by remember(context) {
        mutableFloatStateOf(ZXMotionSpecs.animatorDurationScale(context))
    }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scale = ZXMotionSpecs.animatorDurationScale(context)
            }
        }
        val registered = runCatching {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer,
            )
            true
        }.getOrDefault(false)

        onDispose {
            if (registered) {
                runCatching { resolver.unregisterContentObserver(observer) }
            }
        }
    }

    return scale
}

/**
 * Observes the Expressive Motion & Haptics user preference combined with system
 * [Settings.Global.ANIMATOR_DURATION_SCALE] inside Compose.
 */
@Composable
fun rememberExpressiveMotionEnabled(): Boolean {
    val context = LocalContext.current
    ZXMotionPreferences.ensureLoaded(context)
    val prefEnabled by ZXMotionPreferences.expressiveEnabled.collectAsState()
    val durationScale = rememberAnimatorDurationScale()
    return prefEnabled && durationScale > 0f
}

/**
 * Applies a subtle Material 3 Expressive press scale (default `0.97f` with `FastEffects` spring)
 * driven by an [InteractionSource].
 *
 * Reads the animated scale strictly inside the [graphicsLayer] draw/layer phase so pressing
 * never triggers unnecessary recompositions.
 */
fun Modifier.expressivePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = ZXMotionSpecs.PRESS_SCALE_SUBTLE,
    enabled: Boolean? = null,
): Modifier = composed {
    val motionEnabled = enabled ?: rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && motionEnabled) pressedScale else 1f,
        animationSpec = ZXMotionSpecs.fastEffectsSpec(
            enabled = motionEnabled,
            durationScale = durationScale,
        ),
        label = "expressive_press_scale",
    )
    this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}
