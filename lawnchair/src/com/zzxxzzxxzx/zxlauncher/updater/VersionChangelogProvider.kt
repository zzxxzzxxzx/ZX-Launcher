package com.zzxxzzxxzx.zxlauncher.updater

import android.content.Context
import androidx.annotation.Keep
import com.android.launcher3.BuildConfig
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Keep
data class ChangelogSections(
    val added: List<String> = emptyList(),
    val improved: List<String> = emptyList(),
    val fixed: List<String> = emptyList(),
    val removed: List<String> = emptyList(),
    val other: List<String> = emptyList(),
) {
    val hasStructuredSections: Boolean
        get() = added.isNotEmpty() || improved.isNotEmpty() || fixed.isNotEmpty() || removed.isNotEmpty()

    val isEmpty: Boolean
        get() = !hasStructuredSections && other.isEmpty()
}

@Keep
data class VersionChangelogEntry(
    val version: String,
    val releaseDate: String = "",
    val sections: ChangelogSections = ChangelogSections(),
    val isFallback: Boolean = false,
)

/**
 * Offline-first provider for the current version's changelog shown in the About screen.
 *
 * Resolution order:
 * 1. For Thai locale (`th`), returns curated Thai release notes when matching the target version.
 * 2. Otherwise parses `assets/CHANGELOG.md` for an exact or core-semver match.
 * 3. If no entry matches [targetVersion], falls back gracefully to the latest available entry
 *    (localized when available) with [VersionChangelogEntry.isFallback] set to `true`.
 */
@Keep
object VersionChangelogProvider {

    private const val ASSET_CHANGELOG_PATH = "CHANGELOG.md"

    private val versionHeadingRegex = Regex("""^##\s+\[([^\]]+)](?:\s*-\s*(\S+))?""")
    private val semVerCoreRegex = Regex("""(\d+(?:\.\d+){1,3})""")

    @Volatile
    private var cachedAssetEntries: List<VersionChangelogEntry>? = null

    fun getChangelogForVersion(
        context: Context,
        targetVersion: String = BuildConfig.VERSION_DISPLAY_NAME.ifBlank { BuildConfig.VERSION_NAME },
        locale: Locale = Locale.getDefault(),
    ): VersionChangelogEntry {
        val normalizedTarget = normalizeVersion(targetVersion)
        val isThai = locale.language.equals("th", ignoreCase = true)

        if (isThai) {
            findMatchingEntry(thaiCuratedEntries, normalizedTarget)?.let { return it }
        }

        val assetEntries = loadAssetEntries(context)
        findMatchingEntry(assetEntries, normalizedTarget)?.let { return it }

        if (!isThai) {
            findMatchingEntry(englishFallbackEntries, normalizedTarget)?.let { return it }
        }

        // Graceful fallback to the latest available entry so the dialog is never empty
        val fallback = when {
            isThai && thaiCuratedEntries.isNotEmpty() -> thaiCuratedEntries.first()
            assetEntries.isNotEmpty() -> assetEntries.first()
            else -> englishFallbackEntries.first()
        }
        return fallback.copy(isFallback = true)
    }

    fun formatReleaseDate(
        isoDate: String,
        locale: Locale = Locale.getDefault(),
    ): String {
        val trimmed = isoDate.trim()
        if (trimmed.isEmpty()) return ""
        return runCatching {
            val localDate = LocalDate.parse(trimmed.take(10))
            val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(locale)
            localDate.format(formatter)
        }.getOrElse {
            trimmed
        }
    }

    private fun loadAssetEntries(context: Context): List<VersionChangelogEntry> {
        cachedAssetEntries?.let { return it }
        val parsed = runCatching {
            context.assets.open(ASSET_CHANGELOG_PATH).bufferedReader(Charsets.UTF_8).use { reader ->
                parseChangelogMarkdown(reader.readText())
            }
        }.getOrDefault(emptyList())

        if (parsed.isNotEmpty()) {
            cachedAssetEntries = parsed
        }
        return parsed
    }

