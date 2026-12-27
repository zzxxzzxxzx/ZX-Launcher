package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.layout.PreferenceLazyColumn
import app.lawnchair.ui.preferences.components.layout.PreferenceScaffold
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.cache.rememberCachedAppIcon
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WeeklyUsageReportScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var hasPermission by remember { mutableStateOf(AppUsageStatsHelper.hasUsageStatsPermission(context)) }
    var isLoading by remember { mutableStateOf(true) }
    var report by remember { mutableStateOf<WeeklyUsageReport?>(null) }
    var selectedDayIndex by remember { mutableIntStateOf(6) }

    fun loadReport() {
        val granted = AppUsageStatsHelper.hasUsageStatsPermission(context)
        hasPermission = granted
        if (!granted) {
            isLoading = false
            report = null
            return
        }
        isLoading = true
        coroutineScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                WeeklyUsageInsightsHelper.loadWeeklyReport(context)
            }
            report = loaded
            selectedDayIndex = (loaded.days.size - 1).coerceAtLeast(0)
            isLoading = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                loadReport()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val listState = rememberLazyListState()

    PreferenceScaffold(
        label = stringResource(R.string.zx_usage_insights_title),
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) { contentPadding ->
        PreferenceLazyColumn(
            contentPadding = contentPadding,
            state = listState,
        ) {
            if (!hasPermission) {
                item(key = "permission_required") {
                    UsageInsightsPermissionCard(
                        onGrantClick = { AppUsageStatsHelper.openUsageAccessSettings(context) },
                    )
                }
            } else if (isLoading && report == null) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ContainedLoadingIndicator(modifier = Modifier.size(72.dp))
                    }
                }
            } else {
                val data = report ?: return@PreferenceLazyColumn
                val selectedDay = data.days.getOrNull(selectedDayIndex)

                item(key = "focus_sessions_summary") {
                    LaunchedEffect(Unit) { FocusSessionStorage.ensureLoaded(context) }
                    val focusHistory by FocusSessionStorage.history.collectAsState()
                    val streakDays = remember(focusHistory) {
                        FocusSessionPolicy.computeStreakDays(focusHistory.days)
                    }
                    val weeklyMins = remember(focusHistory) {
                        FocusSessionPolicy.lastSevenDaysMinutes(focusHistory.days)
                    }
                    val weeklyCount = remember(focusHistory) {
                        FocusSessionPolicy.lastSevenDaysSessions(focusHistory.days)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clickable { FocusSessionActivity.launch(context) },
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.zx_focus_session_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.zx_focus_session_report_summary,
                                        weeklyMins,
                                        weeklyCount,
                                        streakDays,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.zx_focus_session_start_short),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                item(key = "summary_kpis") {
                    WeeklySummaryKpiRow(report = data)
                }

                item(key = "weekly_bar_chart") {
                    WeeklyBarChartCard(
                        days = data.days,
                        selectedIndex = selectedDayIndex,
                        onSelectDay = { selectedDayIndex = it },
                    )
                }

                if (selectedDay != null) {
                    item(key = "selected_day_detail") {
                        val expressiveEnabled = rememberExpressiveMotionEnabled()
                        val durationScale = rememberAnimatorDurationScale()
                        AnimatedContent(
                            targetState = selectedDay,
                            transitionSpec = {
                                ZXMotionSpecs.expressiveScaleFadeTransform(
                                    enabled = expressiveEnabled,
                                    durationScale = durationScale,
                                )
                            },
                            label = "usage_selected_day_detail",
                        ) { day ->
                            SelectedDayDetailCard(day = day)
                        }
                    }
                }

                item(key = "top_apps_card") {
                    TopWeeklyAppsCard(
                        topApps = data.topApps,
                        totalWeekMs = data.totalWeekScreenTimeMs,
                    )
                }

                item(key = "daily_unlocks_card") {
                    DailyUnlocksBreakdownCard(days = data.days)
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun UsageInsightsPermissionCard(
    onGrantClick: () -> Unit,
) {
    com.zzxxzzxxzx.zxlauncher.ui.m3.M3PermissionBannerCard(
        title = stringResource(R.string.zx_wellbeing_permission_missing_title),
        description = stringResource(R.string.zx_usage_insights_permission_desc),
        actionLabel = stringResource(R.string.zx_wellbeing_grant_permission),
        icon = Icons.Rounded.Warning,
        onActionClick = onGrantClick,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun WeeklySummaryKpiRow(
    report: WeeklyUsageReport,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        KpiCard(
            modifier = Modifier
                .weight(1f)
                .expressiveEntrance(index = 0),
            icon = Icons.Rounded.AccessTime,
            label = stringResource(R.string.zx_usage_insights_weekly_total),
            value = formatDurationShort(context, report.totalWeekScreenTimeMs),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        KpiCard(
            modifier = Modifier
                .weight(1f)
                .expressiveEntrance(index = 1),
            icon = Icons.Rounded.BarChart,
            label = stringResource(R.string.zx_usage_insights_daily_avg),
            value = formatDurationShort(context, report.averageDailyScreenTimeMs),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        KpiCard(
            modifier = Modifier
                .weight(1f)
                .expressiveEntrance(index = 2),
            icon = Icons.Rounded.LockOpen,
            label = stringResource(R.string.zx_usage_insights_total_unlocks),
            value = report.totalWeekUnlocks.toString(),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

@Composable
private fun KpiCard(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WeeklyBarChartCard(
    days: List<DailyUsageSummary>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val maxMs = (days.maxOfOrNull { it.totalScreenTimeMs } ?: 0L).coerceAtLeast(60_000L)
    val primaryColor = MaterialTheme.colorScheme.primary
    val inactiveBarColor = MaterialTheme.colorScheme.primaryContainer
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant

    val chartGrowth = remember { Animatable(if (expressiveEnabled) 0f else 1f) }
    LaunchedEffect(days, expressiveEnabled) {
        if (expressiveEnabled && durationScale > 0f) {
            chartGrowth.snapTo(0f)
            chartGrowth.animateTo(
                targetValue = 1f,
                animationSpec = ZXMotionSpecs.slowSpatial(durationScale = durationScale),
            )
        } else {
            chartGrowth.snapTo(1f)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .expressiveEntrance(index = 1),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.zx_usage_insights_chart_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.zx_usage_insights_last_7_days),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Bar chart drawn with Compose Canvas using MaterialTheme.colorScheme
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp),
            ) {
                val chartHeight = size.height - 8.dp.toPx()
                val slotWidth = size.width / days.size.coerceAtLeast(1)
                val barWidth = (slotWidth * 0.48f).coerceAtMost(32.dp.toPx())
                val cornerPx = 8.dp.toPx()

                // Horizontal reference lines (0%, 50%, 100%)
                listOf(0.05f, 0.5f, 0.98f).forEach { fraction ->
                    val y = chartHeight * fraction
                    drawLine(
                        color = gridLineColor.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                days.forEachIndexed { index, day ->
                    val ratio = (day.totalScreenTimeMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                    val growth = chartGrowth.value.coerceAtLeast(0f)
                    val isSelected = index == selectedIndex
                    val effectiveBarWidth = if (isSelected) barWidth * 1.12f else barWidth
                    val barHeight = (chartHeight * ratio * growth).coerceAtLeast(6.dp.toPx())
                    val left = slotWidth * index + (slotWidth - effectiveBarWidth) / 2f
                    val top = chartHeight - barHeight
                    val color = if (isSelected) primaryColor else inactiveBarColor

                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(effectiveBarWidth, barHeight),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    )
                }
            }

            // Interactive day labels below bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                days.forEachIndexed { index, day ->
                    val isSelected = index == selectedIndex
                    val dayInteraction = remember { MutableInteractionSource() }
                    val pillBg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = ZXMotionSpecs.fastEffectsSpec(expressiveEnabled, durationScale),
                        label = "day_pill_bg_$index",
                    )
                    val dayDesc = "${day.dayFullLabel}, ${formatDurationShort(context, day.totalScreenTimeMs)}"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .expressivePressScale(
                                interactionSource = dayInteraction,
                                pressedScale = ZXMotionSpecs.PRESS_SCALE_TILE,
                            )
                            .clip(CircleShape)
                            .background(pillBg)
                            .semantics {
                                contentDescription = dayDesc
                                selected = isSelected
                            }
                            .clickable(
                                interactionSource = dayInteraction,
                                indication = null,
                                role = Role.Tab,
                            ) {
                                ZXHaptics.clockTick(view)
                                onSelectDay(index)
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = day.dayShortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedDayDetailCard(
    day: DailyUsageSummary,
) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = day.dayFullLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.zx_usage_insights_day_unlocks_format,
                        day.unlockCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatDurationShort(context, day.totalScreenTimeMs),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun TopWeeklyAppsCard(
    topApps: List<TopAppUsage>,
    totalWeekMs: Long,
) {
    val context = LocalContext.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val maxAppMs = (topApps.maxOfOrNull { it.totalTimeMs } ?: 1L).coerceAtLeast(1L)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.zx_usage_insights_top_apps_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (topApps.isEmpty()) {
                Text(
                    text = stringResource(R.string.zx_usage_insights_no_data),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                topApps.forEachIndexed { index, app ->
                    val iconBitmap = rememberCachedAppIcon(
                        packageName = app.packageName,
                        sizeDp = 36.dp,
                    )
                    val sharePct = if (totalWeekMs > 0L) {
                        ((app.totalTimeMs * 100L) / totalWeekMs).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    val barProgress = (app.totalTimeMs.toFloat() / maxAppMs.toFloat()).coerceIn(0.04f, 1f)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = app.appLabel,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${index + 1}. ${app.appLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${formatDurationShort(context, app.totalTimeMs)} ($sharePct%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            val animatedBarProgress by animateFloatAsState(
                                targetValue = barProgress,
                                animationSpec = ZXMotionSpecs.defaultSpatialSpec(
                                    enabled = expressiveEnabled,
                                    durationScale = durationScale,
                                ),
                                label = "top_app_bar_$index",
                            )
                            LinearProgressIndicator(
                                progress = { animatedBarProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                    }

                    if (index < topApps.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyUnlocksBreakdownCard(
    days: List<DailyUsageSummary>,
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.zx_usage_insights_unlocks_heading),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            days.asReversed().forEachIndexed { index, day ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = day.dayFullLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatDurationShort(context, day.totalScreenTimeMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val context = LocalContext.current
    Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.zx_usage_insights_unlock_chip,
                                    day.unlockCount,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                if (index < days.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                }
            }
        }
    }
}

private fun formatDurationShort(context: android.content.Context, durationMs: Long): String {
    val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(durationMs.coerceAtLeast(0L))
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> context.getString(R.string.zx_widget_duration_hm, hours, minutes)
        hours > 0L -> context.getString(R.string.zx_widget_duration_h, hours)
        else -> context.getString(R.string.zx_widget_duration_m, minutes)
    }
}
