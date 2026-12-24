package com.zzxxzzxxzx.zxlauncher.ui.motion

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unified Material 3 Expressive motion physics tokens and composable animation primitives
 * for ZX Launcher.
 *
 * Token taxonomy (Material 3 Expressive Motion Scheme):
 * - **Spatial Springs** (`FastSpatial`, `DefaultSpatial`, `SlowSpatial`, `ExpressivePop`):
 *   organic spring physics with subtle expressive overshoot for movement, scaling, shape morphing,
 *   cards, panels, sheets, navigation, and staggered entrances.
 * - **Effects Springs** (`FastEffects`, `DefaultEffects`, `SlowEffects`):
 *   critically damped (`dampingRatio = 1.0f`, zero overshoot) for color, opacity, scrims,
 *   and elevation shifts.
 *
 * All helpers honor both the user's Expressive Motion preference and Android's system
 * [Settings.Global.ANIMATOR_DURATION_SCALE] (Developer Options / Accessibility "Remove animations").
 */
@Keep
object ZXMotionSpecs {

    // ── Material 3 Expressive Spring Constants ────────────────────────────────
    const val FAST_SPATIAL_DAMPING = 0.72f
    const val FAST_SPATIAL_STIFFNESS = 800f

    const val DEFAULT_SPATIAL_DAMPING = 0.76f
    const val DEFAULT_SPATIAL_STIFFNESS = 380f

    const val SLOW_SPATIAL_DAMPING = 0.80f
    const val SLOW_SPATIAL_STIFFNESS = 200f

    const val EXPRESSIVE_POP_DAMPING = 0.56f
    const val EXPRESSIVE_POP_STIFFNESS = 620f

    const val FAST_EFFECTS_DAMPING = 1.0f
    const val FAST_EFFECTS_STIFFNESS = 1400f

    const val DEFAULT_EFFECTS_DAMPING = 1.0f
    const val DEFAULT_EFFECTS_STIFFNESS = 800f

    const val SLOW_EFFECTS_DAMPING = 1.0f
    const val SLOW_EFFECTS_STIFFNESS = 380f

    const val PRESS_SCALE_SUBTLE = 0.97f
    const val PRESS_SCALE_CARD = 0.96f
    const val PRESS_SCALE_TILE = 0.94f
    const val PRESS_SCALE_ICON = 0.90f

    /** Standard Shared-Axis X horizontal travel fraction (14% of screen width). */
    const val SHARED_AXIS_X_SLIDE_FRACTION = 0.14f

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

