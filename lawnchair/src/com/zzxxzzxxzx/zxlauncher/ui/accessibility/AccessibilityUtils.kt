package com.zzxxzzxxzx.zxlauncher.ui.accessibility

import android.app.UiModeManager
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.annotation.Keep
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Accessibility helpers for High Contrast mode and FontScale adaptation.
 */
@Keep
object AccessibilityUtils {

    private const val SECURE_HIGH_TEXT_CONTRAST_ENABLED = "high_text_contrast_enabled"

    private val _highContrastState = MutableStateFlow(false)
    val highContrastState: StateFlow<Boolean> = _highContrastState

    @Volatile
    private var observerRegistered = false

    fun isHighContrastEnabled(context: Context): Boolean {
        val highTextContrast = runCatching {
            Settings.Secure.getInt(
                context.contentResolver,
                SECURE_HIGH_TEXT_CONTRAST_ENABLED,
                0,
            ) == 1
        }.getOrDefault(false)
        if (highTextContrast) return true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val uiContrast = runCatching {
                val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
                (uiModeManager?.contrast ?: 0f) >= 0.5f
            }.getOrDefault(false)
            if (uiContrast) return true
        }
        return false
    }

    internal fun ensureObserverRegistered(context: Context) {
        val appContext = context.applicationContext
        _highContrastState.value = isHighContrastEnabled(appContext)
        if (observerRegistered) return
        synchronized(this) {
            if (observerRegistered) return
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    _highContrastState.value = isHighContrastEnabled(appContext)
                }
            }
            observerRegistered = runCatching {
                appContext.contentResolver.registerContentObserver(
                    Settings.Secure.getUriFor(SECURE_HIGH_TEXT_CONTRAST_ENABLED),
                    false,
                    observer,
                )
                true
            }.getOrDefault(false)
        }
    }
}

@Composable
fun rememberIsHighContrastEnabled(): Boolean {
    val context = LocalContext.current
    AccessibilityUtils.ensureObserverRegistered(context)
    val enabled by AccessibilityUtils.highContrastState.collectAsStateWithLifecycle()
    return enabled
}

@Composable
fun rememberIsLargeFontScale(threshold: Float = 1.25f): Boolean {
    return LocalDensity.current.fontScale >= threshold
}

@Composable
fun highContrastBorderStroke(
    enabled: Boolean = rememberIsHighContrastEnabled(),
    color: Color = MaterialTheme.colorScheme.outline,
): BorderStroke? {
    return if (enabled) BorderStroke(1.5.dp, color) else null
}

@Composable
fun Modifier.highContrastOutline(
    shape: Shape,
    enabled: Boolean = rememberIsHighContrastEnabled(),
    color: Color = MaterialTheme.colorScheme.outline,
): Modifier {
    return if (enabled) {
        this.border(width = 1.5.dp, color = color, shape = shape)
    } else {
        this
    }
}
