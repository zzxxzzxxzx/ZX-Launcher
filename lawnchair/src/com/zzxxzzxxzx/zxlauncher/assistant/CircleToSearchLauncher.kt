package com.zzxxzzxxzx.zxlauncher.assistant

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.Keep
import com.android.launcher3.R

@Keep
object CircleToSearchLauncher {

    private const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"
    private const val GOOGLE_LENS_PACKAGE = "com.google.ar.lens"
    private const val ACTION_LAUNCH_CONTEXTUAL_SEARCH =
        "android.app.contextualsearch.action.LAUNCH_CONTEXTUAL_SEARCH"

    /**
     * Triggers Google Circle to Search (Omni / Contextual Search) with automatic fallback
     * to Google Lens and Google Search if the device does not support Circle to Search.
     */
    fun launch(context: Context): Boolean {
        val candidates = listOf(
            // 1. Android 14/15+ Contextual Search (Circle to Search / Omni)
            {
                Intent(ACTION_LAUNCH_CONTEXTUAL_SEARCH).apply {
                    `package` = GOOGLE_APP_PACKAGE
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 2. Google App Omni / Circle to Search activity
            {
                Intent().apply {
                    component = ComponentName(
                        GOOGLE_APP_PACKAGE,
                        "com.google.android.apps.search.omnient.host.activity.OmnientActivity",
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 3. Google App Voice Command / Assistant trigger
            {
                Intent(Intent.ACTION_VOICE_COMMAND).apply {
                    `package` = GOOGLE_APP_PACKAGE
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 4. Fallback: Google Lens via Google App deep link
            {
                Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://lens")).apply {
                    `package` = GOOGLE_APP_PACKAGE
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 5. Fallback: Standalone Google Lens app
            {
                context.packageManager.getLaunchIntentForPackage(GOOGLE_LENS_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 6. Fallback: Google Search via Google App
            {
                Intent(Intent.ACTION_WEB_SEARCH).apply {
                    `package` = GOOGLE_APP_PACKAGE
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 7. Fallback: Generic web search
            {
                Intent(Intent.ACTION_WEB_SEARCH).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
        )

        for (intentProvider in candidates) {
            val intent = runCatching { intentProvider() }.getOrNull() ?: continue
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }

        Toast.makeText(
            context,
            R.string.zx_cts_unavailable_toast,
            Toast.LENGTH_SHORT,
        ).show()
        return false
    }

    fun isDefaultAssistant(context: Context): Boolean {
        val pkg = context.packageName
        val resolver = context.contentResolver
        val assistant = runCatching {
            Settings.Secure.getString(resolver, "assistant")
        }.getOrNull().orEmpty()
        val voiceInteraction = runCatching {
            Settings.Secure.getString(resolver, "voice_interaction_service")
        }.getOrNull().orEmpty()
        return assistant.contains(pkg, ignoreCase = true) ||
            voiceInteraction.contains(pkg, ignoreCase = true)
    }

    fun openDefaultAssistantSettings(context: Context) {
        val voiceIntent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(voiceIntent)
            true
        }.getOrDefault(false)
        if (!opened) {
            val fallback = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }
}
