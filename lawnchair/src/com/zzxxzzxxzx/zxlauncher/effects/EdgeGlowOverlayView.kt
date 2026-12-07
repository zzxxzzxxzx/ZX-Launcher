package com.zzxxzzxxzx.zxlauncher.effects

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.os.Build
import android.util.AttributeSet
import android.view.RoundedCorner
import android.view.View
import android.view.animation.LinearInterpolator
import app.lawnchair.theme.color.tokens.ColorTokens

/**
 * Lightweight, non-interactive edge glow overlay.
 * Stays View.GONE with zero active animators when idle to maximize battery efficiency.
 */
class EdgeGlowOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val drawRect = RectF()
    private val shaderMatrix = Matrix()
    private var sweepGradient: SweepGradient? = null

    private var primaryColor: Int = Color.CYAN
    private var tertiaryColor: Int = Color.MAGENTA
    private var strokeWidthPx: Float = dpToPx(5f)
    private var rotationAngle: Float = 0f
    private var fadeAlpha: Float = 0f
    private var speedMultiplier: Float = 1.0f

    private var animator: ValueAnimator? = null

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        visibility = GONE
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    fun playGlow(config: EdgeGlowConfig) {
        stopGlow()

        resolveThemeColors()
        strokeWidthPx = dpToPx(config.strokeWidthDp.coerceIn(2f, 12f))
        speedMultiplier = config.speedMultiplier.coerceIn(0.5f, 2.5f)
        val durationMs = config.durationMs.coerceIn(3000L, 5000L)

        glowPaint.strokeWidth = strokeWidthPx * 2.2f
        glowPaint.maskFilter = BlurMaskFilter(
            (strokeWidthPx * 2.4f).coerceAtLeast(4f),
            BlurMaskFilter.Blur.NORMAL,
        )
        corePaint.strokeWidth = strokeWidthPx

        rebuildShader(width, height)
        visibility = VISIBLE

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                // Smooth fade in (first 12%), steady glow, smooth fade out (last 22%)
                fadeAlpha = when {
                    t < 0.12f -> (t / 0.12f)
                    t > 0.78f -> ((1f - t) / 0.22f).coerceIn(0f, 1f)
                    else -> 1f
                }
                rotationAngle = (t * 360f * 2.0f * speedMultiplier) % 360f
                invalidate()
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        fadeAlpha = 0f
                        visibility = GONE
                        animator = null
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        fadeAlpha = 0f
                        visibility = GONE
                        animator = null
                    }
                },
            )
            start()
        }
    }

    fun stopGlow() {
        animator?.cancel()
        animator = null
        fadeAlpha = 0f
        visibility = GONE
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShader(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        if (visibility != VISIBLE || fadeAlpha <= 0.005f || width <= 0 || height <= 0) return

        val shader = sweepGradient ?: return
        shaderMatrix.setRotate(rotationAngle, width / 2f, height / 2f)
        shader.setLocalMatrix(shaderMatrix)

        val inset = strokeWidthPx * 0.9f
        drawRect.set(inset, inset, width - inset, height - inset)
        val radius = resolveCornerRadiusPx()

        glowPaint.alpha = (fadeAlpha * 175f).toInt().coerceIn(0, 255)
        corePaint.alpha = (fadeAlpha * 245f).toInt().coerceIn(0, 255)

        canvas.drawRoundRect(drawRect, radius, radius, glowPaint)
        canvas.drawRoundRect(drawRect, radius, radius, corePaint)
    }

    private fun resolveThemeColors() {
        val fallbackPrimary = runCatching {
            ColorTokens.ColorAccent.resolveColor(context)
        }.getOrDefault(0xFF4285F4.toInt())

        primaryColor = runCatching {
            ColorTokens.Accent1_300.resolveColor(context)
        }.getOrDefault(fallbackPrimary)

        tertiaryColor = runCatching {
            ColorTokens.Accent3_100.resolveColor(context)
        }.getOrDefault(shiftHue(primaryColor))
    }

    private fun shiftHue(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[0] = (hsv[0] + 60f) % 360f
        return Color.HSVToColor(hsv)
    }

    private fun rebuildShader(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val transparentPrimary = Color.argb(
            40,
            Color.red(primaryColor),
            Color.green(primaryColor),
            Color.blue(primaryColor),
        )
        val colors = intArrayOf(
            primaryColor,
            tertiaryColor,
            transparentPrimary,
            primaryColor,
            tertiaryColor,
            primaryColor,
        )
        val positions = floatArrayOf(0f, 0.22f, 0.45f, 0.68f, 0.88f, 1f)
        sweepGradient = SweepGradient(w / 2f, h / 2f, colors, positions).also {
            glowPaint.shader = it
            corePaint.shader = it
        }
    }

    private fun resolveCornerRadiusPx(): Float {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val corner = rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
            if (corner != null && corner.radius > 0) {
                return corner.radius.toFloat()
            }
        }
        return dpToPx(28f)
    }

    private fun dpToPx(dp: Float): Float = dp * resources.displayMetrics.density
}
