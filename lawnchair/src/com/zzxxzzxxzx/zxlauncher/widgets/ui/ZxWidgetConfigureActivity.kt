package com.zzxxzzxxzx.zxlauncher.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetRefreshInterval
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Keep
class ZxWidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        enableEdgeToEdge()

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val widgetLabel = AppWidgetManager.getInstance(this)
            ?.getAppWidgetInfo(appWidgetId)
            ?.loadLabel(packageManager)
            ?.takeIf { it.isNotBlank() }
            ?: getString(R.string.zx_widgets_settings_title)

        val initialOpacity = ZxWidgetPreferences.getBgOpacity(this, appWidgetId)

        setContent {
            LawnchairTheme {
                EdgeToEdge()
                val scope = rememberCoroutineScope()
                var initialized by rememberSaveable { mutableStateOf(false) }
                var globalInterval by remember { mutableStateOf(WidgetRefreshInterval.DEFAULT) }
                var selectedOverride by rememberSaveable { mutableStateOf<WidgetRefreshInterval?>(null) }

                LaunchedEffect(appWidgetId) {
                    globalInterval = ZxWidgetPreferences.getGlobalRefreshInterval(this@ZxWidgetConfigureActivity)
                    if (!initialized) {
                        selectedOverride = ZxWidgetPreferences.getWidgetRefreshIntervalOverride(
                            this@ZxWidgetConfigureActivity,
                            appWidgetId,
                        )
                        initialized = true
                    }
                }

                ZxWidgetConfigureScreen(
                    widgetLabel = widgetLabel,
                    initialOpacity = initialOpacity,
                    globalInterval = globalInterval,
                    selectedOverride = selectedOverride,
                    onSelectOverride = { selectedOverride = it },
                    onCancel = { finish() },
                    onSave = { opacity, intervalOverride ->
                        scope.launch {
                            ZxWidgetPreferences.saveBgOpacity(
                                this@ZxWidgetConfigureActivity,
                                appWidgetId,
                                opacity,
                            )
                            ZxWidgetPreferences.setWidgetRefreshIntervalOverride(
                                this@ZxWidgetConfigureActivity,
                                appWidgetId,
                                intervalOverride,
                            )
                            WidgetUpdateScheduler.sync(this@ZxWidgetConfigureActivity)
                            WidgetUpdateScheduler.refreshSingleWidget(
                                this@ZxWidgetConfigureActivity,
                                appWidgetId,
                            )
                            val resultIntent = Intent().putExtra(
                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                appWidgetId,
                            )
                            setResult(RESULT_OK, resultIntent)
                            finish()
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZxWidgetConfigureScreen(
    widgetLabel: String,
    initialOpacity: Float,
    globalInterval: WidgetRefreshInterval,
    selectedOverride: WidgetRefreshInterval?,
    onSelectOverride: (WidgetRefreshInterval?) -> Unit,
    onCancel: () -> Unit,
    onSave: (Float, WidgetRefreshInterval?) -> Unit,
) {
    var bgOpacity by rememberSaveable { mutableFloatStateOf(initialOpacity) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.zx_widget_config_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    com.zzxxzzxxzx.zxlauncher.ui.m3.SettingsBackButton(
                        onClick = onCancel,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Button(
                        onClick = { onSave(bgOpacity, selectedOverride) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.zx_minimal_glance_config_save),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Live Glassmorphism opacity preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = bgOpacity))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(24.dp),
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Text(
                        text = widgetLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.zx_widget_config_preview_summary,
                            (bgOpacity * 100).roundToInt(),
                            stringResource((selectedOverride ?: globalInterval).labelRes),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Shared Background Opacity control
            Surface(
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.zx_minimal_glance_config_opacity),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${(bgOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Slider(
                        value = bgOpacity,
                        onValueChange = { bgOpacity = it },
                        valueRange = 0f..1f,
                    )
                }
            }

            // Per-widget Refresh Interval selector
            Surface(
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.zx_widget_refresh_interval_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )

                    RefreshOptionRow(
                        title = stringResource(R.string.zx_widget_refresh_use_global),
                        subtitle = stringResource(globalInterval.labelRes),
                        selected = selectedOverride == null,
                        onClick = { onSelectOverride(null) },
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )

                    WidgetRefreshInterval.entries.forEach { option ->
                        RefreshOptionRow(
                            title = stringResource(option.labelRes),
                            subtitle = stringResource(option.descriptionRes),
                            selected = selectedOverride == option,
                            onClick = { onSelectOverride(option) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RefreshOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
