package com.zzxxzzxxzx.zxlauncher.effects

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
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
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * True edge-to-edge, ultra-smooth Dual-Layer Bloom overlay for all 5 Edge Glow styles.
 *
 * Enhancements:
 * - Seamless Lifecycle Envelope: 600ms Cubic Ease-In fade-in & 800ms Cubic Ease-Out fade-out.
 * - Aurora Sweep: C1-continuous periodic cosine-blended SweepGradient (zero 360° -> 0° seam).
 * - Dual Comet Trail: Multi-stop Gaussian alpha falloff (0.0 -> 0.25 -> 0.85 -> 1.0 -> 0.85 -> 0.25 -> 0.0)
 *   with exact PathMeasure arc-length pacing across straight edges & physical 4-corner radii + head flare.
 * - Ambient Bloom, Horizon Glow & Ripple Pulse: Dual-Layer Bloom (bright inner core + wide outer aura)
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

    // Fill bloom paint for Horizon washes & Comet head flare
    private val fillBloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
        applyLightBlendMode(this, additive = false)
    }

    private val cometFlarePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
        applyLightBlendMode(this, additive = true)
    }

    private val drawRect = RectF()
    private val borderPath = Path()
    private val topStartPath = Path()
    private val cometSegmentPath = Path()
    private val pathMeasure = PathMeasure()
    private val shaderMatrix = Matrix()
    private val posTanPoint = FloatArray(2)
    private val posTanSlope = FloatArray(2)

    private var sweepGradient: SweepGradient? = null
    private var topHorizonShader: LinearGradient? = null
    private var bottomHorizonShader: LinearGradient? = null
    private var rippleGradient: RadialGradient? = null
    private var cometFlareShader: RadialGradient? = null
    private var cachedTopPathLength: Float = 0f
    private var activeColors: IntArray = intArrayOf(Color.CYAN, Color.MAGENTA)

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
        onGlowFinished = onFinished

        currentConfig = config
        activeColors = resolvePalette(config)
        strokeWidthPx = dpToPx(config.strokeWidthDp.coerceIn(2f, 12f))
        speedMultiplier = config.speedMultiplier.coerceIn(0.5f, 2.5f)
        activeDurationMs = config.durationMs.coerceIn(3000L, 5000L)

        setLayerType(LAYER_TYPE_HARDWARE, null)
        configurePaints()
        rebuildGeometryAndShaders(width, height)
        visibility = VISIBLE

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = activeDurationMs
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                progress = t
                fadeAlpha = EdgeGlowMath.lifecycleEnvelopeAlpha(t, activeDurationMs)
                invalidate()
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
            EdgeGlowStyle.DUAL_COMET_TRAIL -> drawDualCometTrail(canvas)
            EdgeGlowStyle.HORIZON_GLOW -> drawHorizonGlow(canvas)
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
        shaderMatrix.setRotate(driftAngle, width / 2f, height / 2f)
        shader.setLocalMatrix(shaderMatrix)

        val breath = EdgeGlowMath.organicBreathWave(progress * speedMultiplier * 1.35f)
        val outerAlpha = (fadeAlpha * breath * 120f).toInt().coerceIn(0, 255)
        val midAlpha = (fadeAlpha * breath * 145f).toInt().coerceIn(0, 255)
        val coreAlpha = (fadeAlpha * (0.78f + 0.22f * breath) * 165f).toInt().coerceIn(0, 255)

        outerBloomPaint.shader = shader
        midBloomPaint.shader = shader
        innerCorePaint.shader = shader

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
        shaderMatrix.setRotate(angle, width / 2f, height / 2f)
        shader.setLocalMatrix(shaderMatrix)

        val shimmer = 0.86f + 0.14f * EdgeGlowMath.organicBreathWave(progress * speedMultiplier * 1.8f)

        outerBloomPaint.shader = shader
        midBloomPaint.shader = shader
        innerCorePaint.shader = shader

        outerBloomPaint.alpha = (fadeAlpha * shimmer * 135f).toInt().coerceIn(0, 255)
        midBloomPaint.alpha = (fadeAlpha * shimmer * 168f).toInt().coerceIn(0, 255)
        innerCorePaint.alpha = (fadeAlpha * shimmer * 190f).toInt().coerceIn(0, 255)

        canvas.drawPath(borderPath, outerBloomPaint)
        canvas.drawPath(borderPath, midBloomPaint)
        canvas.drawPath(borderPath, innerCorePaint)
    }

    /**
     * Style 3: Dual Comet Trail
     * - Constant arc-length velocity computed via [PathMeasure] over the physical 4-corner perimeter.
     * - Multi-stop Gaussian alpha falloff (0.0 -> 0.25 -> 0.85 -> 1.0 -> 0.85 -> 0.25 -> 0.0) across
     *   14 overlapping micro-segments for liquid-smooth head & tail tapering.
     * - Soft luminous radial head flare tracked via [PathMeasure.getPosTan].
     */
    private fun drawDualCometTrail(canvas: Canvas) {
        val totalLength = cachedTopPathLength
        if (totalLength <= 1f) return

        val halfLength = totalLength * 0.5f
        val cometLength = totalLength * 0.30f
        val cycle = (progress * 1.25f * speedMultiplier) % 1f
        val headDist = cycle * (halfLength + cometLength)

        val shader = sweepGradient
        if (shader != null) {
            shaderMatrix.setRotate(progress * 120f * speedMultiplier, width / 2f, height / 2f)
            shader.setLocalMatrix(shaderMatrix)
        }
        outerBloomPaint.shader = shader
        midBloomPaint.shader = shader
        innerCorePaint.shader = shader

        val segments = 14
        val overlap = cometLength / (segments * 3.5f)
        for (i in 0 until segments) {
            // u = 0 at tail tip, u = 1 at leading head tip
            val uStart = i.toFloat() / segments
            val uEnd = (i + 1).toFloat() / segments
            val uMid = (uStart + uEnd) * 0.5f
            val gauss = EdgeGlowMath.gaussianCometAlpha(uMid)
            if (gauss <= 0.01f) continue

            val segOuterAlpha = (fadeAlpha * gauss * 130f).toInt().coerceIn(0, 255)
            val segMidAlpha = (fadeAlpha * gauss * 178f).toInt().coerceIn(0, 255)
            val segCoreAlpha = (fadeAlpha * gauss * 215f).toInt().coerceIn(0, 255)

            // Right-side comet (clockwise: 0 -> halfLength)
            val rSegStart = (headDist - cometLength * (1f - uStart) - overlap).coerceIn(0f, halfLength)
            val rSegEnd = (headDist - cometLength * (1f - uEnd) + overlap).coerceIn(0f, halfLength)
            if (rSegEnd > rSegStart + 0.5f) {
                cometSegmentPath.reset()
                pathMeasure.getSegment(rSegStart, rSegEnd, cometSegmentPath, true)
                outerBloomPaint.alpha = segOuterAlpha
                midBloomPaint.alpha = segMidAlpha
                innerCorePaint.alpha = segCoreAlpha
                canvas.drawPath(cometSegmentPath, outerBloomPaint)
                canvas.drawPath(cometSegmentPath, midBloomPaint)
                canvas.drawPath(cometSegmentPath, innerCorePaint)
            }

            // Left-side comet (counter-clockwise: totalLength -> halfLength)
            val lSegStart = (totalLength - headDist + cometLength * (1f - uEnd) - overlap).coerceIn(halfLength, totalLength)
            val lSegEnd = (totalLength - headDist + cometLength * (1f - uStart) + overlap).coerceIn(halfLength, totalLength)
            if (lSegEnd > lSegStart + 0.5f) {
                cometSegmentPath.reset()
                pathMeasure.getSegment(lSegStart, lSegEnd, cometSegmentPath, true)
                outerBloomPaint.alpha = segOuterAlpha
                midBloomPaint.alpha = segMidAlpha
                innerCorePaint.alpha = segCoreAlpha
                canvas.drawPath(cometSegmentPath, outerBloomPaint)
                canvas.drawPath(cometSegmentPath, midBloomPaint)
                canvas.drawPath(cometSegmentPath, innerCorePaint)
            }
        }

        // Subtle radial head flare at the Gaussian peak (~72% forward along the comet body)
        val flareShader = cometFlareShader
        if (flareShader != null) {
            val peakOffset = cometLength * 0.28f
            val rPeak = headDist - peakOffset
            val flareRadius = (strokeWidthPx * 3.8f).coerceAtLeast(dpToPx(14f))
            cometFlarePaint.shader = flareShader
            cometFlarePaint.alpha = (fadeAlpha * 165f).toInt().coerceIn(0, 255)

            if (rPeak in 1f..(halfLength - 1f) && pathMeasure.getPosTan(rPeak, posTanPoint, posTanSlope)) {
                shaderMatrix.setScale(flareRadius, flareRadius)
                shaderMatrix.postTranslate(posTanPoint[0], posTanPoint[1])
                flareShader.setLocalMatrix(shaderMatrix)
                canvas.drawCircle(posTanPoint[0], posTanPoint[1], flareRadius, cometFlarePaint)
            }

            val lPeak = totalLength - (headDist - peakOffset)
            if (lPeak in (halfLength + 1f)..(totalLength - 1f) && pathMeasure.getPosTan(lPeak, posTanPoint, posTanSlope)) {
                shaderMatrix.setScale(flareRadius, flareRadius)
                shaderMatrix.postTranslate(posTanPoint[0], posTanPoint[1])
                flareShader.setLocalMatrix(shaderMatrix)
                canvas.drawCircle(posTanPoint[0], posTanPoint[1], flareRadius, cometFlarePaint)
            }
        }
    }

    /**
     * Style 4: Top & Bottom Horizon Glow
     * Dual-Layer Horizon Bloom (wide atmospheric wash + luminous rounded edge core)
     * driven by an organic harmonic sine wave and gentle opposing horizontal drift.
     */
    private fun drawHorizonGlow(canvas: Canvas) {
        val topShader = topHorizonShader ?: return
        val bottomShader = bottomHorizonShader ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val bandHeight = (strokeWidthPx * 13.5f).coerceIn(dpToPx(48f), h * 0.25f)

        val breath = EdgeGlowMath.organicBreathWave(progress * speedMultiplier * 1.4f)
        val alpha = (fadeAlpha * breath * 192f).toInt().coerceIn(0, 255)

        val shiftX = sin(progress * 2.0 * PI * speedMultiplier).toFloat() * w * 0.14f
        fillBloomPaint.alpha = alpha

        // Outer Atmospheric Wash: Top Horizon (under Status Bar)
        shaderMatrix.setTranslate(shiftX, 0f)
        topShader.setLocalMatrix(shaderMatrix)
        fillBloomPaint.shader = topShader
        canvas.drawRect(-dpToPx(12f), -dpToPx(12f), w + dpToPx(12f), bandHeight, fillBloomPaint)

        // Outer Atmospheric Wash: Bottom Horizon (under Navigation Bar)
        shaderMatrix.setTranslate(-shiftX, 0f)
        bottomShader.setLocalMatrix(shaderMatrix)
        fillBloomPaint.shader = bottomShader
        canvas.drawRect(-dpToPx(12f), h - bandHeight, w + dpToPx(12f), h + dpToPx(12f), fillBloomPaint)

        // Dual-Layer Inner Core Rim along top & bottom rounded screen edges
        val rimShader = sweepGradient
        if (rimShader != null) {
            shaderMatrix.setRotate(progress * 90f * speedMultiplier, w / 2f, h / 2f)
            rimShader.setLocalMatrix(shaderMatrix)
            midBloomPaint.shader = rimShader
            innerCorePaint.shader = rimShader
            midBloomPaint.alpha = (fadeAlpha * breath * 125f).toInt().coerceIn(0, 255)
            innerCorePaint.alpha = (fadeAlpha * breath * 165f).toInt().coerceIn(0, 255)

            canvas.save()
            canvas.clipRect(0f, 0f, w, bandHeight * 0.42f)
            canvas.drawPath(borderPath, midBloomPaint)
            canvas.drawPath(borderPath, innerCorePaint)
            canvas.restore()

            canvas.save()
            canvas.clipRect(0f, h - bandHeight * 0.42f, w, h)
            canvas.drawPath(borderPath, midBloomPaint)
            canvas.drawPath(borderPath, innerCorePaint)
            canvas.restore()
        }
    }

    /**
     * Style 5: Ripple Pulse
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
        shaderMatrix.setScale((w * 0.5f * scale).coerceAtLeast(16f), (h * 0.5f * scale).coerceAtLeast(16f))
        shaderMatrix.postTranslate(w / 2f, h / 2f)
        rippleShader.setLocalMatrix(shaderMatrix)

        outerBloomPaint.shader = rippleShader
        midBloomPaint.shader = rippleShader
        innerCorePaint.shader = rippleShader

        outerBloomPaint.alpha = (effectiveAlpha * 145f).toInt().coerceIn(0, 255)
        midBloomPaint.alpha = (effectiveAlpha * 175f).toInt().coerceIn(0, 255)
        innerCorePaint.alpha = (effectiveAlpha * 205f).toInt().coerceIn(0, 255)

        canvas.drawPath(borderPath, outerBloomPaint)
        canvas.drawPath(borderPath, midBloomPaint)
        canvas.drawPath(borderPath, innerCorePaint)
    }

    private fun configurePaints() {
        val outerBlur = (strokeWidthPx * 4.5f).coerceAtLeast(dpToPx(16f))
        val midBlur = (strokeWidthPx * 2.2f).coerceAtLeast(dpToPx(8f))
        val innerBlur = (strokeWidthPx * 0.85f).coerceAtLeast(dpToPx(2.8f))
        val fillBlur = (strokeWidthPx * 3.6f).coerceAtLeast(dpToPx(12f))

        outerBloomPaint.strokeWidth = strokeWidthPx * 4.6f
        outerBloomPaint.maskFilter = BlurMaskFilter(outerBlur, BlurMaskFilter.Blur.NORMAL)

        midBloomPaint.strokeWidth = strokeWidthPx * 2.2f
        midBloomPaint.maskFilter = BlurMaskFilter(midBlur, BlurMaskFilter.Blur.NORMAL)

        innerCorePaint.strokeWidth = strokeWidthPx * 0.85f
        innerCorePaint.maskFilter = BlurMaskFilter(innerBlur, BlurMaskFilter.Blur.NORMAL)

        fillBloomPaint.maskFilter = BlurMaskFilter(fillBlur, BlurMaskFilter.Blur.NORMAL)
    }

    private fun rebuildGeometryAndShaders(
        w: Int,
        h: Int,
        insets: android.view.WindowInsets? = rootWindowInsets,
    ) {
        if (w <= 0 || h <= 0) return

        // Flush to physical screen edges (0..w, 0..h) with exact 4-corner hardware radii
        val radii = resolveCornerRadiiPx(insets)
        drawRect.set(0f, 0f, w.toFloat(), h.toFloat())

        borderPath.reset()
        borderPath.addRoundRect(drawRect, radii, Path.Direction.CW)

        buildTopCenteredPath(w.toFloat(), h.toFloat(), radii)
        pathMeasure.setPath(topStartPath, true)
        cachedTopPathLength = pathMeasure.length
        rebuildShaders(w.toFloat(), h.toFloat())
    }

    /**
     * Builds a closed perimeter path matching all 4 rounded corners starting at top-center (w/2, 0),
     * enabling constant-velocity symmetric Dual Comet trails from top-center to bottom-center.
     */
    private fun buildTopCenteredPath(w: Float, h: Float, radii: FloatArray) {
        val tl = radii[0].coerceAtMost(min(w, h) / 2f)
        val tr = radii[2].coerceAtMost(min(w, h) / 2f)
        val br = radii[4].coerceAtMost(min(w, h) / 2f)
        val bl = radii[6].coerceAtMost(min(w, h) / 2f)

        topStartPath.reset()
        topStartPath.moveTo(w / 2f, 0f)
        // Top-right segment & corner
        topStartPath.lineTo(w - tr, 0f)
        if (tr > 0f) {
            topStartPath.arcTo(RectF(w - 2f * tr, 0f, w, 2f * tr), -90f, 90f, false)
        }
        // Right edge & bottom-right corner
        topStartPath.lineTo(w, h - br)
        if (br > 0f) {
            topStartPath.arcTo(RectF(w - 2f * br, h - 2f * br, w, h), 0f, 90f, false)
        }
        // Bottom edge & bottom-left corner
        topStartPath.lineTo(bl, h)
        if (bl > 0f) {
            topStartPath.arcTo(RectF(0f, h - 2f * bl, 2f * bl, h), 90f, 90f, false)
        }
        // Left edge & top-left corner
        topStartPath.lineTo(0f, tl)
        if (tl > 0f) {
            topStartPath.arcTo(RectF(0f, 0f, 2f * tl, 2f * tl), 180f, 90f, false)
        }
        topStartPath.lineTo(w / 2f, 0f)
        topStartPath.close()
    }

    private fun rebuildShaders(w: Float, h: Float) {
        val palette = if (activeColors.isEmpty()) intArrayOf(Color.CYAN, Color.MAGENTA) else activeColors
        val (ringColors, ringPositions) = EdgeGlowMath.buildPeriodicSweepRing(palette, sampleCount = 36)
        sweepGradient = SweepGradient(w / 2f, h / 2f, ringColors, ringPositions)

        val bandHeight = (strokeWidthPx * 13.5f).coerceIn(dpToPx(48f), h * 0.25f)
        val primary = palette.first()
        val secondary = palette.last()

        topHorizonShader = LinearGradient(
            0f,
            0f,
            w * 0.28f,
            bandHeight,
            intArrayOf(
                EdgeGlowMath.withAlpha(primary, 0.94f),
                EdgeGlowMath.withAlpha(secondary, 0.48f),
                EdgeGlowMath.withAlpha(primary, 0.14f),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.34f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )

        bottomHorizonShader = LinearGradient(
            w * 0.28f,
            h,
            0f,
            h - bandHeight,
            intArrayOf(
                EdgeGlowMath.withAlpha(secondary, 0.94f),
                EdgeGlowMath.withAlpha(primary, 0.48f),
                EdgeGlowMath.withAlpha(secondary, 0.14f),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.34f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )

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

        cometFlareShader = RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(
                EdgeGlowMath.withAlpha(Color.WHITE, 0.95f),
                EdgeGlowMath.withAlpha(primary, 0.72f),
                EdgeGlowMath.withAlpha(secondary, 0.22f),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.28f, 0.65f, 1f),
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
            val tl = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat() ?: 0f
            val tr = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius?.toFloat() ?: tl
            val br = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius?.toFloat() ?: tl
            val bl = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius?.toFloat() ?: br
            return floatArrayOf(tl, tl, tr, tr, br, br, bl, bl)
        }
        return floatArrayOf(fallback, fallback, fallback, fallback, fallback, fallback, fallback, fallback)
    }

    private fun shiftHue(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[0] = (hsv[0] + 60f) % 360f
        return Color.HSVToColor(hsv)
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
