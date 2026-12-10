package com.zzxxzzxxzx.zxlauncher.smartfolder

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import app.lawnchair.LawnchairLauncher
import app.lawnchair.launcherNullable
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.CellLayout
import com.android.launcher3.DropTarget
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.celllayout.CellPosMapper
import com.android.launcher3.dragndrop.DragOptions
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.logging.StatsLogManager
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.touch.ItemClickHandler
import com.android.launcher3.touch.ItemLongClickListener
import com.android.launcher3.views.OptionsPopupView
import kotlin.math.roundToInt

/**
 * Custom [FolderIcon] subclass instantiated via LawnchairLayoutFactory.
 * Supports toggling desktop folders between 1x1 normal mode and 2x2 / 3x3 expanded grid modes
 * where apps can be launched directly from the Home Screen.
 */
@Keep
class ZxSmartFolderIcon @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FolderIcon(context, attrs) {

    private var expandedContainer: FrameLayout? = null
    private var expandedGrid: GridLayout? = null
    private var activeMode: SmartFolderMode = SmartFolderMode.NORMAL_1X1
    private var delegateLongClickListener: OnLongClickListener? = null
    private var activePopup: OptionsPopupView<LawnchairLauncher>? = null
    private var savedPadding: Rect? = null

    private val isDesktopFolder: Boolean
        get() = mInfo != null && mInfo.container == LauncherSettings.Favorites.CONTAINER_DESKTOP

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncModeFromInfoAndRender()
    }

    override fun onDetachedFromWindow() {
        runCatching { activePopup?.close(false) }
        activePopup = null
        super.onDetachedFromWindow()
    }

    override fun onItemsChanged(animate: Boolean) {
        super.onItemsChanged(animate)
        if (activeMode.isExpanded) {
            populateExpandedGrid()
        }
    }

    override fun onTitleChanged(title: CharSequence?) {
        super.onTitleChanged(title)
        if (activeMode.isExpanded) {
            contentDescription = getAccessiblityTitle(title)
        }
    }

    override fun getWorkspaceVisualDragBounds(bounds: Rect) {
        if (activeMode.isExpanded) {
            val container = expandedContainer
            if (container != null && container.width > 0 && container.height > 0) {
                bounds.set(container.left, container.top, container.right, container.bottom)
                return
            }
            bounds.set(0, 0, width, height)
            return
        }
        super.getWorkspaceVisualDragBounds(bounds)
    }

    override fun setOnLongClickListener(l: OnLongClickListener?) {
        delegateLongClickListener = l
        super.setOnLongClickListener { view ->
            if (isDesktopFolder && handleSmartFolderLongClick()) {
                true
            } else {
                delegateLongClickListener?.onLongClick(view) == true
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (activeMode.isExpanded) {
            val container = expandedContainer ?: return
            if (savedPadding == null) {
                savedPadding = Rect(paddingLeft, paddingTop, paddingRight, paddingBottom)
            }
            if (paddingLeft != 0 || paddingTop != 0 || paddingRight != 0 || paddingBottom != 0) {
                setPadding(0, 0, 0, 0)
            }
            val width = MeasureSpec.getSize(widthMeasureSpec)
            val height = MeasureSpec.getSize(heightMeasureSpec)
            val lp = container.layoutParams as? MarginLayoutParams
            val horizontalMargins = (lp?.leftMargin ?: 0) + (lp?.rightMargin ?: 0)
            val verticalMargins = (lp?.topMargin ?: 0) + (lp?.bottomMargin ?: 0)
            container.measure(
                MeasureSpec.makeMeasureSpec((width - horizontalMargins).coerceAtLeast(0), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((height - verticalMargins).coerceAtLeast(0), MeasureSpec.EXACTLY),
            )
            setMeasuredDimension(width, height)
        }
    }

    private fun resolveEffectiveMode(): SmartFolderMode {
        val info = mInfo ?: return SmartFolderMode.NORMAL_1X1
        if (info.container != LauncherSettings.Favorites.CONTAINER_DESKTOP) {
            return SmartFolderMode.NORMAL_1X1
        }
        val stored = SmartFolderStorage.getMode(context, info.id)
        if (stored.isExpanded) {
            return stored
        }
        return SmartFolderMode.fromSpan(info.spanX, info.spanY)
    }

    private fun syncModeFromInfoAndRender() {
        var mode = resolveEffectiveMode()

        // Reconcile CellLayout span after AOSP WorkspaceItemProcessor resets folder spanX/spanY to 1x1 on reload.
        val cellLayout = parent?.parent as? CellLayout
        val lp = layoutParams as? CellLayoutLayoutParams
        val info = mInfo
        if (cellLayout != null && lp != null && info != null) {
            if (mode.isExpanded) {
                val fits = lp.cellX >= 0 &&
                    lp.cellY >= 0 &&
                    lp.cellX + mode.span <= cellLayout.countX &&
                    lp.cellY + mode.span <= cellLayout.countY
                if (!fits) {
                    mode = SmartFolderMode.NORMAL_1X1
                } else if (lp.cellHSpan != mode.span || lp.cellVSpan != mode.span || info.spanX != mode.span || info.spanY != mode.span) {
                    runCatching {
                        cellLayout.markCellsAsUnoccupiedForView(this)
                        info.spanX = mode.span
                        info.spanY = mode.span
                        lp.cellHSpan = mode.span
                        lp.cellVSpan = mode.span
                        cellLayout.markCellsAsOccupiedForView(this)
                        (parent as? View)?.requestLayout()
                    }
                }
            } else if (lp.cellHSpan != 1 || lp.cellVSpan != 1) {
                runCatching {
                    cellLayout.markCellsAsUnoccupiedForView(this)
                    info.spanX = 1
                    info.spanY = 1
                    lp.cellHSpan = 1
                    lp.cellVSpan = 1
                    cellLayout.markCellsAsOccupiedForView(this)
                    (parent as? View)?.requestLayout()
                }
            }
        }

        activeMode = mode

        if (!mode.isExpanded) {
            expandedContainer?.visibility = View.GONE
            savedPadding?.let {
                setPadding(it.left, it.top, it.right, it.bottom)
                savedPadding = null
            }
            super.setIconVisible(true)
            val prefs2 = PreferenceManager2.getInstance(context)
            val showLabels = runCatching { prefs2.showIconLabelsOnHomeScreen.firstCached(prefs2) }.getOrDefault(true)
            getFolderName()?.visibility = if (showLabels) View.VISIBLE else View.GONE
            requestLayout()
            invalidate()
            return
        }

        ensureExpandedViews()
        super.setIconVisible(false)
        getFolderName()?.visibility = View.GONE
        expandedContainer?.visibility = View.VISIBLE
        updateExpandedBackground()
        populateExpandedGrid()
        requestLayout()
        invalidate()
    }

    private fun ensureExpandedViews() {
        if (expandedContainer != null) return

        val outerMargin = dpToPx(6f)
        val innerPadding = dpToPx(10f)

        val container = FrameLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
                setMargins(outerMargin, outerMargin, outerMargin, outerMargin)
            }
            setPadding(innerPadding, innerPadding, innerPadding, innerPadding)
            clipToPadding = false
            clipChildren = true
            isClickable = true
            isLongClickable = true
            setOnClickListener { openParentFolder() }
            setOnLongClickListener { handleSmartFolderLongClick() }
        }

        val grid = GridLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
        }

        container.addView(grid)
        addView(container)
        expandedContainer = container
        expandedGrid = grid
    }

    private fun updateExpandedBackground() {
        val container = expandedContainer ?: return
        val prefs2 = PreferenceManager2.getInstance(context)
        val opacity = prefs2.folderPreviewBackgroundOpacity.firstCached(prefs2).coerceIn(0.15f, 1f)

        val baseSurfaceColor = resolveSystemSurfaceColor()
        val strokeColor = resolveSystemOutlineColor()
        val alpha = (opacity * 255f).roundToInt().coerceIn(38, 255)
        val fillColor = Color.argb(
            alpha,
            Color.red(baseSurfaceColor),
            Color.green(baseSurfaceColor),
            Color.blue(baseSurfaceColor),
        )
        val borderColor = Color.argb(
            (alpha * 0.45f).roundToInt().coerceIn(24, 140),
            Color.red(strokeColor),
            Color.green(strokeColor),
            Color.blue(strokeColor),
        )

        val cornerRadius = dpToPx(if (activeMode == SmartFolderMode.EXPANDED_3X3) 26f else 22f).toFloat()
        container.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            this.cornerRadius = cornerRadius
            setColor(fillColor)
            setStroke(dpToPx(1f), borderColor)
        }
    }

    private fun populateExpandedGrid() {
        val grid = expandedGrid ?: return
        val info = mInfo ?: return
        val span = activeMode.span.coerceAtLeast(2)
        val totalSlots = span * span

        grid.removeAllViews()
        grid.columnCount = span
        grid.rowCount = span

        val items = info.getContents()
            .filterIsInstance<WorkspaceItemInfo>()
            .sortedBy { it.rank }
        val hasOverflow = items.size > totalSlots
        val directAppCount = if (hasOverflow) totalSlots - 1 else items.size.coerceAtMost(totalSlots)
        val cellPadding = dpToPx(if (span == 3) 4f else 6f)

        for (index in 0 until totalSlots) {
            val row = index / span
            val col = index % span
            val cellParams = GridLayout.LayoutParams(
                GridLayout.spec(row, 1f),
                GridLayout.spec(col, 1f),
            ).apply {
                width = 0
                height = 0
                setGravity(Gravity.FILL)
            }

            when {
                index < directAppCount -> {
                    val appItem = items[index]
                    val iconView = ImageView(context).apply {
                        layoutParams = cellParams
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setPadding(cellPadding, cellPadding, cellPadding, cellPadding)
                        contentDescription = appItem.title
                        setImageDrawable(appItem.newIcon(context))
                        isClickable = true
                        isLongClickable = true
                        setOnClickListener { clickedView ->
                            launchItemDirectly(clickedView, appItem)
                        }
                        setOnLongClickListener { handleSmartFolderLongClick() }
                    }
                    grid.addView(iconView)
                }

                index == totalSlots - 1 && (hasOverflow || items.size >= totalSlots - 1) -> {
                    val expandButton = createExpandMoreCell(
                        overflowItems = if (hasOverflow) items.drop(directAppCount) else emptyList(),
                        cellParams = cellParams,
                        paddingPx = cellPadding,
                    )
                    grid.addView(expandButton)
                }

                else -> {
                    val spacer = View(context).apply {
                        layoutParams = cellParams
                        isClickable = true
                        isLongClickable = true
                        setOnClickListener { openParentFolder() }
                        setOnLongClickListener { handleSmartFolderLongClick() }
                    }
                    grid.addView(spacer)
                }
            }
        }
    }

    private fun createExpandMoreCell(
        overflowItems: List<WorkspaceItemInfo>,
        cellParams: GridLayout.LayoutParams,
        paddingPx: Int,
    ): View {
        val wrapper = FrameLayout(context).apply {
            layoutParams = cellParams
            setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
            contentDescription = context.getString(R.string.zx_smart_folder_expand_all)
            isClickable = true
            isLongClickable = true
            setOnClickListener { openParentFolder() }
            setOnLongClickListener { handleSmartFolderLongClick() }
        }

        val badgeColor = resolveSystemAccentContainerColor()
        val miniContainer = GridLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            columnCount = 2
            rowCount = 2
            val miniPad = dpToPx(5f)
            setPadding(miniPad, miniPad, miniPad, miniPad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(14f).toFloat()
                setColor(badgeColor)
            }
        }

        val dotColor = resolveSystemOnAccentContainerColor()
        val previewCount = 4
        for (i in 0 until previewCount) {
            val miniParams = GridLayout.LayoutParams(
                GridLayout.spec(i / 2, 1f),
                GridLayout.spec(i % 2, 1f),
            ).apply {
                width = 0
                height = 0
                val m = dpToPx(1.5f)
                setMargins(m, m, m, m)
                setGravity(Gravity.FILL)
            }
            val item = overflowItems.getOrNull(i)
            val miniView = ImageView(context).apply {
                layoutParams = miniParams
                scaleType = ImageView.ScaleType.FIT_CENTER
                if (item != null) {
                    setImageDrawable(item.newIcon(context))
                } else {
                    setImageDrawable(
                        GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(dotColor)
                        },
                    )
                    val dotPad = dpToPx(3f)
                    setPadding(dotPad, dotPad, dotPad, dotPad)
                }
            }
            miniContainer.addView(miniView)
        }

        wrapper.addView(miniContainer)
        return wrapper
    }

    private fun launchItemDirectly(view: View, item: WorkspaceItemInfo) {
        val launcher = context.launcherNullable
        if (launcher != null) {
            view.tag = item
            runCatching {
                ItemClickHandler.onClickAppShortcut(view, item, launcher)
            }.onFailure {
                val intent = item.intent
                if (intent != null) {
                    launcher.startActivitySafely(view, intent, item)
                } else {
                    openParentFolder()
                }
            }
        } else {
            openParentFolder()
        }
    }

    private fun openParentFolder() {
        val folder = getFolder() ?: return
        if (!folder.isOpen && !folder.isDestroyed) {
            folder.animateOpen()
        }
    }

    private fun handleSmartFolderLongClick(): Boolean {
        val launcher = context.launcherNullable ?: return false
        val info = mInfo ?: return false
        if (info.container != LauncherSettings.Favorites.CONTAINER_DESKTOP) return false
        if (!ItemLongClickListener.canStartDrag(launcher) || !launcher.isInState(LauncherState.NORMAL)) {
            return false
        }

        val prefs2 = PreferenceManager2.getInstance(launcher)
        val isLocked = prefs2.lockHomeScreen.firstCached(prefs2)
        if (isLocked) {
            runCatching { launcher.workspace?.showHomeScreenLockedToast() }
            return true
        }

        val bounds = Rect()
        launcher.dragLayer.getDescendantRectRelativeToSelf(this, bounds)

        val options = buildList {
            if (activeMode.isExpanded) {
                add(
                    OptionsPopupView.OptionItem(
                        launcher,
                        R.string.zx_smart_folder_expand_all,
                        R.drawable.ic_folder,
                        StatsLogManager.LauncherEvent.IGNORE,
                    ) {
                        openParentFolder()
                        true
                    },
                )
            }
            if (activeMode != SmartFolderMode.NORMAL_1X1) {
                add(
                    OptionsPopupView.OptionItem(
                        launcher,
                        R.string.zx_smart_folder_mode_normal,
                        R.drawable.ic_folder,
                        StatsLogManager.LauncherEvent.IGNORE,
                    ) {
                        applyFolderMode(launcher, info, SmartFolderMode.NORMAL_1X1)
                        true
                    },
                )
            }
            if (activeMode != SmartFolderMode.EXPANDED_2X2) {
                add(
                    OptionsPopupView.OptionItem(
                        launcher,
                        R.string.zx_smart_folder_mode_2x2,
                        R.drawable.widgets_24px,
                        StatsLogManager.LauncherEvent.IGNORE,
                    ) {
                        applyFolderMode(launcher, info, SmartFolderMode.EXPANDED_2X2)
                        true
                    },
                )
            }
            if (activeMode != SmartFolderMode.EXPANDED_3X3) {
                add(
                    OptionsPopupView.OptionItem(
                        launcher,
                        R.string.zx_smart_folder_mode_3x3,
                        R.drawable.widgets_24px,
                        StatsLogManager.LauncherEvent.IGNORE,
                    ) {
                        applyFolderMode(launcher, info, SmartFolderMode.EXPANDED_3X3)
                        true
                    },
                )
            }
        }

        activePopup?.close(false)
        val popup = OptionsPopupView.show<LawnchairLauncher>(
            launcher,
            RectF(bounds),
            options,
            true,
        )
        activePopup = popup

        val touchSlop = ViewConfiguration.get(launcher).scaledTouchSlop.toDouble()
        val dragOptions = DragOptions().apply {
            preDragCondition = object : DragOptions.PreDragCondition {
                override fun shouldStartDrag(distanceDragged: Double): Boolean {
                    return distanceDragged >= touchSlop
                }

                override fun onPreDragStart(dragObject: DropTarget.DragObject?) {
                    // Keep popup open while user holds finger without dragging.
                }

                override fun onPreDragEnd(dragObject: DropTarget.DragObject?, dragStarted: Boolean) {
                    if (dragStarted) {
                        popup?.close(false)
                        activePopup = null
                    }
                }
            }
        }
        ItemLongClickListener.beginDrag(this, launcher, info, dragOptions)

        return true
    }

    private fun applyFolderMode(
        launcher: LawnchairLauncher,
        info: FolderInfo,
        targetMode: SmartFolderMode,
    ) {
        val prefs2 = PreferenceManager2.getInstance(launcher)
        if (prefs2.lockHomeScreen.firstCached(prefs2)) {
            runCatching { launcher.workspace?.showHomeScreenLockedToast() }
            return
        }
        val idp = LauncherAppState.getIDP(launcher)
        val columns = idp.numColumns
        val rows = idp.numRows
        val targetSpan = targetMode.span

        if (targetSpan > columns || targetSpan > rows) {
            Toast.makeText(launcher, R.string.zx_smart_folder_no_space, Toast.LENGTH_SHORT).show()
            return
        }

        val launcherModel = LauncherAppState.getInstance(launcher).model
        val modelWriter = launcherModel.getWriter(
            verifyChanges = false,
            cellPosMapper = CellPosMapper.DEFAULT,
            owner = null,
        )

        val desktopItems = modelWriter.getDesktopItemsSnapshot()
        val sameScreenItems = desktopItems.filter { it.screenId == info.screenId && it.id != info.id }

        val targetCoords = findBestSlotForSpan(
            occupiedItems = sameScreenItems,
            columns = columns,
            rows = rows,
            preferredX = info.cellX,
            preferredY = info.cellY,
            span = targetSpan,
        )

        if (targetCoords == null) {
            Toast.makeText(launcher, R.string.zx_smart_folder_no_space, Toast.LENGTH_SHORT).show()
            return
        }

        info.cellX = targetCoords.first
        info.cellY = targetCoords.second
        info.spanX = targetSpan
        info.spanY = targetSpan

        SmartFolderStorage.setMode(launcher, info.id, targetMode)
        modelWriter.updateItemInDatabase(info)
        launcherModel.forceReload()
    }

    private fun findBestSlotForSpan(
        occupiedItems: List<ItemInfo>,
        columns: Int,
        rows: Int,
        preferredX: Int,
        preferredY: Int,
        span: Int,
    ): Pair<Int, Int>? {
        val occupied = Array(rows) { BooleanArray(columns) }
        for (item in occupiedItems) {
            val effectiveSpanX = if (item.itemType == LauncherSettings.Favorites.ITEM_TYPE_FOLDER) {
                maxOf(item.spanX, SmartFolderStorage.getMode(context, item.id).span)
            } else {
                item.spanX.coerceAtLeast(1)
            }
            val effectiveSpanY = if (item.itemType == LauncherSettings.Favorites.ITEM_TYPE_FOLDER) {
                maxOf(item.spanY, SmartFolderStorage.getMode(context, item.id).span)
            } else {
                item.spanY.coerceAtLeast(1)
            }
            val startX = item.cellX.coerceIn(0, columns - 1)
            val startY = item.cellY.coerceIn(0, rows - 1)
            val endX = (item.cellX + effectiveSpanX).coerceAtMost(columns)
            val endY = (item.cellY + effectiveSpanY).coerceAtMost(rows)
            for (y in startY until endY) {
                for (x in startX until endX) {
                    occupied[y][x] = true
                }
            }
        }

        fun canPlace(x: Int, y: Int): Boolean {
            if (x < 0 || y < 0 || x + span > columns || y + span > rows) return false
            for (cy in y until y + span) {
                for (cx in x until x + span) {
                    if (occupied[cy][cx]) return false
                }
            }
            return true
        }

        // First try keeping or clamping near the folder's current cell.
        val clampedX = preferredX.coerceIn(0, (columns - span).coerceAtLeast(0))
        val clampedY = preferredY.coerceIn(0, (rows - span).coerceAtLeast(0))
        if (canPlace(clampedX, clampedY)) {
            return clampedX to clampedY
        }

        // Otherwise search for the nearest free slot on the same screen.
        var best: Pair<Int, Int>? = null
        var bestDist = Int.MAX_VALUE
        for (y in 0..(rows - span)) {
            for (x in 0..(columns - span)) {
                if (canPlace(x, y)) {
                    val dist = kotlin.math.abs(x - clampedX) + kotlin.math.abs(y - clampedY)
                    if (dist < bestDist) {
                        bestDist = dist
                        best = x to y
                    }
                }
            }
        }
        return best
    }

    private fun resolveSystemSurfaceColor(): Int {
        val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val resId = if (isNight) {
                android.R.color.system_neutral1_800
            } else {
                android.R.color.system_neutral1_100
            }
            return ContextCompat.getColor(context, resId)
        }
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(android.R.attr.colorBackground, tv, true)) {
            tv.data
        } else {
            ContextCompat.getColor(context, android.R.color.background_light)
        }
    }

    private fun resolveSystemOutlineColor(): Int {
        val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val resId = if (isNight) {
                android.R.color.system_neutral1_400
            } else {
                android.R.color.system_neutral1_500
            }
            return ContextCompat.getColor(context, resId)
        }
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(android.R.attr.textColorSecondary, tv, true)) {
            tv.data
        } else {
            ContextCompat.getColor(context, android.R.color.darker_gray)
        }
    }

    private fun resolveSystemAccentContainerColor(): Int {
        val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val resId = if (isNight) {
                android.R.color.system_accent1_700
            } else {
                android.R.color.system_accent1_100
            }
            return ContextCompat.getColor(context, resId)
        }
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(android.R.attr.colorAccent, tv, true)) {
            Color.argb(60, Color.red(tv.data), Color.green(tv.data), Color.blue(tv.data))
        } else {
            ContextCompat.getColor(context, android.R.color.darker_gray)
        }
    }

    private fun resolveSystemOnAccentContainerColor(): Int {
        val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val resId = if (isNight) {
                android.R.color.system_accent1_100
            } else {
                android.R.color.system_accent1_800
            }
            return ContextCompat.getColor(context, resId)
        }
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(android.R.attr.textColorPrimary, tv, true)) {
            tv.data
        } else {
            ContextCompat.getColor(context, android.R.color.primary_text_light)
        }
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics,
        ).roundToInt()
    }
}
