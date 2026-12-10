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
import app.lawnchair.theme.color.tokens.ColorTokens
import com.android.launcher3.Insettable
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * True edge-to-edge, multi-layer ambient bloom overlay.
 * Implements [Insettable] as a no-op so DragLayer never applies status/nav bar margins.
 * Stays View.GONE with zero active animators when idle for zero battery drain.
 */
class EdgeGlowOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs), Insettable {

    private val outerBloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        applyLightBlendMode(this, additive = false)
    }

    private val midBloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        applyLightBlendMode(this, additive = false)
    }

    private val innerFeatherPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        applyLightBlendMode(this, additive = true)
    }

    private val fillBloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        applyLightBlendMode(this, additive = false)
    }

    private val drawRect = RectF()
    private val borderPath = Path()
    private val topStartPath = Path()
    private val cometSegmentPath = Path()
    private val pathMeasure = PathMeasure()
    private val shaderMatrix = Matrix()

    private var sweepGradient: SweepGradient? = null
    private var topHorizonShader: LinearGradient? = null
    private var bottomHorizonShader: LinearGradient? = null
    private var rippleGradient: RadialGradient? = null
    private var cachedTopPathLength: Float = 0f
    private var activeColors: IntArray = intArrayOf(Color.CYAN, Color.MAGENTA)

    private var currentConfig: EdgeGlowConfig = EdgeGlowConfig()
    private var strokeWidthPx: Float = dpToPx(5f)
    private var progress: Float = 0f
    private var fadeAlpha: Float = 0f
    private var speedMultiplier: Float = 1.0f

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
        val durationMs = config.durationMs.coerceIn(3000L, 5000L)

        setLayerType(LAYER_TYPE_HARDWARE, null)
        configurePaints()
        rebuildGeometryAndShaders(width, height)
        visibility = VISIBLE

        // Smooth ease-in-out (~650ms in, ~750ms out)
        val fadeInFraction = (650f / durationMs.toFloat()).coerceIn(0.12f, 0.26f)
        val fadeOutFraction = (750f / durationMs.toFloat()).coerceIn(0.16f, 0.30f)

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                progress = t
                fadeAlpha = when {
                    t < fadeInFraction -> smoothStep(t / fadeInFraction)
                    t > 1f - fadeOutFraction -> smoothStep((1f - t) / fadeOutFraction)
                    else -> 1f
                }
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
        if (visibility != VISIBLE || fadeAlpha <= 0.005f || width <= 0 || height <= 0) return

        when (currentConfig.style) {
            EdgeGlowStyle.AMBIENT_BLOOM -> drawAmbientBloom(canvas)
            EdgeGlowStyle.AURORA_SWEEP -> drawAuroraSweep(canvas)
            EdgeGlowStyle.DUAL_COMET_TRAIL -> drawDualCometTrail(canvas)
            EdgeGlowStyle.HORIZON_GLOW -> drawHorizonGlow(canvas)
            EdgeGlowStyle.RIPPLE_PULSE -> drawRipplePulse(canvas)
        }
    }

    private fun drawAmbientBloom(canvas: Canvas) {
        val shader = sweepGradient ?: return
        val driftAngle = (progress * 180f * speedMultiplier) % 360f
        shaderMatrix.setRotate(driftAngle, width / 2f, height / 2f)
        shader.setLocalMatrix(shaderMatrix)

        val breath = 0.68f + 0.32f * (0.5f + 0.5f * sin(progress * 2.0 * PI * speedMultiplier * 1.4).toFloat())
        val alphaFactor = fadeAlpha * breath

        outerBloomPaint.shader = shader
        midBloomPaint.shader = shader
        innerFeatherPaint.shader = shader

        outerBloomPaint.alpha = (alphaFactor * 110f).toInt().coerceIn(0, 255)
        midBloomPaint.alpha = (alphaFactor * 135f).toInt().coerceIn(0, 255)
        innerFeatherPaint.alpha = (alphaFactor * 140f).toInt().coerceIn(0, 255)

        canvas.drawPath(borderPath, outerBloomPaint)
        canvas.drawPath(borderPath, midBloomPaint)
        canvas.drawPath(borderPath, innerFeatherPaint)
    }

    private fun drawAuroraSweep(canvas: Canvas) {
        val shader = sweepGradient ?: return
        val angle = (progress * 360f * 1.8f * speedMultiplier) % 360f
        shaderMatrix.setRotate(angle, width / 2f, height / 2f)
        shader.setLocalMatrix(shaderMatrix)

        outerBloomPaint.shader = shader
        midBloomPaint.shader = shader
        innerFeatherPaint.shader = shader

        outerBloomPaint.alpha = (fadeAlpha * 125f).toInt().coerceIn(0, 255)
        midBloomPaint.alpha = (fadeAlpha * 160f).toInt().coerceIn(0, 255)
        innerFeatherPaint.alpha = (fadeAlpha * 175f).toInt().coerceIn(0, 255)

        canvas.drawPath(borderPath, outerBloomPaint)
        canvas.drawPath(borderPath, midBloomPaint)
        canvas.drawPath(borderPath, innerFeatherPaint)
    }

    private fun drawDualCometTrail(canvas: Canvas) {
        val totalLength = cachedTopPathLength
        if (totalLength <= 1f) return

        val halfLength = totalLength * 0.5f
        val tailLength = totalLength * 0.24f
        val cycle = (progress * 1.35f * speedMultiplier) % 1f
        val headDist = cycle * (halfLength + tailLength)

        val shader = sweepGradient
        if (shader != null) {
            shaderMatrix.setRotate(progress * 120f * speedMultiplier, width / 2f, height / 2f)
            shader.setLocalMatrix(shaderMatrix)
        }
        outerBloomPaint.shader = shader
        midBloomPaint.shader = shader
        innerFeatherPaint.shader = shader

        // Draw segmented tapering comet trails (clockwise & counter-clockwise from top-center to bottom-center)
        val steps = 6
        for (i in 0 until steps) {
            val fracStart = i.toFloat() / steps
            val fracEnd = (i + 1).toFloat() / steps
            val intensity = (1f - fracStart) * (1f - fracStart)

            val segOuterAlpha = (fadeAlpha * intensity * 120f).toInt().coerceIn(0, 255)
            val segMidAlpha = (fadeAlpha * intensity * 170f).toInt().coerceIn(0, 255)
            val segInnerAlpha = (fadeAlpha * intensity * 200f).toInt().coerceIn(0, 255)

            // Right-side comet (clockwise: 0 -> halfLength)
            val rEnd = (headDist - tailLength * fracStart).coerceIn(0f, halfLength)
            val rStart = (headDist - tailLength * fracEnd).coerceIn(0f, halfLength)
            if (rEnd > rStart + 0.5f) {
                cometSegmentPath.reset()
                pathMeasure.getSegment(rStart, rEnd, cometSegmentPath, true)
                outerBloomPaint.alpha = segOuterAlpha
                midBloomPaint.alpha = segMidAlpha
                innerFeatherPaint.alpha = segInnerAlpha
                canvas.drawPath(cometSegmentPath, outerBloomPaint)
                canvas.drawPath(cometSegmentPath, midBloomPaint)
                canvas.drawPath(cometSegmentPath, innerFeatherPaint)
            }

            // Left-side comet (counter-clockwise: totalLength -> halfLength)
            val lStart = (totalLength - headDist + tailLength * fracStart).coerceIn(halfLength, totalLength)
            val lEnd = (totalLength - headDist + tailLength * fracEnd).coerceIn(halfLength, totalLength)
            if (lEnd > lStart + 0.5f) {
                cometSegmentPath.reset()
                pathMeasure.getSegment(lStart, lEnd, cometSegmentPath, true)
                outerBloomPaint.alpha = segOuterAlpha
                midBloomPaint.alpha = segMidAlpha
                innerFeatherPaint.alpha = segInnerAlpha
                canvas.drawPath(cometSegmentPath, outerBloomPaint)
                canvas.drawPath(cometSegmentPath, midBloomPaint)
                canvas.drawPath(cometSegmentPath, innerFeatherPaint)
            }
        }
    }

    private fun drawHorizonGlow(canvas: Canvas) {
        val topShader = topHorizonShader ?: return
        val bottomShader = bottomHorizonShader ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val bandHeight = (strokeWidthPx * 13f).coerceIn(dpToPx(44f), h * 0.24f)

        val breath = 0.72f + 0.28f * (0.5f + 0.5f * sin(progress * 2.0 * PI * speedMultiplier * 1.5).toFloat())
        val alpha = (fadeAlpha * breath * 185f).toInt().coerceIn(0, 255)

        // Subtle horizontal color shift across top & bottom bands
        val shiftX = sin(progress * 2.0 * PI * speedMultiplier).toFloat() * w * 0.14f
        fillBloomPaint.alpha = alpha

        // Top Horizon (under Status Bar)
        shaderMatrix.setTranslate(shiftX, 0f)
        topShader.setLocalMatrix(shaderMatrix)
        fillBloomPaint.shader = topShader
        canvas.drawRect(-dpToPx(12f), -dpToPx(12f), w + dpToPx(12f), bandHeight, fillBloomPaint)

        // Bottom Horizon (under Navigation Bar)
        shaderMatrix.setTranslate(-shiftX, 0f)
        bottomShader.setLocalMatrix(shaderMatrix)
        fillBloomPaint.shader = bottomShader
        canvas.drawRect(-dpToPx(12f), h - bandHeight, w + dpToPx(12f), h + dpToPx(12f), fillBloomPaint)

        // Soft top/bottom edge rim accent
        val rimShader = sweepGradient
        if (rimShader != null) {
            shaderMatrix.setRotate(progress * 90f * speedMultiplier, w / 2f, h / 2f)
            rimShader.setLocalMatrix(shaderMatrix)
            innerFeatherPaint.shader = rimShader
            innerFeatherPaint.alpha = (fadeAlpha * breath * 135f).toInt().coerceIn(0, 255)
            canvas.save()
            canvas.clipRect(0f, 0f, w, bandHeight * 0.45f)
            canvas.drawPath(borderPath, innerFeatherPaint)
            canvas.restore()

            canvas.save()
            canvas.clipRect(0f, h - bandHeight * 0.45f, w, h)
            canvas.drawPath(borderPath, innerFeatherPaint)
            canvas.restore()
        }
    }

    private fun drawRipplePulse(canvas: Canvas) {
        val rippleShader = rippleGradient ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val pulseCycle = (progress * 2.0f * speedMultiplier) % 1f
        val eased = 1f - (1f - pulseCycle) * (1f - pulseCycle)
        val pulseAlpha = sin(pulseCycle * PI).toFloat().coerceIn(0f, 1f)

        // Aspect-matched elliptical scale ensures the ripple washes evenly over all 4 edges & corners.
        val scale = 0.82f + 0.65f * eased
        shaderMatrix.setScale((w * 0.5f * scale).coerceAtLeast(16f), (h * 0.5f * scale).coerceAtLeast(16f))
        shaderMatrix.postTranslate(w / 2f, h / 2f)
        rippleShader.setLocalMatrix(shaderMatrix)

        val effectiveAlpha = fadeAlpha * (0.35f + 0.65f * pulseAlpha)
        outerBloomPaint.shader = rippleShader
        midBloomPaint.shader = rippleShader
        innerFeatherPaint.shader = rippleShader

        outerBloomPaint.alpha = (effectiveAlpha * 140f).toInt().coerceIn(0, 255)
        midBloomPaint.alpha = (effectiveAlpha * 175f).toInt().coerceIn(0, 255)
        innerFeatherPaint.alpha = (effectiveAlpha * 195f).toInt().coerceIn(0, 255)

        canvas.drawPath(borderPath, outerBloomPaint)
        canvas.drawPath(borderPath, midBloomPaint)
        canvas.drawPath(borderPath, innerFeatherPaint)
    }

    private fun configurePaints() {
        val outerBlur = (strokeWidthPx * 4.2f).coerceAtLeast(dpToPx(14f))
        val midBlur = (strokeWidthPx * 2.2f).coerceAtLeast(dpToPx(7f))
        val innerBlur = (strokeWidthPx * 0.9f).coerceAtLeast(dpToPx(3f))
        val fillBlur = (strokeWidthPx * 3.5f).coerceAtLeast(dpToPx(12f))

        outerBloomPaint.strokeWidth = strokeWidthPx * 4.4f
        outerBloomPaint.maskFilter = BlurMaskFilter(outerBlur, BlurMaskFilter.Blur.NORMAL)

        midBloomPaint.strokeWidth = strokeWidthPx * 2.3f
        midBloomPaint.maskFilter = BlurMaskFilter(midBlur, BlurMaskFilter.Blur.NORMAL)

        innerFeatherPaint.strokeWidth = strokeWidthPx * 0.95f
        innerFeatherPaint.maskFilter = BlurMaskFilter(innerBlur, BlurMaskFilter.Blur.NORMAL)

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
     * enabling symmetric Dual Comet trails from top-center to bottom-center.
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
        val sweepColors = buildSeamlessSweepColors(palette)
        sweepGradient = SweepGradient(w / 2f, h / 2f, sweepColors, null)

        val bandHeight = (strokeWidthPx * 13f).coerceIn(dpToPx(44f), h * 0.24f)
        val primary = palette.first()
        val secondary = palette.last()

        topHorizonShader = LinearGradient(
            0f,
            0f,
            w * 0.28f,
            bandHeight,
            intArrayOf(
                withAlpha(primary, 0.92f),
                withAlpha(secondary, 0.45f),
                withAlpha(primary, 0.12f),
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
                withAlpha(secondary, 0.92f),
                withAlpha(primary, 0.45f),
                withAlpha(secondary, 0.12f),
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
                withAlpha(c0, 0.30f),
                withAlpha(c1, 0.95f),
                withAlpha(c2, 0.78f),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.55f, 0.80f, 0.92f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private fun buildSeamlessSweepColors(palette: IntArray): IntArray {
        if (palette.size == 1) {
            val base = palette[0]
            val soft = withAlpha(base, 0.35f)
            return intArrayOf(base, soft, base, soft, base)
        }
        // Mirror / close loop seamlessly so there is never a hard seam at 0°/360°
        val result = IntArray(palette.size + 1)
        for (i in palette.indices) {
            result[i] = palette[i]
        }
        result[palette.size] = palette[0]
        return result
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

                intArrayOf(primary, tertiary, primary)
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

    private fun withAlpha(color: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun smoothStep(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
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
