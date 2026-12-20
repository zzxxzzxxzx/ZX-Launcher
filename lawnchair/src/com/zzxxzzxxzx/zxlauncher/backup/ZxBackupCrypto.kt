package com.zzxxzzxxzx.zxlauncher.backup

import android.content.Context
import android.net.Uri
import androidx.annotation.Keep
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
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
    private const val FORMAT_VERSION_V1: Byte = 1
    private const val FORMAT_VERSION: Byte = 2
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val STREAM_BUFFER_SIZE = 16 * 1024
    private const val MAX_ARCHIVE_BYTES = 128L * 1024L * 1024L

    private val secureRandom = SecureRandom()

    private fun buildHeaderBytes(version: Byte, iterations: Int, salt: ByteArray, iv: ByteArray): ByteArray {
        val headerOut = ByteArrayOutputStream(MAGIC.size + 7 + salt.size + iv.size)
        DataOutputStream(headerOut).use { dos ->
            dos.write(MAGIC)
            dos.writeByte(version.toInt())
            dos.writeInt(iterations)
            dos.writeByte(salt.size)
            dos.write(salt)
            dos.writeByte(iv.size)
            dos.write(iv)
        }
        return headerOut.toByteArray()
    }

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
        val header = buildHeaderBytes(FORMAT_VERSION, PBKDF2_ITERATIONS, salt, iv)
        val key = deriveAesKey(password, salt, PBKDF2_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(header)
        val ciphertext = cipher.doFinal(plainZipBytes)

        val baos = ByteArrayOutputStream(header.size + ciphertext.size)
        baos.write(header)
        baos.write(ciphertext)
        return baos.toByteArray()
    }

    fun encryptFile(plainFile: File, outputStream: OutputStream, password: String) {
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val header = buildHeaderBytes(FORMAT_VERSION, PBKDF2_ITERATIONS, salt, iv)
        val key = deriveAesKey(password, salt, PBKDF2_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(header)

        outputStream.write(header)
        val cipherOut = CipherOutputStream(outputStream, cipher)
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        FileInputStream(plainFile).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                cipherOut.write(buffer, 0, read)
            }
        }
        cipherOut.flush()
        cipherOut.close()
    }

    private data class ParsedHeader(
        val version: Byte,
        val iterations: Int,
        val salt: ByteArray,
        val iv: ByteArray,
        val rawHeader: ByteArray,
    )

    private fun readAndValidateHeader(dis: DataInputStream): ParsedHeader {
        val magic = ByteArray(MAGIC.size)
        dis.readFully(magic)
        if (!isEncryptedHeader(magic)) {
            throw IllegalArgumentException("Not an encrypted ZX Backup archive")
        }
        val version = dis.readByte()
        if (version != FORMAT_VERSION_V1 && version != FORMAT_VERSION) {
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
        val rawHeader = buildHeaderBytes(version, iterations, salt, iv)
        return ParsedHeader(version, iterations, salt, iv, rawHeader)
    }

    fun decrypt(encryptedStream: InputStream, password: String): ByteArray {
        val dis = DataInputStream(encryptedStream)
        val header = readAndValidateHeader(dis)

        val out = ByteArrayOutputStream()
        val buf = ByteArray(STREAM_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = dis.read(buf)
            if (read == -1) break
            total += read
            if (total > MAX_ARCHIVE_BYTES) {
                throw IllegalArgumentException("Encrypted backup exceeds maximum supported size")
            }
            out.write(buf, 0, read)
        }
        val ciphertext = out.toByteArray()

        val key = deriveAesKey(password, header.salt, header.iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, header.iv))
        cipher.updateAAD(if (header.version == FORMAT_VERSION_V1) MAGIC else header.rawHeader)
        return try {
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw ZxBackupWrongPasswordException(cause = e)
        } catch (e: Exception) {
            throw ZxBackupWrongPasswordException(cause = e)
        }
    }

    fun decryptToFile(encryptedStream: InputStream, destFile: File, password: String) {
        val dis = DataInputStream(encryptedStream)
        val header = readAndValidateHeader(dis)

        val key = deriveAesKey(password, header.salt, header.iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, header.iv))
        cipher.updateAAD(if (header.version == FORMAT_VERSION_V1) MAGIC else header.rawHeader)

        destFile.parentFile?.mkdirs()
        try {
            CipherInputStream(dis, cipher).use { cipherIn ->
                FileOutputStream(destFile).use { fileOut ->
                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = cipherIn.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_ARCHIVE_BYTES) {
                            throw IllegalArgumentException("Decrypted backup exceeds maximum supported size")
                        }
                        fileOut.write(buffer, 0, read)
                    }
                    fileOut.flush()
                }
            }
        } catch (e: AEADBadTagException) {
            runCatching { destFile.delete() }
            throw ZxBackupWrongPasswordException(cause = e)
        } catch (e: Exception) {
            runCatching { destFile.delete() }
            if (e is IllegalArgumentException) throw e
            throw ZxBackupWrongPasswordException(cause = e)
        }
    }

    private fun deriveAesKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        var keyBytes: ByteArray? = null
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
            keyBytes?.fill(0)
        }
    }
}
