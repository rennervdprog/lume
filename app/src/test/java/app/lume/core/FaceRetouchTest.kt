package app.lume.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Retoque de rosto (v8): máscaras (orelha FORA da pele por
 * construção — correção do Renner), healing sem borrão/remendo
 * claro (a outra correção), dose do Auto, espinha automática
 * conservadora (pinta não se apaga) e receita (JSON antigo
 * abre, preset não carrega retoque).
 */
class FaceRetouchTest {

    private fun ellipse(
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        points: Int = 36
    ): List<FacePoint> = (0 until points).map { i ->
        val angle = i.toFloat() / points * 2f * Math.PI.toFloat()
        FacePoint(cx + rx * cos(angle), cy + ry * sin(angle))
    }

    /** Rosto sintético: oval, olhos, sobrancelhas, boca, orelhas fora. */
    private fun syntheticFace(): FaceGeometry = FaceGeometry(
        oval = ellipse(0.5f, 0.5f, 0.22f, 0.30f),
        leftEye = ellipse(0.42f, 0.44f, 0.035f, 0.018f, 16),
        rightEye = ellipse(0.58f, 0.44f, 0.035f, 0.018f, 16),
        leftBrow = ellipse(0.42f, 0.40f, 0.045f, 0.012f, 16),
        rightBrow = ellipse(0.58f, 0.40f, 0.045f, 0.012f, 16),
        lipsOuter = ellipse(0.5f, 0.66f, 0.07f, 0.03f, 20),
        upperLipInner = (0..8).map {
            FacePoint(0.45f + it * 0.0125f, 0.655f)
        },
        lowerLipInner = (0..8).map {
            FacePoint(0.45f + it * 0.0125f, 0.672f)
        },
        noseBottom = ellipse(0.5f, 0.58f, 0.03f, 0.015f, 16),
        leftEar = FacePoint(0.24f, 0.52f),
        rightEar = FacePoint(0.76f, 0.52f)
    )

    private fun alphaAt(
        alpha: FloatArray,
        width: Int,
        height: Int,
        u: Float,
        v: Float
    ): Float {
        val x = (u * (width - 1)).toInt()
        val y = (v * (height - 1)).toInt()
        return alpha[y * width + x]
    }

    @Test
    fun mascaraDePele_orelhaForaPorConstrucao() {
        val masks = FaceMaskMath.build(listOf(syntheticFace()), 400, 400)
        // Orelhas (e brinco): zero — suavizar NÃO pega.
        assertEquals(
            0f, alphaAt(masks.skin, 400, 400, 0.24f, 0.52f), 0.001f
        )
        assertEquals(
            0f, alphaAt(masks.skin, 400, 400, 0.76f, 0.52f), 0.001f
        )
        // Lateral além do oval encolhido: zero.
        assertEquals(
            0f, alphaAt(masks.skin, 400, 400, 0.27f, 0.52f), 0.001f
        )
        // Bochecha/testa/queixo: pele de verdade.
        assertTrue(alphaAt(masks.skin, 400, 400, 0.40f, 0.55f) > 0.8f)
        assertTrue(alphaAt(masks.skin, 400, 400, 0.50f, 0.30f) > 0.8f)
        assertTrue(alphaAt(masks.skin, 400, 400, 0.50f, 0.74f) > 0.8f)
        // Olho, sobrancelha e boca fora da pele.
        assertEquals(
            0f, alphaAt(masks.skin, 400, 400, 0.42f, 0.44f), 0.001f
        )
        assertEquals(
            0f, alphaAt(masks.skin, 400, 400, 0.42f, 0.40f), 0.001f
        )
        assertEquals(
            0f, alphaAt(masks.skin, 400, 400, 0.50f, 0.66f), 0.001f
        )
    }

    @Test
    fun mascarasDentesEOlhos_soDentroDoContorno() {
        val masks = FaceMaskMath.build(listOf(syntheticFace()), 400, 400)
        // Dentes: dentro da boca sim, lábio/fora não.
        assertTrue(alphaAt(masks.teeth, 400, 400, 0.50f, 0.663f) > 0.5f)
        assertEquals(
            0f, alphaAt(masks.teeth, 400, 400, 0.50f, 0.635f), 0.001f
        )
        assertEquals(
            0f, alphaAt(masks.teeth, 400, 400, 0.50f, 0.70f), 0.001f
        )
        // Olhos: no olho sim, na bochecha não (sem halo).
        assertTrue(alphaAt(masks.eyes, 400, 400, 0.42f, 0.44f) > 0.5f)
        assertEquals(
            0f, alphaAt(masks.eyes, 400, 400, 0.42f, 0.52f), 0.001f
        )
    }

