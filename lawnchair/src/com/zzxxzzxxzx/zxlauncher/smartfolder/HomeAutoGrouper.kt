package com.zzxxzzxxzx.zxlauncher.smartfolder

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.annotation.Keep
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings
import com.android.launcher3.R
import com.android.launcher3.celllayout.CellPosMapper
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
object HomeAutoGrouper {

    private enum class CategoryBucket(val titleRes: Int) {
        GAMES(R.string.auto_categorize_tab_games),
        SOCIAL(R.string.auto_categorize_tab_social),
        MEDIA(R.string.auto_categorize_tab_media),
        PRODUCTIVITY(R.string.auto_categorize_tab_productivity),
        PHOTOGRAPHY(R.string.auto_categorize_tab_photography),
        MAPS(R.string.auto_categorize_tab_maps),
        NEWS(R.string.auto_categorize_tab_news),
        UTILITIES(R.string.auto_categorize_tab_utilities),
        OTHERS(R.string.auto_categorize_tab_others),
    }

    /**
     * Groups standalone 1x1 application icons on the Home Screen into categorized folders
     * based on [ApplicationInfo.category]. Only categories with at least 2 apps form a folder.
     */
    suspend fun autoGroupHomeScreenApps(context: Context): HomeAutoGroupResult =
        withContext(Dispatchers.IO) {
            val launcherModel = LauncherAppState.getInstance(context).model
            val modelWriter = launcherModel.getWriter(
                verifyChanges = false,
                cellPosMapper = CellPosMapper.DEFAULT,
                owner = null,
            )

            val desktopItems = modelWriter.getDesktopItemsSnapshot()
            val standaloneApps = desktopItems
                .filterIsInstance<WorkspaceItemInfo>()
                .filter { item ->
                    item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP &&
                        item.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION &&
                        item.spanX == 1 &&
                        item.spanY == 1
                }

            if (standaloneApps.size < 2) {
                return@withContext HomeAutoGroupResult(groupedAppCount = 0, createdFolderCount = 0)
            }

            val pm = context.packageManager
            val grouped = linkedMapOf<CategoryBucket, MutableList<WorkspaceItemInfo>>()
            CategoryBucket.entries.forEach { grouped[it] = mutableListOf() }

            for (item in standaloneApps) {
                val pkg = item.targetComponent?.packageName ?: item.intent?.`package` ?: continue
                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                val bucket = if (appInfo != null) mapCategoryToBucket(appInfo) else CategoryBucket.OTHERS
                grouped.getValue(bucket).add(item)
            }

            var createdFolders = 0
            var groupedApps = 0

            for ((bucket, items) in grouped) {
                if (items.size < 2) continue

                val sortedItems = items.sortedWith(
                    compareBy<WorkspaceItemInfo>({ it.screenId }, { it.cellY }, { it.cellX }, { it.id }),
                )
                val anchor = sortedItems.first()
                val folderTitle = context.getString(bucket.titleRes)

                val folderInfo = FolderInfo().apply {
                    title = folderTitle
                    spanX = 1
                    spanY = 1
                }

                modelWriter.addItemToDatabase(
                    folderInfo,
                    LauncherSettings.Favorites.CONTAINER_DESKTOP,
                    anchor.screenId,
                    anchor.cellX,
                    anchor.cellY,
                )

                sortedItems.forEachIndexed { index, appItem ->
                    appItem.rank = index
                    modelWriter.addOrMoveItemInDatabase(
                        appItem,
                        folderInfo.id,
                        0,
                        index % 4,
                        index / 4,
                    )
                }

                createdFolders++
                groupedApps += sortedItems.size
            }

            if (createdFolders > 0) {
                launcherModel.forceReload()
            }

            HomeAutoGroupResult(
                groupedAppCount = groupedApps,
                createdFolderCount = createdFolders,
            )
        }

    private fun mapCategoryToBucket(appInfo: ApplicationInfo): CategoryBucket {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return CategoryBucket.OTHERS
        }
        return when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> CategoryBucket.GAMES
            ApplicationInfo.CATEGORY_SOCIAL -> CategoryBucket.SOCIAL
            ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_AUDIO,
            -> CategoryBucket.MEDIA
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> CategoryBucket.PRODUCTIVITY
            ApplicationInfo.CATEGORY_IMAGE -> CategoryBucket.PHOTOGRAPHY
            ApplicationInfo.CATEGORY_MAPS -> CategoryBucket.MAPS
            ApplicationInfo.CATEGORY_NEWS -> CategoryBucket.NEWS
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> CategoryBucket.UTILITIES
            else -> CategoryBucket.OTHERS
        }
    }
}
