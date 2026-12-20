package com.zzxxzzxxzx.zxlauncher.updater

import androidx.annotation.Keep
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Analyzes GitHub release metadata to classify update importance,
 * format release timestamps, and structure Markdown release notes
 * into Added / Improved / Fixed sections.
 */
@Keep
object ReleaseNotesParser {

    private val preReleaseWordRegex = Regex(
        """(?i)(?:pre-release|prerelease|/pre|build-\d+|\b(?:alpha|beta|rc\d*|pre|preview|canary|nightly|dev)\b)""",
    )
    private val boldRegex = Regex("""\*\*(.+?)\*\*""")
    private val underlineBoldRegex = Regex("""__(.+?)__""")
    private val markdownLinkRegex = Regex("""\[(.+?)]\(.+?\)""")

    private val criticalKeywords = listOf(
        "hotfix",
        "critical",
        "security",
        "urgent",
        "crash",
        "bugfix",
        "bug fix",
        "cve",
        "แก้ไขบั๊กสำคัญ",
        "ความปลอดภัย",
    )

    fun detectImportance(release: ReleaseInfo): UpdateImportance {
        val tagAndName = "${release.tagName} ${release.name}"
        if (release.isPreRelease || preReleaseWordRegex.containsMatchIn(tagAndName)) {
            return UpdateImportance.PRE_RELEASE
        }

        val combined = "$tagAndName ${release.body}".lowercase(Locale.ROOT)
        if (criticalKeywords.any { combined.contains(it) }) {
            return UpdateImportance.CRITICAL_FIX
        }

        val parsed = parse(release.body)
        if (parsed.fixed.isNotEmpty() && parsed.added.isEmpty() && parsed.improved.isEmpty()) {
            return UpdateImportance.CRITICAL_FIX
        }

        return UpdateImportance.RECOMMENDED
    }

    fun parse(rawBody: String): ParsedReleaseNotes {
        if (rawBody.isBlank()) return ParsedReleaseNotes()

        val added = mutableListOf<String>()
        val improved = mutableListOf<String>()
        val fixed = mutableListOf<String>()
        val other = mutableListOf<String>()

        var currentBucket: MutableList<String> = other

        rawBody.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed == "---" || trimmed == "***") {
                return@forEach
            }

            if (trimmed.startsWith("#")) {
                val heading = trimmed.trimStart('#').trim().lowercase(Locale.ROOT)
                currentBucket = when {
                    heading.contains("added") || heading.contains("new") || heading.contains("ฟีเจอร์ใหม่") || heading.contains("เพิ่ม") -> added
                    heading.contains("improved") || heading.contains("changed") || heading.contains("enhanced") || heading.contains("updated") || heading.contains("ปรับปรุง") -> improved
                    heading.contains("fixed") || heading.contains("bug") || heading.contains("hotfix") || heading.contains("แก้ไข") -> fixed
                    else -> other
                }
                return@forEach
            }

            val cleaned = cleanMarkdownBullet(trimmed)
            if (cleaned.isNotEmpty()) {
                currentBucket.add(cleaned)
            }
        }

        return ParsedReleaseNotes(
            added = added,
            improved = improved,
            fixed = fixed,
            other = other,
        )
    }

    fun formatPublishedDate(isoString: String): String {
        val trimmed = isoString.trim()
        if (trimmed.isEmpty()) return ""
        return runCatching {
            val instant = Instant.parse(trimmed)
            val localDate = instant.atZone(ZoneId.systemDefault()).toLocalDate()
            val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(Locale.getDefault())
            localDate.format(formatter)
        }.getOrElse {
            trimmed.substringBefore("T").take(10)
        }
    }

    private fun cleanMarkdownBullet(line: String): String {
        var text = line
            .removePrefix("- ")
            .removePrefix("* ")
            .removePrefix("• ")
            .trim()
        text = boldRegex.replace(text, "$1")
        text = underlineBoldRegex.replace(text, "$1")
        text = text.replace("`", "")
        text = markdownLinkRegex.replace(text, "$1")
        return text.trim()
    }
}
