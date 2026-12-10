package app.lawnchair.allapps

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.lawnchair.data.folder.FolderEntry
import app.lawnchair.data.folder.model.FolderViewModel
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.util.categorizeAppsWithSystemAndGoogle
import app.lawnchair.util.observeOnce
import com.android.launcher3.InvariantDeviceProfile.OnIDPChangeListener
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.AlphabeticalAppsList
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.PrivateProfileManager
import com.android.launcher3.allapps.WorkProfileManager
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.views.ActivityContext
import com.patrykmichalik.opto.core.onEach
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import java.util.function.Predicate
import kotlinx.coroutines.launch

@Suppress("SYNTHETIC_PROPERTY_WITHOUT_JAVA_ORIGIN")
class LawnchairAlphabeticalAppsList<T>(
    private val context: T,
    private val appsStore: AllAppsStore<T>,
    workProfileManager: WorkProfileManager?,
    privateProfileManager: PrivateProfileManager?,
) : AlphabeticalAppsList<T>(context, appsStore, workProfileManager, privateProfileManager),
    OnIDPChangeListener,
    DefaultLifecycleObserver
    where T : Context, T : ActivityContext {

    private var hiddenApps: Set<String> = setOf()
    private var tabPackages: Set<String>? = null
    private var baseItemFilter: Predicate<ItemInfo>? = null
    private val prefs2 = PreferenceManager2.getInstance(context)
    private val prefs = PreferenceManager.getInstance(context)

    private val viewModel = FolderViewModel(context.applicationContext as Application)
    private val folderList = mutableListOf<FolderEntry>()
    private val filteredList = mutableListOf<AppInfo>()

    init {
        context.deviceProfile.inv.addOnChangeListener(this)
        context.lifecycle.addObserver(this)
        try {
            prefs2.hiddenApps.onEach(launchIn = context.lifecycleScope) {
                hiddenApps = it
                onAppsUpdated()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize hidden apps", t)
        }
        try {
            HiddenSpaceStorage.ensureLoaded(context)
            context.lifecycleScope.launch {
                HiddenSpaceStorage.state.collect {
                    onAppsUpdated()
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to observe hidden space state", t)
        }
        observeFolders()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        context.deviceProfile.inv.removeOnChangeListener(this)
    }

    private fun observeFolders() {
        viewModel.folders.observeOnce(context) { folders ->
            if (folders != null) {
                folderList.clear()
                folderList.addAll(folders)
                updateAdapterItems()
            }
        }
    }

    fun getTabPackageFilter(): Set<String>? = tabPackages

    fun setTabPackageFilter(packages: Set<String>?) {
        val safePackages = packages?.toSet()
        if (tabPackages == safePackages) return
        tabPackages = safePackages
        try {
            updateItemFilter(baseItemFilter)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to apply tab package filter", t)
        }
    }

    override fun updateItemFilter(itemFilter: Predicate<ItemInfo>?) {
        baseItemFilter = itemFilter
        mItemFilter = Predicate { info ->
            if (info !is AppInfo) return@Predicate false
            try {
                val componentKey = info.toComponentKey().toString()
                val pkg = info.componentName?.packageName
                val currentTabPackages = tabPackages
                (itemFilter?.test(info) != false) &&
                    !hiddenApps.contains(componentKey) &&
                    !HiddenSpaceStorage.isHiddenPackage(context, pkg) &&
                    (currentTabPackages == null || (pkg != null && currentTabPackages.contains(pkg)))
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to evaluate item filter for ${info.title}", t)
                false
            }
        }
        try {
            onAppsUpdated()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to update apps list after filter change", t)
        }
    }

    override fun addAppsWithSections(appList: List<AppInfo?>?, startPosition: Int): Int {
        if (appList.isNullOrEmpty()) return startPosition
        val drawerListDefault = prefs.drawerList.get()
        filteredList.clear()
        var position = startPosition

        // Show app drawer folders only on main profile and "All" tab, to prevent state complexity
        if (tabPackages != null || isWorkOrPrivateSpace(appList)) {
            return super.addAppsWithSections(appList, position)
        }

        if (!drawerListDefault) {
            val validApps = appList.mapNotNull { it }
            val finalCategorizedApps = categorizeAppsWithSystemAndGoogle(validApps, context)

            finalCategorizedApps.forEach { (category, apps) ->
                if (apps.size == 1) {
                    mAdapterItems.add(AdapterItem.asApp(apps.first()))
                } else {
                    val folderInfo = FolderInfo().apply {
                        title = category
                        apps.forEach { add(it) }
                    }
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                }
                position++
            }
        } else {
            folderList.forEach { folderEntry ->
                val resolvedApps = folderEntry.itemComponentKeys.mapNotNull { keyString ->
                    val componentKey = ComponentKey.fromString(keyString) ?: return@mapNotNull null
                    val app = appsStore.getApp(componentKey) as? AppInfo ?: return@mapNotNull null
                    val pkg = app.componentName?.packageName
                    if (hiddenApps.contains(app.toComponentKey().toString()) ||
                        HiddenSpaceStorage.isHiddenPackage(context, pkg)
                    ) {
                        null
                    } else {
                        app
                    }
                }

                val minFolderSize = if (prefs.hideSingleAppFolders.get()) 2 else 1
                if (resolvedApps.size >= minFolderSize) {
                    val folderInfo = FolderInfo().apply {
                        id = folderEntry.id
                        title = folderEntry.title
                        resolvedApps.forEach { add(it) }
                    }
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                    position++

                    if (prefs.folderApps.get()) {
                        filteredList.addAll(resolvedApps)
                    }
                }
            }
            val remainingApps = appList.filterNot { app -> filteredList.contains(app) && prefs.folderApps.get() }
            position = super.addAppsWithSections(remainingApps, position)
        }

        return position
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) {
        onAppsUpdated()
    }
}
