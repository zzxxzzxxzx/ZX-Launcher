package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.palette.QuickMathAndUnitEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickMathAndUnitEngineTest {

    @Test
    fun evaluatesArithmeticWithPrecedence() {
        val result = QuickMathAndUnitEngine.evaluate("2 + 3 * (4 + 1)")
        assertNotNull(result)
        assertEquals("17", result!!.rawCopyValue)
    }

    @Test
    fun evaluatesPercentageOfAndDiscounts() {
        val pctOf = QuickMathAndUnitEngine.evaluate("15% of 200")
        assertNotNull(pctOf)
        assertEquals("30", pctOf!!.rawCopyValue)

        val thaiPctOf = QuickMathAndUnitEngine.evaluate("20% ของ 500")
        assertNotNull(thaiPctOf)
        assertEquals("100", thaiPctOf!!.rawCopyValue)

        val discount = QuickMathAndUnitEngine.evaluate("1200 - 15%")
        assertNotNull(discount)
        assertEquals("1020", discount!!.rawCopyValue)

        val markup = QuickMathAndUnitEngine.evaluate("100 + 7%")
        assertNotNull(markup)
        assertEquals("107", markup!!.rawCopyValue)
    }

    @Test
    fun evaluatesBillSplitInEnglishAndThai() {
        val split = QuickMathAndUnitEngine.evaluate("split 850 4")
        assertNotNull(split)
        assertEquals("212.5", split!!.rawCopyValue)

        val thaiSplit = QuickMathAndUnitEngine.evaluate("หาร 1000 5")
        assertNotNull(thaiSplit)
        assertEquals("200", thaiSplit!!.rawCopyValue)
    }

    @Test
    fun convertsUnitsAndOfflineCurrencies() {
        val kmToMi = QuickMathAndUnitEngine.evaluate("10 km to m")
        assertNotNull(kmToMi)
        assertTrue(kmToMi!!.isUnitConversion)
        assertEquals("10000 m", kmToMi.rawCopyValue)

        val temp = QuickMathAndUnitEngine.evaluate("100 c to f")
        assertNotNull(temp)
        assertEquals("212 °F", temp!!.rawCopyValue)

        val currency = QuickMathAndUnitEngine.evaluate("10 usd to thb")
        assertNotNull(currency)
        assertTrue(currency!!.formattedValue.startsWith("≈ "))
        assertTrue(currency.rawCopyValue.endsWith("THB"))
    }

    @Test
    fun ignoresPlainNumbersAndInvalidInput() {
        assertNull(QuickMathAndUnitEngine.evaluate("2026"))
        assertNull(QuickMathAndUnitEngine.evaluate("hello world"))
        assertNull(QuickMathAndUnitEngine.evaluate("10 km to kg"))
        assertNull(QuickMathAndUnitEngine.evaluate("split 100 0"))
    }
}
