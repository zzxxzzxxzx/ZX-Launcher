package com.zzxxzzxxzx.zxlauncher.updater

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object UpdatePreferences {

    private const val PREFS_NAME = "zx_launcher_updater_prefs"
    private const val KEY_INCLUDE_PRE_RELEASES = "include_pre_releases"
    private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
    private const val KEY_LAST_NOTIFIED_TAG = "last_notified_tag"
    private const val KEY_LAST_CHECKED_MILLIS = "last_checked_millis"

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getIncludePreReleases(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_INCLUDE_PRE_RELEASES, true)
    }

    fun setIncludePreReleases(context: Context, enabled: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_INCLUDE_PRE_RELEASES, enabled)
        }
    }

    fun isNotificationsEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_NOTIFICATIONS_ENABLED, false)
    }

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit {
            putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled)
        }
    }

    fun getLastNotifiedTag(context: Context): String? {
        return prefs(context).getString(KEY_LAST_NOTIFIED_TAG, null)
    }

    fun setLastNotifiedTag(context: Context, tag: String) {
        prefs(context).edit {
            putString(KEY_LAST_NOTIFIED_TAG, tag)
        }
    }

    fun getLastCheckedMillis(context: Context): Long {
        return prefs(context).getLong(KEY_LAST_CHECKED_MILLIS, 0L)
    }

    fun setLastCheckedMillis(context: Context, millis: Long) {
        prefs(context).edit {
            putLong(KEY_LAST_CHECKED_MILLIS, millis)
        }
    }
}
