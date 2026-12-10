package com.zzxxzzxxzx.zxlauncher.sidebar

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionPreferences
import kotlin.math.abs

/**
 * Subtle translucent Edge Handle attached to the left or right edge of the Home Screen.
 * Swiping inward from the edge (or tapping the handle) triggers the Quick Launch Pad.
 */
@Keep
class EdgeSidebarHandleView(
    context: Context,
    private val onTriggerOpen: () -> Unit,
) : View(context) {

    private var side: EdgeSidebarSide = EdgeSidebarSide.RIGHT
    private var handleOpacity: Float = 0.55f

    private var downX = 0f
    private var downY = 0f
    private var triggered = false
    private var touchExpandFraction = 0f
    private var expandAnimator: ValueAnimator? = null

    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val pillRect = RectF()
    private val exclusionRect = Rect()
    private val swipeThresholdPx = dp(24f)
    private val tapSlopPx = dp(12f)
    private val maxExclusionHeightPx = dp(196f).toInt()

    init {
        isClickable = true
        isFocusable = false
        applySystemColors()
    }

    fun configure(side: EdgeSidebarSide, opacity: Float) {
        this.side = side
        this.handleOpacity = opacity.coerceIn(
            EdgeSidebarConfig.MIN_OPACITY,
            EdgeSidebarConfig.MAX_OPACITY,
        )
        applySystemColors()
        invalidate()
    }

    private fun applySystemColors() {
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val fillColor: Int
        val strokeColor: Int

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isNight) {
                fillColor = ContextCompat.getColor(context, android.R.color.system_accent1_200)
                strokeColor = ContextCompat.getColor(context, android.R.color.system_neutral1_100)
            } else {
                fillColor = ContextCompat.getColor(context, android.R.color.system_accent1_600)
                strokeColor = ContextCompat.getColor(context, android.R.color.system_neutral1_800)
            }
        } else {
            val tv = TypedValue()
            fillColor = if (context.theme.resolveAttribute(android.R.attr.colorAccent, tv, true)) {
                if (tv.resourceId != 0) ContextCompat.getColor(context, tv.resourceId) else tv.data
            } else {
                ContextCompat.getColor(context, android.R.color.white)
            }
            strokeColor = fillColor
        }

        pillPaint.color = fillColor
        pillPaint.alpha = (handleOpacity * 255).toInt().coerceIn(40, 255)
        strokePaint.color = strokeColor
        strokePaint.alpha = (handleOpacity * 160).toInt().coerceIn(25, 180)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        updateSystemGestureExclusionRects()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateSystemGestureExclusionRects()
    }

    private fun updateSystemGestureExclusionRects() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            if (visibility == VISIBLE && width > 0 && height > 0) {
                val clampedHeight = height.coerceAtMost(maxExclusionHeightPx)
                val topInset = ((height - clampedHeight) / 2).coerceAtLeast(0)
                exclusionRect.set(0, topInset, width, topInset + clampedHeight)
                ViewCompat.setSystemGestureExclusionRects(this, listOf(exclusionRect))
            } else {
                ViewCompat.setSystemGestureExclusionRects(this, emptyList())
            }
        }
    }

    private fun animateExpand(expanded: Boolean) {
        val target = if (expanded) 1f else 0f
        expandAnimator?.cancel()
        if (!ZXMotionPreferences.isEnabled(context)) {
            touchExpandFraction = target
            invalidate()
            return
        }
        expandAnimator = ValueAnimator.ofFloat(touchExpandFraction, target).apply {
            duration = if (expanded) 220L else 280L
            interpolator = OvershootInterpolator(if (expanded) 1.8f else 1.2f)
            addUpdateListener { anim ->
                touchExpandFraction = (anim.animatedValue as Float).coerceIn(0f, 1.25f)
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        expandAnimator?.cancel()
        expandAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val baseWidth = dp(5f)
        val extraWidth = dp(3.5f) * touchExpandFraction
        val barWidth = baseWidth + extraWidth
        val barHeight = height * (0.62f + 0.14f * touchExpandFraction).coerceAtMost(0.84f)
        val top = (height - barHeight) / 2f
        val edgeMargin = dp(3f) - dp(1f) * touchExpandFraction.coerceIn(0f, 1f)
        val left = if (side == EdgeSidebarSide.LEFT) edgeMargin else width - barWidth - edgeMargin
        pillRect.set(left, top, left + barWidth, top + barHeight)
        val radius = barWidth / 2f
        val dynamicAlpha = ((handleOpacity + 0.28f * touchExpandFraction.coerceIn(0f, 1f)) * 255)
            .toInt()
            .coerceIn(40, 255)
        pillPaint.alpha = dynamicAlpha
        canvas.drawRoundRect(pillRect, radius, radius, pillPaint)
        canvas.drawRoundRect(pillRect, radius, radius, strokePaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                triggered = false
                parent?.requestDisallowInterceptTouchEvent(true)
                ZXHaptics.gestureStart(this)
                animateExpand(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!triggered) {
                    val dx = event.x - downX
                    val dy = abs(event.y - downY)
                    val swipedInward = if (side == EdgeSidebarSide.LEFT) {
                        dx >= swipeThresholdPx
                    } else {
                        dx <= -swipeThresholdPx
                    }
                    if (swipedInward && abs(dx) > dy) {
                        triggered = true
                        ZXHaptics.gestureEnd(this)
                        animateExpand(false)
                        onTriggerOpen()
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                animateExpand(false)
                if (!triggered) {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    if (dx <= tapSlopPx && dy <= tapSlopPx) {
                        ZXHaptics.gestureEnd(this)
                        onTriggerOpen()
                    }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                animateExpand(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics,
        )
}
