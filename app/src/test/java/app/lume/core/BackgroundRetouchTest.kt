package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals(8, restored?.version)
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

    // ---- Pincel ao vivo (13/12): o efeito tem que aparecer
    // DURANTE o arrasto, não só ao soltar o dedo. ----

    @Test
    fun filaAoVivo_publicaIntermediarioSemCancelarEmVoo() {
        // Simula o arrasto: prévias chegam enquanto um render
        // roda. O render em voo termina e publica o estado
        // intermediário; só a prévia mais recente fica pendente.
        val queue = LatestOnlyQueue<Int>()
        val owner = queue.submit(1)
        assertTrue(owner != null)
        // Arrasto continua: 2, 3, 4 chegam com o render 1 em voo.
        assertNull(queue.submit(2))
        assertNull(queue.submit(3))
        assertNull(queue.submit(4))
        // Render 1 publica (intermediário, antes do fim do
        // toque) e o próximo é o mais recente — 2 e 3, que o
        // dedo já passou, são descartados sem travar a fila.
        assertEquals(4, queue.next(owner!!))
        // Render 4 publica e a fila fica livre para o próximo
        // traço começar um laço novo.
        assertNull(queue.next(owner))
        assertTrue(queue.submit(5) != null)
    }

    @Test
    fun filaAoVivo_renderCompletoDescartaPendente() {
        val queue = LatestOnlyQueue<Int>()
        val owner = queue.submit(1)!!
        assertNull(queue.submit(2))
        // Confirmar/cancelar/slider: render completo assume e o
        // pendente do pincel não roda depois por cima dele.
        queue.clearPending()
        assertNull(queue.next(owner))
    }

    @Test
    fun filaAoVivo_lacoVelhoNaoConsomePendenteAposReset() {
        val queue = LatestOnlyQueue<Int>()
        val oldOwner = queue.submit(1)!!
        // Troca de foto no meio do render.
        queue.reset()
        val newOwner = queue.submit(2)!!
        assertNull(queue.submit(3))
        // O laço velho termina: não consome o 3 nem libera a fila.
        assertNull(queue.next(oldOwner))
        assertEquals(3, queue.next(newOwner))
        assertNull(queue.next(newOwner))
    }

    @Test
    fun extensao_arrastoGanhandoPontosEIncremental() {
        val applied = listOf(
            stroke(RetouchMode.ERASE, 0.2f to 0.5f, 0.3f to 0.5f)
        )
        val next = listOf(
            stroke(
                RetouchMode.ERASE,
                0.2f to 0.5f, 0.3f to 0.5f, 0.45f to 0.55f
            )
        )
        val extension = BackgroundRetouchMath.extensionOf(
            applied, next
        )
        assertEquals(2, extension?.fromPoint)
        assertEquals(next.last(), extension?.stroke)
        // Região suja inclui o ponto anterior ao pedaço novo.
        assertEquals(2, extension?.dirtyPoints?.size)
    }

    @Test
    fun extensao_tracoNovoDeApagarERestaurarEIncremental() {
        val applied = listOf(
            stroke(RetouchMode.ERASE, 0.2f to 0.5f)
        )
        val next = applied + stroke(
            RetouchMode.RESTORE, 0.6f to 0.5f, 0.7f to 0.5f
        )
        val extension = BackgroundRetouchMath.extensionOf(
            applied, next
        )
        assertEquals(0, extension?.fromPoint)
        assertEquals(next.last(), extension?.stroke)
    }

    @Test
    fun extensao_desfazerCancelarECorParecidaNaoSaoIncrementais() {
        val one = listOf(stroke(RetouchMode.ERASE, 0.2f to 0.5f))
        val two = one + stroke(RetouchMode.ERASE, 0.6f to 0.5f)
        // Desfazer / 2º dedo cancelando: lista encolhe.
        assertNull(BackgroundRetouchMath.extensionOf(two, one))
        assertNull(
            BackgroundRetouchMath.extensionOf(one, emptyList())
        )
        // Cor parecida é flood fill, não carimbo.
        assertNull(
            BackgroundRetouchMath.extensionOf(
                one,
                one + stroke(RetouchMode.SIMILAR_COLOR, 0.6f to 0.5f)
            )
        )
        // Mesmo tamanho sem ganhar ponto, ou raio trocado no meio.
        assertNull(BackgroundRetouchMath.extensionOf(one, one))
        assertNull(
            BackgroundRetouchMath.extensionOf(
                one,
                listOf(
                    stroke(
                        RetouchMode.ERASE,
                        0.2f to 0.5f, 0.3f to 0.5f,
                        radius = 0.09f
                    )
                )
            )
        )
    }

    @Test
    fun carimboIncremental_identicoAoTracoInteiro() {
        // Pintar em lotes durante o arrasto (ponto a ponto, como
        // as prévias chegam) tem que dar o MESMO alfa que aplicar
        // o traço final de uma vez — senão o que se vê ao vivo
        // mudaria ao confirmar.
        val w = 160
        val h = 120
        val points = listOf(
            0.1f to 0.2f, 0.25f to 0.35f, 0.4f to 0.3f,
            0.55f to 0.55f, 0.7f to 0.5f, 0.85f to 0.75f
        )
        val full = stroke(RetouchMode.ERASE, *points.toTypedArray())
        val expected = BackgroundRetouchMath.applyStrokes(
            FloatArray(w * h) { 1f }, w, h, listOf(full), null
        )
        val live = FloatArray(w * h) { 1f }
        var applied = emptyList<RetouchStroke>()
        for (count in 1..points.size) {
            val next = listOf(
                stroke(
                    RetouchMode.ERASE,
                    *points.subList(0, count).toTypedArray()
                )
            )
            val extension = BackgroundRetouchMath.extensionOf(
                applied, next
            )!!
            BackgroundRetouchMath.stampStrokeFrom(
                live, w, h, extension.stroke,
                target = 0f, fromPoint = extension.fromPoint
            )
            applied = next
            // Intermediário já apagou até o ponto atual: o efeito
            // existe antes do fim do toque.
            val point = points[count - 1]
            val cx = (point.first * (w - 1)).toInt()
            val cy = (point.second * (h - 1)).toInt()
            assertEquals(0f, live[cy * w + cx], 0.001f)
        }
        for (index in expected.indices) {
            assertEquals(expected[index], live[index], 0.0001f)
        }
    }

    @Test
    fun carimboIncremental_restaurarSobreApagadoIdentico() {
        val w = 120
        val h = 90
        val erase = stroke(
            RetouchMode.ERASE, 0.1f to 0.5f, 0.9f to 0.5f,
            radius = 0.08f
        )
        val restorePoints = listOf(
            0.3f to 0.5f, 0.5f to 0.45f, 0.7f to 0.5f
        )
        val restore = stroke(
            RetouchMode.RESTORE, *restorePoints.toTypedArray(),
            radius = 0.05f
        )
        val expected = BackgroundRetouchMath.applyStrokes(
            FloatArray(w * h) { 1f }, w, h,
            listOf(erase, restore), null
        )
        val live = BackgroundRetouchMath.applyStrokes(
            FloatArray(w * h) { 1f }, w, h, listOf(erase), null
        )
        var applied = listOf(erase)
        for (count in 1..restorePoints.size) {
            val next = listOf(
                erase,
                stroke(
                    RetouchMode.RESTORE,
                    *restorePoints.subList(0, count).toTypedArray(),
                    radius = 0.05f
                )
            )
            val extension = BackgroundRetouchMath.extensionOf(
                applied, next
            )!!
            BackgroundRetouchMath.stampStrokeFrom(
                live, w, h, extension.stroke,
                target = 1f, fromPoint = extension.fromPoint
            )
            applied = next
        }
        for (index in expected.indices) {
            assertEquals(expected[index], live[index], 0.0001f)
        }
    }
}
