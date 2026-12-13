package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Retoque do recorte (12/12): traços apagar/restaurar sobre a
 * máscara, cor parecida conectada com tolerância, zoom ancorado
 * no ponto focal (correção do Renner no preview), geometria
 * exibida↔original e persistência na receita v7.
 */
class BackgroundRetouchTest {

    private fun stroke(
        mode: RetouchMode,
        vararg points: Pair<Float, Float>,
        radius: Float = 0.05f,
        tolerance: Float = RetouchStroke.DEFAULT_TOLERANCE
    ) = RetouchStroke(
        mode = mode,
        radiusFraction = radius,
        tolerance = tolerance,
        points = points.map { RetouchPoint(it.first, it.second) }
    )

    @Test
    fun apagar_zeraAlfaNoCaminhoEPreservaLonge() {
        val w = 100
        val h = 100
        val alpha = FloatArray(w * h) { 1f }
        val out = BackgroundRetouchMath.applyStrokes(
            alpha, w, h,
            listOf(
                stroke(
                    RetouchMode.ERASE,
                    0.1f to 0.5f, 0.9f to 0.5f
                )
            ),
            null
        )
        assertEquals(0f, out[50 * w + 50], 0.001f)
        assertEquals(0f, out[50 * w + 20], 0.001f)
        assertEquals(1f, out[5 * w + 50], 0.001f)
        assertEquals(1f, out[95 * w + 95], 0.001f)
        // A máscara de entrada não é mutada.
        assertEquals(1f, alpha[50 * w + 50], 0.001f)
    }

    @Test
    fun apagar_tracoContinuoSemBuracosEntrePontos() {
        // Dois pontos bem distantes: o meio do caminho também
        // apaga (carimbos interpolados).
        val w = 200
        val h = 40
        val out = BackgroundRetouchMath.applyStrokes(
            FloatArray(w * h) { 1f }, w, h,
            listOf(
                stroke(
                    RetouchMode.ERASE,
                    0.05f to 0.5f, 0.95f to 0.5f,
                    radius = 0.02f
                )
            ),
            null
        )
        for (x in 10 until 190 step 5) {
            assertEquals(
                "buraco no traço em x=$x",
                0f, out[20 * w + x], 0.001f
            )
        }
    }

    @Test
    fun restaurar_trazAlfaDeVolta() {
        val w = 100
        val h = 100
        val out = BackgroundRetouchMath.applyStrokes(
            FloatArray(w * h) { 0f }, w, h,
            listOf(
                stroke(
                    RetouchMode.RESTORE,
                    0.5f to 0.5f
                )
            ),
            null
        )
        assertEquals(1f, out[50 * w + 50], 0.001f)
        assertEquals(0f, out[5 * w + 5], 0.001f)
    }

