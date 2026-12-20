package app.lawnchair.widget.zxglance

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.annotation.Keep
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Keep
class ZxMinimalGlanceConfigureActivity : ComponentActivity() {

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

        val initialOpacity = ZxMinimalGlancePrefs.getBgOpacity(this, appWidgetId)
        val initialShowBattery = ZxMinimalGlancePrefs.getShowBattery(this, appWidgetId)
        val batteryState = ZxMinimalGlanceProvider.readBatteryState(this)

        setContent {
            LawnchairTheme {
                EdgeToEdge()
                ZxMinimalGlanceConfigureScreen(
                    initialOpacity = initialOpacity,
                    initialShowBattery = initialShowBattery,
                    batteryState = batteryState,
                    onCancel = { finish() },
                    onSave = { opacity, showBattery ->
                        saveAndFinish(opacity, showBattery)
                    },
                )
            }
        }
    }

    private fun saveAndFinish(bgOpacity: Float, showBattery: Boolean) {
        ZxMinimalGlancePrefs.saveConfig(this, appWidgetId, bgOpacity, showBattery)

        val appWidgetManager = AppWidgetManager.getInstance(this)
        ZxMinimalGlanceProvider.updateAppWidget(this, appWidgetManager, appWidgetId)
        ZxMinimalGlanceProvider.ensureBatteryMonitorRegistered(this)

        val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_OK, resultIntent)
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZxMinimalGlanceConfigureScreen(
    initialOpacity: Float,
    initialShowBattery: Boolean,
    batteryState: ZxMinimalGlanceProvider.BatteryState,
    onCancel: () -> Unit,
    onSave: (Float, Boolean) -> Unit,
) {
    var bgOpacity by rememberSaveable { mutableFloatStateOf(initialOpacity) }
    var showBattery by rememberSaveable { mutableStateOf(initialShowBattery) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.zx_minimal_glance_config_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    com.zzxxzzxxzx.zxlauncher.ui.m3.SettingsBackButton(
                        onClick = onCancel,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                },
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
                        onClick = { onSave(bgOpacity, showBattery) },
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            WidgetPreviewCard(
                bgOpacity = bgOpacity,
                showBattery = showBattery,
                batteryState = batteryState,
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column {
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.zx_minimal_glance_config_show_battery),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.zx_minimal_glance_config_show_battery_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = showBattery,
                            onCheckedChange = { showBattery = it },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    bgOpacity: Float,
    showBattery: Boolean,
    batteryState: ZxMinimalGlanceProvider.BatteryState,
) {
    val now = remember { Date() }
    val dateText = remember(now) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now)
    }
    val timeText = remember(now) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(20.dp),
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
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dateText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (showBattery) {
                    Icon(
                        painter = painterResource(
                            id = if (batteryState.isCharging) {
                                R.drawable.ic_zx_battery_charging
                            } else {
                                R.drawable.ic_zx_battery
                            },
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${batteryState.levelPercent}%",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = timeText,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 42.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-0.5).sp,
            )
        }
    }
}
