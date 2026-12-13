package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Remover fundo (v6): matemática da máscara (ilhas, aperto de
 * borda, feather, cobertura), escolha na receita (JSON antigo
 * abre, preset não carrega) e clamp.
 */
class BackgroundRemovalTest {

    @Test
    fun removeSmallIslands_keepsSubjectAndDropsNoise() {
        // 20x20: assunto 10x10 no canto + ilha 2x2 longe.
        val width = 20
        val height = 20
        val alpha = FloatArray(width * height)
        for (y in 0 until 10) {
            for (x in 0 until 10) alpha[y * width + x] = 1f
        }
        alpha[18 * width + 18] = 1f
        alpha[18 * width + 19] = 1f
        alpha[19 * width + 18] = 1f
        alpha[19 * width + 19] = 1f
        val cleaned = BackgroundMaskMath.removeSmallIslands(
            alpha, width, height
        )
        assertEquals(1f, cleaned[5 * width + 5], 0.001f)
        assertEquals(0f, cleaned[18 * width + 18], 0.001f)
        assertEquals(0f, cleaned[19 * width + 19], 0.001f)
    }

    @Test
    fun removeSmallIslands_neverRemovesLargestComponent() {
        // Só uma ilha pequena: é o assunto, fica.
        val alpha = FloatArray(100)
        alpha[55] = 1f
        val cleaned = BackgroundMaskMath.removeSmallIslands(alpha, 10, 10)
        assertEquals(1f, cleaned[55], 0.001f)
    }

    @Test
    fun tighten_zeroesFringeAndRescales() {
        val result = BackgroundMaskMath.tighten(
            floatArrayOf(0f, 0.05f, 0.54f, 1f)
        )
        assertEquals(0f, result[0], 0.001f)
        assertEquals(0f, result[1], 0.001f)
        assertEquals(0.5f, result[2], 0.01f)
        assertEquals(1f, result[3], 0.001f)
    }

    @Test
    fun feather_softensStepEdge() {
        // Metade esquerda 1, direita 0: a borda vira rampa.
        val width = 20
        val height = 4
        val alpha = FloatArray(width * height) { index ->
            if (index % width < 10) 1f else 0f
        }
        val softened = BackgroundMaskMath.feather(alpha, width, height, 2f)
        val row = width
        assertTrue(softened[row + 2] > 0.95f)
        assertTrue(softened[row + 9] in 0.5f..0.95f)
        assertTrue(softened[row + 10] in 0.05f..0.5f)
        assertTrue(softened[row + 17] < 0.05f)
    }

    @Test
    fun featherRadius_proportionalToMaskSize() {
        // Mesmo slider, máscara dobrada = raio dobrado: preview e
        // exportação suavizam a mesma fração da foto.
        val small = BackgroundMaskMath.featherRadiusPx(100f, 512, 384)
        val large = BackgroundMaskMath.featherRadiusPx(100f, 1024, 768)
        assertEquals(small * 2f, large, 0.01f)
        // 100 numa máscara de 1024px: ~20px de raio (antes o teto
        // fixo era 6px e o slider parecia não fazer nada).
        assertTrue(large in 18f..23f)
        // Padrão 35 continua discreto, mas já perceptível.
        val standard = BackgroundMaskMath.featherRadiusPx(
            BackgroundRemoval.DEFAULT_FEATHER, 1024, 768
        )
        assertTrue(standard in 3.5f..7f)
        assertEquals(
            0f,
            BackgroundMaskMath.featherRadiusPx(0f, 1024, 768),
            0.001f
        )
    }

    @Test
    fun feather_transitionWidensMonotonicallyWithSlider() {
        // Borda reta numa máscara de 1024px: a largura da
        // transição de alfa (10%..90%) tem que crescer com o
        // slider e o 100 ser materialmente mais macio que o 0 —
        // é o comportamento que o vídeo do aparelho negou.
        val width = 1024
        val height = 8
        val alpha = FloatArray(width * height) { index ->
            if (index % width < width / 2) 1f else 0f
        }
        fun transitionWidth(feather: Float): Int {
            val radius = BackgroundMaskMath.featherRadiusPx(
                feather, width, height
            )
            val result = BackgroundMaskMath.feather(
                BackgroundMaskMath.tighten(alpha), width, height, radius
            )
            val row = (height / 2) * width
            return (0 until width).count { x ->
                result[row + x] > 0.1f && result[row + x] < 0.9f
            }
        }
        val at0 = transitionWidth(0f)
        val at35 = transitionWidth(35f)
        val at100 = transitionWidth(100f)
        assertEquals(0, at0)
        assertTrue("35 ($at35) deveria suavizar", at35 >= 6)
        assertTrue("100 ($at100) > 35 ($at35)", at100 > at35 * 2)
        assertTrue("100 ($at100) bem macio", at100 >= 30)
    }

