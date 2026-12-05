package app.lawnchair.ui.crash

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import com.android.launcher3.R

/**
 * Minimal, dependency-free crash screen running in `:crash` process.
 * Uses system/theme attributes so it remains resilient even if launcher state or Compose fails.
 */
class CrashActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashLog = intent.getStringExtra(EXTRA_CRASH_LOG)
            ?: getString(R.string.crash_log_unavailable)

        val dp = resources.displayMetrics.density
        fun Int.dp(): Int = (this * dp).toInt()

        val bgColor = resolveThemeColor(android.R.attr.colorBackground, 0xFF121212.toInt())
        val textPrimary = resolveThemeColor(android.R.attr.textColorPrimary, 0xFFFFFFFF.toInt())
        val textSecondary = resolveThemeColor(android.R.attr.textColorSecondary, 0xFFB0B0B0.toInt())
        val accentColor = resolveThemeColor(android.R.attr.colorAccent, 0xFF6750A4.toInt())
        val surfaceColor = resolveSurfaceColor(bgColor)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
            setPadding(20.dp(), 40.dp(), 20.dp(), 20.dp())
            fitsSystemWindows = true
        }

        val titleView = TextView(this).apply {
            text = getString(R.string.crash_screen_title)
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(typeface, Typeface.BOLD)
        }
        root.addView(titleView)

        val subtitleView = TextView(this).apply {
            text = getString(R.string.crash_screen_subtitle)
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, 6.dp(), 0, 14.dp())
        }
        root.addView(subtitleView)

        val logCard = ScrollView(this).apply {
            background = GradientDrawable().apply {
                setColor(surfaceColor)
                cornerRadius = 12.dp().toFloat()
            }
            setPadding(12.dp(), 12.dp(), 12.dp(), 12.dp())
            isVerticalScrollBarEnabled = true
        }

        val horizontalScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = true
        }

        val logText = TextView(this).apply {
            text = crashLog
            setTextColor(textPrimary)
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
            setOnClickListener {
                val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
                finish()
            }
        }

        val copyButton = Button(this).apply {
            text = getString(R.string.crash_action_copy)
            setTextColor(0xFFFFFFFF.toInt())
            background = GradientDrawable().apply {
                setColor(accentColor)
                cornerRadius = 20.dp().toFloat()
            }
            setPadding(16.dp(), 8.dp(), 16.dp(), 8.dp())
            setOnClickListener {
                val clipboard = getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("Crash Log", crashLog))
                Toast.makeText(
                    this@CrashActivity,
                    getString(R.string.crash_log_copied),
                    Toast.LENGTH_SHORT,
                ).show()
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

    private fun resolveSurfaceColor(bgColor: Int): Int {
        val r = (bgColor shr 16) and 0xFF
        val g = (bgColor shr 8) and 0xFF
        val b = bgColor and 0xFF
        val luminance = (0.299 * r + 0.587 * g + 0.114 * b)
        return if (luminance < 128) 0xFF1E1E1E.toInt() else 0xFFF2F2F2.toInt()
    }

    companion object {
        const val EXTRA_CRASH_LOG = "extra_crash_log"
    }
}
