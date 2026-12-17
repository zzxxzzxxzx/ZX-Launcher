package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultRepository
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxQuickNoteWidgetProvider : BaseZxWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE_TODO) {
            val noteId = intent.getStringExtra(EXTRA_VAULT_NOTE_ID)
            if (!noteId.isNullOrBlank()) {
                ZXHaptics.widgetToggleClick(context)
                val appContext = context.applicationContext
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    SmartVaultRepository.toggleNoteDone(appContext, noteId)
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override suspend fun buildRemoteViewsSuspend(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_quick_note)

        val standaloneText = ZxWidgetPreferences.getQuickNote(context, appWidgetId).trim()
        val explicitLinkedId = ZxWidgetPreferences.getLinkedVaultNoteId(context, appWidgetId)
        val effectiveNoteId = explicitLinkedId ?: if (standaloneText.isEmpty()) {
            ZxWidgetPreferences.getDefaultPinnedVaultNoteId(context)
        } else {
            null
        }
        val linkedNote = effectiveNoteId?.let { SmartVaultRepository.getQuickNoteById(context, it) }

        if (linkedNote != null) {
            views.setTextViewText(
                R.id.zx_quick_note_title,
                context.getString(R.string.zx_widget_quick_note_vault_header),
            )
            views.setTextViewText(R.id.zx_quick_note_body, linkedNote.content)
            val paintFlags = if (linkedNote.isTodo && linkedNote.isDone) {
                Paint.ANTI_ALIAS_FLAG or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                Paint.ANTI_ALIAS_FLAG
            }
            views.setInt(R.id.zx_quick_note_body, "setPaintFlags", paintFlags)

            if (linkedNote.isTodo) {
                views.setViewVisibility(R.id.zx_quick_note_todo_toggle, View.VISIBLE)
                views.setTextViewText(
                    R.id.zx_quick_note_todo_toggle,
                    if (linkedNote.isDone) "☑" else "☐",
                )
                views.setOnClickPendingIntent(
                    R.id.zx_quick_note_todo_toggle,
                    toggleTodoPendingIntent(context, appWidgetId, linkedNote.id),
                )
            } else {
                views.setViewVisibility(R.id.zx_quick_note_todo_toggle, View.GONE)
            }
        } else {
            val displayText = standaloneText.ifEmpty {
                context.getString(R.string.zx_widget_quick_note_placeholder)
            }
            views.setTextViewText(
                R.id.zx_quick_note_title,
                context.getString(R.string.zx_widget_quick_note_header),
            )
            views.setTextViewText(R.id.zx_quick_note_body, displayText)
            views.setInt(R.id.zx_quick_note_body, "setPaintFlags", Paint.ANTI_ALIAS_FLAG)
            views.setViewVisibility(R.id.zx_quick_note_todo_toggle, View.GONE)
        }

        views.setOnClickPendingIntent(
            R.id.zx_quick_note_target,
            ZxWidgetSystemInfo.quickNoteEditorPendingIntent(context, appWidgetId),
        )
        return views
    }

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_quick_note)
        views.setTextViewText(
            R.id.zx_quick_note_title,
            context.getString(R.string.zx_widget_quick_note_header),
        )
        views.setTextViewText(
            R.id.zx_quick_note_body,
            context.getString(R.string.zx_widget_quick_note_placeholder),
        )
        views.setViewVisibility(R.id.zx_quick_note_todo_toggle, View.GONE)
        views.setOnClickPendingIntent(
            R.id.zx_quick_note_target,
            ZxWidgetSystemInfo.quickNoteEditorPendingIntent(context, appWidgetId),
        )
        return views
    }

    private fun toggleTodoPendingIntent(
        context: Context,
        appWidgetId: Int,
        noteId: String,
    ): PendingIntent {
        val intent = Intent(context, ZxQuickNoteWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_TODO
            data = Uri.parse("zxwidget://note-todo/$appWidgetId/$noteId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(EXTRA_VAULT_NOTE_ID, noteId)
        }
        return PendingIntent.getBroadcast(
            context,
            RC_TOGGLE_TODO_BASE + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_TOGGLE_TODO =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_QUICK_NOTE_TOGGLE_TODO"
        private const val EXTRA_VAULT_NOTE_ID = "extra_vault_note_id"
        private const val RC_TOGGLE_TODO_BASE = 2800
    }
}
