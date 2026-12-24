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
import android.view.VelocityTracker
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionPreferences
import kotlin.math.abs

/**
 * Subtle translucent Edge Handle attached to the left or right edge of the Home Screen.
 * Expands and brightens proportionally as the user drags inward, fires threshold haptic feedback,
 * passes swipe velocity to the Quick Launch Pad, and gently fades when idle.
 */
@Keep
class EdgeSidebarHandleView(
    context: Context,
    private val onTriggerOpen: (velocityPxPerSec: Float) -> Unit,
) : View(context) {

    private var side: EdgeSidebarSide = EdgeSidebarSide.RIGHT
    private var handleOpacity: Float = 0.55f

    private var downX = 0f
    private var downY = 0f
    private var triggered = false
    private var isTouching = false
    private var touchExpandFraction = 0f
    private var dragProgress = 0f
    private var idleAlphaMultiplier = 1f
    private var expandSpringAnim: SpringAnimation? = null
    private var dragReleaseSpringAnim: SpringAnimation? = null
    private var idleFadeAnimator: ValueAnimator? = null
    private var velocityTracker: VelocityTracker? = null

    private val idleFadeRunnable = Runnable {
        if (!isTouching && visibility == VISIBLE) {
            animateIdleAlpha(IDLE_ALPHA_MULTIPLIER)
        }
    }

    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val pillRect = RectF()
    private val exclusionRect = Rect()
    private val exclusionRectList = listOf(exclusionRect)
    private val swipeThresholdPx = dp(24f)
    private val tapSlopPx = dp(12f)
    private val maxExclusionHeightPx = dp(196f).toInt()

    init {
        isClickable = true
        isFocusable = true
        contentDescription = context.getString(R.string.zx_sidebar_handle_desc)
        applySystemColors()
    }

    fun configure(side: EdgeSidebarSide, opacity: Float) {
        this.side = side
        this.handleOpacity = opacity.coerceIn(
            EdgeSidebarConfig.MIN_OPACITY,
            EdgeSidebarConfig.MAX_OPACITY,
        )
        applySystemColors()
        wakeFromIdleAndReschedule()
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

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (visibility == VISIBLE) {
            wakeFromIdleAndReschedule()
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        updateSystemGestureExclusionRects()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateSystemGestureExclusionRects()
        if (visibility == VISIBLE) {
            wakeFromIdleAndReschedule()
        } else {
            removeCallbacks(idleFadeRunnable)
            idleFadeAnimator?.cancel()
        }
    }

    private fun wakeFromIdleAndReschedule() {
        removeCallbacks(idleFadeRunnable)
        animateIdleAlpha(1f)
        if (!isTouching && visibility == VISIBLE) {
            postDelayed(idleFadeRunnable, IDLE_FADE_DELAY_MS)
        }
    }

    fun stopAnimationsImmediately() {
        removeCallbacks(idleFadeRunnable)
        expandSpringAnim?.cancel()
        expandSpringAnim = null
        dragReleaseSpringAnim?.cancel()
        dragReleaseSpringAnim = null
        idleFadeAnimator?.cancel()
        idleFadeAnimator = null
        recycleVelocityTracker()
        triggered = false
        isTouching = false
        parent?.requestDisallowInterceptTouchEvent(false)
        touchExpandFraction = 0f
        dragProgress = 0f
        invalidate()
    }

    private fun animateIdleAlpha(target: Float) {
        if (abs(idleAlphaMultiplier - target) < 0.01f) {
            idleFadeAnimator?.cancel()
            return
        }
        idleFadeAnimator?.cancel()
        val lowPower = SmartBatterySaverManager.isPowerSavingActive(context)
        if (!ZXMotionPreferences.isEnabled(context) || lowPower) {
            idleAlphaMultiplier = target
            invalidate()
            return
        }
        idleFadeAnimator = ValueAnimator.ofFloat(idleAlphaMultiplier, target).apply {
            duration = if (target < idleAlphaMultiplier) IDLE_FADE_OUT_MS else IDLE_WAKE_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                idleAlphaMultiplier = (anim.animatedValue as Float).coerceIn(0.2f, 1f)
                invalidate()
            }
            start()
        }
    }

    private fun updateSystemGestureExclusionRects() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            if (visibility == VISIBLE && width > 0 && height > 0) {
                val clampedHeight = height.coerceAtMost(maxExclusionHeightPx)
                val topInset = ((height - clampedHeight) / 2).coerceAtLeast(0)
                exclusionRect.set(0, topInset, width, topInset + clampedHeight)
                ViewCompat.setSystemGestureExclusionRects(this, exclusionRectList)
            } else {
                ViewCompat.setSystemGestureExclusionRects(this, emptyList())
            }
        }
    }

    private fun animateExpand(expanded: Boolean) {
        val target = if (expanded) 1f else 0f
        expandSpringAnim?.cancel()
        dragReleaseSpringAnim?.cancel()
        val lowPower = SmartBatterySaverManager.isPowerSavingActive(context)
        if (!ZXMotionPreferences.isEnabled(context) || lowPower) {
            touchExpandFraction = target
            if (!expanded) dragProgress = 0f
            invalidate()
            return
        }
        val expandHolder = FloatValueHolder(touchExpandFraction * 1000f)
        expandSpringAnim = SpringAnimation(expandHolder).apply {
            spring = SpringForce(target * 1000f).apply {
                dampingRatio = if (expanded) 0.58f else 0.68f
                stiffness = if (expanded) 620f else 420f
            }
            addUpdateListener { _, value, _ ->
                touchExpandFraction = (value / 1000f).coerceIn(0f, 1.35f)
                invalidate()
            }
            start()
        }
        if (!expanded && dragProgress > 0.001f) {
            val dragHolder = FloatValueHolder(dragProgress * 1000f)
            dragReleaseSpringAnim = SpringAnimation(dragHolder).apply {
                spring = SpringForce(0f).apply {
                    dampingRatio = 0.70f
                    stiffness = 460f
                }
                addUpdateListener { _, value, _ ->
                    dragProgress = (value / 1000f).coerceIn(0f, 1.35f)
                    invalidate()
                }
                start()
            }
        }
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(idleFadeRunnable)
        expandSpringAnim?.cancel()
        expandSpringAnim = null
        dragReleaseSpringAnim?.cancel()
        dragReleaseSpringAnim = null
        idleFadeAnimator?.cancel()
        idleFadeAnimator = null
        recycleVelocityTracker()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val combinedExpand = maxOf(touchExpandFraction, dragProgress).coerceIn(0f, 1.35f)
        val baseWidth = dp(5f)
        val extraWidth = dp(4f) * combinedExpand
        val barWidth = baseWidth + extraWidth
        val barHeight = height * (0.60f + 0.18f * combinedExpand).coerceAtMost(0.88f)
        val top = (height - barHeight) / 2f
        val baseMargin = dp(3f)
        val inwardPullPx = dp(4f) * dragProgress.coerceIn(0f, 1.2f)
        val edgeMargin = (baseMargin - dp(1f) * touchExpandFraction.coerceIn(0f, 1f) + inwardPullPx)
            .coerceIn(dp(1.5f), (width - barWidth - dp(1f)).coerceAtLeast(dp(1.5f)))
        val left = if (side == EdgeSidebarSide.LEFT) edgeMargin else width - barWidth - edgeMargin
        pillRect.set(left, top, left + barWidth, top + barHeight)
        val radius = barWidth / 2f

        val restingOpacity = handleOpacity * idleAlphaMultiplier
        val brightenedOpacity = (restingOpacity + 0.36f * combinedExpand.coerceIn(0f, 1f)).coerceIn(0.15f, 1f)
        pillPaint.alpha = (brightenedOpacity * 255).toInt().coerceIn(32, 255)
        strokePaint.alpha = (brightenedOpacity * 190).toInt().coerceIn(20, 220)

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
                isTouching = true
                dragProgress = 0f
                removeCallbacks(idleFadeRunnable)
                animateIdleAlpha(1f)
                recycleVelocityTracker()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                parent?.requestDisallowInterceptTouchEvent(true)
                ZXHaptics.gestureStart(this)
                animateExpand(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                if (!triggered) {
                    val dx = event.x - downX
                    val dy = abs(event.y - downY)
                    val inwardDx = if (side == EdgeSidebarSide.LEFT) dx else -dx
                    dragProgress = (inwardDx / swipeThresholdPx).coerceIn(0f, 1.35f)
                    invalidate()

                    if (inwardDx >= swipeThresholdPx && abs(dx) > dy) {
                        triggered = true
                        velocityTracker?.computeCurrentVelocity(1000, MAX_FLING_VELOCITY_PX)
                        val vx = velocityTracker?.xVelocity ?: 0f
                        val inwardVelocity = (if (side == EdgeSidebarSide.LEFT) vx else -vx)
                            .coerceAtLeast(0f)
                        ZXHaptics.confirm(this)
                        animateExpand(false)
                        onTriggerOpen(inwardVelocity)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                isTouching = false
                parent?.requestDisallowInterceptTouchEvent(false)
                animateExpand(false)
                if (!triggered) {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    if (dx <= tapSlopPx && dy <= tapSlopPx) {
                        performClick()
                    }
                }
                recycleVelocityTracker()
                postDelayed(idleFadeRunnable, IDLE_FADE_DELAY_MS)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isTouching = false
                parent?.requestDisallowInterceptTouchEvent(false)
                animateExpand(false)
                recycleVelocityTracker()
                postDelayed(idleFadeRunnable, IDLE_FADE_DELAY_MS)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        ZXHaptics.gestureEnd(this)
        onTriggerOpen(0f)
        return true
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics,
        )

    companion object {
        private const val IDLE_FADE_DELAY_MS = 2800L
        private const val IDLE_FADE_OUT_MS = 450L
        private const val IDLE_WAKE_MS = 140L
        private const val IDLE_ALPHA_MULTIPLIER = 0.45f
        private const val MAX_FLING_VELOCITY_PX = 8000f
    }
}
