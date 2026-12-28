package com.zzxxzzxxzx.zxlauncher.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.Keep
import app.lawnchair.backup.LawnchairBackup
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.widget.Toast
import com.android.launcher3.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Keep
data class AutoBackupRunResult(
    val success: Boolean,
    val fileName: String,
    val errorMessage: String = "",
)

@Keep
object AutoBackupExecutor {

    private const val TAG = "AutoBackupExecutor"
    private const val FILE_PREFIX = "ZXLauncher_AutoBackup_"
    private const val FILE_SUFFIX = ".${LawnchairBackup.FILE_EXTENSION}"
    private const val MAX_RETAINED_FILES = 3

    private val manualBackupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /**
     * Launches a manual auto-backup on an application-lifetime scope so navigating away
     * from the Backup settings screen cannot cancel an in-progress write.
     */
    fun triggerManualBackup(context: Context) {
        if (_isRunning.value) return
        val appContext = context.applicationContext
        manualBackupScope.launch {
            val result = performAutoBackup(appContext)
            withContext(Dispatchers.Main) {
                val message = if (result.success) {
                    appContext.getString(R.string.zx_auto_backup_now_success, result.fileName)
                } else {
                    appContext.getString(R.string.zx_auto_backup_now_failed)
                }
                Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun generateAutoBackupFileName(date: Date = Date()): String {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(date)
        return "$FILE_PREFIX$stamp$FILE_SUFFIX"
    }

    suspend fun performAutoBackup(context: Context): AutoBackupRunResult = withContext(Dispatchers.IO) {
        if (!_isRunning.compareAndSet(expect = false, update = true)) {
            return@withContext AutoBackupRunResult(
                success = false,
                fileName = "",
                errorMessage = "Backup already in progress",
            )
        }
        val appContext = context.applicationContext
        val fileName = generateAutoBackupFileName()
        val contents = LawnchairBackup.INCLUDE_LAYOUT_AND_SETTINGS or
            LawnchairBackup.INCLUDE_DRAWER_TABS or
            LawnchairBackup.INCLUDE_APP_LOCK

        val placeholderBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        var targetUri: Uri? = null
        try {
            targetUri = createDownloadUri(appContext, fileName)
                ?: return@withContext AutoBackupRunResult(
                    success = false,
                    fileName = fileName,
                    errorMessage = "Unable to open Downloads destination",
                ).also {
                    AutoBackupStorage.recordResult(
                        context = appContext,
                        success = false,
                        fileName = fileName,
                        errorMessage = it.errorMessage,
                    )
                }

            LawnchairBackup.create(
                context = appContext,
                contents = contents,
                screenshotBitmap = placeholderBitmap,
                fileUri = targetUri,
                includeSensitiveData = false,
            )

            finalizeDownloadUri(appContext, targetUri, fileName)
            pruneOldAutoBackups(appContext, keepCount = MAX_RETAINED_FILES)

            AutoBackupStorage.recordResult(
                context = appContext,
                success = true,
                fileName = fileName,
            )
            AutoBackupRunResult(success = true, fileName = fileName)
        } catch (ce: CancellationException) {
            targetUri?.let { failedUri -> cleanupFailedDestination(appContext, failedUri) }
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Auto-backup failed", e)
            targetUri?.let { failedUri -> cleanupFailedDestination(appContext, failedUri) }
            val err = e.localizedMessage ?: e.javaClass.simpleName
            AutoBackupStorage.recordResult(
                context = appContext,
                success = false,
                fileName = fileName,
                errorMessage = err,
            )
            AutoBackupRunResult(success = false, fileName = fileName, errorMessage = err)
        } finally {
            placeholderBitmap.recycle()
            _isRunning.value = false
        }
    }

    private fun createDownloadUri(context: Context, fileName: String): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI

            // Write as pending first; previous same-day backup is only removed after finalize succeeds.
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, LawnchairBackup.MIME_TYPE)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            return resolver.insert(collection, values)
        }

        // Legacy API 26-28 fallback: public Downloads or app-scoped external Downloads
        @Suppress("DEPRECATION")
        val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val targetDir = if (publicDir != null && (publicDir.exists() || publicDir.mkdirs()) && publicDir.canWrite()) {
            publicDir
        } else {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.apply { mkdirs() }
        } ?: return null

        val tempFile = File(targetDir, "$fileName.tmp")
        if (tempFile.exists()) {
            runCatching { tempFile.delete() }
        }
        return Uri.fromFile(tempFile)
    }

    private fun cleanupFailedDestination(context: Context, uri: Uri) {
        runCatching {
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null)
            } else if (uri.scheme == "file") {
                uri.path?.let { File(it).delete() }
            }
        }
    }

    private fun finalizeDownloadUri(context: Context, uri: Uri, fileName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val newId = runCatching { ContentUris.parseId(uri) }.getOrNull()
            // Publish the new file first so a failed update never deletes the prior valid backup.
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            val updated = resolver.update(uri, values, null, null)
            if (updated <= 0) {
                throw IOException("Failed to publish backup in Downloads")
            }
            // Remove any prior completed backup with the same day name after publishing succeeds.
            if (newId != null) {
                runCatching {
                    resolver.delete(
                        collection,
                        "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns._ID} != ?",
                        arrayOf(fileName, newId.toString()),
                    )
                }
            }
        } else if (uri.scheme == "file") {
            val tempFile = uri.path?.let { File(it) } ?: return
            val finalFile = File(tempFile.parentFile, fileName)
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                runCatching { tempFile.delete() }
            }
        }
    }

    private fun pruneOldAutoBackups(context: Context, keepCount: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pruneMediaStoreAutoBackups(context, keepCount)
        } else {
            pruneLegacyAutoBackups(context, keepCount)
        }
    }

    private fun pruneMediaStoreAutoBackups(context: Context, keepCount: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_MODIFIED,
        )
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
        val selectionArgs = arrayOf("$FILE_PREFIX%$FILE_SUFFIX")
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC, ${MediaStore.MediaColumns.DISPLAY_NAME} DESC"

        val idsToDelete = mutableListOf<Long>()
        runCatching {
            resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                var count = 0
                while (cursor.moveToNext()) {
                    count++
                    if (count > keepCount && idIdx >= 0) {
                        idsToDelete.add(cursor.getLong(idIdx))
                    }
                }
            }
        }

        for (id in idsToDelete) {
            runCatching {
                val itemUri = ContentUris.withAppendedId(collection, id)
                resolver.delete(itemUri, null, null)
            }
        }
    }

    private fun pruneLegacyAutoBackups(context: Context, keepCount: Int) {
        @Suppress("DEPRECATION")
        val dirs = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
        )
        for (dir in dirs) {
            if (!dir.exists() || !dir.isDirectory) continue
            val files = dir.listFiles { _, name ->
                name.startsWith(FILE_PREFIX) && name.endsWith(FILE_SUFFIX)
            }?.sortedByDescending { it.lastModified() } ?: continue

            files.drop(keepCount).forEach { oldFile ->
                runCatching { oldFile.delete() }
            }
        }
    }
}
