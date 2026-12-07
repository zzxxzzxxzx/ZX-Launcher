package com.zzxxzzxxzx.zxlauncher.updater

/**
 * Safely compares GitHub release versions (e.g. `v16.1.0`, `v16.0.6-zxlauncher`,
 * `v16.0.7-beta.1`, `build-15-20250401`) against `BuildConfig.VERSION_NAME` without crashing.
 */
object VersionComparator {

    private val semVerRegex = Regex("""(\d+(?:\.\d+){1,3})(?:[-_.]?([a-zA-Z0-9._-]+))?""")
    private val numberTokenRegex = Regex("""\d+""")

    private data class ParsedVersion(
        val coreNumbers: List<Long>,
        val preReleaseTokens: List<String>,
        val isPreReleaseSuffix: Boolean,
    )

    /**
     * Returns `true` if the remote release is strictly newer than [currentVersion].
     */
    fun isNewerVersion(
        currentVersion: String,
        remoteTag: String,
        remoteName: String = "",
    ): Boolean {
        val cleanCurrent = normalizeRaw(currentVersion)
        val cleanRemoteTag = normalizeRaw(remoteTag)
        val cleanRemoteName = normalizeRaw(remoteName)

        if (cleanRemoteTag.isBlank() && cleanRemoteName.isBlank()) return false
        if (cleanCurrent.equals(cleanRemoteTag, ignoreCase = true)) return false

        val currentParsed = parseVersion(cleanCurrent)
        val remoteCandidate = when {
            semVerRegex.containsMatchIn(cleanRemoteTag) -> cleanRemoteTag
            semVerRegex.containsMatchIn(cleanRemoteName) -> cleanRemoteName
            else -> cleanRemoteTag.ifBlank { cleanRemoteName }
        }
        val remoteParsed = parseVersion(remoteCandidate)

        if (currentParsed == null || remoteParsed == null) {
            return cleanRemoteTag.isNotBlank() && !cleanRemoteTag.equals(cleanCurrent, ignoreCase = true)
        }

        return compareParsed(remoteParsed, currentParsed) > 0
    }

    private fun normalizeRaw(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V").trim()
    }

    private fun parseVersion(input: String): ParsedVersion? {
        if (input.isBlank()) return null

        val match = semVerRegex.find(input)
        if (match != null) {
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
            val isPre = isPreReleaseIndicator(suffixTokens)
            return ParsedVersion(
                coreNumbers = core,
                preReleaseTokens = suffixTokens,
                isPreReleaseSuffix = isPre,
            )
        }

        val fallbackNumbers = numberTokenRegex.findAll(input)
            .mapNotNull { it.value.toLongOrNull() }
            .take(4)
            .toList()
        if (fallbackNumbers.isEmpty()) return null

        return ParsedVersion(
            coreNumbers = fallbackNumbers,
            preReleaseTokens = emptyList(),
            isPreReleaseSuffix = false,
        )
    }

    private fun isPreReleaseIndicator(tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return false
        val preKeywords = setOf("alpha", "beta", "rc", "pre", "dev", "nightly", "snapshot", "canary")
        return tokens.any { token ->
            val lower = token.lowercase()
            preKeywords.any { kw -> lower == kw || lower.startsWith(kw) }
        }
    }

    private fun compareParsed(a: ParsedVersion, b: ParsedVersion): Int {
        val maxLen = maxOf(a.coreNumbers.size, b.coreNumbers.size)
        for (i in 0 until maxLen) {
            val av = a.coreNumbers.getOrElse(i) { 0L }
            val bv = b.coreNumbers.getOrElse(i) { 0L }
            if (av != bv) return av.compareTo(bv)
        }

        // Core numbers are equal.
        // A stable version (no pre-release suffix) is newer than a pre-release of the same core version.
        if (a.isPreReleaseSuffix != b.isPreReleaseSuffix) {
            return if (a.isPreReleaseSuffix) -1 else 1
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

        // Both have pre-release suffixes: compare token by token.
        val tokenLen = maxOf(a.preReleaseTokens.size, b.preReleaseTokens.size)
        for (i in 0 until tokenLen) {
            val at = a.preReleaseTokens.getOrNull(i) ?: return -1
            val bt = b.preReleaseTokens.getOrNull(i) ?: return 1

            val an = at.toLongOrNull()
            val bn = bt.toLongOrNull()
            val cmp = when {
                an != null && bn != null -> an.compareTo(bn)
                else -> at.lowercase().compareTo(bt.lowercase())
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}