    @Test
    fun corParecida_apagaSoRegiaoConectadaSemelhante() {
        val w = 20
        val h = 20
        val red = (0xFF shl 24) or (200 shl 16) or (40 shl 8) or 40
        val blue = (0xFF shl 24) or (40 shl 16) or (40 shl 8) or 200
        // Metade esquerda vermelha, direita azul; uma ilha
        // vermelha isolada no meio do azul NÃO pode apagar.
        val pixels = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            when {
                x < 10 -> red
                x in 14..15 && y in 9..10 -> red
                else -> blue
            }
        }
        val out = BackgroundRetouchMath.applyStrokes(
            FloatArray(w * h) { 1f }, w, h,
            listOf(
                stroke(
                    RetouchMode.SIMILAR_COLOR,
                    0.25f to 0.5f,
                    tolerance = 25f
                )
            ),
            pixels
        )
        assertEquals(0f, out[10 * w + 5], 0.001f)
        assertEquals(1f, out[10 * w + 17], 0.001f)
        assertEquals(
            "ilha desconectada não apaga",
            1f, out[10 * w + 14], 0.001f
        )
    }

    @Test
    fun corParecida_toleranciaControlaAlcance() {
        val w = 20
        val h = 4
        // Degradê de vermelho: 100 → 190 da esquerda p/ direita.
        val pixels = IntArray(w * h) { i ->
            val x = i % w
            val r = 100 + x * 5
            (0xFF shl 24) or (r shl 16) or (40 shl 8) or 40
        }
        val alpha = FloatArray(w * h) { 1f }
        val baixa = BackgroundRetouchMath.applyStrokes(
            alpha, w, h,
            listOf(
                stroke(
                    RetouchMode.SIMILAR_COLOR,
                    0.02f to 0.5f, tolerance = 2f
                )
            ),
            pixels
        )
        val alta = BackgroundRetouchMath.applyStrokes(
            alpha, w, h,
            listOf(
                stroke(
                    RetouchMode.SIMILAR_COLOR,
                    0.02f to 0.5f, tolerance = 60f
                )
            ),
            pixels
        )
        val apagadosBaixa = baixa.count { it == 0f }
        val apagadosAlta = alta.count { it == 0f }
        assertTrue(
            "tolerância maior apaga mais ($apagadosBaixa x " +
                "$apagadosAlta)",
            apagadosAlta > apagadosBaixa
        )
        assertTrue(apagadosBaixa > 0)
    }

    @Test
    fun corParecida_foraDoRecorteNaoFazNada() {
        val w = 10
        val h = 10
        val red = (0xFF shl 24) or (200 shl 16)
        val alpha = FloatArray(w * h) { i ->
            if (i % w < 5) 1f else 0f
        }
        val out = BackgroundRetouchMath.applyStrokes(
            alpha, w, h,
            listOf(
                stroke(
                    RetouchMode.SIMILAR_COLOR,
                    0.8f to 0.5f, tolerance = 90f
                )
            ),
            IntArray(w * h) { red }
        )
        assertTrue(
            "tocar fora do recorte não muda a máscara",
            out.contentEquals(alpha)
        )
    }

    @Test
    fun zoomFocal_pontoForaDoCentroFicaSobOsDedos() {
        // Correção do Renner: pinça no canto NÃO força p/ centro.
        val areaW = 400f
        val areaH = 500f
        val centerX = areaW / 2f
        val centerY = areaH / 2f
        val centroidX = 60f
        val centroidY = 90f
        val zoom = RetouchZoom().pinch(
            prevCentroidX = centroidX,
            prevCentroidY = centroidY,
            centroidX = centroidX,
            centroidY = centroidY,
            scaleFactor = 2.5f,
            centerX = centerX,
            centerY = centerY,
            areaWidth = areaW,
            areaHeight = areaH
        )
        assertEquals(2.5f, zoom.scale, 0.001f)
        // Ponto da foto que estava sob os dedos (escala 1, sem
        // deslocamento): o próprio centroide. Depois da pinça ele
        // tem que continuar sob o centroide.
        val screenX = centerX +
            (centroidX - centerX) * zoom.scale + zoom.offsetX
        val screenY = centerY +
            (centroidY - centerY) * zoom.scale + zoom.offsetY
        assertEquals(centroidX, screenX, 0.01f)
        assertEquals(centroidY, screenY, 0.01f)
    }

    @Test
    fun zoom_panNaoRecentralizaEVoltarA100Encaixa() {
        val zoom = RetouchZoom(scale = 2f, offsetX = 50f, offsetY = -30f)
        val panned = zoom.pan(20f, 10f, 400f, 500f)
        assertEquals(70f, panned.offsetX, 0.001f)
        assertEquals(-20f, panned.offsetY, 0.001f)
        // Pan além da borda para na borda, não volta ao centro.
        val clamped = zoom.pan(10_000f, 0f, 400f, 500f)
        assertEquals(200f, clamped.offsetX, 0.001f)
        // Voltar a 100% encaixa (deslocamento zerado).
        val fit = zoom.zoomBy(0.5f, 400f, 500f)
        assertEquals(1f, fit.scale, 0.001f)
        assertEquals(0f, fit.offsetX, 0.001f)
        assertEquals(0f, fit.offsetY, 0.001f)
        // Escala tem teto.
        assertEquals(
            RetouchZoom.MAX_SCALE,
            zoom.zoomBy(100f, 400f, 500f).scale,
            0.001f
        )
    }

    @Test
    fun geometria_idaEVoltaComCorteGiroFlipEEndireitar() {
        val geometries = listOf(
            Geometry(),
            Geometry(crop = CropRect(0.1f, 0.2f, 0.9f, 0.8f)),
            Geometry(rotationDegrees = 90),
            Geometry(rotationDegrees = 270, flipHorizontal = true),
            Geometry(straightenDegrees = 6f),
            Geometry(
                rotationDegrees = 90,
                flipVertical = true,
                straightenDegrees = -4f,
                crop = CropRect(0.05f, 0.05f, 0.95f, 0.9f)
            )
        )
        val original = RetouchPoint(0.35f, 0.62f)
        for (geometry in geometries) {
            val displayed = RetouchGeometry.originalToDisplayed(
                original, geometry, 400, 300
            )
            val back = RetouchGeometry.displayedToOriginal(
                displayed.x, displayed.y,
                geometry, 400, 300
            )
            assertTrue(
                "ida e volta $geometry: $back",
                abs(back.x - original.x) < 0.02f &&
                    abs(back.y - original.y) < 0.02f
            )
        }
    }

    @Test
    fun receitaV7_tracosSobrevivemRoundTripEV6Abre() {
        val recipe = Recipe(
            background = BackgroundRemoval(
                applied = true,
                retouch = listOf(
                    stroke(
                        RetouchMode.ERASE,
                        0.2f to 0.3f, 0.4f to 0.5f
                    ),
                    stroke(
                        RetouchMode.SIMILAR_COLOR,
                        0.7f to 0.7f, tolerance = 40f
                    )
                )
            )
        )
        val restored = RecipeJson.decodeRecipe(RecipeJson.encodeRecipe(recipe))
        assertEquals(7, restored?.version)
        assertEquals(
            recipe.background.retouch,
            restored?.background?.retouch
        )
        // JSON v6 (sem retoque) abre com lista vazia.
        val v6 = """{"version":6,"background":{"applied":true,""" +
            """"kind":"WHITE","feather":0.5}}"""
        val old = RecipeJson.decodeRecipe(v6)
        assertTrue(old?.background?.applied == true)
        assertTrue(old?.background?.retouch?.isEmpty() == true)
    }

    @Test
    fun historico_cancelarPreviaNaoEmpilha() {
        val history = EditHistory(Recipe(exposure = 0f))
        history.preview(Recipe(exposure = 1f))
        history.preview(Recipe(exposure = 2f))
        history.cancelPreview()
        assertEquals(0f, history.current.exposure, 0.001f)
        assertTrue(!history.canUndo)
    }
}
