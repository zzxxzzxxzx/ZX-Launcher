package com.zzxxzzxxzx.zxlauncher.updater

import com.android.launcher3.BuildConfig
import java.util.Locale

/**
 * Safely compares GitHub release versions (e.g. `v16.2.0`, `v16.2.1-beta.1`,
 * `build-45-a1b2c3d` with title `ZX Launcher v16.2.0 /pre release (#45)`)
 * against `BuildConfig.VERSION_NAME` and `BuildConfig.VERSION_CODE` without crashing.
 */
object VersionComparator {

    private val semVerRegex = Regex("""(\d+(?:\.\d+){1,3})(?:[-_.]?([a-zA-Z0-9._-]+))?""")
    private val ciBuildTagRegex = Regex("""build[-_](\d+)""", RegexOption.IGNORE_CASE)
    private val titleBuildNumberRegex = Regex("""\(#(\d+)\)""")

    private data class ParsedVersion(
        val coreNumbers: List<Long>,
        val preReleaseTokens: List<String>,
        val isPreReleaseSuffix: Boolean,
        val ciBuildNumber: Long? = null,
    )

    /**
     * Returns `true` if the remote release is strictly newer than [currentVersion].
     */
    fun isNewerVersion(
        currentVersion: String,
        remoteTag: String,
        remoteName: String = "",
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        isRemotePreRelease: Boolean = false,
    ): Boolean {
        val cleanCurrent = normalizeRaw(currentVersion)
        val cleanRemoteTag = normalizeRaw(remoteTag)
        val cleanRemoteName = normalizeRaw(remoteName)

        if (cleanRemoteTag.isBlank() && cleanRemoteName.isBlank()) return false

        val currentBuildNum = (currentVersionCode % 10_000).toLong().takeIf { it > 0L }
        val currentParsed = parseVersion(cleanCurrent, ciBuildNumber = currentBuildNum)
        val remoteParsed = parseRemoteRelease(
            cleanTag = cleanRemoteTag,
            cleanName = cleanRemoteName,
            forcePreRelease = isRemotePreRelease,
        )

        if (currentParsed == null || remoteParsed == null) {
            return false
        }

        if (cleanCurrent.equals(cleanRemoteTag, ignoreCase = true)) {
            return currentParsed.isPreReleaseSuffix && !remoteParsed.isPreReleaseSuffix
        }

        return compareParsed(remoteParsed, currentParsed) > 0
    }

    /**
     * Compares two remote releases to pick the highest version.
     */
    fun compareRemoteReleases(
        tagA: String,
        nameA: String,
        tagB: String,
        nameB: String,
    ): Int {
        val parsedA = parseRemoteRelease(normalizeRaw(tagA), normalizeRaw(nameA))
        val parsedB = parseRemoteRelease(normalizeRaw(tagB), normalizeRaw(nameB))
        if (parsedA == null && parsedB == null) return 0
        if (parsedA == null) return -1
        if (parsedB == null) return 1
        return compareParsed(parsedA, parsedB)
    }

    private fun parseRemoteRelease(
        cleanTag: String,
        cleanName: String,
        forcePreRelease: Boolean = false,
    ): ParsedVersion? {
        val buildNum = extractCiBuildNumber(cleanTag) ?: extractCiBuildNumber(cleanName)
        val remoteCandidate = when {
            semVerRegex.containsMatchIn(cleanTag) -> cleanTag
            semVerRegex.containsMatchIn(cleanName) -> cleanName
            else -> return null
        }
        val parsed = parseVersion(remoteCandidate, ciBuildNumber = buildNum) ?: return null
        return if (forcePreRelease && !parsed.isPreReleaseSuffix) {
            parsed.copy(isPreReleaseSuffix = true)
        } else {
            parsed
        }
    }

    private fun extractCiBuildNumber(input: String): Long? {
        ciBuildTagRegex.find(input)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { return it }
        titleBuildNumberRegex.find(input)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { return it }
        return null
    }

    private fun normalizeRaw(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V").trim()
    }

