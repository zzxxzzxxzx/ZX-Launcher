package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxQuickNoteWidgetProvider : BaseZxWidgetProvider() {

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_quick_note)
        val savedNote = ZxWidgetPreferences.getQuickNoteBlocking(context, appWidgetId).trim()
        val displayText = savedNote.ifEmpty {
            context.getString(R.string.zx_widget_quick_note_placeholder)
        }
        views.setTextViewText(R.id.zx_quick_note_body, displayText)
        views.setOnClickPendingIntent(
            R.id.zx_quick_note_target,
            ZxWidgetSystemInfo.quickNoteEditorPendingIntent(context, appWidgetId),
        )
        return views
    }
}
