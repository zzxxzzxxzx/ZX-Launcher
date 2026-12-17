package com.zzxxzzxxzx.zxlauncher.backup

import android.content.Context
import android.net.Uri
import androidx.annotation.Keep
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Keep
class ZxBackupWrongPasswordException(
    message: String = "Incorrect backup password or corrupted archive",
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Password-based AES-256-GCM + PBKDF2-HMAC-SHA256 encryption for `.zxbackup` archives.
 *
 * Binary layout:
 * [8 bytes MAGIC "ZXBKENC1"][1 byte formatVersion=1][4 bytes iterations]
 * [1 byte saltLen=16][salt][1 byte ivLen=12][iv][AES-256-GCM ciphertext + 16-byte tag]
 */
@Keep
object ZxBackupCrypto {

    private val MAGIC = "ZXBKENC1".toByteArray(Charsets.US_ASCII)
    private const val FORMAT_VERSION: Byte = 1
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    fun isEncryptedHeader(headerBytes: ByteArray): Boolean {
        if (headerBytes.size < MAGIC.size) return false
        for (i in MAGIC.indices) {
            if (headerBytes[i] != MAGIC[i]) return false
        }
        return true
    }

    fun isEncryptedUri(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(MAGIC.size)
                var readTotal = 0
                while (readTotal < header.size) {
                    val r = stream.read(header, readTotal, header.size - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }
                readTotal == MAGIC.size && isEncryptedHeader(header)
            } ?: false
        }.getOrDefault(false)
    }

    fun encrypt(plainZipBytes: ByteArray, password: String): ByteArray {
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveAesKey(password, salt, PBKDF2_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        val ciphertext = cipher.doFinal(plainZipBytes)

        val baos = ByteArrayOutputStream(MAGIC.size + 32 + ciphertext.size)
        DataOutputStream(baos).use { dos ->
            dos.write(MAGIC)
            dos.writeByte(FORMAT_VERSION.toInt())
            dos.writeInt(PBKDF2_ITERATIONS)
            dos.writeByte(salt.size)
            dos.write(salt)
            dos.writeByte(iv.size)
            dos.write(iv)
            dos.write(ciphertext)
        }
        return baos.toByteArray()
    }

    fun decrypt(encryptedStream: InputStream, password: String): ByteArray {
        val dis = DataInputStream(encryptedStream)
        val magic = ByteArray(MAGIC.size)
        dis.readFully(magic)
        if (!isEncryptedHeader(magic)) {
            throw IllegalArgumentException("Not an encrypted ZX Backup archive")
        }
        val version = dis.readByte()
        if (version != FORMAT_VERSION) {
            throw IllegalArgumentException("Unsupported encrypted backup version: $version")
        }
        val iterations = dis.readInt()
        if (iterations !in 10_000..1_000_000) {
            throw IllegalArgumentException("Invalid PBKDF2 iteration count: $iterations")
        }
        val saltLen = dis.readUnsignedByte()
        if (saltLen !in 8..64) {
            throw IllegalArgumentException("Invalid salt length: $saltLen")
        }
        val salt = ByteArray(saltLen).also { dis.readFully(it) }
        val ivLen = dis.readUnsignedByte()
        if (ivLen !in 12..16) {
            throw IllegalArgumentException("Invalid IV length: $ivLen")
        }
        val iv = ByteArray(ivLen).also { dis.readFully(it) }
        val ciphertext = dis.readBytes()

        val key = deriveAesKey(password, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        return try {
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw ZxBackupWrongPasswordException(cause = e)
        } catch (e: Exception) {
            throw ZxBackupWrongPasswordException(cause = e)
        }
    }

    private fun deriveAesKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
