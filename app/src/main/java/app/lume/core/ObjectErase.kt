package app.lume.core

import kotlinx.serialization.Serializable
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Apagar objeto (receita v9, em teste): a pessoa/coisa pintada
 * some e o fundo é reconstruído pelo MI-GAN no aparelho (ver
 * imaging/ObjectEraseEngine). A ESCOLHA mora aqui — cada
 * apagada é a lista de traços pintados, em coordenadas
 * normalizadas da foto ORIGINAL (mesmo espaço da máscara do
 * Remover fundo e das correções do Retoque); o resultado NÃO
 * mora na receita: é recalculado deterministicamente ao
 * reabrir/exportar (o modelo é o mesmo, a máscara é a mesma).
 * Na sessão, o resultado fica em cache para o render não
 * rodar o modelo a cada movimento.
 *
 * Ordem de composição (preview = exportação): apagar objeto
 * sobre a foto original → cor → retoque de rosto → geometria
 * → remover fundo. Preset NÃO carrega apagada.
 *
 * Ressalva registrada: o MI-GAN é MIT (código e pesos), mas
 * foi treinado no Places2, cujos termos são de pesquisa não
 * comercial. Isso não trava o teste; antes de cobrar pelo
 * recurso, confirmar esse ponto. Nenhum copy promete venda.
 */

/** Estado da ferramenta na tela (download/inferência assíncronos). */
enum class ObjectToolStatus {
    IDLE, DOWNLOADING_MODEL, READY, PROCESSING, FAILED
}

/** Um traço do pincel (pinta) ou da borracha (desmarca). */
@Serializable
data class ObjectPaintStroke(
    /** true = pincel (marca p/ apagar); false = borracha. */
    val paint: Boolean = true,
    /** Raio, fração do lado maior da foto original. */
    val radiusFraction: Float = DEFAULT_RADIUS_FRACTION,
    /** Pontos normalizados 0..1 da foto original, em ordem. */
    val points: List<RetouchPoint> = emptyList()
) {
    fun clamped(): ObjectPaintStroke = copy(
        radiusFraction = radiusFraction.coerceIn(
            MIN_RADIUS_FRACTION, MAX_RADIUS_FRACTION
        ),
        points = points.take(MAX_POINTS).map {
            RetouchPoint(
                it.x.coerceIn(-0.1f, 1.1f),
                it.y.coerceIn(-0.1f, 1.1f)
            )
        }
    )

    companion object {
        const val DEFAULT_RADIUS_FRACTION: Float = 0.035f
        const val MIN_RADIUS_FRACTION: Float = 0.004f
        const val MAX_RADIUS_FRACTION: Float = 0.16f
        const val MAX_POINTS: Int = 2000

        /** Slider de tamanho (1..100) → raio na foto. */
        fun radiusFraction(brushSize: Float): Float =
            0.006f + brushSize.coerceIn(1f, 100f) / 100f * 0.094f
    }
}

/** Uma apagada: os traços pintados de uma vez (um passo). */
@Serializable
data class ObjectErasure(
    val strokes: List<ObjectPaintStroke> = emptyList()
) {
    fun clamped(): ObjectErasure = copy(
        strokes = strokes.takeLast(MAX_STROKES)
            .map { it.clamped() }
            .filter { it.points.isNotEmpty() }
    )

    companion object {
        const val MAX_STROKES: Int = 200
    }
}

@Serializable
data class ObjectErase(
    /** Apagadas em ordem de aplicação. Vazia = nada apagado. */
    val erasures: List<ObjectErasure> = emptyList()
) {
    val isApplied: Boolean get() = erasures.isNotEmpty()

    fun clamped(): ObjectErase = copy(
        erasures = erasures.takeLast(MAX_ERASURES)
            .map { it.clamped() }
            .filter { it.strokes.isNotEmpty() }
    )

    companion object {
        const val MAX_ERASURES: Int = 50
        /** Cobertura máxima da máscara (fração da foto). */
        const val MAX_COVERAGE: Float = 0.45f
        val IDENTITY: ObjectErase = ObjectErase()
    }
}

/** Retângulo em pixels (recorte em volta do buraco). */
data class EraseRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val isEmpty: Boolean get() = width <= 0 || height <= 0
}

