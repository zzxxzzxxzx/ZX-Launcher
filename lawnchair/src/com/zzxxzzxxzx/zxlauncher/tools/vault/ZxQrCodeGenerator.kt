package com.zzxxzzxxzx.zxlauncher.tools.vault

import androidx.annotation.Keep

/**
 * Lightweight, zero-dependency ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level L,
 * Versions 1..10 supporting up to 271 UTF-8 bytes) for instant offline QR sharing in ZX Launcher.
 */
@Keep
object ZxQrCodeGenerator {

    @Keep
    data class QrMatrix(
        val size: Int,
        val modules: BooleanArray,
    ) {
        fun get(x: Int, y: Int): Boolean = modules[y * size + x]
    }

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val group1Blocks: Int,
        val group1DataCodewords: Int,
        val group2Blocks: Int,
        val group2DataCodewords: Int,
        val alignmentCenters: IntArray,
    ) {
        val totalDataCodewords: Int
            get() = group1Blocks * group1DataCodewords + group2Blocks * group2DataCodewords
    }

    // Standard ISO/IEC 18004 EC Level L specifications for Versions 1..14
    private val VERSION_SPECS = arrayOf(
        VersionSpec(1, 26, 7, 1, 19, 0, 0, intArrayOf()),
        VersionSpec(2, 44, 10, 1, 34, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 70, 15, 1, 55, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 100, 20, 1, 80, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 134, 26, 1, 108, 0, 0, intArrayOf(6, 30)),
        VersionSpec(6, 172, 18, 2, 68, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 196, 20, 2, 78, 0, 0, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 24, 2, 97, 0, 0, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 30, 2, 116, 0, 0, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 18, 2, 68, 2, 69, intArrayOf(6, 28, 50)),
        VersionSpec(11, 404, 20, 4, 81, 0, 0, intArrayOf(6, 30, 54)),
        VersionSpec(12, 466, 24, 2, 92, 2, 93, intArrayOf(6, 32, 58)),
        VersionSpec(13, 532, 26, 4, 107, 0, 0, intArrayOf(6, 34, 62)),
        VersionSpec(14, 581, 30, 3, 115, 1, 116, intArrayOf(6, 26, 46, 66)),
    )

    const val MAX_UTF8_BYTES = 458

    fun encode(text: String): QrMatrix? {
        val payload = text.toByteArray(Charsets.UTF_8)
        if (payload.isEmpty() || payload.size > MAX_UTF8_BYTES) return null

        val spec = selectVersion(payload.size) ?: return null
        val dataCodewords = buildDataCodewords(payload, spec)
        val finalCodewords = interleaveWithReedSolomon(dataCodewords, spec)

        val size = spec.version * 4 + 17
        val baseModules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        drawFunctionPatterns(size, spec, baseModules, isFunction)
        placeDataBits(size, finalCodewords, baseModules, isFunction)

        // Evaluate all 8 standard masks and pick the lowest penalty score
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules = baseModules
        for (mask in 0..7) {
            val candidate = baseModules.copyOf()
            applyMask(size, mask, candidate, isFunction)
            drawFormatBits(size, mask, candidate, isFunction)
            val penalty = computePenalty(size, candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }
        // Format bits already drawn on bestModules for bestMask
        @Suppress("UNUSED_VARIABLE")
        val chosen = bestMask
        return QrMatrix(size = size, modules = bestModules)
    }

    private fun selectVersion(byteCount: Int): VersionSpec? {
        for (spec in VERSION_SPECS) {
            val countBits = if (spec.version <= 9) 8 else 16
            val neededBits = 4 + countBits + byteCount * 8
            if (neededBits <= spec.totalDataCodewords * 8) {
                return spec
            }
        }
        return null
    }

    private fun buildDataCodewords(payload: ByteArray, spec: VersionSpec): ByteArray {
        val totalBits = spec.totalDataCodewords * 8
        val bits = ArrayList<Boolean>(totalBits)

        fun appendBits(value: Int, bitCount: Int) {
            for (i in (bitCount - 1) downTo 0) {
                bits.add(((value ushr i) and 1) != 0)
            }
        }

        // Mode indicator: Byte mode = 0100
        appendBits(0b0100, 4)
        // Character count indicator
        val countBits = if (spec.version <= 9) 8 else 16
        appendBits(payload.size, countBits)
        // Payload bytes
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        // Terminator (up to 4 zero bits)
        val terminatorLen = minOf(4, totalBits - bits.size)
        repeat(terminatorLen) { bits.add(false) }
        // Pad to byte boundary
        while (bits.size % 8 != 0) {
            bits.add(false)
        }
        // Pad codewords alternating 0xEC and 0x11
        var padToggle = false
        while (bits.size < totalBits) {
            appendBits(if (padToggle) 0x11 else 0xEC, 8)
            padToggle = !padToggle
        }

        val out = ByteArray(spec.totalDataCodewords)
        for (i in out.indices) {
            var value = 0
            for (b in 0..7) {
                value = (value shl 1) or if (bits[i * 8 + b]) 1 else 0
            }
            out[i] = value.toByte()
        }
        return out
    }

    private fun interleaveWithReedSolomon(data: ByteArray, spec: VersionSpec): ByteArray {
        val totalBlocks = spec.group1Blocks + spec.group2Blocks
        val dataBlocks = ArrayList<ByteArray>(totalBlocks)
        val ecBlocks = ArrayList<ByteArray>(totalBlocks)
        val divisor = reedSolomonDivisor(spec.ecCodewordsPerBlock)

        var offset = 0
        for (i in 0 until totalBlocks) {
            val blockDataLen = if (i < spec.group1Blocks) {
                spec.group1DataCodewords
            } else {
                spec.group2DataCodewords
            }
            val block = data.copyOfRange(offset, offset + blockDataLen)
            offset += blockDataLen
            dataBlocks.add(block)
            ecBlocks.add(reedSolomonRemainder(block, divisor))
        }

        val result = ByteArray(spec.totalCodewords)
        var outIdx = 0
        val maxDataLen = maxOf(spec.group1DataCodewords, spec.group2DataCodewords)
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) {
                    result[outIdx++] = block[i]
                }
            }
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (ec in ecBlocks) {
                result[outIdx++] = ec[i]
            }
        }
        return result
    }

    private fun reedSolomonDivisor(degree: Int): ByteArray {
        val result = ByteArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = gfMultiply(result[j].toInt() and 0xFF, root).toByte()
                if (j + 1 < degree) {
                    result[j] = ((result[j].toInt() and 0xFF) xor (result[j + 1].toInt() and 0xFF)).toByte()
                }
            }
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun reedSolomonRemainder(data: ByteArray, divisor: ByteArray): ByteArray {
        val result = ByteArray(divisor.size)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor (result[0].toInt() and 0xFF)
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.size - 1] = 0
            for (i in result.indices) {
                result[i] = (
                    (result[i].toInt() and 0xFF) xor
                        gfMultiply(divisor[i].toInt() and 0xFF, factor)
                    ).toByte()
            }
        }
        return result
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun drawFunctionPatterns(
        size: Int,
        spec: VersionSpec,
        modules: BooleanArray,
        isFunction: BooleanArray,
    ) {
        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                val idx = y * size + x
                modules[idx] = dark
                isFunction[idx] = true
            }
        }

        // Timing patterns
        for (i in 0 until size) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }

        // 3 Finder patterns + separators
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val xx = cx + dx
                    val yy = cy + dy
                    if (xx in 0 until size && yy in 0 until size) {
                        setFunc(xx, yy, dist != 2 && dist != 4)
                    }
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (i in centers.indices) {
            for (j in centers.indices) {
                val skip = (i == 0 && j == 0) ||
                    (i == 0 && j == centers.lastIndex) ||
                    (i == centers.lastIndex && j == 0)
                if (skip) continue
                val cx = centers[i]
                val cy = centers[j]
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(cx + dx, cy + dy, dist != 1)
                    }
                }
            }
        }

        // Reserve format info areas (populated per mask later)
        drawFormatBits(size, 0, modules, isFunction)

        // Version information (for Version >= 7)
        if (spec.version >= 7) {
            var rem = spec.version
            repeat(12) {
                rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
            }
            val bits = (spec.version shl 12) or rem
            for (i in 0 until 18) {
                val dark = ((bits ushr i) and 1) != 0
                val a = size - 11 + i % 3
                val b = i / 3
                setFunc(a, b, dark)
                setFunc(b, a, dark)
            }
        }
    }

    private fun drawFormatBits(
        size: Int,
        mask: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
    ) {
        fun setFunc(x: Int, y: Int, dark: Boolean) {
            val idx = y * size + x
            modules[idx] = dark
            isFunction[idx] = true
        }

        // EC Level L format indicator = 01
        val data = (0b01 shl 3) or (mask and 0b111)
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        // First copy around top-left finder
        for (i in 0..5) setFunc(8, i, ((bits ushr i) and 1) != 0)
        setFunc(8, 7, ((bits ushr 6) and 1) != 0)
        setFunc(8, 8, ((bits ushr 7) and 1) != 0)
        setFunc(7, 8, ((bits ushr 8) and 1) != 0)
        for (i in 9..14) setFunc(14 - i, 8, ((bits ushr i) and 1) != 0)

        // Second copy around top-right and bottom-left finders
        for (i in 0..7) setFunc(size - 1 - i, 8, ((bits ushr i) and 1) != 0)
        for (i in 8..14) setFunc(8, size - 15 + i, ((bits ushr i) and 1) != 0)
        // Always-dark module
        setFunc(8, size - 8, true)
    }

    private fun placeDataBits(
        size: Int,
        codewords: ByteArray,
        modules: BooleanArray,
        isFunction: BooleanArray,
    ) {
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                for (j in 0..1) {
                    val x = right - j
                    val upward = ((right + 1) and 2) == 0
                    val y = if (upward) size - 1 - vert else vert
                    val idx = y * size + x
                    if (!isFunction[idx] && bitIndex < totalBits) {
                        val byteVal = codewords[bitIndex ushr 3].toInt() and 0xFF
                        modules[idx] = ((byteVal ushr (7 - (bitIndex and 7))) and 1) != 0
                        bitIndex++
                    }
                }
            }
            right -= 2
        }
    }

    private fun applyMask(
        size: Int,
        mask: Int,
        modules: BooleanArray,
        isFunction: BooleanArray,
    ) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (isFunction[idx]) continue
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (x / 3 + y / 2) % 2 == 0
                    5 -> (x * y) % 2 + (x * y) % 3 == 0
                    6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
                    7 -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
                    else -> false
                }
                if (invert) {
                    modules[idx] = !modules[idx]
                }
            }
        }
    }

    private fun computePenalty(size: Int, modules: BooleanArray): Int {
        var score = 0
        // Adjacent modules in row having same color
        for (y in 0 until size) {
            var runColor = modules[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                    if (runLen == 5) score += 3 else if (runLen > 5) score += 1
                } else {
                    runColor = c
                    runLen = 1
                }
            }
        }
        // Adjacent modules in column having same color
        for (x in 0 until size) {
            var runColor = modules[x]
            var runLen = 1
            for (y in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                    if (runLen == 5) score += 3 else if (runLen > 5) score += 1
                } else {
                    runColor = c
                    runLen = 1
                }
            }
        }
        // 2x2 blocks of same color
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = modules[y * size + x]
                if (c == modules[y * size + x + 1] &&
                    c == modules[(y + 1) * size + x] &&
                    c == modules[(y + 1) * size + x + 1]
                ) {
                    score += 3
                }
            }
        }
        // Balance of dark and light modules
        var darkCount = 0
        for (m in modules) {
            if (m) darkCount++
        }
        val total = size * size
        val k = kotlin.math.abs(darkCount * 20 - total * 10) / total
        score += k * 10
        return score
    }
}
