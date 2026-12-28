package app.lawnchair.backup

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.LawnchairProto.BackupInfo
import app.lawnchair.data.AppDatabase
import app.lawnchair.util.hasFlag
import app.lawnchair.util.scaleDownTo
import app.lawnchair.util.scaleDownToDisplaySize
import app.lawnchair.wallpaper.WallpaperColorsCompat
import app.lawnchair.wallpaper.WallpaperManagerCompat
import com.android.launcher3.BuildConfig
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherFiles
import com.android.launcher3.R
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.model.ModelDbController
import com.android.launcher3.provider.RestoreDbTask
import com.google.protobuf.Timestamp
import com.zzxxzzxxzx.zxlauncher.backup.ZxBackupCrypto
import com.zzxxzzxxzx.zxlauncher.backup.ZxBackupManager
import com.zzxxzzxxzx.zxlauncher.backup.ZxBackupMetadata
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LawnchairBackup(
    private val context: Context,
    private val uri: Uri,
    private val password: String? = null,
) {
    lateinit var info: BackupInfo
    var screenshot: Bitmap? = null
    var wallpaper: Bitmap? = null
    var zxMetadata: ZxBackupMetadata? = null
    @Volatile
    private var cachedDecryptedZipFile: File? = null

    fun clearCache() {
        cachedDecryptedZipFile?.let { file ->
            runCatching { file.delete() }
        }
        cachedDecryptedZipFile = null
    }

    suspend fun readInfoAndPreview() {
        var tmpScreenshot: Bitmap? = null
        var tmpWallpaper: Bitmap? = null
        var tmpMetadata: ZxBackupMetadata? = null
        readZip(
            mapOf(
                INFO_FILE_NAME to { info = BackupInfo.newBuilder().mergeFrom(it).build() },
                SCREENSHOT_FILE_NAME to { tmpScreenshot = BitmapFactory.decodeStream(it) },
                WALLPAPER_FILE_NAME to { tmpWallpaper = BitmapFactory.decodeStream(it) },
                ZxBackupManager.METADATA_FILE_NAME to { tmpMetadata = ZxBackupManager.decodeMetadata(it) },
            ),
        )
        val size = max(info.previewWidth, info.previewHeight).coerceAtMost(4000)
        screenshot = tmpScreenshot?.scaleDownTo(size)
        wallpaper = tmpWallpaper?.scaleDownToDisplaySize(context)
        zxMetadata = tmpMetadata
    }

    suspend fun restore(selectedContents: Int, layoutProfileOnly: Boolean = false) {
        val handlers = mutableMapOf<String, suspend (InputStream) -> Unit>()
        val contents = selectedContents and info.contents
        val restoreLayoutAndSettings = contents.hasFlag(INCLUDE_LAYOUT_AND_SETTINGS)
        val restoreDrawerTabs = contents.hasFlag(INCLUDE_DRAWER_TABS)
        val restoreAppLock = contents.hasFlag(INCLUDE_APP_LOCK)

        // Preserve current Drawer Tabs / App Lock if the user unchecked them while restoring layout & settings.
        val preservedExtras = if (restoreLayoutAndSettings && (!restoreDrawerTabs || !restoreAppLock)) {
            ZxBackupManager.captureMetadata(
                context = context,
                includeDrawerTabs = !restoreDrawerTabs,
                includeAppLock = !restoreAppLock,
            )
        } else {
            null
        }

        val stagingDir = if (restoreLayoutAndSettings) {
            File(context.cacheDir, "backup_tmp/restore_stage_${System.currentTimeMillis()}").apply {
                mkdirs()
            }
        } else {
            null
        }

        try {
            val targetFiles = if (restoreLayoutAndSettings) {
                getFiles(
                    context = context,
                    forRestore = true,
                    includeSensitiveData = !layoutProfileOnly,
                    layoutProfileOnly = layoutProfileOnly,
                )
            } else {
                emptyMap()
            }

            if (restoreLayoutAndSettings && stagingDir != null) {
                targetFiles.keys.forEach { entryName ->
                    handlers[entryName] = { input ->
                        val stagedFile = File(stagingDir, entryName)
                        val stagingCanonical = stagingDir.canonicalPath + File.separator
                        if (!stagedFile.canonicalPath.startsWith(stagingCanonical)) {
                            throw IOException("Invalid backup entry path: $entryName")
                        }
                        stagedFile.parentFile?.mkdirs()
                        stagedFile.outputStream().use { out -> input.copyTo(out) }
                    }
                }
            }
            if (contents.hasFlag(INCLUDE_WALLPAPER)) {
                handlers[WALLPAPER_FILE_NAME] = {
                    val wallpaperManager = WallpaperManager.getInstance(context)
                    BitmapFactory.decodeStream(it)?.let { bmp -> wallpaperManager.setBitmap(bmp) }
                }
            }
            if (handlers.isNotEmpty()) {
                readZip(handlers)
            }
            if (restoreLayoutAndSettings && stagingDir != null) {
                withContext(Dispatchers.IO) {
                    // Validate the staged launcher database before wiping the live databases directory.
                    val stagedDb = File(stagingDir, LAUNCHER_DB_FILE_NAME)
                    if (stagedDb.exists()) {
                        verifyReadableSqliteDb(stagedDb)
                    } else {
                        throw IOException("Backup archive is missing $LAUNCHER_DB_FILE_NAME")
                    }

                    context.getDatabasePath(LAUNCHER_DB_FILE_NAME).parentFile?.deleteRecursively()
                    targetFiles.forEach { (entryName, destination) ->
                        val stagedFile = File(stagingDir, entryName)
                        if (!stagedFile.exists()) return@forEach
                        destination.parentFile?.mkdirs()
                        stagedFile.copyTo(destination, overwrite = true)
                    }
                }

                // Written after the zip has been extracted: the backed up preferences file is one of
                // the restored entries, so writing the grid state first would let it be overwritten.
                DeviceGridState(info.gridState).writeToPrefs(context, true)

                val dbController = ModelDbController(context)
                val restoredOk = RestoreDbTask.performRestore(context, dbController)
                if (!restoredOk) {
                    throw IOException("Failed to verify restored launcher database")
                }

                preservedExtras?.let { preserved ->
                    ZxBackupManager.restoreExtrasToPreferences(
                        context = context,
                        metadata = preserved,
                        restoreDrawerTabs = !restoreDrawerTabs,
                        restoreAppLock = !restoreAppLock,
                    )
                }
            } else if (restoreDrawerTabs || restoreAppLock) {
                zxMetadata?.let { metadata ->
                    ZxBackupManager.restoreExtrasToPreferences(
                        context = context,
                        metadata = metadata,
                        restoreDrawerTabs = restoreDrawerTabs,
                        restoreAppLock = restoreAppLock,
                    )
                }
            }
        } finally {
            stagingDir?.let { runCatching { it.deleteRecursively() } }
            clearCache()
        }
    }

    private fun verifyReadableSqliteDb(dbFile: File) {
        SQLiteDatabase.openDatabase(
            dbFile.path,
            null,
            SQLiteDatabase.OPEN_READONLY,
        ).use { db ->
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' LIMIT 1", null)?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    throw IOException("Restored launcher database has no tables")
                }
            } ?: throw IOException("Unable to query restored launcher database")
        }
    }

    private suspend fun readZip(handlers: Map<String, suspend (InputStream) -> Unit>) {
        withContext(Dispatchers.IO) {
            val cached = cachedDecryptedZipFile?.takeIf { it.exists() }
            val encrypted = cached != null || ZxBackupCrypto.isEncryptedUri(context, uri)
            if (encrypted) {
                val decryptedFile = cached ?: run {
                    val pwd = password.orEmpty()
                    val tmpDir = File(context.cacheDir, "backup_tmp").apply { mkdirs() }
                    val tmpFile = File.createTempFile("zx_restore_", ".zip", tmpDir)
                    val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                        ?: run {
                            runCatching { tmpFile.delete() }
                            throw IOException("Failed to open backup file descriptor")
                        }
                    pfd.use {
                        FileInputStream(it.fileDescriptor).buffered().use { rawIn ->
                            ZxBackupCrypto.decryptToFile(rawIn, tmpFile, pwd)
                        }
                    }
                    tmpFile.also { cachedDecryptedZipFile = it }
                }
                FileInputStream(decryptedFile).buffered().use { fileIn ->
                    ZipInputStream(fileIn).use { zipIs ->
                        var entry: ZipEntry?
                        while (true) {
                            entry = zipIs.nextEntry
                            if (entry == null) break
                            handlers[entry.name]?.invoke(zipIs)
                            zipIs.closeEntry()
                        }
                    }
                }
            } else {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw IOException("Failed to open backup file descriptor")
                pfd.use {
                    FileInputStream(it.fileDescriptor).use { inStream ->
                        ZipInputStream(inStream).use { zipIs ->
                            var entry: ZipEntry?
                            while (true) {
                                entry = zipIs.nextEntry
                                if (entry == null) break
                                handlers[entry.name]?.invoke(zipIs)
                                zipIs.closeEntry()
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val BACKUP_VERSION = 1
        private const val PREFS_FILE_NAME = "${LauncherFiles.SHARED_PREFERENCES_KEY}.xml"
        private const val PREFS_DB_FILE_NAME = "preferences"
        private const val PREFS_DATASTORE_FILE_NAME = "preferences.preferences_pb"

        const val INFO_FILE_NAME = "info.pb"
        const val WALLPAPER_FILE_NAME = "wallpaper.png"
        const val SCREENSHOT_FILE_NAME = "screenshot.png"
        const val LAUNCHER_DB_FILE_NAME = "launcher.db"
        const val RESTORED_DB_FILE_NAME = "restored.db"

        const val INCLUDE_LAYOUT_AND_SETTINGS = 1 shl 0
        const val INCLUDE_WALLPAPER = 1 shl 1
        const val INCLUDE_DRAWER_TABS = 1 shl 2
        const val INCLUDE_APP_LOCK = 1 shl 3

        const val FILE_EXTENSION = "zxbackup"
        const val MIME_TYPE = "application/octet-stream"
        val EXTRA_MIME_TYPES = arrayOf(MIME_TYPE, "application/zip", "application/x-zip", "application/x-zip-compressed")

        fun isBackupFileName(name: String?): Boolean {
            val lower = name?.lowercase(Locale.ROOT) ?: return false
            return lower.endsWith(".$FILE_EXTENSION") || lower.endsWith(".lawnchairbackup")
        }

        val contentOptions = listOf(
            INCLUDE_LAYOUT_AND_SETTINGS to R.string.backup_content_layout_and_settings,
            INCLUDE_DRAWER_TABS to R.string.backup_content_drawer_tabs,
            INCLUDE_APP_LOCK to R.string.backup_content_app_lock,
            INCLUDE_WALLPAPER to R.string.backup_content_wallpaper,
        )

        fun generateBackupFileName(): String {
            val date = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            return "ZXLauncher_Backup_$date.$FILE_EXTENSION"
        }

        fun getFiles(
            context: Context,
            forRestore: Boolean,
            includeSensitiveData: Boolean = true,
            layoutProfileOnly: Boolean = false,
        ): Map<String, File> {
            val dataRoot = context.cacheDir.parent
            return buildMap {
                put(LAUNCHER_DB_FILE_NAME, launcherDbFile(context, forRestore))
                put(PREFS_FILE_NAME, prefsFile(context))
                put(PREFS_DB_FILE_NAME, prefsDbFile(context))
                put(PREFS_DATASTORE_FILE_NAME, prefsDataStoreFile(context))
                // Include isolated ZX Launcher custom feature stores for complete .zxbackup export/restore
                if (dataRoot != null) {
                    val prefFiles = buildList {
                        addAll(ZX_LAYOUT_PREFS_FILES)
                        if (!layoutProfileOnly) {
                            addAll(ZX_NON_SENSITIVE_EXTRA_PREFS_FILES)
                            if (includeSensitiveData) {
                                addAll(ZX_SENSITIVE_PREFS_FILES)
                            }
                        }
                    }
                    prefFiles.forEach { prefFileName ->
                        put("$ZX_PREFS_ZIP_PREFIX$prefFileName", File(dataRoot, "shared_prefs/$prefFileName"))
                    }
                }
                val dataStoreFiles = if (layoutProfileOnly) {
                    ZX_LAYOUT_DATASTORE_FILES
                } else {
                    ZX_DATASTORE_FILES
                }
                dataStoreFiles.forEach { dataStoreFileName ->
                    put(
                        "$ZX_DATASTORE_ZIP_PREFIX$dataStoreFileName",
                        File(context.filesDir, "datastore/$dataStoreFileName"),
                    )
                }
            }
        }

        private const val ZX_PREFS_ZIP_PREFIX = "zx_prefs/"
        private const val ZX_DATASTORE_ZIP_PREFIX = "zx_datastore/"
        private val ZX_LAYOUT_DATASTORE_FILES = listOf(
            "zx_widget_suite_prefs.preferences_pb",
        )
        private val ZX_DATASTORE_FILES = listOf(
            "zx_widget_suite_prefs.preferences_pb",
            "quick_settings_tiles.preferences_pb",
        )
        private val ZX_LAYOUT_PREFS_FILES = listOf(
            "zx_effects_prefs.xml",
            "zx_edge_sidebar_prefs.xml",
            "zx_minimal_glance_prefs.xml",
            "zx_web_apps.xml",
            "zx_motion_haptics_prefs.xml",
            "zx_habit_countdown_widgets.xml",
            "zx_preset_modes.xml",
            "zx_smart_routines.xml",
        )
        private val ZX_NON_SENSITIVE_EXTRA_PREFS_FILES = listOf(
            "zx_app_wellbeing.xml",
            "zx_focus_sessions.xml",
            "zx_smart_battery_saver_prefs.xml",
            "zx_auto_backup_prefs.xml",
            "zx_command_palette_prefs.xml",
        )
        private val ZX_SENSITIVE_PREFS_FILES = listOf(
            "zx_hidden_space_prefs.xml",
            "zx_smart_vault.xml",
            "zx_media_notify_prefs.xml",
        )

        fun isEncrypted(context: Context, uri: Uri): Boolean {
            return ZxBackupCrypto.isEncryptedUri(context, uri)
        }

        private fun checkpointLauncherDatabase(dbFile: File) {
            if (!dbFile.exists()) return
            runCatching {
                SQLiteDatabase.openDatabase(
                    dbFile.path,
                    null,
                    SQLiteDatabase.OPEN_READWRITE,
                ).use { db ->
                    db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null)?.use { cursor ->
                        cursor.moveToFirst()
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        suspend fun create(
            context: Context,
            contents: Int,
            screenshotBitmap: Bitmap,
            fileUri: Uri,
            password: String? = null,
            includeSensitiveData: Boolean = true,
            layoutProfileOnly: Boolean = false,
        ) {
            val idp = LauncherAppState.getIDP(context)
            val createdAt = Timestamp.newBuilder()
                .setSeconds(System.currentTimeMillis() / 1000)
            val colorHints = WallpaperManagerCompat.INSTANCE.get(context).wallpaperColors?.colorHints ?: 0
            val wallpaperSupportsDarkText = (colorHints and WallpaperColorsCompat.HINT_SUPPORTS_DARK_TEXT) != 0
            val info = BackupInfo.newBuilder()
                .setLawnchairVersion(BuildConfig.VERSION_CODE)
                .setVersionName(BuildConfig.VERSION_NAME)
                .setBackupVersion(BACKUP_VERSION)
                .setCreatedAt(createdAt)
                .setContents(contents)
                .setGridState(DeviceGridState(idp).toProtoMessage())
                .setPreviewWidth(screenshotBitmap.width)
                .setPreviewHeight(screenshotBitmap.height)
                .setPreviewDarkText(wallpaperSupportsDarkText)
                .build()

            val zxMetadata = ZxBackupManager.captureMetadata(
                context = context,
                includeDrawerTabs = contents.hasFlag(INCLUDE_DRAWER_TABS),
                includeAppLock = contents.hasFlag(INCLUDE_APP_LOCK),
            )

            val pfd = runCatching {
                context.contentResolver.openFileDescriptor(fileUri, "wt")
            }.getOrNull() ?: context.contentResolver.openFileDescriptor(fileUri, "w")
                ?: throw IOException("Failed to open backup destination descriptor")
            withContext(Dispatchers.IO) {
                if (contents.hasFlag(INCLUDE_LAYOUT_AND_SETTINGS)) {
                    runCatching { AppDatabase.INSTANCE.get(context).checkpoint() }
                    checkpointLauncherDatabase(launcherDbFile(context, forRestore = false))
                }
                fun writeZipEntries(out: ZipOutputStream) {
                    out.putNextEntry(ZipEntry(INFO_FILE_NAME))
                    info.writeTo(out)
                    out.closeEntry()

                    out.putNextEntry(ZipEntry(ZxBackupManager.METADATA_FILE_NAME))
                    out.write(ZxBackupManager.encodeMetadata(zxMetadata))
                    out.closeEntry()

                    if (contents.hasFlag(INCLUDE_WALLPAPER)) {
                        val wallpaperManager = WallpaperManager.getInstance(context)
                        val wallpaperBitmap = wallpaperManager.drawable?.toBitmap()
                        if (wallpaperBitmap != null) {
                            out.putNextEntry(ZipEntry(WALLPAPER_FILE_NAME))
                            wallpaperBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            out.closeEntry()
                        }
                    }
                    if (contents.hasFlag(INCLUDE_LAYOUT_AND_SETTINGS)) {
                        out.putNextEntry(ZipEntry(SCREENSHOT_FILE_NAME))
                        screenshotBitmap.compress(Bitmap.CompressFormat.PNG, 85, out)
                        out.closeEntry()

                        getFiles(
                            context = context,
                            forRestore = false,
                            includeSensitiveData = includeSensitiveData,
                            layoutProfileOnly = layoutProfileOnly,
                        ).entries.forEach {
                            if (!it.value.exists()) return@forEach
                            out.putNextEntry(ZipEntry(it.key))
                            it.value.inputStream().use { input -> input.copyTo(out) }
                            out.closeEntry()
                        }
                    }
                }

                pfd.use {
                    if (!password.isNullOrEmpty()) {
                        val tmpDir = File(context.cacheDir, "backup_tmp").apply { mkdirs() }
                        val tmpZip = File.createTempFile("zx_create_", ".zip", tmpDir)
                        try {
                            ZipOutputStream(FileOutputStream(tmpZip).buffered()).use { zipOut ->
                                writeZipEntries(zipOut)
                            }
                            FileOutputStream(pfd.fileDescriptor).buffered().use { fileOut ->
                                ZxBackupCrypto.encryptFile(tmpZip, fileOut, password)
                                fileOut.flush()
                            }
                        } finally {
                            runCatching { tmpZip.delete() }
                        }
                    } else {
                        ZipOutputStream(FileOutputStream(pfd.fileDescriptor).buffered()).use { out ->
                            writeZipEntries(out)
                        }
                    }
                }
            }
        }

        private fun launcherDbFile(context: Context, forRestore: Boolean): File {
            val dbName = if (forRestore) RESTORED_DB_FILE_NAME else LauncherAppState.getIDP(context).dbFile
            return context.getDatabasePath(dbName)
        }

        private fun prefsFile(context: Context): File {
            val dir = context.cacheDir.parent
            return File(dir, "shared_prefs/$PREFS_FILE_NAME")
        }

        private fun prefsDbFile(context: Context): File {
            return context.getDatabasePath(PREFS_DB_FILE_NAME)
        }

        private fun prefsDataStoreFile(context: Context): File {
            return File(context.filesDir, "datastore/${PREFS_DATASTORE_FILE_NAME}")
        }
    }
}
