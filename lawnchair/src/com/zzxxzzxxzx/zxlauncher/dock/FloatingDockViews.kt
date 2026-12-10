package com.zzxxzzxxzx.zxlauncher.dock

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import kotlin.math.abs

/**
 * Resolves dynamic Material You / Day-Night surface, outline, accent, and text colors
 * without hardcoding any fixed hex colors.
 */
internal object FloatingDockThemeColors {
    fun surfaceColor(context: Context): Int {
        val isNight = isNightMode(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.getColor(
                context,
                if (isNight) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50,
            )
        }
        return resolveAttrColor(
            context,
            android.R.attr.colorBackground,
            if (isNight) Color.DKGRAY else Color.WHITE,
        )
    }

    fun outlineBorderColor(context: Context): Int {
        val isNight = isNightMode(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.getColor(
                context,
                if (isNight) android.R.color.system_neutral2_600 else android.R.color.system_neutral2_300,
            )
        }
        return resolveAttrColor(
            context,
            android.R.attr.colorControlHighlight,
            if (isNight) Color.LTGRAY else Color.GRAY,
        )
    }

    fun accentColor(context: Context): Int {
        val isNight = isNightMode(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.getColor(
                context,
                if (isNight) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
            )
        }
        return resolveAttrColor(context, android.R.attr.colorAccent, Color.WHITE)
    }

    fun onSurfaceColor(context: Context): Int {
        val isNight = isNightMode(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.getColor(
                context,
                if (isNight) android.R.color.system_neutral1_100 else android.R.color.system_neutral1_900,
            )
        }
        return resolveAttrColor(
            context,
            android.R.attr.textColorPrimary,
            if (isNight) Color.WHITE else Color.BLACK,
        )
    }

    private fun isNightMode(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun resolveAttrColor(context: Context, attr: Int, fallback: Int): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(attr, tv, true)) {
            if (tv.resourceId != 0) ContextCompat.getColor(context, tv.resourceId) else tv.data
        } else {
            fallback
        }
    }
}

/**
 * Translucent pill-shaped backdrop with a crisp 1dp system-themed border for Floating Pill Dock.
 */
@Keep
class FloatingDockBackdropView(context: Context) : View(context) {

    private var backgroundOpacity: Float = DockStyleConfig.DEFAULT_BG_OPACITY
    private var cornerRadiusPx: Float = dp(DockStyleConfig.DEFAULT_CORNER_RADIUS_DP)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val drawRect = RectF()

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        refreshThemeColors()
    }

    fun updateStyle(opacity: Float, cornerRadiusDp: Float) {
        backgroundOpacity = opacity.coerceIn(DockStyleConfig.MIN_BG_OPACITY, DockStyleConfig.MAX_BG_OPACITY)
        cornerRadiusPx = dp(cornerRadiusDp.coerceIn(DockStyleConfig.MIN_CORNER_RADIUS_DP, DockStyleConfig.MAX_CORNER_RADIUS_DP))
        refreshThemeColors()
        invalidate()
    }

    fun refreshThemeColors() {
        val baseSurface = FloatingDockThemeColors.surfaceColor(context)
        val baseBorder = FloatingDockThemeColors.outlineBorderColor(context)
        fillPaint.color = baseSurface
        fillPaint.alpha = (backgroundOpacity * 255f).toInt().coerceIn(0, 255)

        borderPaint.color = baseBorder
        val borderAlpha = ((0.22f + backgroundOpacity * 0.45f) * 255f).toInt().coerceIn(36, 180)
        borderPaint.alpha = borderAlpha
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        val halfStroke = borderPaint.strokeWidth / 2f
        drawRect.set(halfStroke, halfStroke, width - halfStroke, height - halfStroke)
        val clampedRadius = cornerRadiusPx.coerceAtMost(minOf(drawRect.width(), drawRect.height()) / 2f)
        if (fillPaint.alpha > 0) {
            canvas.drawRoundRect(drawRect, clampedRadius, clampedRadius, fillPaint)
        }
        canvas.drawRoundRect(drawRect, clampedRadius, clampedRadius, borderPaint)
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)
}

/**
 * Page dots indicator displayed below the Floating Pill Dock when pageCount > 1.
 */
@Keep
class FloatingDockPageDotsView(context: Context) : View(context) {

