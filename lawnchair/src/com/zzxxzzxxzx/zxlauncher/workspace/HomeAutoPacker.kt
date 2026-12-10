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
import com.zzxxzzxxzx.zxlauncher.smartfolder.SmartFolderStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
data class AutoPackResult(
    val movedCount: Int,
    val affectedScreens: Int,
)

@Keep
object HomeAutoPacker {

    /**
     * Packs 1x1 home screen icons and normal folders toward the top-left of each page
     * to eliminate empty gaps while preserving widgets, Smartspace, and 2x2/3x3 Smart Folders.
     * Pre-plans every cell atomically per screen so icons can never collide or be lost.
     */
    suspend fun autoPackHomeScreen(context: Context): AutoPackResult =
        withContext(Dispatchers.IO) {
            val prefs2 = PreferenceManager2.getInstance(context)
            if (prefs2.lockHomeScreen.firstCached(prefs2)) {
                return@withContext AutoPackResult(movedCount = 0, affectedScreens = 0)
            }

            val idp = LauncherAppState.getIDP(context)
            val columns = idp.numColumns
            val rows = idp.numRows
            if (columns <= 0 || rows <= 0) {
                return@withContext AutoPackResult(movedCount = 0, affectedScreens = 0)
            }

            val launcherModel = LauncherAppState.getInstance(context).model
            val modelWriter = launcherModel.getWriter(
                verifyChanges = false,
                cellPosMapper = CellPosMapper.DEFAULT,
                owner = null,
            )

            val desktopItems = modelWriter.getDesktopItemsSnapshot()
            if (desktopItems.isEmpty()) {
                return@withContext AutoPackResult(movedCount = 0, affectedScreens = 0)
            }

            val smartspaceEnabled = prefs2.enableSmartspace.firstCached(prefs2)
            val smartspaceCols = idp.numSearchContainerColumns.coerceIn(0, columns)

            val itemsByScreen = desktopItems.groupBy { it.screenId }
            var totalMoved = 0
            var affectedScreens = 0

            for ((screenId, items) in itemsByScreen) {
                val occupied = Array(rows) { BooleanArray(columns) }

                val effectiveSpans = items.associateWith { item ->
                    val spanX = if (item.itemType == LauncherSettings.Favorites.ITEM_TYPE_FOLDER) {
                        maxOf(item.spanX, SmartFolderStorage.getMode(context, item.id).span)
                    } else {
                        item.spanX.coerceAtLeast(1)
                    }
                    val spanY = if (item.itemType == LauncherSettings.Favorites.ITEM_TYPE_FOLDER) {
                        maxOf(item.spanY, SmartFolderStorage.getMode(context, item.id).span)
                    } else {
                        item.spanY.coerceAtLeast(1)
                    }
                    spanX to spanY
                }

                val (fixedItems, packableItems) = items.partition { item ->
                    val (spanX, spanY) = effectiveSpans.getValue(item)
                    item.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET ||
                        item.itemType == LauncherSettings.Favorites.ITEM_TYPE_CUSTOM_APPWIDGET ||
                        spanX > 1 ||
                        spanY > 1
                }

                if (packableItems.isEmpty()) continue

                // Reserve Smartspace footprint on screen 0 row 0.
                if (screenId == Workspace.FIRST_SCREEN_ID && smartspaceEnabled && smartspaceCols > 0) {
                    for (x in 0 until smartspaceCols) {
                        occupied[0][x] = true
                    }
                }

                // Mark all cells occupied by widgets and multi-cell items (including 2x2/3x3 Smart Folders).
                for (fixed in fixedItems) {
                    val (spanX, spanY) = effectiveSpans.getValue(fixed)
                    val startX = fixed.cellX.coerceIn(0, columns - 1)
                    val startY = fixed.cellY.coerceIn(0, rows - 1)
                    val endX = (fixed.cellX + spanX).coerceAtMost(columns)
                    val endY = (fixed.cellY + spanY).coerceAtMost(rows)
                    for (y in startY until endY) {
                        for (x in startX until endX) {
                            occupied[y][x] = true
                        }
                    }
                }

                // Count free cells first; if widget overlap leaves fewer free cells than packable items,
                // skip this screen so we never cause cell collisions that drop icons on reload.
                var freeCellCount = 0
                for (y in 0 until rows) {
                    for (x in 0 until columns) {
                        if (!occupied[y][x]) freeCellCount++
                    }
                }
                if (freeCellCount < packableItems.size) {
                    continue
                }

                // Preserve original reading order (row by row, left to right) in a staged plan first.
                val ordered = packableItems.sortedWith(compareBy<ItemInfo>({ it.cellY }, { it.cellX }, { it.id }))
                val plannedCoords = LinkedHashMap<ItemInfo, Pair<Int, Int>>(ordered.size)
                var planValid = true

                for (item in ordered) {
                    val nextSlot = findFirstEmptyCell(occupied, columns, rows)
                    if (nextSlot == null) {
                        planValid = false
                        break
                    }
                    occupied[nextSlot.second][nextSlot.first] = true
                    plannedCoords[item] = nextSlot
                }

                if (!planValid) continue

                val updatedForScreen = ArrayList<ItemInfo>()
                for ((item, target) in plannedCoords) {
                    val (targetX, targetY) = target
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

            AutoPackResult(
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
