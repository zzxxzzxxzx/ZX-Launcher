package app.lawnchair.applock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.SecurityEventSource
import com.zzxxzzxxzx.zxlauncher.privacy.SecurityLogStorage
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics

@Keep
class AppLockAuthActivity : FragmentActivity() {

    private var mode: String = MODE_APP_LAUNCH
    private var packageNameTarget: String? = null
    private var requestId: Long = INVALID_REQUEST_ID
    private var allowUnsecuredFallback: Boolean = false
    private var eventSource: SecurityEventSource = SecurityEventSource.HIDDEN_SPACE_BIOMETRIC
    private var authHandled: Boolean = false

    private val deviceCredentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            handleAuthSuccess()
        } else {
            handleAuthCancelled()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_APP_LAUNCH
        packageNameTarget = intent.getStringExtra(EXTRA_PACKAGE_NAME)
        requestId = intent.getLongExtra(EXTRA_REQUEST_ID, INVALID_REQUEST_ID)
        allowUnsecuredFallback = intent.getBooleanExtra(EXTRA_ALLOW_UNSECURED_FALLBACK, false)
        val sourceName = intent.getStringExtra(EXTRA_SECURITY_EVENT_SOURCE)
        eventSource = sourceName?.let {
            runCatching { SecurityEventSource.valueOf(it) }.getOrNull()
        } ?: if (mode == MODE_APP_LAUNCH) {
            SecurityEventSource.APP_LOCK
        } else {
            SecurityEventSource.HIDDEN_SPACE_BIOMETRIC
        }

        if (!canAuthenticate()) {
            Toast.makeText(this, R.string.app_lock_no_security_warning, Toast.LENGTH_SHORT).show()
            if (allowUnsecuredFallback) {
                handleAuthSuccess()
            } else {
                handleAuthCancelled()
            }
            return
        }

        val prompt = buildBiometricPrompt()
        if (savedInstanceState == null) {
            showBiometricPrompt(prompt)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !authHandled && mode == MODE_APP_LAUNCH && requestId != INVALID_REQUEST_ID) {
            AppLockManager.cancelPendingLaunch(requestId)
        }
    }

    private fun canAuthenticate(): Boolean {
        val biometricManager = BiometricManager.from(this)
        if (biometricManager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS) {
            return true
        }
        val keyguardManager = getSystemService(KeyguardManager::class.java)
        return keyguardManager?.isDeviceSecure == true
    }

    private fun buildBiometricPrompt(): BiometricPrompt {
        val executor = ContextCompat.getMainExecutor(this)
        return BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    handleAuthSuccess()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    SecurityLogStorage.recordFailedAttempt(
                        context = this@AppLockAuthActivity,
                        source = eventSource,
                        packageName = if (mode == MODE_APP_LAUNCH) packageNameTarget else null,
                    )
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    handleAuthCancelled()
                }
            },
        )
    }

    private fun showBiometricPrompt(prompt: BiometricPrompt) {
        val subtitle = when (mode) {
            MODE_SETTINGS_GATE -> getString(R.string.app_lock_settings_prompt_subtitle)
            else -> {
                val appLabel = resolveAppLabel(packageNameTarget)
                if (appLabel != null) {
                    getString(R.string.app_lock_prompt_subtitle, appLabel)
                } else {
                    getString(R.string.app_lock_prompt_subtitle_generic)
                }
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.app_lock_prompt_title))
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        runCatching {
            prompt.authenticate(promptInfo)
        }.onFailure {
            val km = getSystemService(KeyguardManager::class.java)
            @Suppress("DEPRECATION")
            val fallbackIntent = km?.createConfirmDeviceCredentialIntent(
                getString(R.string.app_lock_prompt_title),
                subtitle,
            )
            if (fallbackIntent != null) {
                runCatching { deviceCredentialLauncher.launch(fallbackIntent) }
                    .onFailure { handleAuthCancelled() }
            } else {
                handleAuthCancelled()
            }
        }
    }

    private fun resolveAppLabel(pkg: String?): String? {
        if (pkg.isNullOrEmpty()) return null
        return try {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    private fun handleAuthSuccess() {
        if (authHandled) return
        authHandled = true
        ZXHaptics.confirm(window?.decorView)
        if (mode == MODE_APP_LAUNCH) {
            val pkg = packageNameTarget
            val pending = if (requestId != INVALID_REQUEST_ID) {
                AppLockManager.consumePendingLaunch(requestId)
            } else {
                null
            }
            when (pending?.type ?: AppLockManager.PendingLaunchType.APP_LOCK) {
                AppLockManager.PendingLaunchType.APP_LOCK -> AppLockManager.markUnlocked(pkg)
                AppLockManager.PendingLaunchType.WELLBEING -> AppLockManager.markWellbeingUnlocked(pkg)
                AppLockManager.PendingLaunchType.BOTH -> {
                    AppLockManager.markUnlocked(pkg)
                    AppLockManager.markWellbeingUnlocked(pkg)
                }
            }
            pending?.onUnlocked?.run()
        }
        setResult(RESULT_OK)
        finish()
    }

    private fun handleAuthCancelled() {
        if (authHandled) return
        authHandled = true
        ZXHaptics.reject(window?.decorView)
        if (mode == MODE_APP_LAUNCH && requestId != INVALID_REQUEST_ID) {
            AppLockManager.cancelPendingLaunch(requestId)
        }
        setResult(RESULT_CANCELED)
        finish()
    }

    companion object {
        const val EXTRA_MODE = "app.lawnchair.applock.EXTRA_MODE"
        const val EXTRA_PACKAGE_NAME = "app.lawnchair.applock.EXTRA_PACKAGE_NAME"
        const val EXTRA_REQUEST_ID = "app.lawnchair.applock.EXTRA_REQUEST_ID"
        const val EXTRA_ALLOW_UNSECURED_FALLBACK = "app.lawnchair.applock.EXTRA_ALLOW_UNSECURED_FALLBACK"
        const val EXTRA_SECURITY_EVENT_SOURCE = "app.lawnchair.applock.EXTRA_SECURITY_EVENT_SOURCE"

        const val MODE_APP_LAUNCH = "app_launch"
        const val MODE_SETTINGS_GATE = "settings_gate"

        private const val INVALID_REQUEST_ID = -1L
        private const val ALLOWED_AUTHENTICATORS =
            BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL

        @JvmStatic
        fun startForAppLaunch(context: Context, packageName: String, requestId: Long): Boolean {
            val intent = Intent(context, AppLockAuthActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_APP_LAUNCH)
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_REQUEST_ID, requestId)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        @JvmOverloads
        @JvmStatic
        fun createSettingsGateIntent(
            context: Context,
            allowUnsecuredFallback: Boolean = false,
            eventSource: SecurityEventSource = SecurityEventSource.HIDDEN_SPACE_BIOMETRIC,
        ): Intent =
            Intent(context, AppLockAuthActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_SETTINGS_GATE)
                putExtra(EXTRA_ALLOW_UNSECURED_FALLBACK, allowUnsecuredFallback)
                putExtra(EXTRA_SECURITY_EVENT_SOURCE, eventSource.name)
            }
    }
}
