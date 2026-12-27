package app.lawnchair.search.algorithms

import android.content.Context
import android.content.pm.ShortcutInfo
import app.lawnchair.applock.AppLockManager
import app.lawnchair.launcher
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.ui.preferences.components.HiddenAppsInSearch
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.pm.UserCache
import com.android.launcher3.popup.PopupPopulator
import com.android.launcher3.search.StringMatcherUtility
import com.android.launcher3.shortcuts.ShortcutRequest
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import java.util.Locale
import me.xdrop.fuzzywuzzy.FuzzySearch
import me.xdrop.fuzzywuzzy.algorithms.WeightedRatio

object SearchUtils {
    fun normalSearch(
        apps: List<AppInfo>,
        query: String,
        maxResultsCount: Int,
        hiddenApps: Set<String>,
        hiddenAppsInSearch: String,
        context: Context? = null,
    ): List<AppInfo> {
        // Do an intersection of the words in the query and each title, and filter out all the
        // apps that don't match all of the words in the query.
        val queryTextLower = query.lowercase(Locale.getDefault())
        val matcher = StringMatcherUtility.StringMatcher.getInstance()
        return apps.asSequence()
            .filter { StringMatcherUtility.matches(queryTextLower, it.title.toString(), matcher) }
            .filterHiddenApps(queryTextLower, hiddenApps, hiddenAppsInSearch, context)
            .take(maxResultsCount)
            .toList()
    }

    fun fuzzySearch(
        apps: List<AppInfo>,
        query: String,
        maxResultsCount: Int,
        hiddenApps: Set<String>,
        hiddenAppsInSearch: String,
        context: Context? = null,
    ): List<AppInfo> {
        val queryTextLower = query.lowercase(Locale.getDefault())
        val filteredApps = apps.asSequence()
            .filterHiddenApps(queryTextLower, hiddenApps, hiddenAppsInSearch, context)
            .toList()
        val matches = FuzzySearch.extractSorted(
            queryTextLower,
            filteredApps,
            { it.sectionName + it.title },
            WeightedRatio(),
            65,
        )

        return matches.take(maxResultsCount)
            .map { it.referent }
    }

    fun getShortcuts(app: AppInfo, context: Context): List<ShortcutInfo> {
        val shortcuts = ShortcutRequest(context.launcher, app.user)
            .withContainer(app.targetComponent)
            .query(ShortcutRequest.PUBLISHED)
        return PopupPopulator.sortAndFilterShortcuts(shortcuts)
    }
}

/** Leaves out the apps of the private space if the user has hidden them in the search. */
fun List<AppInfo>.filterPrivateSpace(context: Context): List<AppInfo> {
    val prefs = PreferenceManager2.getInstance(context)
    if (!prefs.hidePrivateSpaceInSearch.firstCached()) return this
    val userCache = UserCache.INSTANCE.get(context)
    return filterNot { userCache.getUserInfo(it.user).isPrivate }
}

fun Sequence<AppInfo>.filterHiddenApps(
    query: String,
    hiddenApps: Set<String>,
    hiddenAppsInSearch: String,
    context: Context? = null,
): Sequence<AppInfo> {
    val afterHidden = when (hiddenAppsInSearch) {
        HiddenAppsInSearch.ALWAYS -> {
            this
        }

        HiddenAppsInSearch.IF_NAME_TYPED -> {
            filter {
                it.toComponentKey().toString() !in hiddenApps ||
                    it.title.toString().lowercase(Locale.getDefault()) == query
            }
        }

        else -> {
            filter { it.toComponentKey().toString() !in hiddenApps }
        }
    }
    return if (context != null) {
        afterHidden.filter {
            val pkg = it.componentName?.packageName
            !AppLockManager.shouldHideFromSearch(context, pkg) &&
                !HiddenSpaceStorage.isHiddenPackage(context, pkg)
        }
    } else {
        afterHidden
    }
}
