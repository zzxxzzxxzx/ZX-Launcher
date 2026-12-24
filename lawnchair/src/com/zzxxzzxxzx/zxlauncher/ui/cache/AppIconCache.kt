package com.zzxxzzxxzx.zxlauncher.ui.cache

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Memory-bounded Dual-Theme LRU cache for decoded app icon [ImageBitmap]s used across Compose
 * app pickers, App Drawer Custom Tabs, Edge Sidebar, Smart App Vault, Protected Apps,
 * Permission Audit, Weekly Usage Report, and Hidden Space.
 *
 * - Non-themed icons (`isDark == null`) share a single theme-independent key (`"$packageName:$sizePx:n"`)
 *   and are NEVER evicted when toggling Dark/Light Mode.
 * - Theme-sensitive / themed icons (`isDark == true/false`) use Dual-Theme keys
 *   (`"$packageName:$sizePx:d"` / `"$packageName:$sizePx:l"`) so toggling Dark <-> Light
 *   hits RAM immediately without `evictAll()` or re-decoding from `PackageManager`.
 */
@Keep
object AppIconCache {

    private val maxCacheKb: Int by lazy {
        val maxHeapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        // Allow enough headroom for both Light & Dark variants of themed icons without thrashing.
        (maxHeapKb / 14).coerceIn(6_144, 20_480)
    }

    private val cache: LruCache<String, ImageBitmap> = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // ARGB_8888 = 4 bytes per pixel; convert to KB (minimum 1 KB)
            val bytes = value.width.toLong() * value.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    private fun cacheKey(packageName: String, sizePx: Int, isDark: Boolean? = null): String {
        val themeSuffix = when (isDark) {
            true -> "d"
            false -> "l"
            null -> "n"
        }
        return "$packageName:$sizePx:$themeSuffix"
    }

    fun get(packageName: String, sizePx: Int, isDark: Boolean? = null): ImageBitmap? {
        if (packageName.isBlank() || sizePx <= 0) return null
        return cache.get(cacheKey(packageName, sizePx, isDark))
    }

    suspend fun getOrLoad(
        context: Context,
        packageName: String,
        drawable: Drawable? = null,
        sizePx: Int,
        isDark: Boolean? = null,
    ): ImageBitmap? {
        if (packageName.isBlank() || sizePx <= 0) return null
        val key = cacheKey(packageName, sizePx, isDark)
        if (drawable == null) {
            cache.get(key)?.let { return it }
        }

        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val resolvedDrawable = drawable ?: context.packageManager.getApplicationIcon(packageName)
                resolvedDrawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
            }.getOrNull()
        } ?: return null

        if (drawable == null) {
            cache.put(key, loaded)
        }
        return loaded
    }

    fun evict(packageName: String) {
        if (packageName.isBlank()) return
        runCatching {
            val prefix = "$packageName:"
            val snapshot = cache.snapshot()
            for (k in snapshot.keys) {
                if (k.startsWith(prefix)) {
                    cache.remove(k)
                }
            }
        }
    }

    fun trimToHalf() {
        runCatching {
            val currentSize = cache.size()
            if (currentSize > 0) {
                cache.trimToSize((currentSize / 2).coerceAtLeast(0))
            }
        }
    }

    fun clear() {
        runCatching { cache.evictAll() }
    }
}

/**
 * Composable helper that returns a cached [ImageBitmap] synchronously on cache hit,
 * or decodes/loads it off the Main Thread via [Dispatchers.IO] on cache miss.
 *
 * When [themed] is `false` (default for standard app icons), the icon is cached under a
 * theme-independent key so Dark/Light Mode toggles hit RAM immediately without reloading.
 * When [themed] is `true`, Light and Dark variants are cached side-by-side (`:l` and `:d`).
 */
@Composable
fun rememberCachedAppIcon(
    packageName: String,
    drawable: Drawable? = null,
    sizeDp: Dp = 40.dp,
    themed: Boolean = false,
): ImageBitmap? {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { sizeDp.roundToPx().coerceAtLeast(1) }
    val isDark: Boolean? = if (themed) {
        (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    } else {
        null
    }
    val cachedNow = remember(packageName, sizePx, isDark, drawable) {
        if (drawable == null) AppIconCache.get(packageName, sizePx, isDark) else null
    }
    val loaded by produceState<ImageBitmap?>(
        initialValue = cachedNow,
        packageName,
        sizePx,
        isDark,
        drawable,
    ) {
        if (cachedNow != null && drawable == null) {
            value = cachedNow
            return@produceState
        }
        value = AppIconCache.getOrLoad(
            context = context,
            packageName = packageName,
            drawable = drawable,
            sizePx = sizePx,
            isDark = isDark,
        )
    }
    return cachedNow ?: loaded
}
