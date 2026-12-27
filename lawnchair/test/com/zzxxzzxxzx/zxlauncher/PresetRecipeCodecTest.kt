package com.zzxxzzxxzx.zxlauncher

import com.zzxxzzxxzx.zxlauncher.effects.PresetRecipeCodec
import com.zzxxzzxxzx.zxlauncher.effects.ZxPresetRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetRecipeCodecTest {

    @Test
    fun roundTripsTokenDeepLinkAndRawJson() {
        val original = ZxPresetRecipe(
            v = 1,
            n = "Neon Focus",
            ge = true,
            gs = "AURORA_SWEEP",
            gm = "PRESET",
            gp = "NEON_AURORA",
            gw = 7.5f,
            be = true,
            bi = 65,
            em = true,
            sb = false,
            wr = "minutes_30",
            ws = "primary_tonal",
        )
        val token = PresetRecipeCodec.encodeToToken(original)
        assertTrue(token.startsWith("ZXP1_"))
        val deepLink = PresetRecipeCodec.encodeToDeepLink(original)
        assertTrue(deepLink.startsWith("zxlauncher://import-preset?data=ZXP1_"))

        assertEquals(original, PresetRecipeCodec.decode(token))
        assertEquals(original, PresetRecipeCodec.decode(deepLink))

        val rawJson = """{"v":1,"n":"  Calm\nNight  ","ge":false,"gs":"BAD_STYLE","gm":"BAD","gp":"BAD","gw":99.0,"bi":-5,"wr":"bad","ws":"bad"}"""
        val normalized = PresetRecipeCodec.decode(rawJson)
        assertNotNull(normalized)
        assertEquals("Calm Night", normalized!!.n)
        assertEquals("AMBIENT_BLOOM", normalized.gs)
        assertEquals("SYSTEM_DYNAMIC", normalized.gm)
        assertEquals("CYBER_BLUE", normalized.gp)
        assertEquals(12f, normalized.gw, 0.001f)
        assertEquals(0, normalized.bi)
        assertEquals("smart_screen_on", normalized.wr)
        assertEquals("surface_tonal", normalized.ws)

        assertEquals(
            "minutes_30",
            PresetRecipeCodec.decode("""{"v":1,"n":"Alias","wr":"30m"}""")?.wr,
        )
    }

    @Test
    fun rejectsEmptyMalformedAndOversizedInputs() {
        assertNull(PresetRecipeCodec.decode(""))
        assertNull(PresetRecipeCodec.decode("ZXP1_not-valid-base64!!!"))
        assertNull(PresetRecipeCodec.decode("hello world"))
        assertNull(PresetRecipeCodec.decode("x".repeat(PresetRecipeCodec.MAX_INPUT_BYTES + 10)))
    }
}