    /** Lively bouncy spring for icons, badges, checkmarks, chips, and tactile pops. */
    fun <T> expressivePop(
        visibilityThreshold: T? = null,
        durationScale: Float = 1f,
    ): SpringSpec<T> = spring(
        dampingRatio = EXPRESSIVE_POP_DAMPING,
        stiffness = scaledStiffness(EXPRESSIVE_POP_STIFFNESS, durationScale),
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

    fun <T> slowEffects(
        visibilityThreshold: T? = null,
        durationScale: Float = 1f,
    ): SpringSpec<T> = spring(
        dampingRatio = SLOW_EFFECTS_DAMPING,
        stiffness = scaledStiffness(SLOW_EFFECTS_STIFFNESS, durationScale),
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

    fun <T> expressivePopSpec(
        enabled: Boolean,
        durationScale: Float = 1f,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (enabled && durationScale > 0f) {
        expressivePop(visibilityThreshold, durationScale)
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
    ): SpringSpec<T> = spring(
        dampingRatio = 0.70f,
        stiffness = scaledStiffness(420f, durationScale),
        visibilityThreshold = visibilityThreshold,
    )

    /** High-energy bouncy spring for horizontal wrong-PIN shake feedback. */
    fun expressiveShakeSpring(): SpringSpec<Float> = spring(
        dampingRatio = 0.30f,
        stiffness = 1450f,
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

    // ── Material 3 Expressive Transitions for Settings NavHost & Content ──────

    /**
     * Material 3 Expressive Shared-Axis X enter transition:
     * Spring-driven horizontal glide + subtle depth scale-in (0.96 -> 1.0) + frame-synced fade.
     * Automatically collapses to [EnterTransition.None] when [durationScale] <= 0f.
     */
    fun sharedAxisXEnter(
        forward: Boolean,
        durationScale: Float = 1f,
    ): EnterTransition {
        if (durationScale <= 0f) return EnterTransition.None
        val fadeDuration = scaledDurationMs(220, durationScale)
        val fadeDelay = scaledDurationMs(45, durationScale)
        return slideInHorizontally(
            animationSpec = defaultSpatial(
                visibilityThreshold = IntOffset(1, 1),
                durationScale = durationScale,
            ),
            initialOffsetX = { fullWidth ->
                val distance = (fullWidth * SHARED_AXIS_X_SLIDE_FRACTION).roundToInt()
                if (forward) distance else -distance
            },
        ) + scaleIn(
            initialScale = if (forward) 0.96f else 0.97f,
            transformOrigin = TransformOrigin(if (forward) 0.8f else 0.2f, 0.5f),
            animationSpec = defaultSpatial(visibilityThreshold = 0.002f, durationScale = durationScale),
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = fadeDuration,
                delayMillis = fadeDelay,
                easing = FastOutSlowInEasing,
            ),
        )
    }

    /**
     * Material 3 Expressive Shared-Axis X exit transition:
     * Spring-driven horizontal glide + subtle depth recede (1.0 -> 0.96) + crisp fade.
     * Automatically collapses to [ExitTransition.None] when [durationScale] <= 0f.
     */
    fun sharedAxisXExit(
        forward: Boolean,
        durationScale: Float = 1f,
    ): ExitTransition {
        if (durationScale <= 0f) return ExitTransition.None
        val fadeDuration = scaledDurationMs(135, durationScale)
        return slideOutHorizontally(
            animationSpec = fastSpatial(
                visibilityThreshold = IntOffset(1, 1),
                durationScale = durationScale,
            ),
            targetOffsetX = { fullWidth ->
                val distance = (fullWidth * SHARED_AXIS_X_SLIDE_FRACTION).roundToInt()
                if (forward) -distance else distance
            },
        ) + scaleOut(
            targetScale = if (forward) 0.96f else 0.97f,
            transformOrigin = TransformOrigin(if (forward) 0.2f else 0.8f, 0.5f),
            animationSpec = fastEffects(visibilityThreshold = 0.002f, durationScale = durationScale),
        ) + fadeOut(
            animationSpec = tween(durationMillis = fadeDuration, easing = FastOutSlowInEasing),
        )
    }

    /**
     * Expressive vertical rolling content transform for live value pills, counters, and badges.
     */
    fun rollingTextTransform(
        enabled: Boolean,
        durationScale: Float = 1f,
    ): ContentTransform {
        if (!enabled || durationScale <= 0f) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        val enter = slideInVertically(
            animationSpec = fastSpatial(
                visibilityThreshold = IntOffset(1, 1),
                durationScale = durationScale,
            ),
            initialOffsetY = { it / 2 },
        ) + fadeIn(
            animationSpec = fastEffects(durationScale = durationScale),
        )
        val exit = slideOutVertically(
            animationSpec = fastEffects(
                visibilityThreshold = IntOffset(1, 1),
                durationScale = durationScale,
            ),
            targetOffsetY = { -it / 2 },
        ) + fadeOut(
            animationSpec = fastEffects(durationScale = durationScale),
        )
        return enter togetherWith exit
    }

    /**
     * Expressive directional horizontal slide + subtle scale transform for tabbed views.
     */
    fun expressiveTabTransform(
        forward: Boolean,
        enabled: Boolean,
        durationScale: Float = 1f,
    ): ContentTransform {
        if (!enabled || durationScale <= 0f) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        val dir = if (forward) 1 else -1
        val enter = slideInHorizontally(
            animationSpec = defaultSpatial(
                visibilityThreshold = IntOffset(1, 1),
                durationScale = durationScale,
            ),
            initialOffsetX = { (it * 0.14f * dir).roundToInt() },
        ) + fadeIn(
            animationSpec = fastEffects(durationScale = durationScale),
        ) + scaleIn(
            initialScale = 0.97f,
            animationSpec = defaultSpatial(visibilityThreshold = 0.002f, durationScale = durationScale),
        )
        val exit = slideOutHorizontally(
            animationSpec = fastSpatial(
                visibilityThreshold = IntOffset(1, 1),
                durationScale = durationScale,
            ),
            targetOffsetX = { (-it * 0.10f * dir).roundToInt() },
        ) + fadeOut(
            animationSpec = fastEffects(visibilityThreshold = 0.002f, durationScale = durationScale),
        )
        return enter togetherWith exit
    }

    /**
     * Expressive pop-in/out transform for state changes (loading -> content, status icons, cards).
     */
    fun expressiveScaleFadeTransform(
        enabled: Boolean,
        durationScale: Float = 1f,
    ): ContentTransform {
        if (!enabled || durationScale <= 0f) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        return (scaleIn(
            initialScale = 0.93f,
            animationSpec = defaultSpatial(visibilityThreshold = 0.002f, durationScale = durationScale),
        ) + fadeIn(
            animationSpec = fastEffects(visibilityThreshold = 0.002f, durationScale = durationScale),
        )) togetherWith (scaleOut(
            targetScale = 0.96f,
            animationSpec = fastEffects(visibilityThreshold = 0.002f, durationScale = durationScale),
        ) + fadeOut(
            animationSpec = fastEffects(visibilityThreshold = 0.002f, durationScale = durationScale),
        ))
    }
}

/**
 * Process-wide singleton holding a single [ContentObserver] for
 * [Settings.Global.ANIMATOR_DURATION_SCALE] so Compose components share one observer.
 */
private object AnimatorDurationScaleMonitor {
    private val _scale = MutableStateFlow(1f)
    val scale: StateFlow<Float> = _scale

    @Volatile
    private var registered = false

    fun ensureRegistered(context: Context) {
        if (registered) return
        synchronized(this) {
            if (registered) return
            val appContext = context.applicationContext
            _scale.value = ZXMotionSpecs.animatorDurationScale(appContext)
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    _scale.value = ZXMotionSpecs.animatorDurationScale(appContext)
                }
            }
            val ok = runCatching {
                appContext.contentResolver.registerContentObserver(
                    Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                    false,
                    observer,
                )
                true
            }.getOrDefault(false)
            registered = ok
        }
    }
}

/**
 * Observes Android's [Settings.Global.ANIMATOR_DURATION_SCALE] reactively in Compose.
 */
@Composable
fun rememberAnimatorDurationScale(): Float {
    val context = LocalContext.current
    AnimatorDurationScaleMonitor.ensureRegistered(context)
    val scale by AnimatorDurationScaleMonitor.scale.collectAsStateWithLifecycle()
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
    val prefEnabled by ZXMotionPreferences.expressiveEnabled.collectAsStateWithLifecycle()
    val durationScale = rememberAnimatorDurationScale()
    return prefEnabled && durationScale > 0f
}

/**
 * Applies a tactile Material 3 Expressive press scale (default `0.97f` with bouncy `FastSpatial`
 * release spring) driven by an [InteractionSource].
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
    if (!motionEnabled || durationScale <= 0f) return@composed this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = if (isPressed) {
            ZXMotionSpecs.fastEffects(
                visibilityThreshold = 0.002f,
                durationScale = durationScale,
            )
        } else {
            ZXMotionSpecs.expressivePop(
                visibilityThreshold = 0.002f,
                durationScale = durationScale,
            )
        },
        label = "expressive_press_scale",
    )
    this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Applies Material 3 Expressive press shape morphing + tactile press scale in a single
 * draw-phase [graphicsLayer] block so pressing never triggers recomposition or per-frame
 * modifier allocations.
 */
fun Modifier.expressivePressMorph(
    interactionSource: InteractionSource,
    restingRadius: Dp = 24.dp,
    pressedRadius: Dp = 14.dp,
    pressedScale: Float = ZXMotionSpecs.PRESS_SCALE_SUBTLE,
    enabled: Boolean? = null,
): Modifier = composed {
    val motionEnabled = enabled ?: rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    if (!motionEnabled || durationScale <= 0f) {
        return@composed this.clip(RoundedCornerShape(restingRadius))
    }
    val density = LocalDensity.current
    val restingRadiusPx = with(density) { restingRadius.toPx() }
    val pressedRadiusPx = with(density) { pressedRadius.toPx() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = if (isPressed) {
            ZXMotionSpecs.fastEffects(
                visibilityThreshold = 0.002f,
                durationScale = durationScale,
            )
        } else {
            ZXMotionSpecs.expressivePop(
                visibilityThreshold = 0.002f,
                durationScale = durationScale,
            )
        },
        label = "expressive_press_morph_scale",
    )
    val cornerPxState = animateFloatAsState(
        targetValue = if (isPressed) pressedRadiusPx else restingRadiusPx,
        animationSpec = ZXMotionSpecs.fastSpatial(
            visibilityThreshold = 0.25f,
            durationScale = durationScale,
        ),
        label = "expressive_press_morph_radius_px",
    )
    this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
        shape = RoundedCornerShape(cornerPxState.value)
        clip = true
    }
}

