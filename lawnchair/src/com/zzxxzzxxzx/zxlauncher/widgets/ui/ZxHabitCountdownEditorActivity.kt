package com.zzxxzzxxzx.zxlauncher.widgets.ui

import android.app.DatePickerDialog
import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.core.HabitCountdownMode
import com.zzxxzzxxzx.zxlauncher.widgets.core.HabitCountdownStorage
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Keep
class ZxHabitCountdownEditorActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val initial = HabitCountdownStorage.getConfig(this, appWidgetId)

        setContent {
            LawnchairTheme {
                HabitCountdownEditorSheet(
                    initialMode = initial.mode,
                    initialTitle = initial.title,
                    initialDateIso = initial.targetDateIso.ifBlank { LocalDate.now().plusDays(14).toString() },
                    currentStreak = HabitCountdownStorage.effectiveStreak(initial),
                    onSave = { mode, title, dateIso, resetStreak ->
                        val updated = initial.copy(
                            mode = mode,
                            title = title.trim(),
                            targetDateIso = dateIso,
                            streakCount = if (resetStreak) 0 else initial.streakCount,
                            lastCheckedDateIso = if (resetStreak) "" else initial.lastCheckedDateIso,
                            previousCheckedDateIso = if (resetStreak) "" else initial.previousCheckedDateIso,
                            previousStreakBeforeToday = if (resetStreak) 0 else initial.previousStreakBeforeToday,
                        )
                        HabitCountdownStorage.saveConfig(this, appWidgetId, updated)
                        WidgetUpdateScheduler.refreshSingleWidget(this, appWidgetId)
                        finish()
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HabitCountdownEditorSheet(
    initialMode: HabitCountdownMode,
    initialTitle: String,
    initialDateIso: String,
    currentStreak: Int,
    onSave: (mode: HabitCountdownMode, title: String, dateIso: String, resetStreak: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var dateIso by rememberSaveable { mutableStateOf(initialDateIso) }
    var resetStreak by rememberSaveable { mutableStateOf(false) }

    val formattedDate = remember(dateIso) {
        runCatching {
            LocalDate.parse(dateIso).format(
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()),
            )
        }.getOrDefault(dateIso)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.zx_widget_habit_countdown_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = mode == HabitCountdownMode.DAILY_HABIT,
                    onClick = {
                        ZXHaptics.clockTick(view)
                        mode = HabitCountdownMode.DAILY_HABIT
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text(stringResource(R.string.zx_widget_habit_mode_habit))
                }
                SegmentedButton(
                    selected = mode == HabitCountdownMode.EVENT_COUNTDOWN,
                    onClick = {
                        ZXHaptics.clockTick(view)
                        mode = HabitCountdownMode.EVENT_COUNTDOWN
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text(stringResource(R.string.zx_widget_habit_mode_countdown))
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.zx_widget_habit_editor_title_label)) },
                placeholder = {
                    Text(
                        stringResource(
                            if (mode == HabitCountdownMode.DAILY_HABIT) {
                                R.string.zx_widget_habit_default_title
                            } else {
                                R.string.zx_widget_countdown_default_title
                            },
                        ),
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (mode == HabitCountdownMode.EVENT_COUNTDOWN) {
                FilledTonalButton(
                    onClick = {
                        val parsed = runCatching { LocalDate.parse(dateIso) }.getOrElse { LocalDate.now() }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                dateIso = LocalDate.of(y, m + 1, d).toString()
                            },
                            parsed.year,
                            parsed.monthValue - 1,
                            parsed.dayOfMonth,
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(stringResource(R.string.zx_widget_countdown_pick_date, formattedDate))
                }
            } else if (currentStreak > 0 && !resetStreak) {
                TextButton(
                    onClick = {
                        ZXHaptics.contextClick(view)
                        resetStreak = true
                    },
                ) {
                    Text(stringResource(R.string.zx_widget_habit_reset_streak, currentStreak))
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
                Button(
                    onClick = {
                        ZXHaptics.confirm(view)
                        onSave(mode, title, dateIso, resetStreak)
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        }
    }
}
