package com.zzxxzzxxzx.zxlauncher.privacy

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.annotation.Keep
import androidx.compose.runtime.Stable
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@Keep
@Stable
data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
)

/**
 * Thread-safe storage for Hidden Space & Decoy Mode configuration.
 * PINs are stored as salted PBKDF2-HMAC-SHA256 digests with seamless auto-migration
 * from legacy SHA-256 hashes and persisted failed-attempt cooldown protection.
 */
@Keep
object HiddenSpaceStorage {

    private const val PREFS_NAME = "zx_hidden_space_prefs"
    private const val KEY_CONFIG_JSON = "hidden_space_config_json"
    private const val KEY_PIN_FAILED_ATTEMPTS = "pin_failed_attempts"
    private const val KEY_PIN_LOCKOUT_UNTIL_MS = "pin_lockout_until_ms"

    private const val PBKDF2_PREFIX = "pbkdf2_sha256"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val PBKDF2_SALT_BYTES = 16
    private const val PBKDF2_KEY_BITS = 256

    private const val MAX_FREE_ATTEMPTS = 5
    private const val LOCKOUT_TIER_1_MS = 30_000L
    private const val LOCKOUT_TIER_2_MS = 60_000L
    private const val LOCKOUT_TIER_3_MS = 180_000L
    private const val MAX_LOCKOUT_MS = 300_000L

