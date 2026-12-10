package com.zzxxzzxxzx.zxlauncher.widgets.core

import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.android.launcher3.R

@Keep
enum class WidgetRefreshInterval(
    val key: String,
    val periodicMillis: Long?,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
) {
    SMART_SCREEN_ON(
        key = "smart_screen_on",
        periodicMillis = null,
        labelRes = R.string.zx_widget_refresh_smart,
        descriptionRes = R.string.zx_widget_refresh_smart_desc,
    ),
    MINUTES_15(
        key = "minutes_15",
        periodicMillis = 15L * 60L * 1000L,
        labelRes = R.string.zx_widget_refresh_15m,
        descriptionRes = R.string.zx_widget_refresh_15m_desc,
    ),
    MINUTES_30(
        key = "minutes_30",
        periodicMillis = 30L * 60L * 1000L,
        labelRes = R.string.zx_widget_refresh_30m,
        descriptionRes = R.string.zx_widget_refresh_30m_desc,
    ),
    HOUR_1(
        key = "hour_1",
        periodicMillis = 60L * 60L * 1000L,
        labelRes = R.string.zx_widget_refresh_1h,
        descriptionRes = R.string.zx_widget_refresh_1h_desc,
    ),
    MANUAL_ONLY(
        key = "manual_only",
        periodicMillis = null,
        labelRes = R.string.zx_widget_refresh_manual,
        descriptionRes = R.string.zx_widget_refresh_manual_desc,
    ),
    ;

    companion object {
        val DEFAULT = SMART_SCREEN_ON

        fun fromKey(key: String?): WidgetRefreshInterval {
            return entries.firstOrNull { it.key == key } ?: DEFAULT
        }
    }
}
