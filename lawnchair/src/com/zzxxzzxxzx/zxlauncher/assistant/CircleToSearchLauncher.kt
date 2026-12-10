package com.zzxxzzxxzx.zxlauncher.assistant

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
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
     * to Google Lens, Google Search, Voice Command, and Web Browser if the device does not
     * support Circle to Search natively.
     */
    fun launch(
        context: Context,
        startActivityFn: (Intent) -> Unit = { intent -> context.startActivity(intent) },
    ): Boolean {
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
            // 3. Fallback: Google Lens via Google App deep link (visual search priority)
            {
                Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://lens")).apply {
                    `package` = GOOGLE_APP_PACKAGE
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 4. Fallback: Standalone Google Lens app
            {
                context.packageManager.getLaunchIntentForPackage(GOOGLE_LENS_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 5. Fallback: Google Search via Google App
            {
                Intent(Intent.ACTION_WEB_SEARCH).apply {
                    `package` = GOOGLE_APP_PACKAGE
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            // 6. Fallback: Google App Voice Command / Assistant trigger
            {
                Intent(Intent.ACTION_VOICE_COMMAND).apply {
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
            // 8. Final Fallback: Open Google Search in default browser
            {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
        )

        for (intentProvider in candidates) {
            val intent = runCatching { intentProvider() }.getOrNull() ?: continue
            val launched = runCatching {
                startActivityFn(intent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }

        runCatching {
            Toast.makeText(
                context,
                R.string.zx_cts_unavailable_toast,
                Toast.LENGTH_SHORT,
            ).show()
        }
        return false
    }

    fun isDefaultAssistant(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val held = runCatching {
                val roleManager = context.getSystemService(RoleManager::class.java)
                roleManager?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
            }.getOrDefault(false)
            if (held) return true
        }
        val pkg = context.packageName
        val resolver = context.contentResolver
        val assistant = runCatching {
            Settings.Secure.getString(resolver, "assistant")
        }.getOrNull().orEmpty()
        val voiceInteraction = runCatching {
            Settings.Secure.getString(resolver, "voice_interaction_service")
        }.getOrNull().orEmpty()
        return matchesPackage(assistant, pkg) || matchesPackage(voiceInteraction, pkg)
    }

    private fun matchesPackage(rawComponent: String, packageName: String): Boolean {
        if (rawComponent.isBlank()) return false
        val parsed = ComponentName.unflattenFromString(rawComponent)
        return parsed?.packageName == packageName || rawComponent == packageName
    }

    fun openDefaultAssistantSettings(context: Context) {
        val intents = listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return
        }
        runCatching {
            Toast.makeText(context, R.string.lawnchair_action_failed, Toast.LENGTH_SHORT).show()
        }
    }
}