    private val secureRandom = SecureRandom()

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(HiddenSpaceConfig())
    val state: StateFlow<HiddenSpaceConfig> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): HiddenSpaceConfig {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_CONFIG_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                HiddenSpaceConfig()
            } else {
                try {
                    kotlinxJson.decodeFromString<HiddenSpaceConfig>(raw)
                } catch (_: Exception) {
                    HiddenSpaceConfig()
                }
            }
            _state.value = parsed
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    fun update(context: Context, transform: (HiddenSpaceConfig) -> HiddenSpaceConfig) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _state.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_CONFIG_JSON, encoded).apply()
    }

    @JvmStatic
    fun isHiddenPackage(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrEmpty() || packageName == context.packageName) return false
        val config = ensureLoaded(context)
        return config.enabled && packageName in config.hiddenPackages
    }

    @JvmStatic
    fun matchesSecretCode(context: Context, rawQuery: String?): Boolean {
        val query = rawQuery?.trim().orEmpty()
        if (query.isEmpty()) return false
        val config = ensureLoaded(context)
        if (!config.enabled || !config.accessBySecretCode) return false
        val code = config.secretCode.trim()
        return code.isNotEmpty() && query.equals(code, ignoreCase = true)
    }

    fun hashPin(pin: String): String {
        val trimmed = pin.trim()
        if (trimmed.isEmpty()) return ""
        val salt = ByteArray(PBKDF2_SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = derivePbkdf2(trimmed, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return if (derived != null) {
            listOf(
                PBKDF2_PREFIX,
                PBKDF2_ITERATIONS.toString(),
                salt.toHexString(),
                derived.toHexString(),
            ).joinToString("$")
        } else {
            legacySha256Bytes(trimmed).toHexString()
        }
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        val trimmed = pin.trim()
        val stored = storedHash.trim()
        if (trimmed.isEmpty() || stored.isEmpty()) return false

        if (stored.startsWith(PBKDF2_PREFIX + "$")) {
            val parts = stored.split('$')
            if (parts.size != 4) return false
            val iterations = parts[1].toIntOrNull() ?: return false
            if (iterations !in 10_000..1_000_000) return false
            val salt = hexToBytes(parts[2]) ?: return false
            val expected = hexToBytes(parts[3]) ?: return false
            if (salt.isEmpty() || expected.isEmpty()) return false
            val actual = derivePbkdf2(trimmed, salt, iterations, expected.size * 8) ?: return false
            return MessageDigest.isEqual(actual, expected)
        }

        // Backward-compatible constant-time verification for legacy SHA-256 hex digests
        val expectedLegacy = hexToBytes(stored) ?: return false
        val actualLegacy = legacySha256Bytes(trimmed)
        return MessageDigest.isEqual(actualLegacy, expectedLegacy)
    }

    private fun isLegacyHash(storedHash: String): Boolean {
        return storedHash.isNotEmpty() && !storedHash.startsWith(PBKDF2_PREFIX + "$")
    }

    fun getRemainingLockoutMs(context: Context): Long {
        val p = prefs(context)
        val lockoutUntil = p.getLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
        if (lockoutUntil <= 0L) return 0L
        val now = System.currentTimeMillis()
        val remaining = lockoutUntil - now
        if (remaining <= 0L) {
            p.edit().remove(KEY_PIN_LOCKOUT_UNTIL_MS).apply()
            return 0L
        }
        // Guard against backward device-clock jumps locking the user out indefinitely
        if (remaining > MAX_LOCKOUT_MS) {
            p.edit().putLong(KEY_PIN_LOCKOUT_UNTIL_MS, now + MAX_LOCKOUT_MS).apply()
            return MAX_LOCKOUT_MS
        }
        return remaining
    }

    fun recordFailedPinAttempt(context: Context): Long {
        val p = prefs(context)
        val attempts = p.getInt(KEY_PIN_FAILED_ATTEMPTS, 0) + 1
        val cooldownMs = when {
            attempts < MAX_FREE_ATTEMPTS -> 0L
            attempts < 8 -> LOCKOUT_TIER_1_MS
            attempts < 10 -> LOCKOUT_TIER_2_MS
            else -> LOCKOUT_TIER_3_MS
        }
        val editor = p.edit().putInt(KEY_PIN_FAILED_ATTEMPTS, attempts)
        if (cooldownMs > 0L) {
            editor.putLong(KEY_PIN_LOCKOUT_UNTIL_MS, System.currentTimeMillis() + cooldownMs)
        }
        editor.apply()
        return cooldownMs
    }

    fun clearPinLockout(context: Context) {
        prefs(context).edit()
            .remove(KEY_PIN_FAILED_ATTEMPTS)
            .remove(KEY_PIN_LOCKOUT_UNTIL_MS)
            .apply()
    }

    fun evaluatePin(context: Context, inputPin: String): HiddenSpaceUnlockResult {
        if (getRemainingLockoutMs(context) > 0L) {
            return HiddenSpaceUnlockResult.DENIED
        }
        val config = ensureLoaded(context)
        val trimmed = inputPin.trim()
        if (trimmed.isEmpty()) return HiddenSpaceUnlockResult.DENIED

        if (config.masterPinHash.isNotEmpty() && verifyPin(trimmed, config.masterPinHash)) {
            clearPinLockout(context)
            if (isLegacyHash(config.masterPinHash)) {
                val upgraded = hashPin(trimmed)
                update(context) { it.copy(masterPinHash = upgraded) }
            }
            return HiddenSpaceUnlockResult.REAL_SPACE
        }
        if (config.decoyPinHash.isNotEmpty() && verifyPin(trimmed, config.decoyPinHash)) {
            clearPinLockout(context)
            if (isLegacyHash(config.decoyPinHash)) {
                val upgraded = hashPin(trimmed)
                update(context) { it.copy(decoyPinHash = upgraded) }
            }
            return HiddenSpaceUnlockResult.DECOY_SPACE
        }
        recordFailedPinAttempt(context)
        SecurityLogStorage.recordFailedAttempt(context, SecurityEventSource.HIDDEN_SPACE_PIN)
        return HiddenSpaceUnlockResult.DENIED
    }

    fun verifyMasterPin(context: Context, inputPin: String): Boolean {
        if (getRemainingLockoutMs(context) > 0L) return false
        val config = ensureLoaded(context)
        val trimmed = inputPin.trim()
        if (trimmed.isEmpty() || config.masterPinHash.isEmpty()) return false
        if (verifyPin(trimmed, config.masterPinHash)) {
            clearPinLockout(context)
            if (isLegacyHash(config.masterPinHash)) {
                val upgraded = hashPin(trimmed)
                update(context) { it.copy(masterPinHash = upgraded) }
            }
            return true
        }
        recordFailedPinAttempt(context)
        SecurityLogStorage.recordFailedAttempt(context, SecurityEventSource.HIDDEN_SPACE_PIN)
        return false
    }

    private fun derivePbkdf2(
        pin: String,
        salt: ByteArray,
        iterations: Int,
        keyBits: Int,
    ): ByteArray? {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, keyBits)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } catch (_: Exception) {
            null
        } finally {
            spec.clearPassword()
        }
    }

    private fun legacySha256Bytes(trimmedPin: String): ByteArray {
        return MessageDigest.getInstance("SHA-256")
            .digest("zx_hidden_space:$trimmedPin".toByteArray(Charsets.UTF_8))
    }

    private fun ByteArray.toHexString(): String {
        val chars = CharArray(size * 2)
        val hexDigits = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            chars[i * 2] = hexDigits[v ushr 4]
            chars[i * 2 + 1] = hexDigits[v and 0x0F]
        }
        return String(chars)
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    fun toggleHiddenPackage(context: Context, packageName: String) {
        update(context) { current ->
            val updated = current.hiddenPackages.toMutableSet()
            if (!updated.add(packageName)) {
                updated.remove(packageName)
            }
            // Ensure an app isn't listed in both real hidden space and decoy space simultaneously
            val updatedDecoy = current.decoyPackages - packageName
            current.copy(hiddenPackages = updated, decoyPackages = updatedDecoy)
        }
    }

    fun setPackageHidden(context: Context, packageName: String, hidden: Boolean) {
        update(context) { current ->
            val updated = current.hiddenPackages.toMutableSet()
            if (hidden) {
                updated.add(packageName)
            } else {
                updated.remove(packageName)
            }
            val updatedDecoy = if (hidden) current.decoyPackages - packageName else current.decoyPackages
            current.copy(
                enabled = if (hidden) true else current.enabled,
                hiddenPackages = updated,
                decoyPackages = updatedDecoy,
            )
        }
    }

    fun toggleDecoyPackage(context: Context, packageName: String) {
        update(context) { current ->
            // Never allow a real hidden app to be placed into Decoy Space.
            if (packageName in current.hiddenPackages) {
                return@update current
            }
            val updated = current.decoyPackages.toMutableSet()
            if (!updated.add(packageName)) {
                updated.remove(packageName)
            }
            current.copy(decoyPackages = updated)
        }
    }

    fun loadLaunchableApps(context: Context): List<InstalledAppItem> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        } catch (_: Exception) {
            emptyList()
        }
        val ownPkg = context.packageName
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == ownPkg) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                InstalledAppItem(packageName = pkg, label = label, icon = icon)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun resolveAppsByPackages(context: Context, packages: Collection<String>): List<InstalledAppItem> {
        val pm = context.packageManager
        return packages.mapNotNull { pkg ->
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val label = pm.getApplicationLabel(appInfo).toString()
                val icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull()
                InstalledAppItem(packageName = pkg, label = label, icon = icon)
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.label.lowercase() }
    }
}
