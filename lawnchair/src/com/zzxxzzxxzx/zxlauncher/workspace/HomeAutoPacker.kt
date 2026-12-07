package com.zzxxzzxxzx.zxlauncher.workspace

import android.content.Context
import androidx.annotation.Keep
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings
import com.android.launcher3.Workspace
import com.android.launcher3.celllayout.CellPosMapper
import com.android.launcher3.model.data.ItemInfo

@Keep
data class AutoPackResult(
    val movedCount: Int,
    val affectedScreens: Int,
)

object HomeAutoPacker {

    /**
     * Packs 1x1 home screen icons and folders toward the top-left of each page
     * to eliminate empty gaps while preserving widgets and multi-cell items.
     */
    fun autoPackHomeScreen(context: Context): AutoPackResult {
        val idp = LauncherAppState.getIDP(context)
        val columns = idp.numColumns
        val rows = idp.numRows
        if (columns <= 0 || rows <= 0) {
            return AutoPackResult(movedCount = 0, affectedScreens = 0)
        }

        val launcherModel = LauncherAppState.getInstance(context).model
        val modelWriter = launcherModel.getWriter(
            verifyChanges = false,
            cellPosMapper = CellPosMapper.DEFAULT,
            owner = null,
        )

        val desktopItems = modelWriter.getDesktopItemsSnapshot()
        if (desktopItems.isEmpty()) {
            return AutoPackResult(movedCount = 0, affectedScreens = 0)
        }

        val prefs2 = PreferenceManager2.getInstance(context)
        val smartspaceEnabled = prefs2.enableSmartspace.firstCached(prefs2)

        val itemsByScreen = desktopItems.groupBy { it.screenId }
        var totalMoved = 0
        var affectedScreens = 0

        for ((screenId, items) in itemsByScreen) {
            val occupied = Array(rows) { BooleanArray(columns) }

            val (fixedItems, packableItems) = items.partition { item ->
                item.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET ||
                    item.itemType == LauncherSettings.Favorites.ITEM_TYPE_CUSTOM_APPWIDGET ||
                    item.spanX > 1 ||
                    item.spanY > 1
            }

            if (packableItems.isEmpty()) continue

            // Preserve top row on the first screen when Smartspace is active and no 1x1 icon sits on row 0.
            if (screenId == Workspace.FIRST_SCREEN_ID && smartspaceEnabled) {
                val hasPackableInTopRow = packableItems.any { it.cellY == 0 }
                if (!hasPackableInTopRow) {
                    for (x in 0 until columns) {
                        occupied[0][x] = true
                    }
                }
            }

            // Mark all cells occupied by widgets or multi-cell items.
            for (fixed in fixedItems) {
                val startX = fixed.cellX.coerceIn(0, columns - 1)
                val startY = fixed.cellY.coerceIn(0, rows - 1)
                val endX = (fixed.cellX + fixed.spanX.coerceAtLeast(1)).coerceAtMost(columns)
                val endY = (fixed.cellY + fixed.spanY.coerceAtLeast(1)).coerceAtMost(rows)
                for (y in startY until endY) {
                    for (x in startX until endX) {
                        occupied[y][x] = true
                    }
                }
            }

            // Preserve original reading order (row by row, left to right).
            val ordered = packableItems.sortedWith(compareBy<ItemInfo>({ it.cellY }, { it.cellX }, { it.id }))
            val updatedForScreen = ArrayList<ItemInfo>()

            for (item in ordered) {
                val nextSlot = findFirstEmptyCell(occupied, columns, rows) ?: break
                val (targetX, targetY) = nextSlot
                occupied[targetY][targetX] = true

                if (item.cellX != targetX || item.cellY != targetY) {
                    item.cellX = targetX
                    item.cellY = targetY
                    updatedForScreen.add(item)
                }
            }

            if (updatedForScreen.isNotEmpty()) {
                modelWriter.moveItemsInDatabase(
                    updatedForScreen,
                    LauncherSettings.Favorites.CONTAINER_DESKTOP,
                    screenId,
                )
                totalMoved += updatedForScreen.size
                affectedScreens++
            }
        }

        if (totalMoved > 0) {
            launcherModel.forceReload()
        }

        return AutoPackResult(
            movedCount = totalMoved,
            affectedScreens = affectedScreens,
        )
    }

    private fun findFirstEmptyCell(
        occupied: Array<BooleanArray>,
        columns: Int,
        rows: Int,
    ): Pair<Int, Int>? {
        for (y in 0 until rows) {
            for (x in 0 until columns) {
                if (!occupied[y][x]) {
                    return x to y
                }
            }
        }
        return null
    }
}
