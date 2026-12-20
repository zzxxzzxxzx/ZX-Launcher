package app.lawnchair.ui.crash

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.Keep
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.android.launcher3.R

/**
 * Minimal, dependency-free Material 3 crash screen running in `:crash` process.
 * Uses Material 3 errorContainer / onErrorContainer / error / onError tokens
 * so it remains both resilient and visually aligned even if launcher state or Compose fails.
 */
@Keep
class CrashActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashLog = intent.getStringExtra(EXTRA_CRASH_LOG)
            ?: getString(R.string.crash_log_unavailable)

        val dp = resources.displayMetrics.density
        fun Int.dp(): Int = (this * dp).toInt()

        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        // Material 3 Surface & Error tokens (resolved from Material attrs with strict M3 fallbacks)
        val surfaceContainerLowest = resolveThemeColor(
            com.google.android.material.R.attr.colorSurfaceContainerLowest,
            resolveDynamicSurface(isNight, lowest = true),
        )
        val surfaceContainerLow = resolveThemeColor(
            com.google.android.material.R.attr.colorSurfaceContainerLow,
            resolveDynamicSurface(isNight, lowest = false),
        )
        val onSurface = resolveThemeColor(
            com.google.android.material.R.attr.colorOnSurface,
            if (isNight) 0xFFE6E1E5.toInt() else 0xFF1C1B1F.toInt(),
        )
        val errorColor = resolveThemeColor(
            android.R.attr.colorError,
            if (isNight) 0xFFF2B8B5.toInt() else 0xFFB3261E.toInt(),
        )
        val onErrorColor = resolveThemeColor(
            com.google.android.material.R.attr.colorOnError,
            if (isNight) 0xFF601410.toInt() else 0xFFFFFFFF.toInt(),
        )
        val errorContainer = resolveThemeColor(
            com.google.android.material.R.attr.colorErrorContainer,
            if (isNight) 0xFF8C1D18.toInt() else 0xFFF9DEDC.toInt(),
        )
        val onErrorContainer = resolveThemeColor(
            com.google.android.material.R.attr.colorOnErrorContainer,
            if (isNight) 0xFFF9DEDC.toInt() else 0xFF410E0B.toInt(),
        )
        val outlineVariant = resolveThemeColor(
            com.google.android.material.R.attr.colorOutlineVariant,
            if (isNight) 0xFF49454F.toInt() else 0xFFCAC4D0.toInt(),
        )

        val baseH = 16.dp()
        val baseTop = 20.dp()
        val baseBottom = 20.dp()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(surfaceContainerLowest)
            setPadding(baseH, baseTop, baseH, baseBottom)
        }
        WindowInsetsControllerCompat(window, root).apply {
            isAppearanceLightStatusBars = !isNight
            isAppearanceLightNavigationBars = !isNight
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(
                baseH + bars.left,
                baseTop + bars.top,
                baseH + bars.right,
                baseBottom + bars.bottom,
            )
            insets
        }

        // Material 3 Error Hero Banner (errorContainer / onErrorContainer)
        val errorBanner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(errorContainer)
                cornerRadius = 24.dp().toFloat()
            }
            setPadding(20.dp(), 18.dp(), 20.dp(), 18.dp())
        }

        val titleView = TextView(this).apply {
            text = getString(R.string.crash_screen_title)
            setTextColor(onErrorContainer)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTypeface(typeface, Typeface.BOLD)
        }
        errorBanner.addView(titleView)

        val subtitleView = TextView(this).apply {
            text = getString(R.string.crash_screen_subtitle)
            setTextColor(onErrorContainer)
            alpha = 0.88f
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, 6.dp(), 0, 0)
        }
        errorBanner.addView(subtitleView)

        root.addView(
            errorBanner,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                bottomMargin = 14.dp()
            },
        )

        // Material 3 Log Card (surfaceContainerLow + subtle hairline border)
        val logCard = ScrollView(this).apply {
            background = GradientDrawable().apply {
                setColor(surfaceContainerLow)
                setStroke(1.dp(), outlineVariant)
                cornerRadius = 24.dp().toFloat()
            }
            setPadding(16.dp(), 14.dp(), 16.dp(), 14.dp())
            isVerticalScrollBarEnabled = true
        }

        val horizontalScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = true
        }

        val logText = TextView(this).apply {
            text = crashLog
            setTextColor(onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        horizontalScroll.addView(
            logText,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        logCard.addView(
            horizontalScroll,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        root.addView(
            logCard,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, 14.dp(), 0, 0)
        }

        val restartButton = Button(this).apply {
            text = getString(R.string.crash_action_restart)
            isAllCaps = false
            setTextColor(onErrorContainer)
            background = GradientDrawable().apply {
                setColor(errorContainer)
                cornerRadius = 24.dp().toFloat()
            }
            setPadding(20.dp(), 10.dp(), 20.dp(), 10.dp())
            setOnClickListener {
                runCatching {
                    val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
                        ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(packageName)
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    startActivity(launchIntent)
                }
                finish()
            }
        }

        val copyButton = Button(this).apply {
            text = getString(R.string.crash_action_copy)
            isAllCaps = false
            setTextColor(onErrorColor)
            background = GradientDrawable().apply {
                setColor(errorColor)
                cornerRadius = 24.dp().toFloat()
            }
            setPadding(20.dp(), 10.dp(), 20.dp(), 10.dp())
            setOnClickListener {
                runCatching {
                    val clipboard = getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Crash Log", crashLog))
                    Toast.makeText(
                        this@CrashActivity,
                        getString(R.string.crash_log_copied),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }

        buttonRow.addView(
            restartButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = 10.dp()
            },
        )
        buttonRow.addView(
            copyButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        root.addView(
            buttonRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        setContentView(root)
    }

    private fun resolveThemeColor(attr: Int, fallback: Int): Int {
        val typedValue = TypedValue()
        return if (theme.resolveAttribute(attr, typedValue, true)) {
            if (typedValue.resourceId != 0) {
                getColor(typedValue.resourceId)
            } else {
                typedValue.data
            }
        } else {
            fallback
        }
    }

    private fun resolveDynamicSurface(isNight: Boolean, lowest: Boolean): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return runCatching {
                when {
                    isNight && lowest -> getColor(android.R.color.system_neutral1_1000)
                    isNight -> getColor(android.R.color.system_neutral1_900)
                    lowest -> getColor(android.R.color.system_neutral1_0)
                    else -> getColor(android.R.color.system_neutral1_50)
                }
            }.getOrElse {
                when {
                    isNight && lowest -> 0xFF0F0D13.toInt()
                    isNight -> 0xFF1D1B20.toInt()
                    lowest -> 0xFFFFFFFF.toInt()
                    else -> 0xFFF7F2FA.toInt()
                }
            }
        }
        return when {
            isNight && lowest -> 0xFF0F0D13.toInt()
            isNight -> 0xFF1D1B20.toInt()
            lowest -> 0xFFFFFFFF.toInt()
            else -> 0xFFF7F2FA.toInt()
        }
    }

    companion object {
        const val EXTRA_CRASH_LOG = "extra_crash_log"
    }
}
