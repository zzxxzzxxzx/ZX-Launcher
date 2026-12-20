package com.zzxxzzxxzx.zxlauncher.backup

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.Keep
import app.lawnchair.backup.LawnchairBackup
import com.android.launcher3.LauncherAppState
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Keep
object LayoutProfileManager {

    private const val PROFILES_DIR_NAME = "zx_layout_profiles"
    private const val REGISTRY_FILE_NAME = "profiles_registry.json"

    private const val PROFILE_BACKUP_CONTENTS =
        LawnchairBackup.INCLUDE_LAYOUT_AND_SETTINGS or
            LawnchairBackup.INCLUDE_DRAWER_TABS or
            LawnchairBackup.INCLUDE_APP_LOCK

    private val registryMutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private fun profilesDir(context: Context): File {
        return File(context.applicationContext.filesDir, PROFILES_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun registryFile(context: Context): File {
        return File(profilesDir(context), REGISTRY_FILE_NAME)
    }

    private fun profileFile(context: Context, fileName: String): File? {
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) {
            return null
        }
        val dir = profilesDir(context).canonicalFile
        val candidate = File(dir, fileName).canonicalFile
        return candidate.takeIf { it.parentFile == dir }
    }

    private fun loadRegistryUnlocked(context: Context): LayoutProfileRegistry {
        val file = registryFile(context)
        if (!file.exists()) {
            return LayoutProfileRegistry()
        }
        val parsed = runCatching {
            json.decodeFromString<LayoutProfileRegistry>(file.readText(Charsets.UTF_8))
        }.getOrDefault(LayoutProfileRegistry())

        val validProfiles = parsed.profiles
            .filter { profileFile(context, it.fileName)?.exists() == true }
            .sortedByDescending { it.updatedAtMillis }

        val activeId = parsed.activeProfileId?.takeIf { id ->
            validProfiles.any { it.id == id }
        }

        return LayoutProfileRegistry(
            activeProfileId = activeId,
            profiles = validProfiles,
        )
    }

    private fun saveRegistryUnlocked(context: Context, registry: LayoutProfileRegistry) {
        val file = registryFile(context)
        file.parentFile?.mkdirs()
        val tmpFile = File(file.parentFile, "$REGISTRY_FILE_NAME.tmp")
        tmpFile.writeText(json.encodeToString(registry), Charsets.UTF_8)
        if (!tmpFile.renameTo(file)) {
            file.writeText(json.encodeToString(registry), Charsets.UTF_8)
            tmpFile.delete()
        }
    }

    suspend fun loadRegistry(context: Context): LayoutProfileRegistry =
        withContext(Dispatchers.IO) {
            registryMutex.withLock {
                loadRegistryUnlocked(context)
            }
        }

    suspend fun saveCurrentLayoutAsProfile(
        context: Context,
        rawName: String,
    ): LayoutProfile = withContext(Dispatchers.IO) {
        val trimmedName = rawName.trim()
        require(trimmedName.isNotEmpty()) { "Profile name must not be blank" }

        val id = UUID.randomUUID().toString()
        val fileName = "profile_$id.${LawnchairBackup.FILE_EXTENSION}"
        val targetFile = profileFile(context, fileName)
            ?: throw IllegalStateException("Invalid profile file name")
        targetFile.parentFile?.mkdirs()

        val placeholderBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            LawnchairBackup.create(
                context = context,
                contents = PROFILE_BACKUP_CONTENTS,
                screenshotBitmap = placeholderBitmap,
                fileUri = Uri.fromFile(targetFile),
                includeSensitiveData = false,
                layoutProfileOnly = true,
            )
        } catch (t: Throwable) {
            runCatching { targetFile.delete() }
            throw t
        } finally {
            placeholderBitmap.recycle()
        }

        val now = System.currentTimeMillis()
        val idp = LauncherAppState.getIDP(context)
        val profile = LayoutProfile(
            id = id,
            name = trimmedName,
            createdAtMillis = now,
            updatedAtMillis = now,
            gridColumns = idp.numColumns,
            gridRows = idp.numRows,
            fileName = fileName,
        )

        registryMutex.withLock {
            val current = loadRegistryUnlocked(context)
            val updated = current.copy(
                activeProfileId = profile.id,
                profiles = listOf(profile) + current.profiles,
            )
            saveRegistryUnlocked(context, updated)
        }
        profile
    }

    suspend fun switchProfile(
        context: Context,
        profileId: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val targetFile: File
        val registry: LayoutProfileRegistry
        registryMutex.withLock {
            registry = loadRegistryUnlocked(context)
            val profile = registry.profiles.firstOrNull { it.id == profileId } ?: return@withContext false
            val resolved = profileFile(context, profile.fileName) ?: return@withContext false
            if (!resolved.exists()) return@withContext false
            targetFile = resolved
        }

        val backup = LawnchairBackup(context, Uri.fromFile(targetFile))
        backup.readInfoAndPreview()
        backup.restore(PROFILE_BACKUP_CONTENTS, layoutProfileOnly = true)

        registryMutex.withLock {
            val latest = loadRegistryUnlocked(context)
            saveRegistryUnlocked(context, latest.copy(activeProfileId = profileId))
        }
        true
    }

    suspend fun renameProfile(
        context: Context,
        profileId: String,
        newRawName: String,
    ): LayoutProfileRegistry = withContext(Dispatchers.IO) {
        val trimmedName = newRawName.trim()
        registryMutex.withLock {
            val current = loadRegistryUnlocked(context)
            if (trimmedName.isEmpty()) return@withLock current

            val updatedProfiles = current.profiles.map { profile ->
                if (profile.id == profileId) {
                    profile.copy(
                        name = trimmedName,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                } else {
                    profile
                }
            }
            val updated = current.copy(profiles = updatedProfiles)
            saveRegistryUnlocked(context, updated)
            updated
        }
    }

    suspend fun deleteProfile(
        context: Context,
        profileId: String,
    ): LayoutProfileRegistry = withContext(Dispatchers.IO) {
        registryMutex.withLock {
            val current = loadRegistryUnlocked(context)
            val target = current.profiles.firstOrNull { it.id == profileId }
            if (target != null) {
                profileFile(context, target.fileName)?.delete()
            }
            val remaining = current.profiles.filterNot { it.id == profileId }
            val newActiveId = if (current.activeProfileId == profileId) null else current.activeProfileId
            val updated = current.copy(
                activeProfileId = newActiveId,
                profiles = remaining,
            )
            saveRegistryUnlocked(context, updated)
            updated
        }
    }
}
