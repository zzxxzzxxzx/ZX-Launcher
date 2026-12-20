package com.zzxxzzxxzx.zxlauncher.updater

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.annotation.Keep
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Verifies downloaded APK files before launching Android's package installer:
 * 1. Computes full-file SHA-256 digest to confirm file readability & integrity.
 * 2. Parses the archive via PackageManager.getPackageArchiveInfo().
 * 3. Confirms the package name matches the installed launcher package.
 * 4. Confirms the archive version code is valid and not a downgrade.
 * 5. Reads and validates signing certificate SHA-256 against the currently installed build.
 *
 * Automatically deletes corrupted or mismatched APK files immediately.
 */
@Keep
object ApkVerifier {

    private const val BUFFER_SIZE = 16 * 1024
    private const val EXPECTED_BASE_PACKAGE = "com.zzxxzzxxzx.zxlauncher"

    suspend fun verifyApk(
        context: Context,
        apkFile: File,
    ): ApkVerificationResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return@withContext ApkVerificationResult(
                isValid = false,
                failureReason = ApkVerificationFailure.FILE_MISSING,
            )
        }

        val fileSha256 = computeFileSha256(apkFile)
        if (fileSha256.isNullOrBlank()) {
            deleteQuietly(apkFile)
            return@withContext ApkVerificationResult(
                isValid = false,
                failureReason = ApkVerificationFailure.DIGEST_ERROR,
            )
        }

        val pm = context.packageManager
        val archiveInfo = readPackageArchiveInfo(pm, apkFile.absolutePath)
        if (archiveInfo == null) {
            deleteQuietly(apkFile)
            return@withContext ApkVerificationResult(
                isValid = false,
                sha256Digest = fileSha256,
                failureReason = ApkVerificationFailure.ARCHIVE_CORRUPT,
            )
        }

        val archivePkg = archiveInfo.packageName.orEmpty()
        val archiveVersionName = archiveInfo.versionName
        val archiveVersionCode = extractVersionCode(archiveInfo)

        val expectedPackage = context.packageName
        val isPackageMatch = archivePkg == expectedPackage || archivePkg == EXPECTED_BASE_PACKAGE
        if (!isPackageMatch) {
            deleteQuietly(apkFile)
            return@withContext ApkVerificationResult(
                isValid = false,
                packageName = archivePkg,
                versionName = archiveVersionName,
                versionCode = archiveVersionCode,
                sha256Digest = fileSha256,
                failureReason = ApkVerificationFailure.PACKAGE_MISMATCH,
            )
        }

        val installedInfo = readInstalledPackageInfo(pm, expectedPackage)
        val installedVersionCode = installedInfo?.let { extractVersionCode(it) } ?: 0L
        if (archiveVersionCode <= 0L || (installedVersionCode > 0L && archiveVersionCode < installedVersionCode)) {
            deleteQuietly(apkFile)
            return@withContext ApkVerificationResult(
                isValid = false,
                packageName = archivePkg,
                versionName = archiveVersionName,
                versionCode = archiveVersionCode,
                sha256Digest = fileSha256,
                failureReason = ApkVerificationFailure.VERSION_DOWNGRADE,
            )
        }

        val archiveCertDigests = extractSigningCertSha256List(archiveInfo)
        if (archiveCertDigests.isEmpty()) {
            deleteQuietly(apkFile)
            return@withContext ApkVerificationResult(
                isValid = false,
                packageName = archivePkg,
                versionName = archiveVersionName,
                versionCode = archiveVersionCode,
                sha256Digest = fileSha256,
                failureReason = ApkVerificationFailure.SIGNATURE_MISSING,
            )
        }

        val installedCertDigests = installedInfo?.let { extractSigningCertSha256List(it) }.orEmpty()
        if (installedInfo == null || installedCertDigests.isEmpty()) {
            deleteQuietly(apkFile)
            return@withContext ApkVerificationResult(
                isValid = false,
                packageName = archivePkg,
                versionName = archiveVersionName,
                versionCode = archiveVersionCode,
                sha256Digest = fileSha256,
                signingCertSha256 = archiveCertDigests.firstOrNull(),
                failureReason = ApkVerificationFailure.SIGNATURE_MISSING,
            )
        }
        if (archiveCertDigests.any { it !in installedCertDigests }) {
            deleteQuietly(apkFile)
            return@withContext ApkVerificationResult(
                isValid = false,
                packageName = archivePkg,
                versionName = archiveVersionName,
                versionCode = archiveVersionCode,
                sha256Digest = fileSha256,
                signingCertSha256 = archiveCertDigests.firstOrNull(),
                failureReason = ApkVerificationFailure.SIGNATURE_MISMATCH,
            )
        }

        ApkVerificationResult(
            isValid = true,
            packageName = archivePkg,
            versionName = archiveVersionName,
            versionCode = archiveVersionCode,
            sha256Digest = fileSha256,
            signingCertSha256 = archiveCertDigests.firstOrNull(),
            failureReason = null,
        )
    }

    @Suppress("DEPRECATION")
    private fun readPackageArchiveInfo(pm: PackageManager, apkPath: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkPath,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_SIGNING_CERTIFICATES.toLong(),
                    ),
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun readInstalledPackageInfo(pm: PackageManager, packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_SIGNING_CERTIFICATES.toLong(),
                    ),
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
    }

    @Suppress("DEPRECATION")
    private fun extractSigningCertSha256List(info: PackageInfo): List<String> {
        val signatures: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.apkContentsSigners?.takeIf { it.isNotEmpty() }
                    ?: signingInfo.signingCertificateHistory
            }
        } else {
            info.signatures
        }

        if (signatures.isNullOrEmpty()) return emptyList()
        return signatures.mapNotNull { sig ->
            runCatching {
                val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                toHexString(digest)
            }.getOrNull()
        }
    }

    private fun computeFileSha256(file: File): String? {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    md.update(buffer, 0, read)
                }
            }
            toHexString(md.digest())
        }.getOrNull()
    }

    private fun toHexString(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format(Locale.US, "%02X", b))
        }
        return sb.toString()
    }

    private fun deleteQuietly(file: File) {
        runCatching {
            if (file.exists()) {
                file.delete()
            }
        }
    }
}
