package com.zzxxzzxxzx.zxlauncher.routines

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.zzxxzzxxzx.zxlauncher.effects.PresetModeManager
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class RoutineTriggerType {
    TIME_WINDOW,
    CHARGING,
    LOW_BATTERY,
    BLUETOOTH_AUDIO,
    MANUAL,
}

@Keep
@Serializable
enum class RoutineToggleAction {
    UNCHANGED,
    ENABLE,
    DISABLE,
}

@Keep
@Immutable
@Serializable
data class RoutinePreStateSnapshot(
    val presetModeId: String? = null,
    val focusModeEnabled: Boolean = false,
    val mindfulLaunchEnabled: Boolean = false,
    val layoutProfileId: String? = null,
)

@Keep
@Immutable
@Serializable
data class ZxRoutine(
    val id: String,
    val name: String,
    val enabled: Boolean = false,
    val isBuiltIn: Boolean = false,
    val triggerType: RoutineTriggerType = RoutineTriggerType.TIME_WINDOW,
    /** Minutes since midnight (0..1439). */
    val startMinutesOfDay: Int = 9 * 60,
    /** Minutes since midnight (0..1439). May be less than startMinutesOfDay for overnight windows. */
    val endMinutesOfDay: Int = 17 * 60,
    /** ISO day of week (1=Mon .. 7=Sun). Empty means every day. */
    val daysOfWeek: Set<Int> = emptySet(),
    val presetModeId: String = PresetModeManager.ID_BALANCED,
    val focusModeAction: RoutineToggleAction = RoutineToggleAction.UNCHANGED,
    val mindfulLaunchAction: RoutineToggleAction = RoutineToggleAction.UNCHANGED,
    val layoutProfileId: String? = null,
    val priority: Int = 10,
)

@Keep
@Immutable
@Serializable
data class SmartRoutinesState(
    val masterEnabled: Boolean = false,
    val restoreBalancedWhenIdle: Boolean = true,
    val activeRoutineId: String? = null,
    val manualActiveRoutineId: String? = null,
    val preRoutineSnapshot: RoutinePreStateSnapshot? = null,
    val routines: List<ZxRoutine> = defaultBuiltInRoutines(),
)

@Keep
fun defaultBuiltInRoutines(): List<ZxRoutine> = listOf(
    ZxRoutine(
        id = "routine_work_focus",
        name = "Work & Study Focus",
        enabled = false,
        isBuiltIn = true,
        triggerType = RoutineTriggerType.TIME_WINDOW,
        startMinutesOfDay = 9 * 60,
        endMinutesOfDay = 17 * 60,
        daysOfWeek = setOf(1, 2, 3, 4, 5),
        presetModeId = PresetModeManager.ID_MINIMALIST,
        focusModeAction = RoutineToggleAction.ENABLE,
        mindfulLaunchAction = RoutineToggleAction.ENABLE,
        priority = 20,
    ),
    ZxRoutine(
        id = "routine_bedtime",
        name = "Bedtime Wind-Down",
        enabled = false,
        isBuiltIn = true,
        triggerType = RoutineTriggerType.TIME_WINDOW,
        startMinutesOfDay = 23 * 60,
        endMinutesOfDay = 6 * 60 + 30,
        daysOfWeek = emptySet(),
        presetModeId = PresetModeManager.ID_ULTRA_BATTERY,
        focusModeAction = RoutineToggleAction.UNCHANGED,
        mindfulLaunchAction = RoutineToggleAction.ENABLE,
        priority = 30,
    ),
    ZxRoutine(
        id = "routine_charging",
        name = "Charging Boost",
        enabled = false,
        isBuiltIn = true,
        triggerType = RoutineTriggerType.CHARGING,
        presetModeId = PresetModeManager.ID_EXPRESSIVE_NEON,
        focusModeAction = RoutineToggleAction.UNCHANGED,
        mindfulLaunchAction = RoutineToggleAction.UNCHANGED,
        priority = 10,
    ),
    ZxRoutine(
        id = "routine_audio_mode",
        name = "Headphones Connected",
        enabled = false,
        isBuiltIn = true,
        triggerType = RoutineTriggerType.BLUETOOTH_AUDIO,
        presetModeId = PresetModeManager.ID_BALANCED,
        focusModeAction = RoutineToggleAction.UNCHANGED,
        mindfulLaunchAction = RoutineToggleAction.UNCHANGED,
        priority = 15,
    ),
)
