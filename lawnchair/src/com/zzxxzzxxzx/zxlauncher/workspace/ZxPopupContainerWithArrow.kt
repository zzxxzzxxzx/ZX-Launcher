package com.zzxxzzxxzx.zxlauncher.workspace

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Keep
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import app.lawnchair.launcherNullable
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.popup.PopupContainerWithArrow
import com.android.launcher3.views.ActivityContext
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionPreferences
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import kotlin.math.abs

/**
 * Custom [PopupContainerWithArrow] instantiated via LawnchairLayoutFactory.
 *
 * Fixes & Enhancements:
 * 1. Prevents NullPointerException in AOSP LauncherPopupItemDragHandler when long-pressing
 *    a deep shortcut while Home Layout Lock is active (Workspace.beginDragShared returns null).
 * 2. Prevents bottom shortcut buttons from clipping off-screen in compact/landscape layouts.
 * 3. Keeps the popup arrow aligned with the popup bounds (or hidden when vertically clamped).
 * 4. Applies Material 3 Expressive AndroidX [SpringAnimation] pop-in physics when opening.
 */
@Keep
class ZxPopupContainerWithArrow<T> @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : PopupContainerWithArrow<T>(context, attrs, defStyleAttr) where T : Context, T : ActivityContext {

    private var hasPlayedExpressiveOpen = false
    private var hasCompacted = false
    private var openScaleXAnim: SpringAnimation? = null
    private var openScaleYAnim: SpringAnimation? = null
    private var openTranslateYAnim: SpringAnimation? = null
    private var openAlphaAnim: SpringAnimation? = null
    private var activeSpringCount = 0

