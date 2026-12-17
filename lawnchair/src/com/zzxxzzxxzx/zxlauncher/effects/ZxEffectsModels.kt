package com.zzxxzzxxzx.zxlauncher.effects

import androidx.annotation.Keep
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Keep
object ShakeActionTypeSerializer : KSerializer<ShakeActionType> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ShakeActionType", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: ShakeActionType) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): ShakeActionType {
        val raw = runCatching { decoder.decodeString() }.getOrNull()
        return ShakeActionType.fromNameOrDefault(raw)
    }
}

@Keep
@Serializable(with = ShakeActionTypeSerializer::class)
enum class ShakeActionType {
    NONE,
    TOGGLE_FLASHLIGHT,
    OPEN_CAMERA,
    LOCK_SCREEN,
    GO_TO_FIRST_HOME,
    PANIC_LOCK,
    ;

    companion object {
        fun fromNameOrDefault(name: String?): ShakeActionType {
            if (name.isNullOrBlank()) return TOGGLE_FLASHLIGHT
            return entries.firstOrNull { it.name == name } ?: TOGGLE_FLASHLIGHT
        }
    }
}

@Keep
object EdgeGlowStyleSerializer : KSerializer<EdgeGlowStyle> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("EdgeGlowStyle", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: EdgeGlowStyle) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): EdgeGlowStyle {
        val raw = runCatching { decoder.decodeString() }.getOrNull()
        return EdgeGlowStyle.fromNameOrDefault(raw)
    }
}

@Keep
@Serializable(with = EdgeGlowStyleSerializer::class)
enum class EdgeGlowStyle {
    AMBIENT_BLOOM,
    AURORA_SWEEP,
    RIPPLE_PULSE,
    ;

    companion object {
        fun fromNameOrDefault(name: String?): EdgeGlowStyle {
            if (name.isNullOrBlank()) return AMBIENT_BLOOM
            return entries.firstOrNull { it.name == name } ?: AMBIENT_BLOOM
        }
    }
}

@Keep
@Serializable
enum class EdgeGlowColorMode {
    SYSTEM_DYNAMIC,
    PRESET,
    CUSTOM_SOLID,
    CUSTOM_GRADIENT,
}

@Keep
@Serializable
enum class EdgeGlowColorPreset(val colors: List<Int>) {
    CYBER_BLUE(listOf(0xFF00E5FF.toInt(), 0xFF2979FF.toInt())),
    NEON_AURORA(listOf(0xFF00E676.toInt(), 0xFF00B0FF.toInt(), 0xFFD500F9.toInt())),
    SUNSET_GOLD(listOf(0xFFFF9100.toInt(), 0xFFFF3D00.toInt(), 0xFFFFD740.toInt())),
    EMERALD_MIST(listOf(0xFF1DE9B6.toInt(), 0xFF00BFA5.toInt())),
    SAKURA_GLOW(listOf(0xFFFF80AB.toInt(), 0xFFEA80FC.toInt())),
    RGB_RAINBOW(
        listOf(
            0xFFFF1744.toInt(),
            0xFFFF9100.toInt(),
            0xFFFFEA00.toInt(),
            0xFF00E676.toInt(),
            0xFF00B0FF.toInt(),
            0xFFD500F9.toInt(),
        ),
    ),
}

@Keep
@Serializable
data class EdgeGlowConfig(
    val enabled: Boolean = false,
    val triggerOnCharging: Boolean = true,
    val batteryReactiveChargingColor: Boolean = true,
    val triggerOnUnlock: Boolean = true,
    val triggerOnNotification: Boolean = false,
    /** Glow spread / thickness in dp (2f..12f). */
    val strokeWidthDp: Float = 5f,
    /** Animation speed multiplier (0.5f..2.5f). */
    val speedMultiplier: Float = 1.0f,
    /** Duration in milliseconds (3000L..5000L). */
    val durationMs: Long = 4000L,
    val style: EdgeGlowStyle = EdgeGlowStyle.AMBIENT_BLOOM,
    val colorMode: EdgeGlowColorMode = EdgeGlowColorMode.SYSTEM_DYNAMIC,
    val colorPreset: EdgeGlowColorPreset = EdgeGlowColorPreset.CYBER_BLUE,
    val customSolidColor: Int = 0xFF00E5FF.toInt(),
    val customGradientColors: List<Int> = listOf(0xFF00E5FF.toInt(), 0xFFD500F9.toInt()),
)

@Keep
@Serializable
data class ShakeActionConfig(
    val enabled: Boolean = false,
    val action: ShakeActionType = ShakeActionType.TOGGLE_FLASHLIGHT,
    /** 0.0f = requires stronger shake, 1.0f = more sensitive. */
    val sensitivity: Float = 0.5f,
)

@Keep
@Serializable
data class ZxEffectsState(
    val edgeGlow: EdgeGlowConfig = EdgeGlowConfig(),
    val shakeAction: ShakeActionConfig = ShakeActionConfig(),
)
