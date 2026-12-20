package com.zzxxzzxxzx.zxlauncher.webapps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.graphics.drawable.IconCompat
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
object WebAppIconHelper {

    private const val ICON_SIZE_PX = 192
    private const val FAVICON_CACHE_MAX_PX = 128
    private const val CONNECT_TIMEOUT_MS = 4000
    private const val READ_TIMEOUT_MS = 4000
    private const val MAX_FAVICON_BYTES = 512 * 1024
    private const val MAX_REDIRECTS = 3

    private val faviconBitmapCache = object : LruCache<String, Bitmap>(32) {}
    private val faviconImageBitmapCache = object : LruCache<String, ImageBitmap>(32) {}
    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

    /**
     * System-harmonized accent swatches (0L means dynamic Material You primary color).
     */
    val backgroundSwatches: List<Long> = listOf(
        0L, // Dynamic System Primary
        0xFF1E88E5L,
        0xFF00897BL,
        0xFF43A047L,
        0xFFFB8C00L,
        0xFFE53935L,
        0xFF8E24AAL,
        0xFF3949ABL,
        0xFF546E7AL,
    )

    fun presetImageVector(presetId: String): ImageVector = when (WebAppIconPreset.fromId(presetId)) {
        WebAppIconPreset.GLOBE -> Icons.Rounded.Language
        WebAppIconPreset.NEWS -> Icons.Rounded.Newspaper
        WebAppIconPreset.WORK -> Icons.Rounded.Work
        WebAppIconPreset.VIDEO -> Icons.Rounded.PlayCircle
        WebAppIconPreset.MUSIC -> Icons.Rounded.MusicNote
        WebAppIconPreset.SHOPPING -> Icons.Rounded.ShoppingBag
        WebAppIconPreset.CHAT -> Icons.Rounded.Chat
        WebAppIconPreset.CODE -> Icons.Rounded.Code
        WebAppIconPreset.MAIL -> Icons.Rounded.Email
        WebAppIconPreset.BANK -> Icons.Rounded.AccountBalance
    }

    /**
     * Attempts to download a site's favicon using standard [HttpURLConnection].
     * Returns a compact Base64-encoded PNG string, or null if unavailable.
     */
    suspend fun fetchFaviconBase64(rawUrl: String): String? = withContext(Dispatchers.IO) {
        val normalized = WebAppRepository.normalizeUrl(rawUrl)
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return@withContext null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return@withContext null
        val scheme = uri.scheme?.lowercase(Locale.ROOT)?.takeIf { it == "http" || it == "https" } ?: "https"
        if (isDisallowedHost(host)) return@withContext null

        val candidates = listOf(
            "$scheme://$host/apple-touch-icon.png",
            "$scheme://$host/favicon.png",
            "$scheme://$host/favicon.ico",
            "https://www.google.com/s2/favicons?sz=128&domain=${Uri.encode(host)}",
        )

        for (candidate in candidates) {
            val bitmap = downloadBitmap(candidate) ?: continue
            val scaled = scaleDown(bitmap, FAVICON_CACHE_MAX_PX)
            val encoded = encodeBitmapToBase64(scaled)
            if (scaled !== bitmap) bitmap.recycle()
            scaled.recycle()
            if (!encoded.isNullOrBlank()) {
                return@withContext encoded
            }
        }
        null
    }

    private fun isDisallowedHost(host: String): Boolean {
        val lower = host.lowercase(Locale.ROOT)
        if (lower == "localhost" || lower.endsWith(".local") || lower.endsWith(".internal")) return true
        val addresses = runCatching { InetAddress.getAllByName(host) }.getOrNull() ?: return true
        return addresses.any { addr ->
            addr.isLoopbackAddress ||
                addr.isLinkLocalAddress ||
                addr.isSiteLocalAddress ||
                addr.isAnyLocalAddress ||
                addr.isMulticastAddress
        }
    }