    private fun parseVersion(input: String, ciBuildNumber: Long? = null): ParsedVersion? {
        if (input.isBlank()) return null

        val match = semVerRegex.find(input) ?: return null
        val core = match.groupValues[1]
            .split('.')
            .mapNotNull { it.toLongOrNull() }
        if (core.isEmpty()) return null

        val suffix = match.groupValues.getOrElse(2) { "" }.trim()
        val suffixTokens = if (suffix.isBlank()) {
            emptyList()
        } else {
            suffix.split('.', '-', '_').filter { it.isNotBlank() }
        }
        val isPre = isPreReleaseIndicator(suffixTokens) ||
            input.contains("/pre", ignoreCase = true) ||
            input.contains("pre-release", ignoreCase = true)
        return ParsedVersion(
            coreNumbers = core,
            preReleaseTokens = suffixTokens,
            isPreReleaseSuffix = isPre,
            ciBuildNumber = ciBuildNumber,
        )
    }

    private fun isPreReleaseIndicator(tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return false
        val preKeywords = setOf("alpha", "beta", "rc", "pre", "dev", "nightly", "snapshot", "canary")
        return tokens.any { token ->
            val lower = token.lowercase(Locale.ROOT)
            preKeywords.any { kw -> lower == kw || lower.startsWith(kw) }
        }
    }

    private val alphaNumChunkRegex = Regex("""(\d+|\D+)""")

    private fun compareTokenNatural(a: String, b: String): Int {
        val aParts = alphaNumChunkRegex.findAll(a).map { it.value }.toList()
        val bParts = alphaNumChunkRegex.findAll(b).map { it.value }.toList()
        val len = maxOf(aParts.size, bParts.size)
        for (i in 0 until len) {
            val ap = aParts.getOrNull(i) ?: return -1
            val bp = bParts.getOrNull(i) ?: return 1
            val an = ap.toLongOrNull()
            val bn = bp.toLongOrNull()
            val cmp = if (an != null && bn != null) {
                an.compareTo(bn)
            } else {
                ap.lowercase(Locale.ROOT).compareTo(bp.lowercase(Locale.ROOT))
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    private fun compareParsed(a: ParsedVersion, b: ParsedVersion): Int {
        val maxLen = maxOf(a.coreNumbers.size, b.coreNumbers.size)
        for (i in 0 until maxLen) {
            val av = a.coreNumbers.getOrElse(i) { 0L }
            val bv = b.coreNumbers.getOrElse(i) { 0L }
            if (av != bv) return av.compareTo(bv)
        }

        // Core numbers are equal.
        // A stable version (no pre-release suffix) is always newer than a pre-release of the same core version.
        if (a.isPreReleaseSuffix != b.isPreReleaseSuffix) {
            return if (a.isPreReleaseSuffix) -1 else 1
        }

        // If both carry CI build numbers (e.g. build-46 vs build-45 on the same semver), compare them directly.
        if (a.ciBuildNumber != null && b.ciBuildNumber != null && a.ciBuildNumber != b.ciBuildNumber) {
            return a.ciBuildNumber.compareTo(b.ciBuildNumber)
        }

        // If neither is a pre-release suffix (e.g. `16.0.6-zxlauncher` vs `16.0.6`), treat as equal
        // unless both have comparable numeric suffixes.
        if (!a.isPreReleaseSuffix && !b.isPreReleaseSuffix) {
            val aNums = a.preReleaseTokens.mapNotNull { it.toLongOrNull() }
            val bNums = b.preReleaseTokens.mapNotNull { it.toLongOrNull() }
            if (aNums.isNotEmpty() && bNums.isNotEmpty()) {
                val len = maxOf(aNums.size, bNums.size)
                for (i in 0 until len) {
                    val av = aNums.getOrElse(i) { 0L }
                    val bv = bNums.getOrElse(i) { 0L }
                    if (av != bv) return av.compareTo(bv)
                }
            }
            return 0
        }

        // Both have pre-release suffixes: compare token by token naturally (e.g. rc10 > rc2).
        val tokenLen = maxOf(a.preReleaseTokens.size, b.preReleaseTokens.size)
        for (i in 0 until tokenLen) {
            val at = a.preReleaseTokens.getOrNull(i) ?: return -1
            val bt = b.preReleaseTokens.getOrNull(i) ?: return 1

            val cmp = compareTokenNatural(at, bt)
            if (cmp != 0) return cmp
        }
        return 0
    }
}