/**
 * Matemática pura do Apagar objeto (sem Android): rasteriza a
 * máscara dos traços, mede cobertura, recorta em volta do
 * buraco e funde a costura. Testada em ObjectEraseTest.
 */
object ObjectEraseMath {

    /**
     * Máscara binária (1 = apagar, 0 = manter) em [width]×[height],
     * carimbando discos interpolados entre pontos (sem buracos
     * no traço rápido). Borracha carimba 0 por cima.
     */
    fun rasterize(
        strokes: List<ObjectPaintStroke>,
        width: Int,
        height: Int
    ): FloatArray {
        val mask = FloatArray(width * height)
        if (width <= 0 || height <= 0) return mask
        val longest = max(width, height).toFloat()
        for (stroke in strokes) {
            val radius = stroke.radiusFraction.coerceIn(
                ObjectPaintStroke.MIN_RADIUS_FRACTION,
                ObjectPaintStroke.MAX_RADIUS_FRACTION
            ) * longest
            val value = if (stroke.paint) 1f else 0f
            var prev: RetouchPoint? = null
            for (point in stroke.points) {
                val from = prev ?: point
                stampSegment(
                    mask, width, height,
                    from.x * (width - 1), from.y * (height - 1),
                    point.x * (width - 1), point.y * (height - 1),
                    radius, value
                )
                prev = point
            }
        }
        return mask
    }