    private fun findMatchingEntry(
        entries: List<VersionChangelogEntry>,
        normalizedTarget: String,
    ): VersionChangelogEntry? {
        if (entries.isEmpty() || normalizedTarget.isBlank()) return null

        // 1. Exact version match (case-insensitive)
        entries.firstOrNull { entry ->
            normalizeVersion(entry.version).equals(normalizedTarget, ignoreCase = true)
        }?.let { return it }

        // 2. Core SemVer match (e.g. `16.4.3-pre` matches `16.4.3`)
        val targetCore = extractCoreSemVer(normalizedTarget) ?: return null
        return entries.firstOrNull { entry ->
            val entryCore = extractCoreSemVer(normalizeVersion(entry.version))
            entryCore != null && entryCore.equals(targetCore, ignoreCase = true)
        }
    }

    private fun normalizeVersion(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V").trim()
    }

    private fun extractCoreSemVer(version: String): String? {
        return semVerCoreRegex.find(version)?.groupValues?.getOrNull(1)
    }

    internal fun parseChangelogMarkdown(markdown: String): List<VersionChangelogEntry> {
        if (markdown.isBlank()) return emptyList()

        val entries = mutableListOf<VersionChangelogEntry>()
        var currentVersion: String? = null
        var currentDate = ""
        val bodyLines = mutableListOf<String>()

        fun flushCurrent() {
            val ver = currentVersion ?: return
            val sections = parseVersionBody(bodyLines)
            if (!sections.isEmpty) {
                entries.add(
                    VersionChangelogEntry(
                        version = ver,
                        releaseDate = currentDate,
                        sections = sections,
                        isFallback = false,
                    ),
                )
            }
            bodyLines.clear()
        }

        markdown.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val match = versionHeadingRegex.find(trimmed)
            if (match != null) {
                flushCurrent()
                currentVersion = match.groupValues[1].trim()
                currentDate = match.groupValues.getOrElse(2) { "" }.trim()
            } else if (currentVersion != null) {
                bodyLines.add(line)
            }
        }
        flushCurrent()

