package app.lawnchair.util

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import androidx.annotation.Keep
import app.lawnchair.ui.crash.CrashActivity
import com.android.launcher3.BuildConfig
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Global uncaught exception handler that captures fatal crashes and opens [CrashActivity]
 * in a separate `:crash` process so users can inspect and copy the stack trace.
 */
@Keep
object CrashHandler {

    private const val TAG = "CrashHandler"
    private const val MAX_INTENT_LOG_CHARS = 32_000

    private val isHandlingCrash = AtomicBoolean(false)
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    fun install(application: Application) {
        if (isCrashProcess(application)) return
        if (defaultHandler != null) return

        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (!isHandlingCrash.compareAndSet(false, true)) {
                defaultHandler?.uncaughtException(thread, throwable)
                return@setDefaultUncaughtExceptionHandler
            }

            try {
                val report = buildCrashReport(thread, throwable)
                Log.e(TAG, "Uncaught exception on thread ${thread.name}", throwable)

                val intent = Intent(application, CrashActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                    )
                    putExtra(
                        CrashActivity.EXTRA_CRASH_LOG,
                        report.take(MAX_INTENT_LOG_CHARS),
                    )
                }
                application.startActivity(intent)

                Process.killProcess(Process.myPid())
                exitProcess(10)
            } catch (handlerError: Throwable) {
                Log.e(TAG, "Failed to launch CrashActivity", handlerError)
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun buildCrashReport(thread: Thread, throwable: Throwable): String {
        val stackTrace = Log.getStackTraceString(throwable).ifBlank {
            throwable.toString()
        }
        return buildString {
            appendLine("App: ${BuildConfig.APPLICATION_ID}")
            appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(stackTrace)
        }
    }

    fun isCrashProcess(context: Context): Boolean = runCatching {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            val pid = Process.myPid()
            context.getSystemService(ActivityManager::class.java)
                ?.runningAppProcesses
                ?.firstOrNull { it.pid == pid }
                ?.processName
        }
        processName?.endsWith(":crash") == true
    }.getOrDefault(false)
}