/**
 * Staggered Material 3 Expressive entrance animation (spring slide-up + subtle scale-in + fade-in).
 * Runs once per composition key and reads animated values inside [graphicsLayer] for 60/120fps
 * zero-recomposition frame updates.
 */
fun Modifier.expressiveEntrance(
    index: Int = 0,
    staggerDelayMs: Long = 32L,
    slideDistanceDp: Dp = 18.dp,
    initialScale: Float = 0.96f,
    key: Any = Unit,
): Modifier = composed {
    val motionEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val density = LocalDensity.current
    val slidePx = with(density) { slideDistanceDp.toPx() }

    val progress = remember(key) { Animatable(if (motionEnabled) 0f else 1f) }
    val alphaAnim = remember(key) { Animatable(if (motionEnabled) 0f else 1f) }

    LaunchedEffect(key, motionEnabled) {
        if (!motionEnabled || durationScale <= 0f) {
            progress.snapTo(1f)
            alphaAnim.snapTo(1f)
            return@LaunchedEffect
        }
        val cappedIndex = index.coerceIn(0, 10)
        val scaledDelay = ZXMotionSpecs.scaledDurationMs(
            (cappedIndex * staggerDelayMs).toInt(),
            durationScale,
        ).toLong()
        if (scaledDelay > 0L) delay(scaledDelay)
        launch {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = ZXMotionSpecs.defaultSpatial(durationScale = durationScale),
            )
        }
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = ZXMotionSpecs.fastEffects(durationScale = durationScale),
            )
        }
    }

    this.graphicsLayer {
        val p = progress.value
        val s = initialScale + (1f - initialScale) * p
        scaleX = s
        scaleY = s
        translationY = slidePx * (1f - p)
        alpha = alphaAnim.value.coerceIn(0f, 1f)
    }
}

