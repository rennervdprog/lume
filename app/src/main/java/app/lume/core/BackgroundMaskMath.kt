package app.lume.core

import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Matemática pura da máscara de assunto (sem Android, testável em
 * JVM): a confiança 0..1 por pixel que o ML Kit devolve vira alfa
 * utilizável aqui — limpeza de ilhas, aperto de borda (tira o halo
 * da cor do fundo antigo) e feather (suavizar borda).
 *
 * A máscara crua do ML Kit já é suave (confiança, não binária);
 * estas três passadas são o "melhorar ela" da V1: sem ilha
 * solta piscando no fundo, sem franja clara em volta do cabelo e
 * com a borda dosável pelo slider — igual no preview e na
 * exportação, porque os dois chamam o mesmo caminho.
 */
object BackgroundMaskMath {

    /** Fração de pixels com confiança acima de [threshold]. */
    fun coverage(alpha: FloatArray, threshold: Float = 0.5f): Float {
        if (alpha.isEmpty()) return 0f
        var count = 0
        for (value in alpha) {
            if (value > threshold) count++
        }
        return count.toFloat() / alpha.size
    }

    /**
     * Remove ilhas pequenas de "assunto" soltas no fundo (ruído da
     * segmentação): componentes conexos (4 direções) acima de 0.5
     * menores que [minAreaFraction] da imagem são zerados. O maior
     * componente NUNCA é removido, mesmo pequeno — um produto
     * distante continua sendo o assunto.
     */
    fun removeSmallIslands(
        alpha: FloatArray,
        width: Int,
        height: Int,
        minAreaFraction: Float = 0.0002f
    ): FloatArray {
        val total = width * height
        if (total <= 0 || alpha.size < total) return alpha.copyOf()
        val minArea = maxOf(24, (total * minAreaFraction).roundToInt())
        val labels = IntArray(total) { -1 }
        val areas = ArrayList<Int>()
        val stack = IntArray(total)
        for (start in 0 until total) {
            if (alpha[start] <= 0.5f || labels[start] >= 0) continue
            val label = areas.size
            var area = 0
            var top = 0
            stack[top++] = start
            labels[start] = label
            while (top > 0) {
                val index = stack[--top]
                area++
                val x = index % width
                val y = index / width
                if (x > 0) {
                    val n = index - 1
                    if (alpha[n] > 0.5f && labels[n] < 0) {
                        labels[n] = label
                        stack[top++] = n
                    }
                }
                if (x < width - 1) {
                    val n = index + 1
                    if (alpha[n] > 0.5f && labels[n] < 0) {
                        labels[n] = label
                        stack[top++] = n
                    }
                }
                if (y > 0) {
                    val n = index - width
                    if (alpha[n] > 0.5f && labels[n] < 0) {
                        labels[n] = label
                        stack[top++] = n
                    }
                }
                if (y < height - 1) {
                    val n = index + width
                    if (alpha[n] > 0.5f && labels[n] < 0) {
                        labels[n] = label
                        stack[top++] = n
                    }
                }
            }
            areas.add(area)
        }
        if (areas.size <= 1) return alpha.copyOf()
        val largest = areas.indices.maxByOrNull { areas[it] } ?: 0
        val result = alpha.copyOf()
        for (index in 0 until total) {
            val label = labels[index]
            if (label >= 0 && label != largest && areas[label] < minArea) {
                result[index] = 0f
            }
        }
        return result
    }

    /**
     * Aperta a borda: alfa abaixo de [floor] vira 0 e o resto é
     * reescalado — come a franja semitransparente que carrega a cor
     * do fundo antigo (o halo claro em volta do cabelo).
     */
    fun tighten(alpha: FloatArray, floor: Float = 0.08f): FloatArray {
        val span = (1f - floor).coerceAtLeast(0.01f)
        return FloatArray(alpha.size) { index ->
            ((alpha[index] - floor) / span).coerceIn(0f, 1f)
        }
    }

