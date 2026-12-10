package com.zzxxzzxxzx.zxlauncher.dock

import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import androidx.annotation.Keep
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.LauncherState
import com.android.launcher3.util.TouchController
import kotlin.math.abs

/**
 * Intercepts horizontal swipes strictly inside the Floating Pill Dock bounds when Multi-Page Dock
 * is active (pageCount > 1), leaving Workspace horizontal swipes and vertical App Drawer swipes untouched.
 */
@Keep
class FloatingDockTouchController(
    private val launcher: LawnchairLauncher,
    private val dockController: FloatingDockController,
) : TouchController {

    private val touchSlop = ViewConfiguration.get(launcher).scaledTouchSlop.toFloat()
    private val maxFlingVelocity = ViewConfiguration.get(launcher).scaledMaximumFlingVelocity.toFloat()

    private var trackingDockTouch = false
    private var isDragging = false
    private var downX = 0f
    private var downY = 0f
    private var velocityTracker: VelocityTracker? = null

    override fun onControllerInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isDragging = false
                trackingDockTouch = canHandleDockSwipe(ev)
                if (trackingDockTouch) {
                    downX = ev.x
                    downY = ev.y
                    recycleVelocityTracker()
                    velocityTracker = VelocityTracker.obtain().apply { addMovement(ev) }
                }
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                if (!trackingDockTouch) return false
                velocityTracker?.addMovement(ev)
                val dx = ev.x - downX
                val dy = ev.y - downY
                val absDx = abs(dx)
                val absDy = abs(dy)

                if (absDy > touchSlop && absDy >= absDx) {
                    // Predominantly vertical swipe — yield cleanly to vertical gestures / App Drawer
                    trackingDockTouch = false
                    recycleVelocityTracker()
                    return false
                }

                if (absDx > touchSlop && absDx > absDy * 1.15f) {
                    isDragging = true
                    dockController.beginHorizontalDrag()
                    dockController.updateHorizontalDrag(dx)
                    return true
                }
                return false
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                trackingDockTouch = false
                isDragging = false
                recycleVelocityTracker()
                return false
            }
        }
        return false
    }

    override fun onControllerTouchEvent(ev: MotionEvent): Boolean {
        if (!isDragging) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(ev)
                dockController.updateHorizontalDrag(ev.x - downX)
                return true
            }

            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(ev)
                velocityTracker?.computeCurrentVelocity(1000, maxFlingVelocity)
                val vx = velocityTracker?.xVelocity ?: 0f
                isDragging = false
                trackingDockTouch = false
                recycleVelocityTracker()
                dockController.endHorizontalDrag(vx)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                trackingDockTouch = false
                recycleVelocityTracker()
                dockController.endHorizontalDrag(0f)
                return true
            }
        }
        return true
    }

    private fun canHandleDockSwipe(ev: MotionEvent): Boolean {
        if (!dockController.isFloatingMultiPageActive()) return false
        if (!launcher.isInState(LauncherState.NORMAL)) return false
        if (AbstractFloatingView.getTopOpenView(launcher) != null) return false
        return dockController.isPointInDockBounds(ev.x, ev.y)
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }
}