/**
 * Gentle ambient Material 3 Expressive breathing animation for hero icons, empty states,
 * and focal badges. Automatically pauses when Expressive Motion or system animations are off.
 */
fun Modifier.expressiveBreathe(
    minScale: Float = 0.985f,
    maxScale: Float = 1.035f,
    durationMs: Int = 2600,
    enabled: Boolean? = null,
): Modifier = composed {
    val motionEnabled = enabled ?: rememberExpressiveMotionEnabled()
    val isPowerSaving by SmartBatterySaverManager.isSavingActive.collectAsStateWithLifecycle()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (!motionEnabled || isPowerSaving || !lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
        return@composed this
    }

    val infiniteTransition = rememberInfiniteTransition(label = "expressive_breathe")
    val scaleState = infiniteTransition.animateFloat(
        initialValue = minScale,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "expressive_breathe_scale",
    )
    this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Subtle directional nudge (e.g. chevron moving slightly right or back arrow nudging left on press).
 */
fun Modifier.expressivePressNudge(
    interactionSource: InteractionSource,
    nudgeX: Dp = 3.dp,
    enabled: Boolean? = null,
): Modifier = composed {
    val motionEnabled = enabled ?: rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    if (!motionEnabled || durationScale <= 0f) return@composed this
    val isPressed by interactionSource.collectIsPressedAsState()
    val density = LocalDensity.current
    val targetPx = if (isPressed) with(density) { nudgeX.toPx() } else 0f
    val offsetXState = animateFloatAsState(
        targetValue = targetPx,
        animationSpec = ZXMotionSpecs.fastSpatial(
            visibilityThreshold = 0.25f,
            durationScale = durationScale,
        ),
        label = "expressive_press_nudge",
    )
    this.graphicsLayer {
        translationX = offsetXState.value
    }
}

/**
 * Expressive AnimatedContent wrapper for short rolling values (numbers, percentages, badges).
 */
@Keep
@Composable
fun ExpressiveRollingValue(
    text: String,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    val motionEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = {
            ZXMotionSpecs.rollingTextTransform(
                enabled = motionEnabled,
                durationScale = durationScale,
            )
        },
        label = "expressive_rolling_value",
    ) { target ->
        content(target)
    }
}
