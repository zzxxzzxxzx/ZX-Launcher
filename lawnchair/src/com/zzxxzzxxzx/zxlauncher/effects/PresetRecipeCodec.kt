package com.zzxxzzxxzx.zxlauncher.effects

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetRefreshInterval
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSurfaceStyle
import java.net.URLDecoder
import java.util.Base64
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Non-sensitive shareable visual & experience preset recipe (`ZXP1_` Base64URL token)
 * matching the ZX-Launcher-Web Preset Studio 1:1.
 * Pure Kotlin (uses java.util.Base64) so it is fully unit-testable on the JVM.
 */
@Keep
@Immutable
@Serializable
data class ZxPresetRecipe(
    @SerialName("v") val v: Int = 1,
    @SerialName("n") val n: String = "ZX Preset",
    @SerialName("ge") val ge: Boolean = true,
    @SerialName("gs") val gs: String = EdgeGlowStyle.AMBIENT_BLOOM.name,
    @SerialName("gm") val gm: String = EdgeGlowColorMode.SYSTEM_DYNAMIC.name,
    @SerialName("gp") val gp: String = EdgeGlowColorPreset.CYBER_BLUE.name,
    @SerialName("gc") val gc: Int? = null,
    @SerialName("gg") val gg: List<Int>? = null,
    @SerialName("gw") val gw: Float = 5f,
    @SerialName("be") val be: Boolean = true,
    @SerialName("bi") val bi: Int = 40,
    @SerialName("em") val em: Boolean = true,
    @SerialName("sb") val sb: Boolean = true,
    @SerialName("wr") val wr: String = WidgetRefreshInterval.SMART_SCREEN_ON.key,
    @SerialName("ws") val ws: String = ZxWidgetSurfaceStyle.SURFACE_TONAL.key,
)

@Keep
object PresetRecipeCodec {

