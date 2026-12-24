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
}

@Keep
data class ParsedPaletteAction(
    val type: PaletteQuickActionType,
    val label: String,
    val arg1: Int = 0,
    val arg2: Int = 0,
)

/**
 * Pure-Kotlin parser for natural EN/TH Command Palette quick actions
 * (`timer 10m`, `alarm 7:30`, `wifi`, `bt`, `dnd`, `battery`, `display`, `routine`, `mindful`, `setup`).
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
            else -> null
        }
    }
}
