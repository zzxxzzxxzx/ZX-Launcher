package com.zzxxzzxxzx.zxlauncher.privacy

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.annotation.Keep
import androidx.compose.runtime.Stable
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

@Keep
@Stable
data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
)

/**
 * Thread-safe storage for Hidden Space & Decoy Mode configuration.
 * PINs are stored exclusively as SHA-256 digests.
 */
@Keep
object HiddenSpaceStorage {

    private const val PREFS_NAME = "zx_hidden_space_prefs"
    private const val KEY_CONFIG_JSON = "hidden_space_config_json"

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(HiddenSpaceConfig())
    val state: StateFlow<HiddenSpaceConfig> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): HiddenSpaceConfig {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_CONFIG_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                HiddenSpaceConfig()
            } else {
                try {
                    kotlinxJson.decodeFromString<HiddenSpaceConfig>(raw)
                } catch (_: Exception) {
                    HiddenSpaceConfig()
                }
            }
            _state.value = parsed
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    fun update(context: Context, transform: (HiddenSpaceConfig) -> HiddenSpaceConfig) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _state.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_CONFIG_JSON, encoded).apply()
    }

    @JvmStatic
    fun isHiddenPackage(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrEmpty() || packageName == context.packageName) return false
        val config = ensureLoaded(context)
        return config.enabled && packageName in config.hiddenPackages
    }

    @JvmStatic
    fun matchesSecretCode(context: Context, rawQuery: String?): Boolean {
        val query = rawQuery?.trim().orEmpty()
        if (query.isEmpty()) return false
        val config = ensureLoaded(context)
        if (!config.enabled || !config.accessBySecretCode) return false
        val code = config.secretCode.trim()
        return code.isNotEmpty() && query.equals(code, ignoreCase = true)
    }

    fun hashPin(pin: String): String {
        val trimmed = pin.trim()
        if (trimmed.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("zx_hidden_space:$trimmed".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun evaluatePin(context: Context, inputPin: String): HiddenSpaceUnlockResult {
        val config = ensureLoaded(context)
        val hashed = hashPin(inputPin)
        if (hashed.isEmpty()) return HiddenSpaceUnlockResult.DENIED
        if (config.masterPinHash.isNotEmpty() && hashed == config.masterPinHash) {
            return HiddenSpaceUnlockResult.REAL_SPACE
        }
        if (config.decoyPinHash.isNotEmpty() && hashed == config.decoyPinHash) {
            return HiddenSpaceUnlockResult.DECOY_SPACE
        }
        return HiddenSpaceUnlockResult.DENIED
    }

    fun toggleHiddenPackage(context: Context, packageName: String) {
        update(context) { current ->
            val updated = current.hiddenPackages.toMutableSet()
            if (!updated.add(packageName)) {
                updated.remove(packageName)
            }
            // Ensure an app isn't listed in both real hidden space and decoy space simultaneously
            val updatedDecoy = current.decoyPackages - packageName
            current.copy(hiddenPackages = updated, decoyPackages = updatedDecoy)
        }
    }

    fun setPackageHidden(context: Context, packageName: String, hidden: Boolean) {
        update(context) { current ->
            val updated = current.hiddenPackages.toMutableSet()
            if (hidden) {
                updated.add(packageName)
            } else {
                updated.remove(packageName)
            }
            val updatedDecoy = if (hidden) current.decoyPackages - packageName else current.decoyPackages
            current.copy(
                enabled = if (hidden) true else current.enabled,
                hiddenPackages = updated,
                decoyPackages = updatedDecoy,
            )
        }
    }

    fun toggleDecoyPackage(context: Context, packageName: String) {
        update(context) { current ->
            // Never allow a real hidden app to be placed into Decoy Space.
            if (packageName in current.hiddenPackages) {
                return@update current
            }
            val updated = current.decoyPackages.toMutableSet()
            if (!updated.add(packageName)) {
                updated.remove(packageName)
            }
            current.copy(decoyPackages = updated)
        }
    }

    fun loadLaunchableApps(context: Context): List<InstalledAppItem> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        } catch (_: Exception) {
            emptyList()
        }
        val ownPkg = context.packageName
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == ownPkg) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                InstalledAppItem(packageName = pkg, label = label, icon = icon)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun resolveAppsByPackages(context: Context, packages: Collection<String>): List<InstalledAppItem> {
        val pm = context.packageManager
        return packages.mapNotNull { pkg ->
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val label = pm.getApplicationLabel(appInfo).toString()
                val icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull()
                InstalledAppItem(packageName = pkg, label = label, icon = icon)
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.label.lowercase() }
    }
}