    /** Pele com textura (grão) + gradiente suave, como foto real. */
    private fun skinPixels(width: Int, height: Int): IntArray {
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var h = x * 374761393 + y * 668265263
                h = (h xor (h shr 13)) * 1274126177
                h = h xor (h shr 16)
                val grain = ((h and 0xFF) - 128) / 10
                val base = 188 + (x * 20 / width)
                pixels[y * width + x] = FaceRetouchMath.argb(
                    base + grain,
                    base - 42 + grain,
                    base - 78 + grain
                )
            }
        }
        return pixels
    }

    private fun paintDisc(
        pixels: IntArray,
        width: Int,
        cx: Int,
        cy: Int,
        radius: Int,
        color: Int
    ) {
        for (y in cy - radius..cy + radius) {
            for (x in cx - radius..cx + radius) {
                val dx = x - cx
                val dy = y - cy
                if (dx * dx + dy * dy <= radius * radius &&
                    x in 0 until width && y in pixels.indices
                ) {
                    pixels[y * width + x] = color
                }
            }
        }
    }

    private fun meanLuminance(
        pixels: IntArray,
        width: Int,
        cx: Int,
        cy: Int,
        radius: Int
    ): Float {
        var sum = 0f
        var count = 0
        for (y in cy - radius..cy + radius) {
            for (x in cx - radius..cx + radius) {
                val dx = x - cx
                val dy = y - cy
                if (dx * dx + dy * dy <= radius * radius) {
                    val p = pixels[y * width + x]
                    sum += 0.299f * FaceRetouchMath.red(p) +
                        0.587f * FaceRetouchMath.green(p) +
                        0.114f * FaceRetouchMath.blue(p)
                    count++
                }
            }
        }
        return sum / count
    }

    private fun luminanceStdDev(
        pixels: IntArray,
        width: Int,
        cx: Int,
        cy: Int,
        radius: Int
    ): Float {
        val mean = meanLuminance(pixels, width, cx, cy, radius)
        var sumSq = 0f
        var count = 0
        for (y in cy - radius..cy + radius) {
            for (x in cx - radius..cx + radius) {
                val dx = x - cx
                val dy = y - cy
                if (dx * dx + dy * dy <= radius * radius) {
                    val p = pixels[y * width + x]
                    val lum = 0.299f * FaceRetouchMath.red(p) +
                        0.587f * FaceRetouchMath.green(p) +
                        0.114f * FaceRetouchMath.blue(p)
                    sumSq += (lum - mean) * (lum - mean)
                    count++
                }
            }
        }
        return sqrt(sumSq / count)
    }

    @Test
    fun healing_semDiscoClaroEComTextura() {
        val width = 240
        val height = 240
        val pixels = skinPixels(width, height)
        // Espinha vermelha no centro.
        paintDisc(
            pixels, width, 120, 120, 7,
            FaceRetouchMath.argb(215, 70, 60)
        )
        val surroundBefore = meanLuminance(pixels, width, 120, 88, 10)
        val masks = FaceMaskMath.build(listOf(syntheticFace()), width, height)
        val result = FaceRetouchMath.apply(
            pixels, width, height,
            FaceRetouch(
                corrections = listOf(
                    FaceCorrection(0.5f, 0.5f, radiusFraction = 0.04f)
                )
            ),
            listOf(syntheticFace()),
            masks
        )
        val centerAfter = meanLuminance(result, width, 120, 120, 5)
        // Tom da região corrigida casa com o entorno (nada de
        // remendo claro nem mancha escura sobrando).
        assertTrue(
            "centro $centerAfter vs entorno $surroundBefore",
            abs(centerAfter - surroundBefore) < 14f
        )
        // Textura de verdade: o grão continua (disco liso = borrão).
        val texture = luminanceStdDev(result, width, 120, 120, 6)
        assertTrue("textura $texture deveria ter grão", texture > 2.0f)
        // O vermelho da espinha sumiu.
        val center = result[120 * width + 120]
        val redness = FaceRetouchMath.red(center) -
            FaceRetouchMath.green(center)
        assertTrue("vermelhidão $redness", redness < 70)
    }

    @Test
    fun suavizarPele_naoTocaOrelha() {
        val width = 400
        val height = 400
        val pixels = skinPixels(width, height)
        val masks = FaceMaskMath.build(listOf(syntheticFace()), width, height)
        val result = FaceRetouchMath.apply(
            pixels, width, height,
            FaceRetouch(skin = 100f),
            listOf(syntheticFace()),
            masks
        )
        val earIndex = (0.52f * 399).toInt() * width +
            (0.24f * 399).toInt()
        assertEquals(pixels[earIndex], result[earIndex])
        // E a bochecha suavizou (detalhe fino menor que o original).
        val cheekStdBefore = luminanceStdDev(pixels, width, 160, 220, 14)
        val cheekStdAfter = luminanceStdDev(result, width, 160, 220, 14)
        assertTrue(cheekStdAfter < cheekStdBefore)
    }

    @Test
    fun portaoDeCorDoDente() {
        val tooth = FaceRetouchMath.argb(225, 218, 200)
        val lip = FaceRetouchMath.argb(190, 70, 80)
        val gum = FaceRetouchMath.argb(205, 110, 115)
        val shadow = FaceRetouchMath.argb(40, 35, 35)
        assertTrue(FaceRetouchMath.teethColorGate(tooth) > 0.7f)
        assertTrue(FaceRetouchMath.teethColorGate(lip) < 0.1f)
        assertTrue(FaceRetouchMath.teethColorGate(gum) < 0.35f)
        assertTrue(FaceRetouchMath.teethColorGate(shadow) < 0.05f)
    }

    @Test
    fun doseDoAuto_peleLisaMenorEDenteClaroMenor() {
        val width = 400
        val height = 400
        val masks = FaceMaskMath.build(listOf(syntheticFace()), width, height)
        // Foto lisa + dente já claro.
        val smooth = IntArray(width * height) {
            FaceRetouchMath.argb(200, 160, 130)
        }
        paintDisc(
            smooth, width, 200, 265, 16,
            FaceRetouchMath.argb(242, 240, 235)
        )
        val smoothDose = FaceAutoMath.dose(smooth, width, height, masks)
        // Foto áspera (grão forte) + dente escuro/amarelado.
        val rough = skinPixels(width, height)
        paintDisc(
            rough, width, 200, 265, 16,
            FaceRetouchMath.argb(168, 150, 105)
        )
        val roughDose = FaceAutoMath.dose(rough, width, height, masks)
        assertTrue(
            "pele lisa ${smoothDose.skin} < áspera ${roughDose.skin}",
            smoothDose.skin < roughDose.skin
        )
        assertTrue(smoothDose.skin in 25f..70f)
        assertTrue(
            "dente claro ${smoothDose.teeth} < escuro ${roughDose.teeth}",
            smoothDose.teeth < roughDose.teeth
        )
        assertTrue(roughDose.teeth in 18f..68f)
        assertTrue(smoothDose.eyes in 28f..62f)
    }

    @Test
    fun auto_achaEspinhaMasNaoApagaPinta() {
        val width = 400
        val height = 400
        val pixels = skinPixels(width, height)
        // Espinha evidente na bochecha esquerda.
        paintDisc(
            pixels, width, 160, 220, 6,
            FaceRetouchMath.argb(225, 75, 65)
        )
        // Pinta escura na bochecha direita: NÃO pode ser corrigida.
        paintDisc(
            pixels, width, 240, 220, 5,
            FaceRetouchMath.argb(70, 45, 35)
        )
        val masks = FaceMaskMath.build(listOf(syntheticFace()), width, height)
        val found = FaceAutoMath.blemishes(pixels, width, height, masks)
        assertTrue("deveria achar a espinha", found.isNotEmpty())
        assertTrue(found.size <= FaceAutoMath.MAX_AUTO_CORRECTIONS)
        assertTrue(found.all { it.auto })
        val nearPimple = found.any {
            abs(it.x - 0.40f) < 0.03f && abs(it.y - 0.55f) < 0.03f
        }
        assertTrue("correção perto da espinha", nearPimple)
        val nearMole = found.any {
            abs(it.x - 0.60f) < 0.03f && abs(it.y - 0.55f) < 0.03f
        }
        assertTrue("pinta não se apaga", !nearMole)
    }

    @Test
    fun receita_jsonAntigoAbreEPresetNaoCarregaRetoque() {
        // JSON v7 (sem o campo face) decodifica com identidade.
        val old = RecipeJson.decodeRecipe(
            """{"version":7,"exposure":0.5}"""
        )
        assertTrue(old != null)
        assertEquals(FaceRetouch.IDENTITY, old?.face)
        assertEquals(Recipe.CURRENT_VERSION, old?.version)
        // Ida e volta com retoque.
        val recipe = Recipe(
            face = FaceRetouch(
                skin = 55f,
                teeth = 50f,
                eyes = 45f,
                corrections = listOf(
                    FaceCorrection(0.4f, 0.55f, 0.016f, auto = true)
                )
            )
        )
        val decoded = RecipeJson.decodeRecipe(RecipeJson.encodeRecipe(recipe))
        assertEquals(recipe.face, decoded?.face)
        // Preset não carrega retoque: o atual fica.
        val applied = recipe.interpolatedTo(
            Recipe(
                contrast = 20f,
                face = FaceRetouch(skin = 90f)
            ),
            1f
        )
        assertEquals(55f, applied.face.skin, 0.001f)
        assertEquals(20f, applied.contrast, 0.001f)
        // Clamp segura valores fora do intervalo.
        val clamped = FaceRetouch(
            skin = 250f,
            corrections = listOf(FaceCorrection(2f, -1f, 1f))
        ).clamped()
        assertEquals(100f, clamped.skin, 0.001f)
        assertEquals(1f, clamped.corrections.first().x, 0.001f)
        assertEquals(
            FaceCorrection.MAX_RADIUS_FRACTION,
            clamped.corrections.first().radiusFraction,
            0.001f
        )
    }
}
