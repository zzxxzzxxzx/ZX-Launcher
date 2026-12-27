package com.zzxxzzxxzx.zxlauncher.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.SettingsBackButton
import com.zzxxzzxxzx.zxlauncher.ui.motion.ExpressiveRollingValue
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackCardType
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackPolicy
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetRefreshInterval
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetRegistry
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSurfaceStyle
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxSmartStackWidgetProvider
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

        val isSmartStack = ZxWidgetRegistry.resolveProviderForWidget(this, appWidgetId) ==
            ZxSmartStackWidgetProvider::class.java
        val initialOpacity = ZxWidgetPreferences.getBgOpacity(this, appWidgetId)

        setContent {
            LawnchairTheme {
                EdgeToEdge()
                val scope = rememberCoroutineScope()
                var initialized by rememberSaveable { mutableStateOf(false) }
                var globalInterval by remember { mutableStateOf(WidgetRefreshInterval.DEFAULT) }
                var globalStyle by remember { mutableStateOf(ZxWidgetSurfaceStyle.DEFAULT) }
                var selectedOverride by rememberSaveable { mutableStateOf<WidgetRefreshInterval?>(null) }
                var selectedStyleOverride by rememberSaveable { mutableStateOf<ZxWidgetSurfaceStyle?>(null) }
                var stackAutoContext by rememberSaveable { mutableStateOf(true) }
                var stackOrderedCards by remember { mutableStateOf(SmartStackCardType.entries.toList()) }
                var stackEnabledSet by remember { mutableStateOf(SmartStackCardType.entries.toSet()) }

                LaunchedEffect(appWidgetId) {
                    globalInterval = ZxWidgetPreferences.getGlobalRefreshInterval(this@ZxWidgetConfigureActivity)
                    globalStyle = ZxWidgetPreferences.getGlobalSurfaceStyle(this@ZxWidgetConfigureActivity)
                    if (!initialized) {
                        selectedOverride = ZxWidgetPreferences.getWidgetRefreshIntervalOverride(
                            this@ZxWidgetConfigureActivity,
                            appWidgetId,
                        )
                        selectedStyleOverride = ZxWidgetPreferences.getWidgetSurfaceStyleOverride(
                            this@ZxWidgetConfigureActivity,
                            appWidgetId,
                        )
                        if (isSmartStack) {
                            val stackState = ZxWidgetPreferences.getSmartStackState(
                                this@ZxWidgetConfigureActivity,
                                appWidgetId,
                            )
                            val savedEnabled = ZxWidgetPreferences.getSmartStackEnabledCards(
                                this@ZxWidgetConfigureActivity,
                                appWidgetId,
                            )
                            stackAutoContext = stackState.autoContextEnabled
                            stackEnabledSet = savedEnabled.toSet()
                            stackOrderedCards = savedEnabled + SmartStackCardType.entries.filterNot { it in savedEnabled }
                        }
                        initialized = true
                    }
                }

                ZxWidgetConfigureScreen(
                    widgetLabel = widgetLabel,
                    isSmartStack = isSmartStack,
                    initialOpacity = initialOpacity,
                    globalInterval = globalInterval,
                    globalStyle = globalStyle,
                    selectedOverride = selectedOverride,
                    selectedStyleOverride = selectedStyleOverride,
                    stackAutoContext = stackAutoContext,
                    stackOrderedCards = stackOrderedCards,
                    stackEnabledSet = stackEnabledSet,
                    onSelectOverride = { selectedOverride = it },
                    onSelectStyleOverride = { selectedStyleOverride = it },
                    onStackAutoContextChange = { stackAutoContext = it },
                    onToggleStackCard = { card ->
                        val next = stackEnabledSet.toMutableSet()
                        if (card in next) {
                            if (next.size > 1) next.remove(card)
                        } else {
                            next.add(card)
                        }
                        stackEnabledSet = next
                    },
                    onMoveStackCard = { index, delta ->
                        val target = index + delta
                        if (target in stackOrderedCards.indices) {
                            val mutable = stackOrderedCards.toMutableList()
                            val item = mutable.removeAt(index)
                            mutable.add(target, item)
                            stackOrderedCards = mutable
                        }
                    },
                    onCancel = { finish() },
                    onSave = { opacity, intervalOverride, styleOverride ->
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
                            ZxWidgetPreferences.setWidgetSurfaceStyleOverride(
                                this@ZxWidgetConfigureActivity,
                                appWidgetId,
                                styleOverride,
                            )
                            if (isSmartStack) {
                                val currentStack = ZxWidgetPreferences.getSmartStackState(
                                    this@ZxWidgetConfigureActivity,
                                    appWidgetId,
                                )
                                if (currentStack.autoContextEnabled != stackAutoContext) {
                                    ZxWidgetPreferences.toggleSmartStackAutoContext(
                                        this@ZxWidgetConfigureActivity,
                                        appWidgetId,
                                    )
                                }
                                val finalEnabled = SmartStackPolicy.normalizeEnabledCards(
                                    stackOrderedCards.filter { it in stackEnabledSet },
                                )
                                ZxWidgetPreferences.setSmartStackEnabledCards(
                                    this@ZxWidgetConfigureActivity,
                                    appWidgetId,
                                    finalEnabled,
                                )
                            }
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

@Composable
internal fun surfaceStyleColors(style: ZxWidgetSurfaceStyle): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (style) {
        ZxWidgetSurfaceStyle.SURFACE_TONAL -> scheme.surfaceContainer to scheme.onSurface
        ZxWidgetSurfaceStyle.PRIMARY_TONAL -> scheme.primaryContainer to scheme.onPrimaryContainer
        ZxWidgetSurfaceStyle.SECONDARY_TONAL -> scheme.secondaryContainer to scheme.onSecondaryContainer
        ZxWidgetSurfaceStyle.TERTIARY_TONAL -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        ZxWidgetSurfaceStyle.OUTLINED_GLASS -> scheme.surfaceContainerLow to scheme.onSurface
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ZxWidgetConfigureScreen(
    widgetLabel: String,
    isSmartStack: Boolean,
    initialOpacity: Float,
    globalInterval: WidgetRefreshInterval,
    globalStyle: ZxWidgetSurfaceStyle,
    selectedOverride: WidgetRefreshInterval?,
    selectedStyleOverride: ZxWidgetSurfaceStyle?,
    stackAutoContext: Boolean,
    stackOrderedCards: List<SmartStackCardType>,
    stackEnabledSet: Set<SmartStackCardType>,
    onSelectOverride: (WidgetRefreshInterval?) -> Unit,
    onSelectStyleOverride: (ZxWidgetSurfaceStyle?) -> Unit,
    onStackAutoContextChange: (Boolean) -> Unit,
    onToggleStackCard: (SmartStackCardType) -> Unit,
    onMoveStackCard: (Int, Int) -> Unit,
    onCancel: () -> Unit,
    onSave: (Float, WidgetRefreshInterval?, ZxWidgetSurfaceStyle?) -> Unit,
) {
    val view = LocalView.current
    var bgOpacity by rememberSaveable { mutableFloatStateOf(initialOpacity) }
    val effectiveStyle = selectedStyleOverride ?: globalStyle
    val (previewBg, previewFg) = surfaceStyleColors(effectiveStyle)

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
                    SettingsBackButton(
                        onClick = onCancel,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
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
                        onClick = {
                            ZXHaptics.confirm(view)
                            onSave(bgOpacity, selectedOverride, selectedStyleOverride)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(999.dp),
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Live M3 Expressive surface preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(previewBg.copy(alpha = bgOpacity))
                        .then(
                            if (effectiveStyle == ZxWidgetSurfaceStyle.OUTLINED_GLASS ||
                                effectiveStyle == ZxWidgetSurfaceStyle.SURFACE_TONAL
                            ) {
                                Modifier.border(
                                    width = if (effectiveStyle == ZxWidgetSurfaceStyle.OUTLINED_GLASS) 1.5.dp else 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(24.dp),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = widgetLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = previewFg,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = stringResource(effectiveStyle.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.zx_widget_config_preview_summary,
                            (bgOpacity * 100).roundToInt(),
                            stringResource((selectedOverride ?: globalInterval).labelRes),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = previewFg.copy(alpha = 0.8f),
                    )
                }
            }

            // Material 3 Surface Style selector
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.zx_widget_style_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.zx_widget_style_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedStyleOverride == null,
                            onClick = {
                                ZXHaptics.clockTick(view)
                                onSelectStyleOverride(null)
                            },
                            label = { Text(stringResource(R.string.zx_widget_refresh_use_global)) },
                            shape = RoundedCornerShape(999.dp),
                        )
                        ZxWidgetSurfaceStyle.entries.forEach { style ->
                            FilterChip(
                                selected = selectedStyleOverride == style,
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    onSelectStyleOverride(style)
                                },
                                label = { Text(stringResource(style.labelRes)) },
                                shape = RoundedCornerShape(999.dp),
                            )
                        }
                    }
                }
            }

            // Shared Background Opacity control
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.zx_minimal_glance_config_opacity),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            ExpressiveRollingValue(
                                text = "${(bgOpacity * 100).roundToInt()}%",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            ) { value ->
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Slider(
                        value = bgOpacity,
                        onValueChange = { bgOpacity = it },
                        valueRange = 0f..1f,
                    )
                }
            }

            // Smart Stack 8-card customizer & ordering
            if (isSmartStack) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(vertical = 14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.zx_widget_stack_cards_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.zx_widget_stack_cards_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = stackAutoContext,
                                onCheckedChange = onStackAutoContextChange,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        stackOrderedCards.forEachIndexed { index, card ->
                            val enabled = card in stackEnabledSet
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        ZXHaptics.clockTick(view)
                                        onToggleStackCard(card)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (enabled) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = if (enabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(smartStackCardLabelRes(card)),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onMoveStackCard(index, -1) },
                                    enabled = index > 0,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = stringResource(R.string.zx_widget_stack_move_up),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveStackCard(index, 1) },
                                    enabled = index < stackOrderedCards.lastIndex,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = stringResource(R.string.zx_widget_stack_move_down),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Per-widget Refresh Interval selector
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Text(
                        text = stringResource(R.string.zx_widget_refresh_interval_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    )

                    RefreshOptionRow(
                        title = stringResource(R.string.zx_widget_refresh_use_global),
                        subtitle = stringResource(globalInterval.labelRes),
                        selected = selectedOverride == null,
                        onClick = { onSelectOverride(null) },
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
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

private fun smartStackCardLabelRes(card: SmartStackCardType): Int = when (card) {
    SmartStackCardType.GLANCE -> R.string.zx_minimal_glance_name
    SmartStackCardType.NOW_PLAYING -> R.string.zx_widget_now_playing_name
    SmartStackCardType.BATTERY -> R.string.zx_widget_battery_gauge_name
    SmartStackCardType.SCREEN_TIME -> R.string.zx_widget_screen_time_header
    SmartStackCardType.CALENDAR -> R.string.zx_widget_calendar_card_name
    SmartStackCardType.QUICK_NOTE -> R.string.zx_widget_quick_note_name
    SmartStackCardType.HABIT_COUNTDOWN -> R.string.zx_widget_habit_name
    SmartStackCardType.FOCUS_TIMER -> R.string.zx_focus_session_title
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
            .padding(horizontal = 14.dp, vertical = 8.dp),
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