    private fun downloadBitmap(urlString: String): Bitmap? = runCatching {
        var currentUrl = urlString
        var redirects = 0
        var connection: HttpURLConnection? = null
        try {
            while (redirects <= MAX_REDIRECTS) {
                val parsed = URL(currentUrl)
                val scheme = parsed.protocol.lowercase(Locale.ROOT)
                if ((scheme != "http" && scheme != "https") || parsed.host.isNullOrBlank()) return null
                if (isDisallowedHost(parsed.host)) return null

                val conn = (parsed.openConnection() as? HttpURLConnection) ?: return null
                conn.connectTimeout = CONNECT_TIMEOUT_MS
                conn.readTimeout = READ_TIMEOUT_MS
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) Mobile")
                val code = conn.responseCode
                if (code in REDIRECT_CODES) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) return null
                    currentUrl = URL(parsed, location).toString()
                    redirects++
                } else {
                    connection = conn
                    if (code !in 200..299) return null
                    break
                }
            }
            val activeConn = connection ?: return null
            if (activeConn.contentLengthLong > MAX_FAVICON_BYTES) return null

            activeConn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_FAVICON_BYTES) return null
                    out.write(buf, 0, read)
                }
                val bytes = out.toByteArray()
                if (bytes.isEmpty()) return null
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                if (decoded.width < 16 || decoded.height < 16) {
                    decoded.recycle()
                    return null
                }
                decoded
            }
        } finally {
            connection?.disconnect()
        }
    }.getOrNull()

    private fun scaleDown(source: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDim) return source
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (source.width * ratio).toInt().coerceAtLeast(1)
        val h = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun encodeBitmapToBase64(bitmap: Bitmap): String? = runCatching {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    fun decodeFaviconBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        faviconBitmapCache.get(base64)?.takeIf { !it.isRecycled }?.let { return it }
        val decoded = runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull() ?: return null
        faviconBitmapCache.put(base64, decoded)
        return decoded
    }

    suspend fun decodeFaviconImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        faviconImageBitmapCache.get(base64)?.let { return it }
        return withContext(Dispatchers.IO) {
            faviconImageBitmapCache.get(base64)?.let { return@withContext it }
            val bmp = decodeFaviconBitmap(base64) ?: return@withContext null
            bmp.asImageBitmap().also { faviconImageBitmapCache.put(base64, it) }
        }
    }

    /**
     * Builds an adaptive-ready [IconCompat] for Home Screen pinning via ShortcutManagerCompat.
     */
    fun createShortcutIconCompat(
        context: Context,
        shortcut: WebAppShortcut,
        fallbackPrimaryColor: Int,
    ): IconCompat {
        val bitmap = renderShortcutBitmap(shortcut, fallbackPrimaryColor)
        return IconCompat.createWithAdaptiveBitmap(bitmap)
    }

    fun renderShortcutBitmap(
        shortcut: WebAppShortcut,
        fallbackPrimaryColor: Int,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgColor = if (shortcut.backgroundColorArgb != 0L) {
            shortcut.backgroundColorArgb.toInt()
        } else {
            fallbackPrimaryColor
        }
        canvas.drawColor(bgColor)

        val favicon = decodeFaviconBitmap(shortcut.faviconBase64)
        if (favicon != null) {
            val inset = ICON_SIZE_PX * 0.24f
            val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
            }
            val badgeRect = RectF(inset, inset, ICON_SIZE_PX - inset, ICON_SIZE_PX - inset)
            canvas.drawRoundRect(badgeRect, 28f, 28f, badgeBgPaint)

            val iconPad = ICON_SIZE_PX * 0.30f
            val dst = RectF(iconPad, iconPad, ICON_SIZE_PX - iconPad, ICON_SIZE_PX - iconPad)
            canvas.drawBitmap(favicon, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            return bitmap
        }

        // Clean monogram fallback with high-contrast text
        val letter = shortcut.label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkColor(bgColor)) Color.WHITE else Color.parseColor("#111318")
            textSize = ICON_SIZE_PX * 0.38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bounds = Rect()
        textPaint.getTextBounds(letter, 0, letter.length, bounds)
        val centerX = ICON_SIZE_PX / 2f
        val centerY = ICON_SIZE_PX / 2f - bounds.exactCenterY()
        canvas.drawText(letter, centerX, centerY, textPaint)
        return bitmap
    }

    private fun isDarkColor(color: Int): Boolean {
        val r = Color.red(color) / 255.0
        val g = Color.green(color) / 255.0
        val b = Color.blue(color) / 255.0
        val luminance = 0.299 * r + 0.587 * g + 0.114 * b
        return luminance < 0.55
    }
}
