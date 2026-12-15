package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Apagar objeto (v9): máscara dos traços, cobertura, recorte
 * com contexto, costura fundida (fora da máscara pixel
 * idêntico), tensores do MI-GAN (polaridade invertida) e
 * receita v9 abrindo JSON antigo. O modelo real não roda no
 * CI — qualidade só a foto do Renner prova.
 */
class ObjectEraseTest {

    private fun stroke(
        paint: Boolean = true,
        radius: Float = 0.05f,
        vararg points: Pair<Float, Float>
    ): ObjectPaintStroke = ObjectPaintStroke(
        paint = paint,
        radiusFraction = radius,
        points = points.map { RetouchPoint(it.first, it.second) }
    )

    @Test
    fun mascaraPintaEBorrachaDesmarca() {
        val mask = ObjectEraseMath.rasterize(
            listOf(
                stroke(true, 0.1f, 0.5f to 0.5f),
                stroke(false, 0.05f, 0.5f to 0.5f)
            ),
            100, 100
        )
        // Centro desmarcado pela borracha; anel continua pintado.
        assertEquals(0f, mask[50 * 100 + 50], 0f)
        assertEquals(1f, mask[50 * 100 + 58], 0f)
        assertEquals(0f, mask[0], 0f)
    }

    @Test
    fun tracoRapidoNaoDeixaBuraco() {
        val mask = ObjectEraseMath.rasterize(
            listOf(stroke(true, 0.02f, 0.1f to 0.5f, 0.9f to 0.5f)),
            200, 100
        )
        for (x in 20..180 step 10) {
            assertEquals("x=$x", 1f, mask[50 * 200 + x], 0f)
        }
    }

    @Test
    fun coberturaMedeFracaoPintada() {
        val mask = FloatArray(100) { if (it < 25) 1f else 0f }
        assertEquals(0.25f, ObjectEraseMath.coverage(mask), 0.001f)
        assertEquals(0f, ObjectEraseMath.coverage(FloatArray(0)), 0f)
    }

    @Test
    fun recorteTemMargemDeContexto() {
        val mask = ObjectEraseMath.rasterize(
            listOf(stroke(true, 0.05f, 0.5f to 0.5f)), 200, 200
        )
        val rect = ObjectEraseMath.cropRect(mask, 200, 200)
        assertNotNull(rect)
        rect!!
        // Buraco ~20px no centro; recorte bem maior (contexto).
        assertTrue(rect.width > 40)
        assertTrue(rect.left < 90 && rect.right > 110)
        assertTrue(rect.left >= 0 && rect.right <= 200)
    }

    @Test
    fun mascaraVaziaSemRecorte() {
        assertNull(
            ObjectEraseMath.cropRect(FloatArray(100 * 100), 100, 100)
        )
    }

    @Test
    fun costuraForaDaMascaraPixelIdentico() {
        val original = IntArray(100 * 100) { 0xFF204060.toInt() }
        val patch = IntArray(100 * 100) { 0xFFFF0000.toInt() }
        val mask = ObjectEraseMath.rasterize(
            listOf(stroke(true, 0.1f, 0.5f to 0.5f)), 100, 100
        )
        val alpha = ObjectEraseMath.featherAlpha(mask, 100, 100, 3)
        val out = ObjectEraseMath.composite(original, patch, alpha)
        // Canto longe do buraco: idêntico ao original.
        assertEquals(original[0], out[0])
        assertEquals(original[99 * 100 + 99], out[99 * 100 + 99])
        // Centro do buraco: modelo puro.
        assertEquals(patch[50 * 100 + 50], out[50 * 100 + 50])
        // Borda da costura: mistura entre os dois (sem degrau).
        val edge = out[50 * 100 + 61]
        assertTrue(edge != original[0] && edge != patch[0])
    }

    @Test
    fun tensorImagemPlanarRgb() {
        val pixels = intArrayOf(
            0xFF112233.toInt(), 0xFF445566.toInt()
        )
        val bytes = ObjectEraseMath.toPlanarRgb(pixels)
        assertEquals(6, bytes.size)
        assertEquals(0x11.toByte(), bytes[0])
        assertEquals(0x44.toByte(), bytes[1])
        assertEquals(0x22.toByte(), bytes[2])
        assertEquals(0x55.toByte(), bytes[3])
        assertEquals(0x33.toByte(), bytes[4])
        assertEquals(0x66.toByte(), bytes[5])
        val back = ObjectEraseMath.fromPlanarRgb(bytes, 2)
        assertEquals(pixels[0], back[0])
        assertEquals(pixels[1], back[1])
    }

    @Test
    fun tensorMascaraPolaridadeInvertida() {
        // MI-GAN: 255 = manter, 0 = buraco. Erro clássico.
        val bytes = ObjectEraseMath.toModelMask(
            floatArrayOf(1f, 0f, 1f, 0f)
        )
        assertEquals(0.toByte(), bytes[0])
        assertEquals(0xFF.toByte(), bytes[1])
        assertEquals(0.toByte(), bytes[2])
        assertEquals(0xFF.toByte(), bytes[3])
    }

    @Test
    fun receitaV9PresetNaoCarregaApagada() {
        val recipe = Recipe(
            objectErase = ObjectErase(
                erasures = listOf(
                    ObjectErasure(
                        strokes = listOf(
                            stroke(true, 0.05f, 0.5f to 0.5f)
                        )
                    )
                )
            )
        )
        assertEquals(9, Recipe.CURRENT_VERSION)
        assertTrue(recipe.objectErase.isApplied)
        val blended = recipe.interpolatedTo(
            Recipe(contrast = 50f), 1f
        )
        assertEquals(recipe.objectErase, blended.objectErase)
    }

    @Test
    fun jsonAntigoAbreSemApagada() {
        val old = RecipeJson.decodeRecipe(
            """{"version":8,"contrast":10.0}"""
        )
        assertNotNull(old)
        assertEquals(Recipe.CURRENT_VERSION, old!!.version)
        assertTrue(!old.objectErase.isApplied)
    }

    @Test
    fun apagadaSobreviveAoJson() {
        val recipe = Recipe(
            objectErase = ObjectErase(
                erasures = listOf(
                    ObjectErasure(
                        strokes = listOf(
                            stroke(
                                true, 0.05f,
                                0.2f to 0.3f, 0.4f to 0.5f
                            ),
                            stroke(false, 0.02f, 0.3f to 0.4f)
                        )
                    )
                )
            )
        )
        val decoded = RecipeJson.decodeRecipe(
            RecipeJson.encodeRecipe(recipe)
        )
        assertEquals(recipe.objectErase, decoded?.objectErase)
    }
}
