package com.zzxxzzxxzx.zxlauncher.palette

import androidx.annotation.Keep
import java.util.Locale

@Keep
enum class PaletteQuickActionType {
    SET_TIMER,
    SET_ALARM,
    OPEN_WIFI,
    OPEN_BLUETOOTH,
    OPEN_DND,
    OPEN_BATTERY,
    OPEN_DISPLAY,
    OPEN_ROUTINES,
    OPEN_MINDFUL,
    OPEN_ONBOARDING,
    QUICK_NOTE,
    QUICK_TODO,
    START_FOCUS,
    APPLY_PRESET_MODE,
    APPLY_LAYOUT_PROFILE,
    RUN_ROUTINE,
    HABIT_CHECKIN,
    IMPORT_PRESET_RECIPE,
}

@Keep
data class ParsedPaletteAction(
    val type: PaletteQuickActionType,
    val label: String,
    val arg1: Int = 0,
    val arg2: Int = 0,
    val textArg: String = "",
)

/**
 * Pure-Kotlin parser for natural EN/TH Command Palette 2.0 quick actions,
 * quick capture (`note ...`, `todo ...`), workspace switching (`mode ...`, `profile ...`, `routine ...`),
 * Deep Work timer (`focus 25m`), habit check-in, recipe import, and custom alias resolution.
 */
@Keep
object QuickPaletteActionParser {

    private val TIMER_REGEX = Regex(
        """^\s*(?:timer|จับเวลา)\s+(\d+)\s*(s|sec|secs|second|seconds|วิ|วินาที|m|min|mins|minute|minutes|น|นาที|h|hr|hrs|hour|hours|ชม|ชั่วโมง)?\s*$""",
        RegexOption.IGNORE_CASE,
    )

    private val ALARM_REGEX = Regex(
        """^\s*(?:alarm|ปลุก)\s+(\d{1,2})[:.](\d{2})\s*$""",
        RegexOption.IGNORE_CASE,
    )

    private val FOCUS_REGEX = Regex(
        """^\s*(?:focus|pomodoro|โฟกัส)(?:\s+(\d+)\s*(m|min|mins|minute|minutes|น|นาที)?)?\s*$""",
        RegexOption.IGNORE_CASE,
    )