    /**
     * Raio do feather em pixels DA MÁSCARA para o slider 0..100.
     *
     * Proporcional ao lado maior da máscara (2% no 100): preview e
     * exportação usam máscaras do mesmo tamanho relativo, então a
     * largura da transição é a mesma fração da foto nos dois. A
     * curva é mais lenta no começo (expoente 1,35) para o padrão
     * 35 continuar sendo uma suavização discreta — numa máscara de
     * 1024px: 35 → raio ~5px, 50 → ~8px, 100 → ~20px.
     *
     * Antes o teto era fixo em 6px: no 100 a transição inteira
     * tinha ~14px de máscara (~7dp na tela), invisível no cabelo
     * sobre o xadrez — o slider parecia não fazer nada (vídeo do
     * Renner, 12/12).
     */
    fun featherRadiusPx(
        feather: Float,
        maskWidth: Int,
        maskHeight: Int
    ): Float {
        val longest = maxOf(maskWidth, maskHeight)
        if (longest <= 0) return 0f
        val fraction = feather.coerceIn(0f, 100f) / 100f
        return longest * MAX_FEATHER_RADIUS_FRACTION *
            fraction.pow(FEATHER_CURVE_EXPONENT)
    }

    /** Fração do lado maior da máscara que o slider 100 alcança. */
    private const val MAX_FEATHER_RADIUS_FRACTION: Float = 0.02f

    /** Curva do slider: começo fino, fim bem macio. */
    private const val FEATHER_CURVE_EXPONENT: Float = 1.35f

    /**
     * Feather: blur de caixa separável (horizontal + vertical) com
     * raio em pixels da máscara. Raio 0 devolve cópia. Duas
     * passadas de caixa aproximam um gaussiano o bastante para a
     * borda não mostrar degrau. Raio fracionário mistura os dois
     * raios inteiros vizinhos — sem isso o começo do slider
     * (raio < 0,5px arredondando para 0) ficava morto e o arrasto
     * andava em degraus.
     */
    fun feather(
        alpha: FloatArray,
        width: Int,
        height: Int,
        radiusPx: Float
    ): FloatArray {
        val total = width * height
        if (radiusPx <= 0f || total <= 0 || alpha.size < total) {
            return alpha.copyOf()
        }
        val lower = floor(radiusPx).toInt()
        val blend = radiusPx - lower
        if (blend < 0.01f) {
            return featherInteger(alpha, width, height, lower)
        }
        val lowResult = featherInteger(alpha, width, height, lower)
        val highResult = featherInteger(alpha, width, height, lower + 1)
        return FloatArray(total) { index ->
            lowResult[index] * (1f - blend) + highResult[index] * blend
        }
    }

    private fun featherInteger(
        alpha: FloatArray,
        width: Int,
        height: Int,
        radius: Int
    ): FloatArray {
        if (radius <= 0) return alpha.copyOf()
        var current = boxBlur(alpha, width, height, radius, horizontal = true)
        current = boxBlur(current, width, height, radius, horizontal = false)
        current = boxBlur(current, width, height, radius, horizontal = true)
        current = boxBlur(current, width, height, radius, horizontal = false)
        return current
    }

    private fun boxBlur(
        source: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
        horizontal: Boolean
    ): FloatArray {
        val result = FloatArray(width * height)
        val window = radius * 2 + 1
        if (horizontal) {
            for (y in 0 until height) {
                val row = y * width
                var sum = 0f
                for (x in -radius..radius) {
                    sum += source[row + x.coerceIn(0, width - 1)]
                }
                for (x in 0 until width) {
                    result[row + x] = sum / window
                    val outX = (x - radius).coerceIn(0, width - 1)
                    val inX = (x + radius + 1).coerceIn(0, width - 1)
                    sum += source[row + inX] - source[row + outX]
                }
            }
        } else {
            for (x in 0 until width) {
                var sum = 0f
                for (y in -radius..radius) {
                    sum += source[y.coerceIn(0, height - 1) * width + x]
                }
                for (y in 0 until height) {
                    result[y * width + x] = sum / window
                    val outY = (y - radius).coerceIn(0, height - 1)
                    val inY = (y + radius + 1).coerceIn(0, height - 1)
                    sum += source[inY * width + x] - source[outY * width + x]
                }
            }
        }
        return result
    }

