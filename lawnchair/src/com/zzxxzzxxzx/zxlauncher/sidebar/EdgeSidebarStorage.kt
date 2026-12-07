package com.zzxxzzxxzx.zxlauncher.sidebar

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import app.lawnchair.util.kotlinxJson
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.privacy.InstalledAppItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Keep
object EdgeSidebarStorage {

    private const val PREFS_NAME = "zx_edge_sidebar_prefs"
    private const val KEY_CONFIG_JSON = "edge_sidebar_config_json"

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(EdgeSidebarConfig())
    val state: StateFlow<EdgeSidebarConfig> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): EdgeSidebarConfig {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_CONFIG_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                EdgeSidebarConfig()
            } else {
                try {
                    kotlinxJson.decodeFromString<EdgeSidebarConfig>(raw)
                } catch (_: Exception) {
                    EdgeSidebarConfig()
                }
            }
            _state.value = sanitize(parsed)
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    fun update(context: Context, transform: (EdgeSidebarConfig) -> EdgeSidebarConfig) {
        val current = ensureLoaded(context)
        val next = sanitize(transform(current))
        _state.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_CONFIG_JSON, encoded).apply()
    }

    fun toggleFavoritePackage(context: Context, packageName: String): Boolean {
        var addedOrRemoved = true
        update(context) { current ->
            val list = current.favoritePackages.toMutableList()
            if (packageName in list) {
                list.remove(packageName)
            } else if (list.size < EdgeSidebarConfig.MAX_FAVORITE_APPS) {
                list.add(packageName)
            } else {
                addedOrRemoved = false
            }
            current.copy(favoritePackages = list)
        }
        return addedOrRemoved
    }

    /**
     * Resolves the configured favorite apps (6-8 slots). If the user has not picked any yet,
     * falls back to the first 6 non-hidden launchable apps so the Quick Launch Pad is useful immediately.
     */
    fun resolveFavoriteApps(context: Context): List<InstalledAppItem> {
        val config = ensureLoaded(context)
        val configured = config.favoritePackages
            .filterNot { HiddenSpaceStorage.isHiddenPackage(context, it) }
        if (configured.isNotEmpty()) {
            return HiddenSpaceStorage.resolveAppsByPackages(context, configured)
                .take(EdgeSidebarConfig.MAX_FAVORITE_APPS)
        }
        return HiddenSpaceStorage.loadLaunchableApps(context)
            .filterNot { HiddenSpaceStorage.isHiddenPackage(context, it.packageName) }
            .take(6)
    }

    private fun sanitize(config: EdgeSidebarConfig): EdgeSidebarConfig =
        config.copy(
            verticalPositionFraction = config.verticalPositionFraction.coerceIn(
                EdgeSidebarConfig.MIN_VERTICAL_FRACTION,
                EdgeSidebarConfig.MAX_VERTICAL_FRACTION,
            ),
            handleOpacity = config.handleOpacity.coerceIn(
                EdgeSidebarConfig.MIN_OPACITY,
                EdgeSidebarConfig.MAX_OPACITY,
            ),
            favoritePackages = config.favoritePackages
                .distinct()
                .take(EdgeSidebarConfig.MAX_FAVORITE_APPS),
        )
}
