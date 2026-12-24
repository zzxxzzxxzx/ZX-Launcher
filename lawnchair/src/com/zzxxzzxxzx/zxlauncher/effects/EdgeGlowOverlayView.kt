package com.zzxxzzxxzx.zxlauncher.effects

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.Build
import android.util.AttributeSet
import android.view.RoundedCorner
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.annotation.Keep
import app.lawnchair.theme.color.tokens.ColorTokens
import com.android.launcher3.Insettable
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import kotlin.math.PI
import kotlin.math.sin

/**
 * True edge-to-edge, ultra-smooth Dual-Layer Bloom overlay for the 3 Edge Glow styles:
 * Ambient Bloom, Aurora Sweep, and Ripple Pulse.
 *
 * Enhancements:
 * - Seamless Lifecycle Envelope: 600ms Cubic Ease-In fade-in & 800ms Cubic Ease-Out fade-out.
 * - Aurora Sweep: C1-continuous periodic cosine-blended SweepGradient (zero 360° -> 0° seam).
 * - Ambient Bloom & Ripple Pulse: Dual-Layer Bloom (bright inner core + wide outer aura)
 *   with Organic Sine / Damped-Spring Wave modulation.
 * - Implements [Insettable] as a no-op so DragLayer never applies status/nav bar margins.
 * - Stays View.GONE with zero active animators when idle for zero battery drain.
 */
@Keep
class EdgeGlowOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs), Insettable {