    /**
     * Até onde (em pixels da máscara) o feather de [radiusPx]
     * espalha a influência de um pixel: duas passadas de caixa
     * por eixo, raio fracionário mistura o raio vizinho maior.
     * Quem compõe só a região suja do pincel expande o retângulo
     * por isto para não cortar a transição.
     */
    fun featherSpreadPx(radiusPx: Float): Int {
        if (radiusPx <= 0f) return 0
        return 2 * (floor(radiusPx).toInt() + 1)
    }

    /**
     * Aperto + feather só num retângulo da máscara, com resultado
     * IDÊNTICO ao recorte correspondente de
     * `feather(tighten(alpha), ...)`: recorta com margem maior
     * que o espalhamento do blur, então a borda do recorte nunca
     * alcança o retângulo pedido (nas bordas da foto o recorte
     * encosta na borda real e o clamp é o mesmo). É o que deixa
     * o pincel ao vivo recompor só a região do traço em vez da
     * máscara inteira a cada movimento do dedo.
     *
     * Retângulo inclusivo ([left]..[right], [top]..[bottom]),
     * já dentro da máscara; devolve (right-left+1)×(bottom-top+1)
     * valores em ordem de linha.
     */
    fun featherTightenedRegion(
        alpha: FloatArray,
        width: Int,
        height: Int,
        radiusPx: Float,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int
    ): FloatArray {
        val regionWidth = right - left + 1
        val regionHeight = bottom - top + 1
        if (regionWidth <= 0 || regionHeight <= 0) return FloatArray(0)
        val margin = featherSpreadPx(radiusPx) + 1
        val cropLeft = maxOf(0, left - margin)
        val cropTop = maxOf(0, top - margin)
        val cropRight = minOf(width - 1, right + margin)
        val cropBottom = minOf(height - 1, bottom + margin)
        val cropWidth = cropRight - cropLeft + 1
        val cropHeight = cropBottom - cropTop + 1
        val crop = FloatArray(cropWidth * cropHeight)
        for (y in 0 until cropHeight) {
            val sourceRow = (cropTop + y) * width + cropLeft
            val cropRow = y * cropWidth
            for (x in 0 until cropWidth) {
                crop[cropRow + x] = alpha[sourceRow + x]
            }
        }
        val feathered = feather(
            tighten(crop), cropWidth, cropHeight, radiusPx
        )
        val result = FloatArray(regionWidth * regionHeight)
        val offsetX = left - cropLeft
        val offsetY = top - cropTop
        for (y in 0 until regionHeight) {
            val sourceRow = (offsetY + y) * cropWidth + offsetX
            val resultRow = y * regionWidth
            for (x in 0 until regionWidth) {
                result[resultRow + x] = feathered[sourceRow + x]
            }
        }
        return result
    }

    /** Amostra bilinear da máscara em coordenadas normalizadas 0..1. */
    fun sampleBilinear(
        alpha: FloatArray,
        width: Int,
        height: Int,
        u: Float,
        v: Float
    ): Float {
        if (width <= 0 || height <= 0 || alpha.isEmpty()) return 0f
        val x = (u.coerceIn(0f, 1f) * (width - 1)).coerceIn(0f, (width - 1).toFloat())
        val y = (v.coerceIn(0f, 1f) * (height - 1)).coerceIn(0f, (height - 1).toFloat())
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = minOf(x0 + 1, width - 1)
        val y1 = minOf(y0 + 1, height - 1)
        val fx = x - x0
        val fy = y - y0
        val top = alpha[y0 * width + x0] * (1f - fx) + alpha[y0 * width + x1] * fx
        val bottom = alpha[y1 * width + x0] * (1f - fx) + alpha[y1 * width + x1] * fx
        return top * (1f - fy) + bottom * fy
    }
}
