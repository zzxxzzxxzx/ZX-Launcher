package com.zzxxzzxxzx.zxlauncher.effects.blur

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import androidx.annotation.Keep
import com.android.launcher3.Insettable

/**
 * Edge-to-edge anti-banding dimming & glassmorphism backdrop view.
 *
 * - Implements [Insettable] as a no-op so DragLayer never insets it behind system bars.
 * - Uses Paint dithering + a subtle procedural 64x64 micro-noise [BitmapShader] over the
 *   dimming scrim to eliminate 8-bit color banding on OLED screens when dark wallpapers are blurred.
 * - Stays [View.GONE] with zero allocations or active draws when dimming is 0 (Zero Idle Drain).
 */
@Keep
class UniversalBlurBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs), Insettable {

    private val dimPaint = Paint(Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
        isFilterBitmap = true
    }

    private val ditherNoisePaint = Paint(Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
        isFilterBitmap = false
    }

    private var ditherBitmap: Bitmap? = null
    private var dimAlpha: Float = 0f
    private var glassTintAlpha: Float = 0f
    private var glassTintColor: Int = Color.BLACK

    init {
        isClickable = false
        isFocusable = false
        fitsSystemWindows = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        visibility = GONE
    }

    override fun setInsets(insets: Rect) {
        // Intentionally ignored so dimming/dithering covers 100% edge-to-edge under status & nav bars.
    }

    /**
     * Updates the dimming and subtle glassmorphism tint alpha.
     * Automatically hides the view when both values are near zero to avoid overdraw.
     */
    fun updateBackdrop(
        dimFraction: Float,
        glassOverlayAlpha: Float = 0f,
        isDarkMode: Boolean = true,
    ) {
        val nextDim = dimFraction.coerceIn(0f, 0.78f)
        val nextGlass = glassOverlayAlpha.coerceIn(0f, 0.28f)
        val nextTint = if (isDarkMode) 0xFF0A0D14.toInt() else 0xFFF4F7FB.toInt()

        if (nextDim <= 0.004f && nextGlass <= 0.004f) {
            dimAlpha = 0f
            glassTintAlpha = 0f
            if (visibility != GONE) {
                visibility = GONE
            }
            return
        }

        ensureDitherShader()
        dimAlpha = nextDim
        glassTintAlpha = nextGlass
        glassTintColor = nextTint
        if (visibility != VISIBLE) {
            visibility = VISIBLE
        }
        invalidate()
    }

    /**
     * Immediately hides the backdrop and releases the micro-noise tile bitmap to minimize memory when idle.
     */
    fun releaseResources() {
        dimAlpha = 0f
        glassTintAlpha = 0f
        visibility = GONE
        ditherNoisePaint.shader = null
        ditherBitmap?.recycle()
        ditherBitmap = null
    }

    override fun onDetachedFromWindow() {
        releaseResources()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (visibility != VISIBLE || width <= 0 || height <= 0) return

        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Primary dithered dimming scrim
        if (dimAlpha > 0.004f) {
            dimPaint.color = Color.argb((dimAlpha * 255f).toInt().coerceIn(0, 255), 0, 0, 0)
            canvas.drawRect(0f, 0f, w, h, dimPaint)
        }

        // 2. Subtle frosted glass tint for drawer/folder glassmorphism depth
        if (glassTintAlpha > 0.004f) {
            dimPaint.color = Color.argb(
                (glassTintAlpha * 255f).toInt().coerceIn(0, 255),
                Color.red(glassTintColor),
                Color.green(glassTintColor),
                Color.blue(glassTintColor),
            )
            canvas.drawRect(0f, 0f, w, h, dimPaint)
        }

        // 3. Anti-banding micro-dither film (~2% alpha) to break up OLED dark-tone color banding
        if ((dimAlpha > 0.02f || glassTintAlpha > 0.02f) && ditherNoisePaint.shader != null) {
            ditherNoisePaint.alpha = 6
            canvas.drawRect(0f, 0f, w, h, ditherNoisePaint)
        }
    }

    private fun ensureDitherShader() {
        if (ditherBitmap != null && ditherNoisePaint.shader != null) return
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        // Deterministic fast LCG blue-ish high-frequency noise (zero Random allocation overhead)
        var seed = 0x5A17C3E9
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val luma = (seed ushr 24) and 0xFF
            pixels[i] = Color.argb(255, luma, luma, luma)
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        ditherBitmap = bmp
        ditherNoisePaint.shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    companion object {
        /**
         * Safely applies hardware-accelerated [RenderEffect.createBlurEffect] with [Shader.TileMode.CLAMP]
         * on Android 12+ (API 31+) to prevent dark edge artifacts on heavy blurs.
         * Clears the effect immediately when radius <= 0.5f.
         */
        @JvmStatic
        fun applyClampBlurEffect(target: View?, radiusPx: Float) {
            if (target == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            runCatching {
                if (radiusPx <= 0.5f) {
                    if (target.renderEffect != null) {
                        target.setRenderEffect(null)
                    }
                } else {
                    val clampedRadius = radiusPx.coerceIn(0.5f, 120f)
                    target.setRenderEffect(
                        RenderEffect.createBlurEffect(
                            clampedRadius,
                            clampedRadius,
                            Shader.TileMode.CLAMP,
                        ),
                    )
                }
            }
        }
    }
}