    // Wide atmospheric outer bloom layer
    private val outerBloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isDither = true
        applyLightBlendMode(this, additive = false)
    }

    // Mid-spread diffusion layer
    private val midBloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isDither = true
        applyLightBlendMode(this, additive = false)
    }

    // Crisp luminous inner core layer (Dual-Layer Bloom core)
    private val innerCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isDither = true
        applyLightBlendMode(this, additive = true)
    }

    private val drawRect = RectF()
    private val borderPath = Path()
    private val shaderMatrix = Matrix()

    private var sweepGradient: SweepGradient? = null
    private var rippleGradient: RadialGradient? = null
    private var activeColors: IntArray = intArrayOf(Color.CYAN, Color.MAGENTA)
    private val hsvScratch = FloatArray(3)
    private var halfWidth: Float = 0f
    private var halfHeight: Float = 0f
    private var lastConfiguredStrokePx: Float = -1f
    private var lastWasTransparent: Boolean = true

    private var currentConfig: EdgeGlowConfig = EdgeGlowConfig()
    private var strokeWidthPx: Float = dpToPx(5f)
    private var progress: Float = 0f
    private var fadeAlpha: Float = 0f
    private var speedMultiplier: Float = 1.0f
    private var activeDurationMs: Long = 4000L

    private var animator: ValueAnimator? = null
    private var onGlowFinished: (() -> Unit)? = null

    init {
        isClickable = false
        isFocusable = false
        fitsSystemWindows = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        visibility = GONE
    }

    override fun setInsets(insets: Rect) {
        // Intentionally ignored so the overlay spans 100% edge-to-edge under status & nav bars.
    }

    fun playGlow(config: EdgeGlowConfig, onFinished: (() -> Unit)? = null) {
        stopGlow()
        val scale = ZXMotionSpecs.animatorDurationScale(context)
        if (scale <= 0f) {
            onFinished?.invoke()
            return
        }
        onGlowFinished = onFinished

        currentConfig = config
        activeColors = resolvePalette(config)
        strokeWidthPx = dpToPx(config.strokeWidthDp.coerceIn(2f, 12f))
        speedMultiplier = config.speedMultiplier.coerceIn(0.5f, 2.5f)
        activeDurationMs = ZXMotionSpecs.scaledDurationMs(
            config.durationMs.coerceIn(3000L, 5000L).toInt(),
            scale,
        ).toLong().coerceAtLeast(800L)
        lastWasTransparent = true

        setLayerType(LAYER_TYPE_HARDWARE, null)
        configurePaints()
        rebuildGeometryAndShaders(width, height)
        applyStyleShaders()
        visibility = VISIBLE

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = activeDurationMs
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                progress = t
                val nextAlpha = EdgeGlowMath.lifecycleEnvelopeAlpha(t, activeDurationMs)
                fadeAlpha = nextAlpha
                val isTransparent = nextAlpha <= 0.003f
                if (!isTransparent || !lastWasTransparent) {
                    lastWasTransparent = isTransparent
                    invalidate()
                }
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    private var handled = false

                    private fun finishGlow() {
                        if (handled) return
                        handled = true
                        fadeAlpha = 0f
                        visibility = GONE
                        setLayerType(LAYER_TYPE_NONE, null)
                        animator = null
                        val callback = onGlowFinished
                        onGlowFinished = null
                        callback?.invoke()
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        finishGlow()
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        finishGlow()
                    }
                },
            )
            start()
        }
    }

    fun stopGlow() {
        onGlowFinished = null
        animator?.cancel()
        animator = null
        fadeAlpha = 0f
        progress = 0f
        visibility = GONE
        setLayerType(LAYER_TYPE_NONE, null)
    }

    override fun onDetachedFromWindow() {
        stopGlow()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildGeometryAndShaders(w, h)
    }

    override fun onApplyWindowInsets(insets: android.view.WindowInsets): android.view.WindowInsets {
        if (width > 0 && height > 0) {
            rebuildGeometryAndShaders(width, height, insets)
        }
        return super.onApplyWindowInsets(insets)
    }

    override fun onDraw(canvas: Canvas) {
        if (visibility != VISIBLE || fadeAlpha <= 0.003f || width <= 0 || height <= 0) return

        when (currentConfig.style) {
            EdgeGlowStyle.AMBIENT_BLOOM -> drawAmbientBloom(canvas)
            EdgeGlowStyle.AURORA_SWEEP -> drawAuroraSweep(canvas)
            EdgeGlowStyle.RIPPLE_PULSE -> drawRipplePulse(canvas)
        }
    }

    /**
     * Style 1: Ambient Bloom
     * Dual-Layer Bloom (wide atmospheric outer aura + crisp luminous inner core)
     * with Organic Harmonic Sine Wave breathing and seamless periodic color drift.
     */
    private fun drawAmbientBloom(canvas: Canvas) {
        val shader = sweepGradient ?: return
        val driftAngle = (progress * 180f * speedMultiplier) % 360f
        shaderMatrix.setRotate(driftAngle, halfWidth, halfHeight)
        shader.setLocalMatrix(shaderMatrix)

        val breath = EdgeGlowMath.organicBreathWave(progress * speedMultiplier * 1.35f)
        val outerAlpha = (fadeAlpha * breath * 120f).toInt().coerceIn(0, 255)
        val midAlpha = (fadeAlpha * breath * 145f).toInt().coerceIn(0, 255)
        val coreAlpha = (fadeAlpha * (0.78f + 0.22f * breath) * 165f).toInt().coerceIn(0, 255)

        outerBloomPaint.alpha = outerAlpha
        midBloomPaint.alpha = midAlpha
        innerCorePaint.alpha = coreAlpha

        canvas.drawPath(borderPath, outerBloomPaint)
        canvas.drawPath(borderPath, midBloomPaint)
        canvas.drawPath(borderPath, innerCorePaint)
    }

    /**
     * Style 2: Aurora Sweep
     * Uses C1-continuous periodic cosine-blended SweepGradient so the 360° -> 0° wrap
     * is completely invisible at any rotation speed, paired with subtle organic shimmer.
     */
    private fun drawAuroraSweep(canvas: Canvas) {
        val shader = sweepGradient ?: return
        val angle = (progress * 360f * 1.75f * speedMultiplier) % 360f
        shaderMatrix.setRotate(angle, halfWidth, halfHeight)
        shader.setLocalMatrix(shaderMatrix)

        val shimmer = 0.86f + 0.14f * EdgeGlowMath.organicBreathWave(progress * speedMultiplier * 1.8f)

        outerBloomPaint.alpha = (fadeAlpha * shimmer * 135f).toInt().coerceIn(0, 255)
        midBloomPaint.alpha = (fadeAlpha * shimmer * 168f).toInt().coerceIn(0, 255)
        innerCorePaint.alpha = (fadeAlpha * shimmer * 190f).toInt().coerceIn(0, 255)

        canvas.drawPath(borderPath, outerBloomPaint)
        canvas.drawPath(borderPath, midBloomPaint)
        canvas.drawPath(borderPath, innerCorePaint)
    }

    /**
     * Style 3: Ripple Pulse
     * Dual-Layer Concentric Bloom (primary damped-spring wave + trailing harmonic echo)
     * washing evenly across all 4 edges & hardware rounded corners.
     */
    private fun drawRipplePulse(canvas: Canvas) {
        val rippleShader = rippleGradient ?: return
        val w = width.toFloat()
        val h = height.toFloat()

        // Primary damped-spring ripple wave
        val primaryCycle = (progress * 1.85f * speedMultiplier) % 1f
        drawSingleRippleWave(
            canvas = canvas,
            rippleShader = rippleShader,
            w = w,
            h = h,
            cycle = primaryCycle,
            intensityScale = 1.0f,
        )

        // Secondary trailing harmonic echo (phase-shifted by 0.45 for organic continuity)
        val echoCycle = (primaryCycle + 0.55f) % 1f
        drawSingleRippleWave(
            canvas = canvas,
            rippleShader = rippleShader,
            w = w,
            h = h,
            cycle = echoCycle,
            intensityScale = 0.52f,
        )
    }

    private fun drawSingleRippleWave(
        canvas: Canvas,
        rippleShader: RadialGradient,
        w: Float,
        h: Float,
        cycle: Float,
        intensityScale: Float,
    ) {
        val eased = EdgeGlowMath.dampedSpringExpand(cycle)
        val pulseAlpha = sin(cycle * PI).toFloat().coerceIn(0f, 1f)
        val effectiveAlpha = fadeAlpha * pulseAlpha * intensityScale
        if (effectiveAlpha <= 0.01f) return

        val scale = 0.78f + 0.72f * eased
        shaderMatrix.setScale((halfWidth * scale).coerceAtLeast(16f), (halfHeight * scale).coerceAtLeast(16f))
        shaderMatrix.postTranslate(halfWidth, halfHeight)
        rippleShader.setLocalMatrix(shaderMatrix)

        outerBloomPaint.alpha = (effectiveAlpha * 145f).toInt().coerceIn(0, 255)
        midBloomPaint.alpha = (effectiveAlpha * 175f).toInt().coerceIn(0, 255)
        innerCorePaint.alpha = (effectiveAlpha * 205f).toInt().coerceIn(0, 255)

        canvas.drawPath(borderPath, outerBloomPaint)
        canvas.drawPath(borderPath, midBloomPaint)
        canvas.drawPath(borderPath, innerCorePaint)
    }

    private fun configurePaints() {
        if (lastConfiguredStrokePx == strokeWidthPx) return
        lastConfiguredStrokePx = strokeWidthPx

        val outerBlur = (strokeWidthPx * 4.5f).coerceAtLeast(dpToPx(16f))
        val midBlur = (strokeWidthPx * 2.2f).coerceAtLeast(dpToPx(8f))
        val innerBlur = (strokeWidthPx * 0.85f).coerceAtLeast(dpToPx(2.8f))

        outerBloomPaint.strokeWidth = strokeWidthPx * 4.6f
        outerBloomPaint.maskFilter = BlurMaskFilter(outerBlur, BlurMaskFilter.Blur.NORMAL)

        midBloomPaint.strokeWidth = strokeWidthPx * 2.2f
        midBloomPaint.maskFilter = BlurMaskFilter(midBlur, BlurMaskFilter.Blur.NORMAL)

        innerCorePaint.strokeWidth = strokeWidthPx * 0.85f
        innerCorePaint.maskFilter = BlurMaskFilter(innerBlur, BlurMaskFilter.Blur.NORMAL)
    }

    private fun applyStyleShaders() {
        val shader: Shader? = when (currentConfig.style) {
            EdgeGlowStyle.RIPPLE_PULSE -> rippleGradient
            EdgeGlowStyle.AMBIENT_BLOOM, EdgeGlowStyle.AURORA_SWEEP -> sweepGradient
        }
        outerBloomPaint.shader = shader
        midBloomPaint.shader = shader
        innerCorePaint.shader = shader
    }

    private fun rebuildGeometryAndShaders(
        w: Int,
        h: Int,
        insets: android.view.WindowInsets? = rootWindowInsets,
    ) {
        if (w <= 0 || h <= 0) return

        halfWidth = w * 0.5f
        halfHeight = h * 0.5f

        // Flush to physical screen edges (0..w, 0..h) with exact 4-corner hardware radii
        val radii = resolveCornerRadiiPx(insets)
        drawRect.set(0f, 0f, w.toFloat(), h.toFloat())

        borderPath.reset()
        borderPath.addRoundRect(drawRect, radii, Path.Direction.CW)

        rebuildShaders(w.toFloat(), h.toFloat())
        applyStyleShaders()
    }

    private fun rebuildShaders(w: Float, h: Float) {
        val palette = if (activeColors.isEmpty()) intArrayOf(Color.CYAN, Color.MAGENTA) else activeColors
        val (ringColors, ringPositions) = EdgeGlowMath.buildPeriodicSweepRing(palette, sampleCount = 36)
        sweepGradient = SweepGradient(w / 2f, h / 2f, ringColors, ringPositions)

        val c0 = palette.first()
        val c1 = palette[palette.size / 2]
        val c2 = palette.last()
        rippleGradient = RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(
                Color.TRANSPARENT,
                EdgeGlowMath.withAlpha(c0, 0.28f),
                EdgeGlowMath.withAlpha(c1, 0.96f),
                EdgeGlowMath.withAlpha(c2, 0.78f),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.52f, 0.78f, 0.91f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private fun resolvePalette(config: EdgeGlowConfig): IntArray {
        return when (config.colorMode) {
            EdgeGlowColorMode.SYSTEM_DYNAMIC -> {
                val fallbackPrimary = runCatching {
                    ColorTokens.ColorAccent.resolveColor(context)
                }.getOrDefault(0xFF4285F4.toInt())

                val primary = runCatching {
                    ColorTokens.Accent1_300.resolveColor(context)
                }.getOrDefault(fallbackPrimary)

                val tertiary = runCatching {
                    ColorTokens.Accent3_100.resolveColor(context)
                }.getOrDefault(shiftHue(primary))

                intArrayOf(primary, tertiary)
            }
            EdgeGlowColorMode.PRESET -> {
                config.colorPreset.colors.toIntArray()
            }
            EdgeGlowColorMode.CUSTOM_SOLID -> {
                intArrayOf(config.customSolidColor or 0xFF000000.toInt())
            }
            EdgeGlowColorMode.CUSTOM_GRADIENT -> {
                val list = config.customGradientColors.map { it or 0xFF000000.toInt() }
                when {
                    list.isEmpty() -> intArrayOf(0xFF00E5FF.toInt(), 0xFFD500F9.toInt())
                    list.size == 1 -> intArrayOf(list[0], shiftHue(list[0]))
                    else -> list.take(3).toIntArray()
                }
            }
        }
    }

    private fun resolveCornerRadiiPx(insets: android.view.WindowInsets? = rootWindowInsets): FloatArray {
        val fallback = dpToPx(28f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && insets != null) {
            return runCatching {
                val tl = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat() ?: 0f
                val tr = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius?.toFloat() ?: tl
                val br = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius?.toFloat() ?: tl
                val bl = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius?.toFloat() ?: br
                floatArrayOf(tl, tl, tr, tr, br, br, bl, bl)
            }.getOrElse {
                floatArrayOf(fallback, fallback, fallback, fallback, fallback, fallback, fallback, fallback)
            }
        }
        return floatArrayOf(fallback, fallback, fallback, fallback, fallback, fallback, fallback, fallback)
    }

    private fun shiftHue(color: Int): Int {
        Color.colorToHSV(color, hsvScratch)
        hsvScratch[0] = (hsvScratch[0] + 60f) % 360f
        return Color.HSVToColor(hsvScratch)
    }

    private fun applyLightBlendMode(paint: Paint, additive: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            paint.blendMode = if (additive) BlendMode.PLUS else BlendMode.SCREEN
        } else {
            paint.xfermode = PorterDuffXfermode(
                if (additive) PorterDuff.Mode.ADD else PorterDuff.Mode.SCREEN,
            )
        }
    }

    private fun dpToPx(dp: Float): Float = dp * resources.displayMetrics.density
}
