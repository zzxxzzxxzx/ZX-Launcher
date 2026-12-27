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
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetActionReceiver
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxQuickNoteWidgetProvider : BaseZxWidgetProvider() {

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
                views.setInt(
                    R.id.zx_quick_note_todo_toggle,
                    "setBackgroundResource",
                    if (linkedNote.isDone) {
                        R.drawable.zx_widget_primary_pill_ripple
                    } else {
                        R.drawable.zx_widget_tonal_chip_ripple
                    },
                )
                views.setImageViewResource(
                    R.id.zx_quick_note_todo_toggle,
                    if (linkedNote.isDone) {
                        R.drawable.ic_zx_check_circle_filled
                    } else {
                        R.drawable.ic_zx_check_circle_outline
                    },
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

        val editPi = ZxWidgetSystemInfo.quickNoteEditorPendingIntent(context, appWidgetId)
        views.setOnClickPendingIntent(R.id.zx_quick_note_target, editPi)
        views.setOnClickPendingIntent(R.id.zx_quick_note_edit_btn, editPi)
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
        val editPi = ZxWidgetSystemInfo.quickNoteEditorPendingIntent(context, appWidgetId)
        views.setOnClickPendingIntent(R.id.zx_quick_note_target, editPi)
        views.setOnClickPendingIntent(R.id.zx_quick_note_edit_btn, editPi)
        return views
    }

    private fun toggleTodoPendingIntent(
        context: Context,
        appWidgetId: Int,
        noteId: String,
    ): PendingIntent {
        val intent = Intent(context, ZxWidgetActionReceiver::class.java).apply {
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
        const val EXTRA_VAULT_NOTE_ID = "extra_vault_note_id"
        private const val RC_TOGGLE_TODO_BASE = 2800
    }
}