    override fun setPopupItemDragHandler(popupItemDragHandler: PopupItemDragHandler?) {
        if (popupItemDragHandler == null) {
            super.setPopupItemDragHandler(null)
            return
        }
        val wrapped = object : PopupItemDragHandler {
            override fun onTouch(v: View, ev: MotionEvent): Boolean {
                return popupItemDragHandler.onTouch(v, ev)
            }

            override fun onLongClick(v: View): Boolean {
                val prefs2 = PreferenceManager2.getInstance(context)
                if (prefs2.lockHomeScreen.firstCached(prefs2)) {
                    runCatching {
                        context.launcherNullable?.workspace?.showHomeScreenLockedToast()
                    }
                    return false
                }
                return runCatching { popupItemDragHandler.onLongClick(v) }.getOrDefault(false)
            }
        }
        super.setPopupItemDragHandler(wrapped)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!hasPlayedExpressiveOpen &&
            ZXMotionPreferences.isEnabled(context) &&
            ZXMotionSpecs.isSystemMotionEnabled(context)
        ) {
            hasPlayedExpressiveOpen = true
            post { playExpressiveOpenSpring() }
        }
    }

    override fun onDetachedFromWindow() {
        cancelOpenSprings()
        super.onDetachedFromWindow()
    }

    private fun cancelOpenSprings() {
        openScaleXAnim?.cancel()
        openScaleXAnim = null
        openScaleYAnim?.cancel()
        openScaleYAnim = null
        openTranslateYAnim?.cancel()
        openTranslateYAnim = null
        openAlphaAnim?.cancel()
        openAlphaAnim = null
        activeSpringCount = 0
        setLayerType(LAYER_TYPE_NONE, null)
    }

    private fun playExpressiveOpenSpring() {
        if (!isAttachedToWindow || width == 0 || height == 0) return
        cancelOpenSprings()
        val durationScale = ZXMotionSpecs.animatorDurationScale(context)
        if (durationScale <= 0f) return

        val slideStartPx = 8f * resources.displayMetrics.density
        scaleX = 0.90f
        scaleY = 0.90f
        translationY = slideStartPx
        alpha = 0f

        val stiffness = (560f / (durationScale * durationScale)).coerceIn(120f, 2400f)
        setLayerType(LAYER_TYPE_HARDWARE, null)
        activeSpringCount = 4

        val onSpringEnd = DynamicAnimation.OnAnimationEndListener { _, _, _, _ ->
            activeSpringCount = (activeSpringCount - 1).coerceAtLeast(0)
            if (activeSpringCount == 0) {
                setLayerType(LAYER_TYPE_NONE, null)
            }
        }

        openScaleXAnim = SpringAnimation(this, DynamicAnimation.SCALE_X, 1f).apply {
            spring = SpringForce(1f).apply {
                dampingRatio = 0.78f
                this.stiffness = stiffness
            }
            addEndListener(onSpringEnd)
            start()
        }
        openScaleYAnim = SpringAnimation(this, DynamicAnimation.SCALE_Y, 1f).apply {
            spring = SpringForce(1f).apply {
                dampingRatio = 0.78f
                this.stiffness = stiffness
            }
            addEndListener(onSpringEnd)
            start()
        }
        openTranslateYAnim = SpringAnimation(this, DynamicAnimation.TRANSLATION_Y, 0f).apply {
            spring = SpringForce(0f).apply {
                dampingRatio = 0.82f
                this.stiffness = stiffness
            }
            addEndListener(onSpringEnd)
            start()
        }
        openAlphaAnim = SpringAnimation(this, DynamicAnimation.ALPHA, 1f).apply {
            spring = SpringForce(1f).apply {
                dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
                this.stiffness = (stiffness * 1.4f).coerceAtMost(3200f)
            }
            addEndListener(onSpringEnd)
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val dragLayer = runCatching { popupContainer }.getOrNull() ?: return
        val insets = dragLayer.insets
        val maxHeight = (dragLayer.height - insets.top - insets.bottom).coerceAtLeast(0)
        if (maxHeight > 0 && measuredHeight > maxHeight && !hasCompacted) {
            hasCompacted = true
            // Compact vertical padding on child shortcut rows once so all buttons stay inside screen bounds.
            compactShortcutRows(this)
            val constrainedHeightSpec = MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST)
            super.onMeasure(widthMeasureSpec, constrainedHeightSpec)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val prevY = y
        super.onLayout(changed, l, t, r, b)

        val dragLayer = runCatching { popupContainer }.getOrNull() ?: return
        val insets = dragLayer.insets
        val maxX = (dragLayer.width - insets.right - measuredWidth).coerceAtLeast(insets.left)
        val maxY = (dragLayer.height - insets.bottom - measuredHeight).coerceAtLeast(insets.top)

        val clampedX = x.coerceIn(insets.left.toFloat(), maxX.toFloat())
        val clampedY = y.coerceIn(insets.top.toFloat(), maxY.toFloat())
        if (abs(clampedX - x) > 0.5f) {
            x = clampedX
        }
        if (abs(clampedY - y) > 0.5f) {
            y = clampedY
        }

        val arrow = mArrow ?: return
        if (arrow.visibility == View.VISIBLE) {
            val verticallyClamped = abs(y - prevY) > 1f
            if (verticallyClamped) {
                arrow.visibility = View.INVISIBLE
            } else {
                val minArrowX = x + mOutlineRadius
                val maxArrowX = (x + measuredWidth - mOutlineRadius - mArrowWidth).coerceAtLeast(minArrowX)
                arrow.x = arrow.x.coerceIn(minArrowX, maxArrowX)
            }
        }
    }

    private fun compactShortcutRows(group: ViewGroup) {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is ViewGroup) {
                val minPad = (4 * resources.displayMetrics.density).toInt()
                if (child.paddingTop > minPad || child.paddingBottom > minPad) {
                    child.setPadding(child.paddingLeft, minPad, child.paddingRight, minPad)
                }
                if (child.minimumHeight > 0) {
                    child.minimumHeight = (child.minimumHeight * 0.75f).toInt()
                }
                compactShortcutRows(child)
            }
        }
    }
}