    private var pageCount: Int = 1
    private var scrollPosition: Float = 0f

    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val inactivePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotRect = RectF()

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        refreshThemeColors()
    }

    fun refreshThemeColors() {
        activePaint.color = FloatingDockThemeColors.accentColor(context)
        activePaint.alpha = 235
        inactivePaint.color = FloatingDockThemeColors.onSurfaceColor(context)
        inactivePaint.alpha = 95
        invalidate()
    }

    fun updateState(totalPages: Int, currentScrollPosition: Float) {
        pageCount = totalPages.coerceIn(DockStyleConfig.MIN_PAGE_COUNT, DockStyleConfig.MAX_PAGE_COUNT)
        scrollPosition = currentScrollPosition.coerceIn(0f, (pageCount - 1).coerceAtLeast(0).toFloat())
        visibility = if (pageCount > 1) VISIBLE else GONE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (pageCount <= 1 || width <= 0 || height <= 0) return

        val dotSize = dp(5.5f)
        val activeDotWidth = dp(16f)
        val spacing = dp(6f)
        val centerY = height / 2f

        val widths = FloatArray(pageCount) { index ->
            val proximity = (1f - abs(scrollPosition - index)).coerceIn(0f, 1f)
            dotSize + (activeDotWidth - dotSize) * proximity
        }
        val totalWidth = widths.sum() + spacing * (pageCount - 1)
        var x = (width - totalWidth) / 2f

        for (i in 0 until pageCount) {
            val w = widths[i]
            val proximity = (1f - abs(scrollPosition - i)).coerceIn(0f, 1f)
            val paint = if (proximity > 0.5f) activePaint else inactivePaint
            dotRect.set(x, centerY - dotSize / 2f, x + w, centerY + dotSize / 2f)
            canvas.drawRoundRect(dotRect, dotSize / 2f, dotSize / 2f, paint)
            x += w + spacing
        }
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)
}

/**
 * Displays app shortcuts for Floating Dock extra pages (Page 2 or Page 3).
 * Respects Layout Lock: hides the '+' add slot and prevents edits when locked.
 */
@Keep
class FloatingDockExtraPageView(
    context: Context,
    private val pageIndex: Int,
    private val onShortcutClick: (DockShortcutItem) -> Unit,
    private val onShortcutLongClick: (pageIndex: Int, itemIndex: Int, item: DockShortcutItem) -> Unit,
    private val onAddClick: (pageIndex: Int) -> Unit,
) : LinearLayout(context) {

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        clipChildren = false
        clipToPadding = false
    }

    fun bind(
        shortcuts: List<ResolvedDockShortcut>,
        maxSlots: Int,
        isLayoutLocked: Boolean,
        showLabels: Boolean,
        iconSizePx: Int,
    ) {
        removeAllViews()
        val safeMaxSlots = maxSlots.coerceIn(1, DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE)
        val textColor = FloatingDockThemeColors.onSurfaceColor(context)
        val accentColor = FloatingDockThemeColors.accentColor(context)

        shortcuts.take(safeMaxSlots).forEachIndexed { idx, resolved ->
            val slot = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                setPadding(dp(4), dp(4), dp(4), dp(4))
                isClickable = true
                isFocusable = true
                isLongClickable = true
                contentDescription = resolved.label
                setOnClickListener {
                    ZXHaptics.clockTick(this)
                    onShortcutClick(resolved.item)
                }
                setOnLongClickListener {
                    ZXHaptics.contextClick(this)
                    onShortcutLongClick(pageIndex, idx, resolved.item)
                    true
                }
            }

            val iconView = ImageView(context).apply {
                layoutParams = LayoutParams(iconSizePx, iconSizePx)
                scaleType = ImageView.ScaleType.FIT_CENTER
                if (resolved.icon != null) {
                    setImageDrawable(resolved.icon)
                } else {
                    setImageResource(android.R.drawable.sym_def_app_icon)
                }
            }
            slot.addView(iconView)

            if (showLabels) {
                val labelView = TextView(context).apply {
                    layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(2)
                    }
                    text = resolved.label
                    setTextColor(textColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                slot.addView(labelView)
            }

            addView(slot)
        }

        // Show subtle '+' add button when unlocked and page has free slots
        if (!isLayoutLocked && shortcuts.size < safeMaxSlots) {
            val addSlot = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                setPadding(dp(4), dp(4), dp(4), dp(4))
                isClickable = true
                isFocusable = true
                contentDescription = context.getString(R.string.zx_dock_add_app)
                setOnClickListener {
                    ZXHaptics.contextClick(this)
                    onAddClick(pageIndex)
                }
            }

            val badgeSize = (iconSizePx * 0.78f).toInt().coerceAtLeast(dp(34))
            val circleBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(38, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                setStroke(dp(1), Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
            }
            val plusText = TextView(context).apply {
                layoutParams = LayoutParams(badgeSize, badgeSize)
                gravity = Gravity.CENTER
                text = "+"
                setTextColor(accentColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                background = circleBg
            }
            addSlot.addView(plusText)
            addView(addSlot)
        } else if (isLayoutLocked && shortcuts.isEmpty()) {
            val emptyLabel = TextView(context).apply {
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
                text = context.getString(R.string.zx_dock_extra_page_empty_locked, pageIndex + 1)
                setTextColor(Color.argb(170, Color.red(textColor), Color.green(textColor), Color.blue(textColor)))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                gravity = Gravity.CENTER
            }
            addView(emptyLabel)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}
