package com.zzxxzzxxzx.zxlauncher.smartfolder

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.annotation.Keep
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings
import com.android.launcher3.R
import com.android.launcher3.celllayout.CellPosMapper
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
object HomeAutoGrouper {

    private val isRunning = AtomicBoolean(false)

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
     * based on [ApplicationInfo.category]. Merges into existing category folders by title
     * to avoid duplicate folders, and avoids dumping uncategorized apps into a single mega-folder.
     */
    suspend fun autoGroupHomeScreenApps(context: Context): HomeAutoGroupResult =
        withContext(Dispatchers.IO) {
            if (!isRunning.compareAndSet(false, true)) {
                return@withContext HomeAutoGroupResult(groupedAppCount = 0, createdFolderCount = 0)
            }
            try {
                val prefs2 = PreferenceManager2.getInstance(context)
                if (prefs2.lockHomeScreen.firstCached(prefs2)) {
                    return@withContext HomeAutoGroupResult(groupedAppCount = 0, createdFolderCount = 0)
                }

                val launcherModel = LauncherAppState.getInstance(context).model
                val modelWriter = launcherModel.getWriter(
                    verifyChanges = false,
                    cellPosMapper = CellPosMapper.DEFAULT,
                    owner = null,
                )

                val desktopItems = modelWriter.getDesktopItemsSnapshot()
                val existingFoldersByTitle = desktopItems
                    .filterIsInstance<FolderInfo>()
                    .filter { it.container == LauncherSettings.Favorites.CONTAINER_DESKTOP }
                    .associateBy { it.title?.toString()?.trim()?.lowercase().orEmpty() }

                val standaloneApps = desktopItems
                    .filterIsInstance<WorkspaceItemInfo>()
                    .filter { item ->
                        item.container == LauncherSettings.Favorites.CONTAINER_DESKTOP &&
                            item.itemType == LauncherSettings.Favorites.ITEM_TYPE_APPLICATION &&
                            item.spanX == 1 &&
                            item.spanY == 1
                    }

                if (standaloneApps.isEmpty()) {
                    return@withContext HomeAutoGroupResult(groupedAppCount = 0, createdFolderCount = 0)
                }

                val pm = context.packageManager
                val grouped = linkedMapOf<CategoryBucket, MutableList<WorkspaceItemInfo>>()
                CategoryBucket.entries.forEach { grouped[it] = mutableListOf() }

                for (item in standaloneApps) {
                    val pkg = item.targetComponent?.packageName
                        ?: item.intent?.component?.packageName
                        ?: item.intent?.`package`
                        ?: item.targetPackage
                        ?: continue
                    val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
                    val bucket = mapCategoryToBucket(appInfo) ?: continue
                    grouped.getValue(bucket).add(item)
                }

                var affectedFolders = 0
                var groupedApps = 0

                for ((bucket, items) in grouped) {
                    if (items.isEmpty()) continue
                    val folderTitle = context.getString(bucket.titleRes)
                    val normalizedTitle = folderTitle.trim().lowercase()
                    val existingFolder = existingFoldersByTitle[normalizedTitle]

                    // Create a new folder only when at least 2 apps share the category,
                    // or merge 1+ apps into an existing folder with the same category title.
                    if (existingFolder == null && items.size < 2) continue

                    val sortedItems = items.sortedWith(
                        compareBy<WorkspaceItemInfo>({ it.screenId }, { it.cellY }, { it.cellX }, { it.id }),
                    )

                    if (existingFolder != null) {
                        val existingContents = existingFolder.getContents().filterIsInstance<WorkspaceItemInfo>()
                        var nextRank = (existingContents.maxOfOrNull { it.rank } ?: -1) + 1
                        sortedItems.forEach { appItem ->
                            appItem.rank = nextRank
                            modelWriter.addOrMoveItemInDatabase(
                                appItem,
                                existingFolder.id,
                                0,
                                nextRank % 4,
                                nextRank / 4,
                            )
                            nextRank++
                        }
                        affectedFolders++
                        groupedApps += sortedItems.size
                    } else {
                        val anchor = sortedItems.first()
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

                        affectedFolders++
                        groupedApps += sortedItems.size
                    }
                }

                if (affectedFolders > 0) {
                    launcherModel.forceReload()
                }

                HomeAutoGroupResult(
                    groupedAppCount = groupedApps,
                    createdFolderCount = affectedFolders,
                )
            } finally {
                isRunning.set(false)
            }
        }

    @Suppress("DEPRECATION")
    private fun mapCategoryToBucket(appInfo: ApplicationInfo): CategoryBucket? {
        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
            return CategoryBucket.GAMES
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return null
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
            else -> null
        }
    }
}