    private fun stampSegment(
        mask: FloatArray,
        width: Int,
        height: Int,
        x0: Float, y0: Float,
        x1: Float, y1: Float,
        radius: Float,
        value: Float
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val distance = sqrt(dx * dx + dy * dy)
        val steps = max(1, ceil(distance / max(1f, radius * 0.5f)).toInt())
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            stampDisc(
                mask, width, height,
                x0 + dx * t, y0 + dy * t, radius, value
            )
        }
    }

    private fun stampDisc(
        mask: FloatArray,
        width: Int,
        height: Int,
        cx: Float, cy: Float,
        radius: Float,
        value: Float
    ) {
        val left = max(0, floor(cx - radius).toInt())
        val right = min(width - 1, ceil(cx + radius).toInt())
        val top = max(0, floor(cy - radius).toInt())
        val bottom = min(height - 1, ceil(cy + radius).toInt())
        val r2 = radius * radius
        for (y in top..bottom) {
            val dy = y - cy
            val row = y * width
            for (x in left..right) {
                val dx = x - cx
                if (dx * dx + dy * dy <= r2) {
                    mask[row + x] = value
                }
            }
        }
    }

    /** Fração da foto coberta pela máscara (0..1). */
    fun coverage(mask: FloatArray): Float {
        if (mask.isEmpty()) return 0f
        var count = 0
        for (v in mask) if (v > 0.5f) count++
        return count.toFloat() / mask.size
    }

    /**
     * Recorte em volta do buraco com margem de contexto (o
     * modelo reconstrói melhor vendo o entorno; o pipeline
     * interno recorta de novo e reduz a 512). Margem = 40% do
     * lado do buraco, no mínimo 8% do lado maior da foto.
     * Null = máscara vazia.
     */
    fun cropRect(
        mask: FloatArray,
        width: Int,
        height: Int
    ): EraseRect? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (mask[row + x] > 0.5f) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < 0) return null
        val holeW = maxX - minX + 1
        val holeH = maxY - minY + 1
        val margin = max(
            (max(holeW, holeH) * 0.4f).roundToInt(),
            (max(width, height) * 0.08f).roundToInt()
        )
        return EraseRect(
            left = max(0, minX - margin),
            top = max(0, minY - margin),
            right = min(width, maxX + 1 + margin),
            bottom = min(height, maxY + 1 + margin)
        )
    }

    /**
     * Alfa de costura: máscara suavizada (box blur separável,
     * [radius] px) para a borda do remendo fundir sem linha.
     * Longe do buraco o alfa é 0 exato — pixel idêntico ao
     * original por construção.
     */
    fun featherAlpha(
        mask: FloatArray,
        width: Int,
        height: Int,
        radius: Int
    ): FloatArray {
        if (radius <= 0 || width <= 0 || height <= 0) {
            return mask.copyOf()
        }
        val tmp = FloatArray(mask.size)
        val out = FloatArray(mask.size)
        // Horizontal.
        for (y in 0 until height) {
            val row = y * width
            var sum = 0f
            for (x in -radius..radius) {
                sum += mask[row + x.coerceIn(0, width - 1)]
            }
            val window = (2 * radius + 1).toFloat()
            for (x in 0 until width) {
                tmp[row + x] = sum / window
                val leave = mask[row + (x - radius).coerceIn(0, width - 1)]
                val enter = mask[row + (x + radius + 1).coerceIn(0, width - 1)]
                sum += enter - leave
            }
        }
        // Vertical.
        for (x in 0 until width) {
            var sum = 0f
            for (y in -radius..radius) {
                sum += tmp[y.coerceIn(0, height - 1) * width + x]
            }
            val window = (2 * radius + 1).toFloat()
            for (y in 0 until height) {
                out[y * width + x] = (sum / window).coerceIn(0f, 1f)
                val leave = tmp[(y - radius).coerceIn(0, height - 1) * width + x]
                val enter = tmp[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                sum += enter - leave
            }
        }
        return out
    }

    /**
     * Compõe [patch] (resultado do modelo no recorte) sobre
     * [original] usando [alpha] (mesmo tamanho do recorte):
     * alfa 0 = pixel original idêntico, alfa 1 = modelo.
     * Devolve array novo; não muta as entradas.
     */
    fun composite(
        original: IntArray,
        patch: IntArray,
        alpha: FloatArray
    ): IntArray {
        val out = original.copyOf()
        val n = min(original.size, min(patch.size, alpha.size))
        for (i in 0 until n) {
            val a = alpha[i].coerceIn(0f, 1f)
            if (a <= 0f) continue
            if (a >= 1f) {
                out[i] = patch[i]
                continue
            }
            val o = original[i]
            val p = patch[i]
            val r = blendChannel(o shr 16, p shr 16, a)
            val g = blendChannel(o shr 8, p shr 8, a)
            val b = blendChannel(o, p, a)
            out[i] = (o and 0xFF000000.toInt()) or
                (r shl 16) or (g shl 8) or b
        }
        return out
    }

    private fun blendChannel(original: Int, patch: Int, a: Float): Int {
        val o = original and 0xFF
        val p = patch and 0xFF
        return (o + (p - o) * a).roundToInt().coerceIn(0, 255)
    }

    /**
     * Pixels ARGB → tensor planar RGB uint8 (NCHW sem o batch):
     * [R...][G...][B...], byte cru 0..255 — o formato de
     * entrada `image` do pipeline MI-GAN.
     */
    fun toPlanarRgb(pixels: IntArray): ByteArray {
        val out = ByteArray(pixels.size * 3)
        val n = pixels.size
        for (i in 0 until n) {
            val p = pixels[i]
            out[i] = (p shr 16).toByte()
            out[n + i] = (p shr 8).toByte()
            out[2 * n + i] = p.toByte()
        }
        return out
    }

    /**
     * Máscara (1 = apagar) → tensor `mask` do MI-GAN: binário
     * uint8 com polaridade INVERTIDA do senso comum —
     * 255 = manter, 0 = buraco a preencher.
     */
    fun toModelMask(mask: FloatArray): ByteArray {
        val out = ByteArray(mask.size)
        for (i in mask.indices) {
            out[i] = if (mask[i] > 0.5f) 0 else 0xFF.toByte()
        }
        return out
    }

    /** Tensor planar RGB uint8 → pixels ARGB (alfa opaco). */
    fun fromPlanarRgb(bytes: ByteArray, pixelCount: Int): IntArray {
        val out = IntArray(pixelCount)
        for (i in 0 until pixelCount) {
            val r = bytes[i].toInt() and 0xFF
            val g = bytes[pixelCount + i].toInt() and 0xFF
            val b = bytes[2 * pixelCount + i].toInt() and 0xFF
            out[i] = 0xFF000000.toInt() or
                (r shl 16) or (g shl 8) or b
        }
        return out
    }
}
