package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoAdjustTest {

    private fun pixels(r: Int, g: Int, b: Int, count: Int = 400): IntArray =
        IntArray(count) { (0xFF shl 24) or (r shl 16) or (g shl 8) or b }

    @Test
    fun fotoEscura_exposicaoSobe() {
        val stats = AutoAdjust.statsFromPixels(pixels(40, 40, 40))
        val adjusted = AutoAdjust.apply(Recipe(), stats)
        assertTrue("exposição devia subir: ${adjusted.exposure}", adjusted.exposure > 0.5f)
    }

    @Test
    fun fotoEstourada_exposicaoDesce() {
        val stats = AutoAdjust.statsFromPixels(pixels(235, 235, 235))
        val adjusted = AutoAdjust.apply(Recipe(), stats)
        assertTrue("exposição devia descer: ${adjusted.exposure}", adjusted.exposure < -0.3f)
        assertTrue("realces deviam recuar: ${adjusted.highlights}", adjusted.highlights < 0f)
    }

    @Test
    fun fotoNeutra_ajustePequeno() {
        // Cinza médio espalhado: mediana perto do alvo, pontas cheias.
        val mixed = IntArray(1000) { i ->
            val v = (i * 255 / 999)
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val adjusted = AutoAdjust.apply(Recipe(), AutoAdjust.statsFromPixels(mixed))
        assertTrue("exposição: ${adjusted.exposure}", kotlin.math.abs(adjusted.exposure) <= 0.3f)
        assertEquals(0f, adjusted.temperature, 0f)
        assertEquals(0f, adjusted.tint, 0f)
    }

    @Test
    fun fotoQuente_esfriaNaTemperatura() {
        val stats = AutoAdjust.statsFromPixels(pixels(180, 120, 70))
        val adjusted = AutoAdjust.apply(Recipe(), stats)
        assertTrue("temperatura devia esfriar: ${adjusted.temperature}", adjusted.temperature < 0f)
    }

    @Test
    fun fotoLavada_contrasteEVibracaoSobem() {
        // Tudo no meio, sem preto nem branco, cor fraca.
        val stats = AutoAdjust.statsFromPixels(pixels(120, 125, 130))
        val adjusted = AutoAdjust.apply(Recipe(), stats)
        assertTrue("contraste: ${adjusted.contrast}", adjusted.contrast > 20f)
        assertTrue("vibração: ${adjusted.vibrance}", adjusted.vibrance > 0f)
        assertTrue("brancos: ${adjusted.whites}", adjusted.whites > 0f)
        assertTrue("pretos: ${adjusted.blacks}", adjusted.blacks < 0f)
    }

    @Test
    fun valoresSempreNasFaixas() {
        val extremes = listOf(
            pixels(0, 0, 0), pixels(255, 255, 255),
            pixels(255, 0, 0), pixels(0, 255, 0), pixels(0, 0, 255)
        )
        for (sample in extremes) {
            val a = AutoAdjust.apply(Recipe(), AutoAdjust.statsFromPixels(sample))
            assertTrue(a.exposure in -2f..2f)
            assertTrue(a.contrast in -100f..100f)
            assertTrue(a.highlights in -100f..100f)
            assertTrue(a.shadows in -100f..100f)
            assertTrue(a.whites in -100f..100f)
            assertTrue(a.blacks in -100f..100f)
            assertTrue(a.temperature in -100f..100f)
            assertTrue(a.tint in -100f..100f)
            assertTrue(a.vibrance in -100f..100f)
        }
    }

    @Test
    fun naoTocaForaDeLuzCor() {
        val base = Recipe(clarity = 30f, grain = 20f, sharpness = 40f, vignette = 10f)
        val adjusted = AutoAdjust.apply(base, AutoAdjust.statsFromPixels(pixels(40, 40, 40)))
        assertEquals(30f, adjusted.clarity, 0f)
        assertEquals(20f, adjusted.grain, 0f)
        assertEquals(40f, adjusted.sharpness, 0f)
        assertEquals(10f, adjusted.vignette, 0f)
    }

    @Test
    fun restoreVoltaExato() {
        val before = Recipe(exposure = 0.4f, contrast = 12f, temperature = -8f, clarity = 5f)
        val adjusted = AutoAdjust.apply(before, AutoAdjust.statsFromPixels(pixels(40, 60, 90)))
        val restored = AutoAdjust.restore(adjusted.copy(clarity = 9f), before)
        assertEquals(0.4f, restored.exposure, 0f)
        assertEquals(12f, restored.contrast, 0f)
        assertEquals(-8f, restored.temperature, 0f)
        // O que mudou fora de Luz/Cor fica.
        assertEquals(9f, restored.clarity, 0f)
    }

    @Test
    fun lightColorChangedDetecta() {
        val base = Recipe()
        assertFalse(AutoAdjust.lightColorChanged(base, base.copy(clarity = 10f)))
        assertTrue(AutoAdjust.lightColorChanged(base, base.copy(exposure = 0.1f)))
        assertTrue(AutoAdjust.lightColorChanged(base, base.copy(saturation = 5f)))
    }
}

class RecipeDetailTest {

    @Test
    fun camposNovosPadraoZero() {
        val recipe = Recipe()
        assertEquals(0f, recipe.sharpness, 0f)
        assertEquals(0f, recipe.noiseReduction, 0f)
        assertTrue(recipe.isIdentity())
    }

    @Test
    fun jsonAntigoSemCamposNovosDecodifica() {
        val old = """{"version":4,"exposure":0.5,"grain":20.0}"""
        val decoded = RecipeJson.decodeRecipe(old)
        assertTrue(decoded != null)
        assertEquals(0f, decoded!!.sharpness, 0f)
        assertEquals(0f, decoded.noiseReduction, 0f)
        assertEquals(20f, decoded.grain, 0f)
        assertEquals(Recipe.CURRENT_VERSION, decoded.version)
    }

    @Test
    fun clampedAparaDetalheEGrao() {
        val clamped = Recipe(sharpness = 150f, noiseReduction = -10f, grain = -30f).clamped()
        assertEquals(100f, clamped.sharpness, 0f)
        assertEquals(0f, clamped.noiseReduction, 0f)
        assertEquals(0f, clamped.grain, 0f)
    }

    @Test
    fun interpolacaoMoveCamposNovos() {
        val result = Recipe().interpolatedTo(
            Recipe(sharpness = 80f, noiseReduction = 60f, grain = 30f), 0.5f
        )
        assertEquals(40f, result.sharpness, 0.001f)
        assertEquals(30f, result.noiseReduction, 0.001f)
        assertEquals(15f, result.grain, 0.001f)
    }
}