    const val TOKEN_PREFIX = "ZXP1_"
    const val DEEP_LINK_PREFIX = "zxlauncher://import-preset?data="
    const val MAX_INPUT_BYTES = 16 * 1024
    const val MAX_NAME_LENGTH = 40
    const val DEFAULT_NAME = "Imported Preset"

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun sanitizeName(raw: String): String {
        val stripped = raw
            .replace(Regex("""[\p{Cntrl}]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (stripped.isEmpty()) return DEFAULT_NAME
        return stripped.take(MAX_NAME_LENGTH)
    }

    private fun resolveRefreshKey(raw: String?): String = when (raw?.trim()?.lowercase(Locale.ROOT)) {
        "smart", "smart_screen_on" -> WidgetRefreshInterval.SMART_SCREEN_ON.key
        "15m", "minutes_15" -> WidgetRefreshInterval.MINUTES_15.key
        "30m", "minutes_30" -> WidgetRefreshInterval.MINUTES_30.key
        "60m", "1h", "hour_1" -> WidgetRefreshInterval.HOUR_1.key
        "manual", "manual_only" -> WidgetRefreshInterval.MANUAL_ONLY.key
        else -> WidgetRefreshInterval.fromKey(raw).key
    }

    fun normalize(recipe: ZxPresetRecipe): ZxPresetRecipe {
        val safeStyle = EdgeGlowStyle.fromNameOrDefault(recipe.gs).name
        val safeColorMode = EdgeGlowColorMode.entries.firstOrNull { it.name == recipe.gm }?.name
            ?: EdgeGlowColorMode.SYSTEM_DYNAMIC.name
        val safeColorPreset = EdgeGlowColorPreset.entries.firstOrNull { it.name == recipe.gp }?.name
            ?: EdgeGlowColorPreset.CYBER_BLUE.name
        val safeRefresh = resolveRefreshKey(recipe.wr)
        val safeSurface = ZxWidgetSurfaceStyle.fromKey(recipe.ws).key
        val safeWidth = recipe.gw.takeIf { it.isFinite() }?.coerceIn(2f, 12f) ?: 5f
        val safeBlur = recipe.bi.coerceIn(0, 100)
        val safeGradient = recipe.gg?.takeIf { it.isNotEmpty() }?.take(8)
        return ZxPresetRecipe(
            v = 1,
            n = sanitizeName(recipe.n),
            ge = recipe.ge,
            gs = safeStyle,
            gm = safeColorMode,
            gp = safeColorPreset,
            gc = recipe.gc,
            gg = safeGradient,
            gw = safeWidth,
            be = recipe.be,
            bi = safeBlur,
            em = recipe.em,
            sb = recipe.sb,
            wr = safeRefresh,
            ws = safeSurface,
        )
    }

    fun encodeToToken(recipe: ZxPresetRecipe): String {
        val normalized = normalize(recipe)
        val jsonBytes = json.encodeToString(normalized).toByteArray(Charsets.UTF_8)
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(jsonBytes)
        return "$TOKEN_PREFIX$b64"
    }

    fun encodeToDeepLink(recipe: ZxPresetRecipe): String {
        return "$DEEP_LINK_PREFIX${encodeToToken(recipe)}"
    }

    fun decode(rawInput: String): ZxPresetRecipe? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.toByteArray(Charsets.UTF_8).size > MAX_INPUT_BYTES) return null

        val extracted = extractDataParamIfUrl(trimmed) ?: trimmed
        val jsonPayload = when {
            extracted.startsWith(TOKEN_PREFIX) -> {
                val b64Part = extracted.removePrefix(TOKEN_PREFIX).trim()
                if (b64Part.isEmpty()) return null
                runCatching {
                    val decoded = Base64.getUrlDecoder().decode(b64Part)
                    if (decoded.size > MAX_INPUT_BYTES) return null
                    String(decoded, Charsets.UTF_8)
                }.getOrNull() ?: return null
            }
            extracted.startsWith("{") && extracted.endsWith("}") -> extracted
            else -> return null
        }

        val parsed = runCatching {
            json.decodeFromString<ZxPresetRecipe>(jsonPayload)
        }.getOrNull() ?: return null
        return normalize(parsed)
    }

    private fun extractDataParamIfUrl(input: String): String? {
        val qIdx = input.indexOf('?')
        if (!input.startsWith("zxlauncher://", ignoreCase = true) || qIdx < 0) return null
        val query = input.substring(qIdx + 1)
        for (pair in query.split('&')) {
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val key = pair.substring(0, eqIdx)
            if (key == "data") {
                val rawVal = pair.substring(eqIdx + 1).substringBefore('#')
                return runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
            }
        }
        return null
    }

    fun fromPresetMode(
        mode: ZxPresetMode,
        fallbackSurfaceStyleKey: String = ZxWidgetSurfaceStyle.SURFACE_TONAL.key,
    ): ZxPresetRecipe = normalize(
        ZxPresetRecipe(
            v = 1,
            n = mode.name,
            ge = mode.edgeGlowEnabled,
            gs = mode.edgeGlowStyle.name,
            gm = mode.edgeGlowColorMode.name,
            gp = mode.edgeGlowColorPreset.name,
            gc = mode.edgeGlowCustomSolidColor,
            gg = mode.edgeGlowCustomGradientColors,
            gw = mode.edgeGlowStrokeWidthDp,
            be = mode.backgroundBlurEnabled,
            bi = mode.backgroundBlurIntensity,
            em = mode.expressiveMotionEnabled,
            sb = mode.smartBatterySaverEnabled,
            wr = mode.widgetRefreshIntervalKey,
            ws = mode.widgetSurfaceStyleKey ?: fallbackSurfaceStyleKey,
        ),
    )

    fun toPresetMode(recipe: ZxPresetRecipe): ZxPresetMode {
        val normalized = normalize(recipe)
        return ZxPresetMode(
            id = "custom_${UUID.randomUUID()}",
            name = normalized.n,
            isBuiltIn = false,
            edgeGlowEnabled = normalized.ge,
            edgeGlowStyle = EdgeGlowStyle.fromNameOrDefault(normalized.gs),
            edgeGlowColorMode = EdgeGlowColorMode.entries.firstOrNull { it.name == normalized.gm }
                ?: EdgeGlowColorMode.SYSTEM_DYNAMIC,
            edgeGlowColorPreset = EdgeGlowColorPreset.entries.firstOrNull { it.name == normalized.gp }
                ?: EdgeGlowColorPreset.CYBER_BLUE,
            edgeGlowCustomSolidColor = normalized.gc,
            edgeGlowCustomGradientColors = normalized.gg,
            edgeGlowStrokeWidthDp = normalized.gw,
            backgroundBlurEnabled = normalized.be,
            backgroundBlurIntensity = normalized.bi,
            expressiveMotionEnabled = normalized.em,
            smartBatterySaverEnabled = normalized.sb,
            widgetRefreshIntervalKey = WidgetRefreshInterval.fromKey(normalized.wr).key,
            widgetSurfaceStyleKey = ZxWidgetSurfaceStyle.fromKey(normalized.ws).key,
        )
    }
}
