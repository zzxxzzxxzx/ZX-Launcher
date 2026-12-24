package com.zzxxzzxxzx.zxlauncher.palette

import androidx.annotation.Keep
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

@Keep
data class InstantEvalResult(
    val expression: String,
    val formattedValue: String,
    val rawCopyValue: String,
    val isUnitConversion: Boolean,
)

/**
 * Pure-Kotlin, zero-dependency instant math evaluator & unit converter for Quick Command Palette.
 * Supports safe recursive-descent arithmetic (+ - * / % ^ parentheses) and common EN/TH units.
 */
@Keep
object QuickMathAndUnitEngine {

    private val numberFormat = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat =
            DecimalFormat("#,##0.######", DecimalFormatSymbols(Locale.US))
    }
    private val plainFormat = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat =
            DecimalFormat("0.######", DecimalFormatSymbols(Locale.US))
    }
    private val THOUSANDS_COMMA_REGEX = Regex(""",(?=\d{3}(?!\d))""")

    private enum class UnitCategory { LENGTH, WEIGHT, TEMPERATURE, DATA, VOLUME, CURRENCY }

    private data class UnitDef(
        val canonical: String,
        val category: UnitCategory,
        val toBaseFactor: Double,
        val aliases: Set<String>,
    )

    private val UNITS: List<UnitDef> = listOf(
        // Length (base: meter)
        UnitDef("mm", UnitCategory.LENGTH, 0.001, setOf("mm", "millimeter", "millimeters", "มม")),
        UnitDef("cm", UnitCategory.LENGTH, 0.01, setOf("cm", "centimeter", "centimeters", "ซม")),
        UnitDef("m", UnitCategory.LENGTH, 1.0, setOf("m", "meter", "meters", "metre", "เมตร")),
        UnitDef("km", UnitCategory.LENGTH, 1000.0, setOf("km", "kilometer", "kilometers", "กม")),
        UnitDef("in", UnitCategory.LENGTH, 0.0254, setOf("in", "inch", "inches", "นิ้ว")),
        UnitDef("ft", UnitCategory.LENGTH, 0.3048, setOf("ft", "foot", "feet", "ฟุต")),
        UnitDef("yd", UnitCategory.LENGTH, 0.9144, setOf("yd", "yard", "yards", "หลา")),
        UnitDef("mi", UnitCategory.LENGTH, 1609.344, setOf("mi", "mile", "miles", "ไมล์")),

        // Weight (base: gram)
        UnitDef("mg", UnitCategory.WEIGHT, 0.001, setOf("mg", "milligram", "มก")),
        UnitDef("g", UnitCategory.WEIGHT, 1.0, setOf("g", "gram", "grams", "กรัม")),
        UnitDef("kg", UnitCategory.WEIGHT, 1000.0, setOf("kg", "kilogram", "kilograms", "กก", "กิโล", "กิโลกรัม")),
        UnitDef("oz", UnitCategory.WEIGHT, 28.349523125, setOf("oz", "ounce", "ounces", "ออนซ์")),
        UnitDef("lb", UnitCategory.WEIGHT, 453.59237, setOf("lb", "lbs", "pound", "pounds", "ปอนด์")),

        // Temperature (handled specially)
        UnitDef("°C", UnitCategory.TEMPERATURE, 1.0, setOf("c", "°c", "celsius", "เซลเซียส")),
        UnitDef("°F", UnitCategory.TEMPERATURE, 1.0, setOf("f", "°f", "fahrenheit", "ฟาเรนไฮต์")),
        UnitDef("K", UnitCategory.TEMPERATURE, 1.0, setOf("k", "kelvin", "เคลวิน")),

        // Data (base: byte, binary 1024)
        UnitDef("B", UnitCategory.DATA, 1.0, setOf("b", "byte", "bytes", "ไบต์")),
        UnitDef("KB", UnitCategory.DATA, 1024.0, setOf("kb", "kilobyte", "kilobytes")),
        UnitDef("MB", UnitCategory.DATA, 1024.0 * 1024.0, setOf("mb", "megabyte", "megabytes")),
        UnitDef("GB", UnitCategory.DATA, 1024.0 * 1024.0 * 1024.0, setOf("gb", "gigabyte", "gigabytes")),
        UnitDef("TB", UnitCategory.DATA, 1024.0 * 1024.0 * 1024.0 * 1024.0, setOf("tb", "terabyte", "terabytes")),

        // Volume (base: milliliter)
        UnitDef("mL", UnitCategory.VOLUME, 1.0, setOf("ml", "milliliter", "มล")),
        UnitDef("L", UnitCategory.VOLUME, 1000.0, setOf("l", "liter", "liters", "litre", "ลิตร")),
        UnitDef("gal", UnitCategory.VOLUME, 3785.411784, setOf("gal", "gallon", "gallons", "แกลลอน")),

        // Offline reference currencies (anchored to approximate USD rates for instant offline estimates)
        UnitDef("USD", UnitCategory.CURRENCY, 1.0, setOf("usd", "$", "dollar", "dollars", "ดอลลาร์", "ดอลล่าร์")),
        UnitDef("THB", UnitCategory.CURRENCY, 1.0 / 34.5, setOf("thb", "฿", "baht", "บาท")),
        UnitDef("EUR", UnitCategory.CURRENCY, 1.0 / 0.92, setOf("eur", "€", "euro", "euros", "ยูโร")),
        UnitDef("JPY", UnitCategory.CURRENCY, 1.0 / 154.0, setOf("jpy", "¥", "yen", "เยน")),
        UnitDef("GBP", UnitCategory.CURRENCY, 1.0 / 0.79, setOf("gbp", "£", "pound", "pounds", "ปอนด์")),
        UnitDef("CNY", UnitCategory.CURRENCY, 1.0 / 7.25, setOf("cny", "rmb", "yuan", "หยวน")),
        UnitDef("KRW", UnitCategory.CURRENCY, 1.0 / 1400.0, setOf("krw", "won", "วอน")),
        UnitDef("SGD", UnitCategory.CURRENCY, 1.0 / 1.34, setOf("sgd", "สิงคโปร์")),
    )

    private val SPLIT_REGEX = Regex(
        """^\s*(?:split|หาร)\s+(\d+(?:,\d{3})*(?:\.\d+)?)\s+(\d+)\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val PERCENT_OF_REGEX = Regex(
        """^\s*([+-]?\d+(?:\.\d+)?)\s*%\s*(?:of|ของ)\s*([+-]?\d+(?:,\d{3})*(?:\.\d+)?)\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val PERCENT_ADJUST_REGEX = Regex(
        """^\s*([+-]?\d+(?:,\d{3})*(?:\.\d+)?)\s*([+-])\s*(\d+(?:\.\d+)?)\s*%\s*$""",
    )

    private val UNIT_REGEX = Regex(
        """^\s*([+-]?\d{1,3}(?:,\d{3})*(?:[.,]\d+)?|[+-]?\d+(?:[.,]\d+)?)\s*([^\d\s]+)\s*(?:to|in|->|=|เป็น)\s*([^\d\s]+)\s*$""",
        RegexOption.IGNORE_CASE,
    )

    fun evaluate(rawInput: String): InstantEvalResult? {
        val trimmed = rawInput.trim()
        if (trimmed.length < 2) return null

        tryBillSplit(trimmed)?.let { return it }
        tryPercentageMath(trimmed)?.let { return it }
        tryUnitConversion(trimmed)?.let { return it }
        tryMathExpression(trimmed)?.let { return it }
        return null
    }

    private fun tryBillSplit(input: String): InstantEvalResult? {
        val match = SPLIT_REGEX.matchEntire(input) ?: return null
        val total = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val people = match.groupValues[2].toIntOrNull() ?: return null
        if (people <= 0) return null
        val perPerson = total / people
        val cleanNum = formatNumber(perPerson)
        val plainNum = plainFormat.get()!!.format(perPerson)
        return InstantEvalResult(
            expression = "${formatNumber(total)} ÷ $people =",
            formattedValue = "$cleanNum / person",
            rawCopyValue = plainNum,
            isUnitConversion = false,
        )
    }

    private fun tryPercentageMath(input: String): InstantEvalResult? {
        PERCENT_OF_REGEX.matchEntire(input)?.let { match ->
            val pct = match.groupValues[1].toDoubleOrNull() ?: return null
            val base = match.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
            val result = (pct / 100.0) * base
            return InstantEvalResult(
                expression = "${formatNumber(pct)}% of ${formatNumber(base)} =",
                formattedValue = formatNumber(result),
                rawCopyValue = plainFormat.get()!!.format(result),
                isUnitConversion = false,
            )
        }
        PERCENT_ADJUST_REGEX.matchEntire(input)?.let { match ->
            val base = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            val op = match.groupValues[2]
            val pct = match.groupValues[3].toDoubleOrNull() ?: return null
            val factor = if (op == "+") 1.0 + pct / 100.0 else 1.0 - pct / 100.0
            val result = base * factor
            return InstantEvalResult(
                expression = "${formatNumber(base)} $op ${formatNumber(pct)}% =",
                formattedValue = formatNumber(result),
                rawCopyValue = plainFormat.get()!!.format(result),
                isUnitConversion = false,
            )
        }
        return null
    }

    private fun tryUnitConversion(input: String): InstantEvalResult? {
        val match = UNIT_REGEX.matchEntire(input) ?: return null
        val rawToken = match.groupValues[1]
        val valueStr = if (rawToken.contains(',') && rawToken.contains('.')) {
            rawToken.replace(",", "")
        } else if (THOUSANDS_COMMA_REGEX.containsMatchIn(rawToken)) {
            rawToken.replace(",", "")
        } else {
            rawToken.replace(',', '.')
        }
        val rawValue = valueStr.toDoubleOrNull() ?: return null
        val fromToken = match.groupValues[2].lowercase(Locale.ROOT)
        val toToken = match.groupValues[3].lowercase(Locale.ROOT)

        val fromUnit = UNITS.firstOrNull { fromToken in it.aliases } ?: return null
        val toUnit = UNITS.firstOrNull { toToken in it.aliases } ?: return null
        if (fromUnit.category != toUnit.category) return null

        val converted = if (fromUnit.category == UnitCategory.TEMPERATURE) {
            convertTemperature(rawValue, fromUnit.canonical, toUnit.canonical)
        } else {
            val baseVal = rawValue * fromUnit.toBaseFactor
            baseVal / toUnit.toBaseFactor
        }
        if (converted.isNaN() || converted.isInfinite()) return null

        val cleanNum = formatNumber(converted)
        val plainNum = plainFormat.get()!!.format(converted)
        val prefix = if (fromUnit.category == UnitCategory.CURRENCY) "≈ " else ""
        return InstantEvalResult(
            expression = "${formatNumber(rawValue)} ${fromUnit.canonical} → ${toUnit.canonical}",
            formattedValue = "$prefix$cleanNum ${toUnit.canonical}",
            rawCopyValue = "$plainNum ${toUnit.canonical}",
            isUnitConversion = true,
        )
    }

    private fun convertTemperature(value: Double, from: String, to: String): Double {
        val celsius = when (from) {
            "°C" -> value
            "°F" -> (value - 32.0) * 5.0 / 9.0
            "K" -> value - 273.15
            else -> return Double.NaN
        }
        return when (to) {
            "°C" -> celsius
            "°F" -> celsius * 9.0 / 5.0 + 32.0
            "K" -> celsius + 273.15
            else -> Double.NaN
        }
    }

    private fun tryMathExpression(input: String): InstantEvalResult? {
        val normalized = input
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
            .trim()
            .removePrefix("=")
            .trim()

        // Require at least one operator so plain numbers like "2026" don't pop up a calculator card
        if (normalized.none { it in "+-*/%^" }) return null
        if (normalized.any { !it.isDigit() && it !in "+-*/%^(). " }) return null

        val parser = MathParser(normalized)
        val result = runCatching { parser.parse() }.getOrNull() ?: return null
        if (result.isNaN() || result.isInfinite()) return null

        val cleanVal = if (abs(result) < 1e-12) 0.0 else result
        return InstantEvalResult(
            expression = "$normalized =",
            formattedValue = formatNumber(cleanVal),
            rawCopyValue = plainFormat.get()!!.format(cleanVal),
            isUnitConversion = false,
        )
    }

    private fun formatNumber(value: Double): String {
        val rounded = if (abs(value - value.toLong()) < 1e-9 && abs(value) < 1e15) {
            value.toLong().toDouble()
        } else {
            value
        }
        return numberFormat.get()!!.format(rounded)
    }

    private class MathParser(private val expr: String) {
        private var pos = 0

        fun parse(): Double {
            val value = parseAddSub()
            skipSpaces()
            if (pos != expr.length) error("Unexpected char at $pos")
            return value
        }

        private fun skipSpaces() {
            while (pos < expr.length && expr[pos] == ' ') pos++
        }

        private fun parseAddSub(): Double {
            var left = parseMulDiv()
            while (true) {
                skipSpaces()
                if (pos >= expr.length) break
                val op = expr[pos]
                if (op != '+' && op != '-') break
                pos++
                val right = parseMulDiv()
                left = if (op == '+') left + right else left - right
            }
            return left
        }

        private fun parseMulDiv(): Double {
            var left = parsePower()
            while (true) {
                skipSpaces()
                if (pos >= expr.length) break
                val op = expr[pos]
                if (op != '*' && op != '/' && op != '%') break
                pos++
                val right = parsePower()
                left = when (op) {
                    '*' -> left * right
                    '/' -> if (right == 0.0) Double.NaN else left / right
                    '%' -> if (right == 0.0) Double.NaN else left % right
                    else -> left
                }
            }
            return left
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            skipSpaces()
            if (pos < expr.length && expr[pos] == '^') {
                pos++
                val exp = parsePower()
                return base.pow(exp)
            }
            return base
        }

        private fun parseUnary(): Double {
            skipSpaces()
            if (pos < expr.length) {
                when (expr[pos]) {
                    '+' -> {
                        pos++
                        return parseUnary()
                    }
                    '-' -> {
                        pos++
                        return -parseUnary()
                    }
                }
            }
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            skipSpaces()
            if (pos >= expr.length) error("Unexpected end")
            if (expr[pos] == '(') {
                pos++
                val inner = parseAddSub()
                skipSpaces()
                if (pos >= expr.length || expr[pos] != ')') error("Missing ')'")
                pos++
                return inner
            }
            val start = pos
            var hasDot = false
            while (pos < expr.length && (expr[pos].isDigit() || (expr[pos] == '.' && !hasDot))) {
                if (expr[pos] == '.') hasDot = true
                pos++
            }
            if (start == pos) error("Expected number at $pos")
            return expr.substring(start, pos).toDouble()
        }
    }
}
