package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.applock.AppLockManager
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R

@Keep
class AppUsageGuardActivity : ComponentActivity() {

    private var packageNameTarget: String = ""
    private var requestId: Long = INVALID_REQUEST_ID
    private var handedOffToBiometric: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        packageNameTarget = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        requestId = intent.getLongExtra(EXTRA_REQUEST_ID, INVALID_REQUEST_ID)
        if (packageNameTarget.isEmpty() || requestId == INVALID_REQUEST_ID) {
            finish()
            return
        }
        val reasonName = intent.getStringExtra(EXTRA_REASON) ?: WellbeingBlockReason.FOCUS_MODE.name
        val reason = runCatching { WellbeingBlockReason.valueOf(reasonName) }
            .getOrDefault(WellbeingBlockReason.FOCUS_MODE)
        val usedMinutes = intent.getIntExtra(EXTRA_USED_MINUTES, 0)
        val limitMinutes = intent.getIntExtra(EXTRA_LIMIT_MINUTES, 0)
        val appLabel = resolveAppLabel(packageNameTarget)

        setContent {
            LawnchairTheme {
                BackHandler {
                    cancelAndFinish()
                }
                AppUsageGuardDialog(
                    appLabel = appLabel,
                    reason = reason,
                    usedMinutes = usedMinutes,
                    limitMinutes = limitMinutes,
                    onUnlockWithBiometric = { proceedToBiometric() },
                    onDismiss = { cancelAndFinish() },
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !handedOffToBiometric && requestId != INVALID_REQUEST_ID) {
            AppLockManager.cancelPendingLaunch(requestId)
        }
    }

    private fun proceedToBiometric() {
        if (handedOffToBiometric) return
        if (packageNameTarget.isNotEmpty() && requestId != INVALID_REQUEST_ID) {
            handedOffToBiometric = true
            val started = AppLockAuthActivity.startForAppLaunch(this, packageNameTarget, requestId)
            if (!started) {
                handedOffToBiometric = false
                AppLockManager.cancelPendingLaunch(requestId)
                requestId = INVALID_REQUEST_ID
            }
        }
        finish()
    }

    private fun cancelAndFinish() {
        if (!handedOffToBiometric && requestId != INVALID_REQUEST_ID) {
            AppLockManager.cancelPendingLaunch(requestId)
            requestId = INVALID_REQUEST_ID
        }
        finish()
    }

    private fun resolveAppLabel(pkg: String): String {
        if (pkg.isEmpty()) return getString(R.string.derived_app_name)
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    companion object {
        private const val EXTRA_PACKAGE_NAME = "zx.wellbeing.EXTRA_PACKAGE_NAME"
        private const val EXTRA_REQUEST_ID = "zx.wellbeing.EXTRA_REQUEST_ID"
        private const val EXTRA_REASON = "zx.wellbeing.EXTRA_REASON"
        private const val EXTRA_USED_MINUTES = "zx.wellbeing.EXTRA_USED_MINUTES"
        private const val EXTRA_LIMIT_MINUTES = "zx.wellbeing.EXTRA_LIMIT_MINUTES"
        private const val INVALID_REQUEST_ID = -1L

        @JvmStatic
        fun start(
            context: Context,
            packageName: String,
            requestId: Long,
            result: WellbeingCheckResult,
        ): Boolean {
            val intent = Intent(context, AppUsageGuardActivity::class.java).apply {
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_REQUEST_ID, requestId)
                putExtra(EXTRA_REASON, result.reason.name)
                putExtra(EXTRA_USED_MINUTES, result.usedMinutesToday)
                putExtra(EXTRA_LIMIT_MINUTES, result.limitMinutes)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}

@Composable
private fun AppUsageGuardDialog(
    appLabel: String,
    reason: WellbeingBlockReason,
    usedMinutes: Int,
    limitMinutes: Int,
    onUnlockWithBiometric: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isFocus = reason == WellbeingBlockReason.FOCUS_MODE
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.56f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            )
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isFocus) Icons.Rounded.DoNotDisturbOn else Icons.Rounded.HourglassBottom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(32.dp),
                    )
                }

                Text(
                    text = if (isFocus) {
                        stringResource(R.string.zx_wellbeing_guard_focus_title)
                    } else {
                        stringResource(R.string.zx_wellbeing_guard_limit_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = if (isFocus) {
                        stringResource(R.string.zx_wellbeing_guard_focus_message, appLabel)
                    } else {
                        stringResource(
                            R.string.zx_wellbeing_guard_limit_message,
                            appLabel,
                            usedMinutes,
                            limitMinutes,
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onUnlockWithBiometric,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.zx_wellbeing_guard_unlock_button),
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(text = stringResource(R.string.zx_wellbeing_guard_close_button))
                }
            }
        }
    }
}
