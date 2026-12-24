package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.backup.ZxBackupCrypto
import com.zzxxzzxxzx.zxlauncher.backup.ZxBackupWrongPasswordException
import java.io.ByteArrayInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZxBackupCryptoTest {

    @Test
    fun encryptDecryptRoundTripSucceeds() {
        val payload = "ZX-Launcher encrypted backup test payload 12345".toByteArray(Charsets.UTF_8)
        val encrypted = ZxBackupCrypto.encrypt(payload, "correct-horse-battery-staple")
        assertTrue(ZxBackupCrypto.isEncryptedHeader(encrypted))
        val decrypted = ZxBackupCrypto.decrypt(ByteArrayInputStream(encrypted), "correct-horse-battery-staple")
        assertArrayEquals(payload, decrypted)
    }

    @Test(expected = ZxBackupWrongPasswordException::class)
    fun decryptWithWrongPasswordThrows() {
        val payload = "secret-data".toByteArray(Charsets.UTF_8)
        val encrypted = ZxBackupCrypto.encrypt(payload, "right-password")
        ZxBackupCrypto.decrypt(ByteArrayInputStream(encrypted), "wrong-password")
    }

    @Test(expected = ZxBackupWrongPasswordException::class)
    fun decryptRejectsTamperedHeaderAad() {
        val payload = "secret-data".toByteArray(Charsets.UTF_8)
        val encrypted = ZxBackupCrypto.encrypt(payload, "password-123")
        // Flip a byte inside the salt/header section (covered by GCM AAD in v2)
        encrypted[14] = (encrypted[14].toInt() xor 0xFF).toByte()
        ZxBackupCrypto.decrypt(ByteArrayInputStream(encrypted), "password-123")
    }

    @Test
    fun rejectsNonEncryptedHeaders() {
        assertFalse(ZxBackupCrypto.isEncryptedHeader("PK\u0003\u0004".toByteArray()))
        assertFalse(ZxBackupCrypto.isEncryptedHeader(byteArrayOf(1, 2, 3)))
    }
}