        return entries
    }

    private fun parseVersionBody(lines: List<String>): ChangelogSections {
        val added = mutableListOf<String>()
        val improved = mutableListOf<String>()
        val fixed = mutableListOf<String>()
        val removed = mutableListOf<String>()
        val other = mutableListOf<String>()

        var currentBucket: MutableList<String> = other

        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed == "---" || trimmed == "***") {
                return@forEach
            }

            if (trimmed.startsWith("###")) {
                val heading = trimmed.trimStart('#').trim().lowercase(Locale.ROOT)
                currentBucket = when {
                    heading.contains("added") || heading.contains("new") -> added
                    heading.contains("improved") || heading.contains("changed") || heading.contains("updated") -> improved
                    heading.contains("fixed") || heading.contains("bug") -> fixed
                    heading.contains("removed") || heading.contains("deprecated") -> removed
                    else -> other
                }
                return@forEach
            }

            val cleaned = cleanMarkdownItem(trimmed)
            if (cleaned.isNotEmpty()) {
                // Skip parent-only heading bullets ending with ":" when followed by detailed sub-bullets,
                // or keep them cleanly formatted as standalone points.
                currentBucket.add(cleaned)
            }
        }

        return ChangelogSections(
            added = added,
            improved = improved,
            fixed = fixed,
            removed = removed,
            other = other,
        )
    }

    private fun cleanMarkdownItem(line: String): String {
        var text = line
            .removePrefix("- ")
            .removePrefix("* ")
            .removePrefix("• ")
            .trim()
        text = text.replace(Regex("""\*\*(.+?)\*\*"""), "$1")
        text = text.replace(Regex("""__(.+?)__"""), "$1")
        text = text.replace(Regex("""\*(.+?)\*"""), "$1")
        text = text.replace("`", "")
        text = text.replace(Regex("""\[(.+?)]\(.+?\)"""), "$1")
        return text.trim().removeSuffix(":").trim()
    }

    private val thaiCuratedEntries: List<VersionChangelogEntry> = listOf(
        VersionChangelogEntry(
            version = "16.4.6",
            releaseDate = "2026-12-11",
            sections = ChangelogSections(
                added = listOf(
                    "เพิ่มชุดปุ่มลัดแถบแจ้งเตือน (Quick Settings Tiles) 4 ปุ่มที่เรียกใช้ได้จากทุกแอป: เปิดจอค้างไว้ (Caffeine), โหมดโฟกัส, แผงเก็บข้อความและโน้ตด่วน และเร่งความเร็วเครื่อง (อ่าน RAM คงเหลือแบบ On-Demand ไม่กินแบตเบื้องหลัง)",
                    "เพิ่มหน้าตั้งค่า ปุ่มลัดแถบแจ้งเตือน ในหมวดเครื่องมือและสุขภาพดิจิทัล พร้อมปุ่มเพิ่มอัตโนมัติบน Android 13+, ตัวเลือกช่วงเวลากดวนของ Caffeine และสวิตช์ปิดอัตโนมัติเมื่อหน้าจอดับ",
                ),
            ),
        ),
        VersionChangelogEntry(
            version = "16.4.5",
            releaseDate = "2026-12-11",
            sections = ChangelogSections(
                fixed = listOf(
                    "ลดอาการจอกระพริบบนหน้าจอหลัก: ปรับ Edge Sidebar Handle ให้เฟดแบบนุ่มนวลด้วย Hardware Layer, ลดการรีเลย์เอาต์ DragLayer ซ้ำซ้อน, แก้อาการแถบค้นหา Compose วูบ 1 เฟรมตอนแนบหน้าต่าง และป้องกันการหารด้วยศูนย์ใน ScrimView",
                    "แก้ปัญหาแถบ Custom Tabs ด้านล่างทับซ้อนรายการแอปใน App Drawer: แยกขอบเขตล่างของรายการแอปและแถบเลื่อนด่วน (Fast Scroller) ให้หยุดอยู่เหนือแถบแท็บอย่างสะอาดตา (ห่าง 8dp) รองรับ WindowInsets ปุ่มนำทาง/แถบ Gesture โดยยังคงตำแหน่งด้านบน (Top) ไว้เหมือนเดิม",
                ),
            ),
        ),
        VersionChangelogEntry(
            version = "16.4.4",
            releaseDate = "2026-12-10",
            sections = ChangelogSections(
                added = listOf(
                    "ระบบ Floating Pill Dock และ Multi-Page Dock (1–3 หน้า) พร้อมสวิตช์สลับโหมดดั้งเดิม/ลอยตัวในหมวดหน้าจอหลัก ปรับความโปร่งแสง (0%–100%) และความโค้งมุมแคปซูล (16dp–36dp) ได้อิสระ",
                    "รองรับการคำนวณระยะขอบล่างของ Workspace และ Page Indicator อัตโนมัติ, กรองแอปจาก Hidden Space แบบไม่ลบข้อมูล, ผ่านระบบล็อกแอปด้วยไบโอเมตริกซ์, เมนูกดค้างเปลี่ยน/สลับ/ลบ/ล็อกแอป และสำรองร่วมกับไฟล์ .zxbackup และ Layout Profiles",
                ),
                improved = listOf(
                    "อัปเกรดแอนิเมชัน Edge Sidebar เป็น Velocity-Aware Spring Slide พร้อม Staggered Entrance ของไอคอนและเครื่องมือด่วน รวมถึง Haptic Feedback และ Micro-Interaction ของแถบดึงขอบจอ",
                    "จัดลำดับ Z-Index ให้ Edge Glow อยู่ด้านหลังแถบดึงขอบจออย่างกลมกลืน รองรับ Smart Battery Saver (ลดเป็น Simple Fade) และหยุดแอนิเมชันทันทีเมื่อจอดับหรือออกจาก Launcher",
                ),
            ),
        ),
        VersionChangelogEntry(
            version = "16.4.3",
            releaseDate = "2026-12-10",
            sections = ChangelogSections(
                improved = listOf(
                    "ปรับมาตรฐานไอคอนแบบวงกลม Material 3 Tonal Icon Container (40dp) ครบทุกหน้าการตั้งค่า พร้อมจัดแนวรายการให้เป็นระเบียบเท่ากันทั้งหมด",
                    "เพิ่มไอคอนสื่อความหมายสไตล์ Material Rounded ให้ทุกรายการทั้งในหน้าการตั้งค่าหลักและหน้าย่อยทั้งหมด",
                    "ปรับแต่งแสงขอบจอให้กระชับและลื่นไหลยิ่งขึ้น โดยคง 3 รูปแบบหลัก ได้แก่ Ambient Bloom, Aurora Sweep และ Ripple Pulse พร้อมระบบป้องกันแอปเด้งเมื่อใช้ค่าที่บันทึกไว้เดิม",
                    "อัปเดตโค้ดฐานและระบบ Quickstep ให้ทันสมัยตาม Lawnchair 16-dev ล่าสุด",
                ),
                removed = listOf(
                    "นำการปรับตารางแนวนอนแบบกำหนดเองและแถบนำทางด้านข้างออก เพื่อคืนค่าการหมุนหน้าจอมาตรฐานของ Lawnchair 16",
                    "นำฟีเจอร์ Circle to Search / ผู้ช่วยดิจิทัลและการตั้งค่าที่เกี่ยวข้องออก",
                    "นำระบบเบลอพื้นหลังและปรับความคมชัดตัวอักษรแบบกำหนดเองออก เพื่อให้หน้าจอหลักและลิ้นชักแอปแสดงผลตามมาตรฐานของระบบ",
                ),
            ),
        ),
        VersionChangelogEntry(
            version = "16.4.2",
            releaseDate = "2026-12-10",
            sections = ChangelogSections(
                added = listOf(
                    "ระบบออกแบบ Material Design 3 แบบรวมศูนย์ พร้อมรองรับการแสดงผลแบบ Edge-to-Edge และจัดกึ่งกลางบนหน้าจอแนวนอนหรือแท็บเล็ต",
                ),
                improved = listOf(
                    "ยกเครื่องหน้าตา UI ทุกหน้าการตั้งค่าให้เป็น Material 3 (Material You) เต็มรูปแบบ 100% ยึดสีตามธีมระบบทั้งหมด",
                    "ปรับปรุงหน้าตั้งค่าหลัก, ระบบค้นหาการตั้งค่า, หน้าเกี่ยวกับ, ตัวเลือกธีม/สีเน้น และหน้าต่างป๊อปอัปทั้งหมดให้สวยงามและใช้งานง่ายขึ้น",
                ),
            ),
        ),
        VersionChangelogEntry(
            version = "16.4.1",
            releaseDate = "2026-12-10",
            sections = ChangelogSections(
                added = listOf(
                    "เพิ่มรูปแบบแสงขอบจอใหม่ 2 รูปแบบ ได้แก่ แสงมุมจอสี่ทิศ และคลื่นแสงหายใจข้างจอ",
                ),
                improved = listOf(
                    "ปรับปรุงหน้าตัวอย่างสดในหน้าตั้งค่าแสงขอบจอให้รองรับทุกรูปแบบสี พร้อมคำอธิบายภาษาไทยและภาษาอังกฤษครบถ้วน",
                ),
            ),
        ),
        VersionChangelogEntry(
            version = "16.4.0",
            releaseDate = "2026-12-10",
            sections = ChangelogSections(
                added = listOf(
                    "ระบบตรวจสอบลายเซ็นและความสมบูรณ์ของไฟล์ APK (SHA-256) ก่อนติดตั้งในตัวอัปเดตแอป พร้อมป้ายระดับความสำคัญของการอัปเดต",
                    "เครื่องมือตรวจสอบสิทธิ์และความเป็นส่วนตัวสำหรับสแกนแอปที่เข้าถึงตำแหน่ง กล้อง ไมโครโฟน รายชื่อติดต่อ และการติดตั้งแอปภายนอก",
                    "ทางลัดเว็บแอปและการปักหมุดหน้าเว็บลงหน้าจอหลักหรือจัดกลุ่มในแท็บลิ้นชักแอป",
                ),
                improved = listOf(
                    "ปรับปรุงแอนิเมชันแสงขอบจอให้เริ่มต้นและจางหายได้อย่างนุ่มนวลยิ่งขึ้น",
                    "ปรับปรุงการรองรับ TalkBack, โหมดคอนทราสต์สูง และการปรับขนาดตัวอักษรทั่วทั้งแอป",
                ),
                removed = listOf(
                    "นำโหมดขยายโฟลเดอร์ 2x2 / 3x3 ออก เพื่อให้หน้าจอหลักเรียบง่ายและเสถียรยิ่งขึ้น",
                ),
            ),
        ),
    )

    private val englishFallbackEntries: List<VersionChangelogEntry> = listOf(
        VersionChangelogEntry(
            version = "16.4.5",
            releaseDate = "2026-12-11",
            sections = ChangelogSections(
                fixed = listOf(
                    "Reduced Home Screen flicker by smoothing Edge Sidebar Handle transitions with hardware-accelerated alpha fades, removing redundant DragLayer relayouts, fixing 1-frame Compose Search Bar flashes, and guarding ScrimView/FullScreenOverlayView.",
                    "Separated App Drawer RecyclerView and Fast Scroller bounds cleanly above the bottom Custom Tab Bar (8dp gap) with proper navigation bar WindowInsets while preserving Top placement.",
                ),
            ),
        ),
        VersionChangelogEntry(
            version = "16.4.4",
            releaseDate = "2026-12-10",
            sections = ChangelogSections(
                added = listOf(
                    "Floating Pill Dock & Multi-Page Dock (1–3 pages) with Classic/Floating mode switch, opacity (0%–100%), corner radius (16dp–36dp), and live preview.",
                    "Automatic Workspace bottom padding & Page Indicator offset, Biometric App Lock, non-destructive Hidden Space filtering, long-press Replace/Swap/Lock/Remove actions honoring Home Layout Lock, and .zxbackup / Layout Profiles support.",
                ),
                improved = listOf(
                    "Upgraded Edge Sidebar with velocity-aware spring slide, staggered icon & quick-tool entrance, proportional drag micro-interaction, and Haptic Feedback.",
                    "Fixed Edge Glow Z-Index behind the Edge Handle, added Smart Battery Saver Simple Fade mode, and immediate animation stop on ACTION_SCREEN_OFF / ON_PAUSE.",
                ),
            ),
        ),
        VersionChangelogEntry(
            version = "16.4.3",
            releaseDate = "2026-12-10",
            sections = ChangelogSections(
                improved = listOf(
                    "Unified 40dp Material 3 Tonal Icon Containers across every settings screen with consistent 72dp content alignment.",
                    "Added semantic Material Rounded icons to every preference row across all main and sub-settings screens.",
                    "Streamlined Edge Glow to 3 core styles (Ambient Bloom, Aurora Sweep, and Ripple Pulse) with safe fallback handling.",
                    "Synced latest Lawnchair 16-dev Quickstep and compatibility updates.",
                ),
                removed = listOf(
                    "Removed custom landscape grid overrides and landscape navigation rail to restore standard rotation behavior.",
                    "Removed Circle to Search / Digital Assistant actions and related settings.",
                    "Removed custom background blur and contrast overrides to use standard rendering.",
                ),
            ),
        ),
    )
}
