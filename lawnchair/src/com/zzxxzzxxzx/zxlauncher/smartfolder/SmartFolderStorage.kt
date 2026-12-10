package com.zzxxzzxxzx.zxlauncher.smartfolder

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep

@Keep
object SmartFolderStorage {

    private const val PREFS_NAME = "zx_smart_folder_prefs"
    private const val KEY_PREFIX = "folder_mode_"

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getMode(context: Context, folderId: Int): SmartFolderMode {
        if (folderId <= 0) return SmartFolderMode.NORMAL_1X1
        val raw = prefs(context).getString("$KEY_PREFIX$folderId", null)
        return SmartFolderMode.fromId(raw)
    }

    fun setMode(context: Context, folderId: Int, mode: SmartFolderMode) {
        if (folderId <= 0) return
        val editor = prefs(context).edit()
        if (mode == SmartFolderMode.NORMAL_1X1) {
            editor.remove("$KEY_PREFIX$folderId")
        } else {
            editor.putString("$KEY_PREFIX$folderId", mode.id)
        }
        editor.apply()
    }

    fun removeFolder(context: Context, folderId: Int) {
        if (folderId <= 0) return
        prefs(context).edit().remove("$KEY_PREFIX$folderId").apply()
    }

    fun exportAll(context: Context): SmartFolderBackupState {
        val all = prefs(context).all
        val result = linkedMapOf<Int, String>()
        for ((key, value) in all) {
            if (!key.startsWith(KEY_PREFIX)) continue
            val folderId = key.removePrefix(KEY_PREFIX).toIntOrNull() ?: continue
            val modeId = value as? String ?: continue
            val mode = SmartFolderMode.fromId(modeId)
            if (mode.isExpanded) {
                result[folderId] = mode.id
            }
        }
        return SmartFolderBackupState(folderModes = result)
    }

    fun restoreAll(context: Context, state: SmartFolderBackupState?) {
        if (state == null) return
        val editor = prefs(context).edit().clear()
        state.folderModes.forEach { (folderId, modeId) ->
            val mode = SmartFolderMode.fromId(modeId)
            if (folderId > 0 && mode.isExpanded) {
                editor.putString("$KEY_PREFIX$folderId", mode.id)
            }
        }
        // Use synchronous commit() because callers immediately restart the launcher process.
        editor.commit()
    }
}
