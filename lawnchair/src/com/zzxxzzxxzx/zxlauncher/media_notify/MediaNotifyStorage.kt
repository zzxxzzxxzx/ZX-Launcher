package com.zzxxzzxxzx.zxlauncher.media_notify

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.Keep
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.util.kotlinxJson
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe storage for Notification Vault entries (capped at 100 latest items)
 * and Media / Notification feature settings.
 * Persisted payloads are encrypted at rest with Android Keystore AES-256-GCM when available.
 */
@Keep
object MediaNotifyStorage {

    private const val PREFS_NAME = "zx_media_notify_prefs"
    private const val KEY_STATE_JSON = "media_notify_state_json"
    private const val ENC_PREFIX = "enc:v1:"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "zx_media_notify_aes_key"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    const val MAX_VAULT_ENTRIES = 100
    private const val DUPLICATE_WINDOW_MS = 2_000L

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(MediaNotifyPersistedState())
    val state: StateFlow<MediaNotifyPersistedState> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateSecretKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        keyGen.generateKey()
    }.getOrNull()

    private fun encryptPayload(plainJson: String): String {
        val key = getOrCreateSecretKey() ?: return plainJson
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrDefault(plainJson)
    }

    private fun decryptPayload(raw: String): String? {
        if (!raw.startsWith(ENC_PREFIX)) return raw
        val key = getOrCreateSecretKey() ?: return null
        return runCatching {
            val combined = Base64.decode(raw.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LEN) return null
            val iv = combined.copyOfRange(0, GCM_IV_LEN)
            val ciphertext = combined.copyOfRange(GCM_IV_LEN, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    @Synchronized
    fun ensureLoaded(context: Context): MediaNotifyPersistedState {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_STATE_JSON, null)
            val decrypted = raw?.takeIf { it.isNotBlank() }?.let { decryptPayload(it) }
            val parsed = if (decrypted.isNullOrBlank()) {
                MediaNotifyPersistedState()
            } else {
                try {
                    kotlinxJson.decodeFromString<MediaNotifyPersistedState>(decrypted)
                } catch (_: Exception) {
                    MediaNotifyPersistedState()
                }
            }
            _state.value = parsed.copy(entries = parsed.entries.take(MAX_VAULT_ENTRIES))
            initialized = true
            // Seamlessly migrate legacy plaintext JSON to Keystore-encrypted storage
            if (!raw.isNullOrBlank() && !raw.startsWith(ENC_PREFIX)) {
                val encoded = kotlinxJson.encodeToString(_state.value)
                prefs(context).edit().putString(KEY_STATE_JSON, encryptPayload(encoded)).apply()
            }
        }
        return _state.value
    }

    @Synchronized
    private fun update(
        context: Context,
        transform: (MediaNotifyPersistedState) -> MediaNotifyPersistedState,
    ) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _state.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_STATE_JSON, encryptPayload(encoded)).apply()
    }

    fun updateSettings(
        context: Context,
        transform: (MediaNotifySettings) -> MediaNotifySettings,
    ) {
        update(context) { current ->
            current.copy(settings = transform(current.settings))
        }
    }

    fun recordNotification(
        context: Context,
        packageName: String,
        appLabel: String,
        title: String,
        text: String,
        postedAtMillis: Long,
        reason: VaultCaptureReason,
    ) {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        if (cleanTitle.isEmpty() && cleanText.isEmpty()) return

        update(context) { current ->
            val recentDuplicate = current.entries.firstOrNull { existing ->
                existing.packageName == packageName &&
                    existing.title == cleanTitle &&
                    existing.text == cleanText &&
                    kotlin.math.abs(postedAtMillis - existing.postedAtMillis) <= DUPLICATE_WINDOW_MS
            }
            if (recentDuplicate != null) {
                return@update current
            }

            val entry = NotificationVaultEntry(
                id = UUID.randomUUID().toString(),
                packageName = packageName,
                appLabel = appLabel.ifBlank { packageName },
                title = cleanTitle,
                text = cleanText,
                postedAtMillis = postedAtMillis,
                reason = reason,
            )
            val updatedList = (listOf(entry) + current.entries).take(MAX_VAULT_ENTRIES)
            current.copy(entries = updatedList)
        }
    }

    fun deleteEntry(context: Context, entryId: String) {
        update(context) { current ->
            current.copy(entries = current.entries.filterNot { it.id == entryId })
        }
    }

    fun deleteAppEntries(context: Context, packageName: String) {
        update(context) { current ->
            current.copy(entries = current.entries.filterNot { it.packageName == packageName })
        }
    }

    fun clearAllEntries(context: Context) {
        update(context) { current ->
            current.copy(entries = emptyList())
        }
    }

    fun toggleProtectedNotificationPackage(context: Context, packageName: String, enabled: Boolean) {
        updateSettings(context) { current ->
            val nextSet = current.protectedNotificationPackages.toMutableSet()
            if (enabled) {
                nextSet.add(packageName)
            } else {
                nextSet.remove(packageName)
            }
            if (enabled) {
                current.copy(
                    notificationVaultEnabled = true,
                    quietModeAutoSilence = true,
                    protectedNotificationPackages = nextSet,
                )
            } else {
                current.copy(protectedNotificationPackages = nextSet)
            }
        }
        if (enabled) {
            ZXNotificationService.syncComponentState(context, true)
        }
    }

    /**
     * Returns true when Biometric App Lock has at least one locked app configured
     * or Protected Apps has notification-archived apps configured,
     * requiring biometric authentication before opening Notification Vault.
     */
    fun requiresBiometricForVault(context: Context): Boolean {
        return try {
            val persisted = ensureLoaded(context)
            if (persisted.entries.isNotEmpty()) return true
            if (persisted.settings.protectedNotificationPackages.isNotEmpty()) return true
            val prefs2 = PreferenceManager2.getInstance(context.applicationContext)
            prefs2.lockedApps.firstCached(prefs2).isNotEmpty()
        } catch (_: Exception) {
            true
        }
    }
}
