package com.zzxxzzxxzx.zxlauncher.ui.cache

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Memory-bounded LRU cache for decoded app icon [ImageBitmap]s used across Compose
 * app pickers and lists (Protected Apps, Permission Audit, App Timer, Edge Sidebar,
 * Weekly Usage Report, and Hidden Space).
 *
 * Eliminates repeated Main-Thread `Drawable.toBitmap()` and `PackageManager.getApplicationIcon()`
 * allocations during fast 90Hz/120Hz `LazyColumn` scrolling.
 */
@Keep
object AppIconCache {

    private val maxCacheKb: Int by lazy {
        val maxHeapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        (maxHeapKb / 16).coerceIn(4_096, 16_384)
    }

    private val cache: LruCache<String, ImageBitmap> = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // ARGB_8888 = 4 bytes per pixel; convert to KB (minimum 1 KB)
            val bytes = value.width.toLong() * value.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    private fun cacheKey(packageName: String, sizePx: Int): String = "$packageName:$sizePx"

    fun get(packageName: String, sizePx: Int): ImageBitmap? {
        if (packageName.isBlank() || sizePx <= 0) return null
        return cache.get(cacheKey(packageName, sizePx))
    }

    suspend fun getOrLoad(
        context: Context,
        packageName: String,
        drawable: Drawable? = null,
        sizePx: Int,
    ): ImageBitmap? {
        if (packageName.isBlank() || sizePx <= 0) return null
        val key = cacheKey(packageName, sizePx)
        cache.get(key)?.let { return it }

        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val resolvedDrawable = drawable ?: context.packageManager.getApplicationIcon(packageName)
                resolvedDrawable.toBitmap(width = sizePx, height = sizePx).asImageBitmap()
            }.getOrNull()
        } ?: return null

        cache.put(key, loaded)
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

    fun clear() {
        runCatching { cache.evictAll() }
    }
}

/**
 * Composable helper that returns a cached [ImageBitmap] synchronously on cache hit,
 * or decodes/loads it off the Main Thread via [Dispatchers.IO] on cache miss.
 */
@Composable
fun rememberCachedAppIcon(
    packageName: String,
    drawable: Drawable? = null,
    sizeDp: Dp = 40.dp,
): ImageBitmap? {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { sizeDp.roundToPx().coerceAtLeast(1) }
    val cachedNow = remember(packageName, sizePx) {
        AppIconCache.get(packageName, sizePx)
    }
    if (cachedNow != null) return cachedNow

    val loaded by produceState<ImageBitmap?>(initialValue = null, packageName, sizePx, drawable) {
        value = AppIconCache.getOrLoad(
            context = context,
            packageName = packageName,
            drawable = drawable,
            sizePx = sizePx,
        )
    }
    return loaded
}