    private val NOTE_REGEX = Regex(
        """^\s*(?:note|จด|โน้ต)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val TODO_REGEX = Regex(
        """^\s*(?:todo|task|งาน|ต้องทำ)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val MODE_REGEX = Regex(
        """^\s*(?:mode|preset|โหมด)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val PROFILE_REGEX = Regex(
        """^\s*(?:profile|layout|โปรไฟล์)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val ROUTINE_RUN_REGEX = Regex(
        """^\s*(?:routine|routines|กิจวัตร)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    fun resolveAlias(
        rawQuery: String,
        aliases: List<PaletteAlias>,
    ): PaletteAlias? {
        val normalized = rawQuery.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return null
        return aliases.firstOrNull { it.trigger.trim().lowercase(Locale.ROOT) == normalized }
    }

    fun parseWithAliases(
        rawQuery: String,
        aliases: List<PaletteAlias>,
    ): ParsedPaletteAction? {
        val matchedAlias = resolveAlias(rawQuery, aliases)
        val effectiveQuery = matchedAlias?.commandQuery ?: rawQuery
        return parse(effectiveQuery)
    }

    fun parse(rawQuery: String): ParsedPaletteAction? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)

        TIMER_REGEX.matchEntire(trimmed)?.let { match ->
            val value = match.groupValues[1].toIntOrNull() ?: return null
            if (value <= 0) return null
            val unitToken = match.groupValues[2].lowercase(Locale.ROOT)
            val totalSeconds = when (unitToken) {
                "s", "sec", "secs", "second", "seconds", "วิ", "วินาที" -> value
                "h", "hr", "hrs", "hour", "hours", "ชม", "ชั่วโมง" -> value * 3600
                else -> value * 60
            }.coerceAtMost(24 * 3600)
            val formatted = when {
                totalSeconds % 3600 == 0 -> "${totalSeconds / 3600}h"
                totalSeconds % 60 == 0 -> "${totalSeconds / 60}m"
                else -> "${totalSeconds}s"
            }
            return ParsedPaletteAction(
                type = PaletteQuickActionType.SET_TIMER,
                label = "Timer $formatted",
                arg1 = totalSeconds,
            )
        }

        ALARM_REGEX.matchEntire(trimmed)?.let { match ->
            val hour = match.groupValues[1].toIntOrNull() ?: return null
            val minute = match.groupValues[2].toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
            return ParsedPaletteAction(
                type = PaletteQuickActionType.SET_ALARM,
                label = "Alarm $formatted",
                arg1 = hour,
                arg2 = minute,
            )
        }

        FOCUS_REGEX.matchEntire(trimmed)?.let { match ->
            val rawMins = match.groupValues[1].toIntOrNull()
            val mins = (rawMins ?: 25).coerceIn(5, 180)
            return ParsedPaletteAction(
                type = PaletteQuickActionType.START_FOCUS,
                label = if (rawMins != null) "Focus ${mins}m" else "Open Focus Session (${mins}m)",
                arg1 = mins,
                arg2 = if (rawMins != null) 1 else 0,
            )
        }

        NOTE_REGEX.matchEntire(trimmed)?.let { match ->
            val content = match.groupValues[1].trim()
            if (content.isNotEmpty()) {
                return ParsedPaletteAction(
                    type = PaletteQuickActionType.QUICK_NOTE,
                    label = "Note: $content",
                    textArg = content,
                )
            }
        }

        TODO_REGEX.matchEntire(trimmed)?.let { match ->
            val content = match.groupValues[1].trim()
            if (content.isNotEmpty()) {
                return ParsedPaletteAction(
                    type = PaletteQuickActionType.QUICK_TODO,
                    label = "To-do: $content",
                    textArg = content,
                )
            }
        }

        MODE_REGEX.matchEntire(trimmed)?.let { match ->
            val target = match.groupValues[1].trim()
            if (target.isNotEmpty()) {
                return ParsedPaletteAction(
                    type = PaletteQuickActionType.APPLY_PRESET_MODE,
                    label = "Preset: $target",
                    textArg = target,
                )
            }
        }

        PROFILE_REGEX.matchEntire(trimmed)?.let { match ->
            val target = match.groupValues[1].trim()
            if (target.isNotEmpty()) {
                return ParsedPaletteAction(
                    type = PaletteQuickActionType.APPLY_LAYOUT_PROFILE,
                    label = "Profile: $target",
                    textArg = target,
                )
            }
        }

        ROUTINE_RUN_REGEX.matchEntire(trimmed)?.let { match ->
            val target = match.groupValues[1].trim()
            if (target.isNotEmpty()) {
                return ParsedPaletteAction(
                    type = PaletteQuickActionType.RUN_ROUTINE,
                    label = "Routine: $target",
                    textArg = target,
                )
            }
        }

        return when (lower) {
            "wifi", "wi-fi", "ไวไฟ" ->
                ParsedPaletteAction(PaletteQuickActionType.OPEN_WIFI, "Wi-Fi Settings")
            "bt", "bluetooth", "บลูทูธ" ->
                ParsedPaletteAction(PaletteQuickActionType.OPEN_BLUETOOTH, "Bluetooth Settings")
            "dnd", "do not disturb", "ห้ามรบกวน" ->
                ParsedPaletteAction(PaletteQuickActionType.OPEN_DND, "Do Not Disturb")
            "battery", "แบต", "แบตเตอรี่" ->
                ParsedPaletteAction(PaletteQuickActionType.OPEN_BATTERY, "Battery Settings")
            "display", "brightness", "หน้าจอ", "ความสว่าง" ->
                ParsedPaletteAction(PaletteQuickActionType.OPEN_DISPLAY, "Display Settings")
            "routine", "routines", "กิจวัตร", "อัตโนมัติ" ->
                ParsedPaletteAction(PaletteQuickActionType.OPEN_ROUTINES, "Smart Routines")
            "mindful", "breathe", "ชะลอเปิดแอป", "หายใจ" ->
                ParsedPaletteAction(PaletteQuickActionType.OPEN_MINDFUL, "Mindful Launch")
            "setup", "wizard", "onboarding", "ตั้งค่าเริ่มต้น" ->
                ParsedPaletteAction(PaletteQuickActionType.OPEN_ONBOARDING, "Setup Wizard")
            "habit", "checkin", "นิสัย", "เช็กอิน" ->
                ParsedPaletteAction(PaletteQuickActionType.HABIT_CHECKIN, "Habit Check-in")
            "import", "recipe", "นำเข้า" ->
                ParsedPaletteAction(PaletteQuickActionType.IMPORT_PRESET_RECIPE, "Import Preset Recipe")
            else -> null
        }
    }
}