    @Test
    fun feather_zeroRadiusIsCopy() {
        val alpha = floatArrayOf(0f, 0.5f, 1f, 0.25f)
        val result = BackgroundMaskMath.feather(alpha, 2, 2, 0f)
        assertTrue(alpha.contentEquals(result))
        assertFalse(alpha === result)
    }

    @Test
    fun coverage_countsAboveThreshold() {
        val alpha = floatArrayOf(1f, 0.9f, 0.4f, 0f)
        assertEquals(0.5f, BackgroundMaskMath.coverage(alpha), 0.001f)
        assertEquals(0f, BackgroundMaskMath.coverage(FloatArray(0)), 0.001f)
    }

    @Test
    fun sampleBilinear_interpolates() {
        val alpha = floatArrayOf(0f, 1f, 0f, 1f)
        assertEquals(
            0.5f,
            BackgroundMaskMath.sampleBilinear(alpha, 2, 2, 0.5f, 0.5f),
            0.001f
        )
        assertEquals(
            1f,
            BackgroundMaskMath.sampleBilinear(alpha, 2, 2, 1f, 0f),
            0.001f
        )
    }

    @Test
    fun settings_clamped() {
        val clamped = BackgroundRemoval(feather = 250f).clamped()
        assertEquals(100f, clamped.feather, 0.001f)
        assertEquals(
            0f,
            BackgroundRemoval(feather = -5f).clamped().feather,
            0.001f
        )
    }

    @Test
    fun recipeV6_backgroundRoundTrips() {
        val recipe = Recipe(
            background = BackgroundRemoval(
                applied = true,
                kind = BackgroundKind.COLOR,
                colorArgb = 0xFF3F7DFF.toInt(),
                feather = 60f
            )
        )
        val decoded = RecipeJson.decodeRecipe(RecipeJson.encodeRecipe(recipe))
        assertEquals(8, Recipe.CURRENT_VERSION)
        assertEquals(recipe.background, decoded?.background)
    }

    @Test
    fun recipeV5Json_opensWithoutBackground() {
        val oldJson = """{"version":5,"exposure":0.5}"""
        val decoded = RecipeJson.decodeRecipe(oldJson)
        assertEquals(BackgroundRemoval.IDENTITY, decoded?.background)
        assertEquals(8, decoded?.version)
    }

    @Test
    fun presetInterpolation_preservesBackgroundChoice() {
        val current = Recipe(
            background = BackgroundRemoval(
                applied = true,
                kind = BackgroundKind.BLUR
            )
        )
        val preset = Recipe(contrast = 40f)
        val result = current.interpolatedTo(preset, 1f)
        assertEquals(current.background, result.background)
        assertEquals(40f, result.contrast, 0.001f)
    }

    @Test
    fun backgroundRemoval_isProWithTrial() {
        assertFalse(
            ProPolicy.isUnlocked(Feature.BACKGROUND_REMOVAL, isPro = false)
        )
        assertTrue(
            ProPolicy.isUnlocked(Feature.BACKGROUND_REMOVAL, isPro = true)
        )
        assertEquals(3, ProPolicy.FREE_AI_TRIAL_USES)
    }

    @Test
    fun featherTightenedRegion_identicoAoRecorteDoCompleto() {
        // O pincel ao vivo recompõe só a região suja: o feather
        // de região tem que ser pixel a pixel o recorte do
        // aperto+feather da máscara inteira, inclusive com raio
        // fracionário e retângulo encostando na borda.
        val width = 90
        val height = 70
        val alpha = FloatArray(width * height) { index ->
            val x = index % width
            val y = index / width
            // Degrau diagonal com ruído determinístico.
            val base = if (x + y > 80) 1f else 0.15f
            (base + ((x * 31 + y * 17) % 13) / 40f)
                .coerceIn(0f, 1f)
        }
        for (radius in listOf(0f, 0.4f, 2f, 5.3f, 11.7f)) {
            val full = BackgroundMaskMath.feather(
                BackgroundMaskMath.tighten(alpha),
                width, height, radius
            )
            val rects = listOf(
                intArrayOf(30, 20, 55, 45),
                intArrayOf(0, 0, 25, 18),
                intArrayOf(70, 50, 89, 69),
                intArrayOf(44, 34, 44, 34)
            )
            for (rect in rects) {
                val region =
                    BackgroundMaskMath.featherTightenedRegion(
                        alpha, width, height, radius,
                        rect[0], rect[1], rect[2], rect[3]
                    )
                val regionWidth = rect[2] - rect[0] + 1
                assertEquals(
                    regionWidth * (rect[3] - rect[1] + 1),
                    region.size
                )
                for (y in rect[1]..rect[3]) {
                    for (x in rect[0]..rect[2]) {
                        assertEquals(
                            "raio=$radius x=$x y=$y",
                            full[y * width + x],
                            region[
                                (y - rect[1]) * regionWidth +
                                    (x - rect[0])
                            ],
                            0.0001f
                        )
                    }
                }
            }
        }
    }
}
