package com.zzxxzzxxzx.zxlauncher.workspace

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Keep
import app.lawnchair.launcherNullable
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.popup.PopupContainerWithArrow
import com.android.launcher3.views.ActivityContext
import kotlin.math.abs

/**
 * Custom [PopupContainerWithArrow] instantiated via LawnchairLayoutFactory.
 *
 * Fixes:
 * 1. Prevents NullPointerException in AOSP LauncherPopupItemDragHandler when long-pressing
 *    a deep shortcut while Home Layout Lock is active (Workspace.beginDragShared returns null).
 * 2. Prevents bottom shortcut buttons from clipping off-screen in compact/landscape layouts.
 * 3. Keeps the popup arrow aligned with the popup bounds (or hidden when vertically clamped).
 */
@Keep
class ZxPopupContainerWithArrow<T> @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : PopupContainerWithArrow<T>(context, attrs, defStyleAttr) where T : Context, T : ActivityContext {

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

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val dragLayer = runCatching { popupContainer }.getOrNull() ?: return
        val insets = dragLayer.insets
        val maxHeight = (dragLayer.height - insets.top - insets.bottom).coerceAtLeast(0)
        if (maxHeight > 0 && measuredHeight > maxHeight) {
            // Compact vertical padding on child shortcut rows so all buttons stay inside screen bounds.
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
