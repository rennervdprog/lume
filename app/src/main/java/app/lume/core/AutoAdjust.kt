package app.lume.core

import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * Automático de um toque (11/12): lê as estatísticas da foto
 * ORIGINAL e devolve os campos de Luz/Cor ajustados na receita.
 *
 * Puro Kotlin (sem Android): o chamador entrega os pixels de uma
 * amostra reduzida e isto calcula percentis de luminância, médias
 * RGB (gray-world) e saturação média — testável na JVM.
 *
 * Regras, todas amortecidas para não exagerar:
 * - Exposição: mira a mediana de luminância em 0,45, em EV,
 *   amortecida (×0,7) e limitada a -1,2..+1,5.
 * - Contraste: espalha os percentis 1%/99% mirando amplitude
 *   0,85; foto lavada ganha contraste, foto já esticada perde um
 *   pouco. Limitado a -20..+45.
 * - Brancos/Pretos/Realces/Sombras: só entram quando a ponta
 *   correspondente está longe do lugar (branco sem branco, preto
 *   lavado, realce estourado, sombra fechada).
 * - Balanço de branco gray-world: foto quente (R>B) esfria na
 *   Temperatura; excesso de verde tira no Matiz (positivo sobe o
 *   verde no motor — ver RecipeColorMatrix). Limites ±35/±25
 *   para não "corrigir" um pôr do sol de verdade.
 * - Vibração: foto lavada (saturação média baixa) ganha um
 *   empurrão leve; foto já viva não ganha nada.
 *
 * Os valores são ABSOLUTOS (calculados da foto original), não
 * somados ao que já havia: tocar de novo desfaz (o chamador
 * guarda a receita anterior), nunca acumula. Só os campos de
 * Luz/Cor abaixo são tocados; o resto da receita fica intacto.
 */
object AutoAdjust {

    /** Estatísticas da foto original, tudo em 0..1. */
    data class Stats(
        val meanLuminance: Float,
        val p1: Float,
        val p5: Float,
        val p50: Float,
        val p95: Float,
        val p99: Float,
        val meanR: Float,
        val meanG: Float,
        val meanB: Float,
        val meanSaturation: Float
    )

    /** Estatísticas a partir de pixels ARGB de uma amostra. */
    fun statsFromPixels(pixels: IntArray): Stats {
        if (pixels.isEmpty()) {
            return Stats(0.45f, 0f, 0f, 0.45f, 1f, 1f, 0.45f, 0.45f, 0.45f, 0.3f)
        }
        val luminances = FloatArray(pixels.size)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumSat = 0.0
        for (i in pixels.indices) {
            val pixel = pixels[i]
            val r = ((pixel shr 16) and 0xFF) / 255f
            val g = ((pixel shr 8) and 0xFF) / 255f
            val b = (pixel and 0xFF) / 255f
            luminances[i] = 0.2126f * r + 0.7152f * g + 0.0722f * b
            sumR += r
            sumG += g
            sumB += b
            val maxc = maxOf(r, g, b)
            val minc = minOf(r, g, b)
            sumSat += if (maxc > 0.001f) (maxc - minc) / maxc else 0f
        }
        luminances.sort()
        fun percentile(fraction: Float): Float {
            val index = (fraction * (luminances.size - 1)).roundToInt()
                .coerceIn(0, luminances.size - 1)
            return luminances[index]
        }
        val n = pixels.size.toDouble()
        return Stats(
            meanLuminance = (luminances.sum() / pixels.size).toFloat(),
            p1 = percentile(0.01f),
            p5 = percentile(0.05f),
            p50 = percentile(0.50f),
            p95 = percentile(0.95f),
            p99 = percentile(0.99f),
            meanR = (sumR / n).toFloat(),
            meanG = (sumG / n).toFloat(),
            meanB = (sumB / n).toFloat(),
            meanSaturation = (sumSat / n).toFloat()
        )
    }

    /** Receita com Luz/Cor ajustados a partir das estatísticas. */
    fun apply(recipe: Recipe, stats: Stats): Recipe {
        val exposure = (log2(0.45f / stats.p50.coerceAtLeast(0.02f)) * 0.7f)
            .coerceIn(-1.2f, 1.5f)
        val spread = (stats.p99 - stats.p1).coerceIn(0f, 1f)
        val contrast = ((0.85f - spread) * 120f).coerceIn(-20f, 45f)
        val whites = when {
            stats.p99 < 0.85f -> ((0.85f - stats.p99) * 120f).coerceIn(0f, 40f)
            stats.p99 > 0.98f -> -15f
            else -> 0f
        }
        val blacks = if (stats.p1 > 0.08f) {
            (-(stats.p1 - 0.08f) * 150f).coerceIn(-40f, 0f)
        } else {
            0f
        }
        // Realce estourado recua de forma PERCEPTÍVEL: sem o piso
        // de -10, um p95 logo acima de 0,92 gerava -0,5, que
        // arredondava para 0 e o Automático não protegia nada
        // (falha do CI 11/12 em foto uniforme 235: exposição
        // descia -0,7, mas realces ficavam em 0).
        val highlights = if (stats.p95 > 0.92f) {
            (-(stats.p95 - 0.92f) / 0.08f * 25f).coerceIn(-30f, -10f)
        } else {
            0f
        }
        val shadows = when {
            stats.p5 < 0.05f && stats.meanLuminance < 0.4f -> 20f
            stats.meanLuminance > 0.65f -> -10f
            else -> 0f
        }
        // Gray-world amortecido: só metade do desvio vira correção.
        val temperature = ((stats.meanB - stats.meanR) * 90f).coerceIn(-35f, 35f)
        val tint = (-(stats.meanG - (stats.meanR + stats.meanB) / 2f) * 90f)
            .coerceIn(-25f, 25f)
        val vibrance = if (stats.meanSaturation < 0.25f) {
            ((0.25f - stats.meanSaturation) * 120f).coerceIn(0f, 30f)
        } else {
            0f
        }
        return recipe.copy(
            exposure = round1(exposure),
            contrast = contrast.roundToInt().toFloat(),
            highlights = highlights.roundToInt().toFloat(),
            shadows = shadows,
            whites = whites.roundToInt().toFloat(),
            blacks = blacks.roundToInt().toFloat(),
            temperature = temperature.roundToInt().toFloat(),
            tint = tint.roundToInt().toFloat(),
            vibrance = vibrance.roundToInt().toFloat(),
            saturation = 0f
        ).clamped()
    }

    /**
     * Restaura só os campos que o Automático mexe, a partir da
     * receita anterior guardada — o resto (Detalhe, Efeitos,
     * preset) continua como está.
     */
    fun restore(current: Recipe, before: Recipe): Recipe = current.copy(
        exposure = before.exposure,
        contrast = before.contrast,
        highlights = before.highlights,
        shadows = before.shadows,
        whites = before.whites,
        blacks = before.blacks,
        temperature = before.temperature,
        tint = before.tint,
        vibrance = before.vibrance,
        saturation = before.saturation
    )

    /** True quando Luz/Cor diferem entre as duas receitas. */
    fun lightColorChanged(a: Recipe, b: Recipe): Boolean =
        a.exposure != b.exposure || a.contrast != b.contrast ||
            a.highlights != b.highlights || a.shadows != b.shadows ||
            a.whites != b.whites || a.blacks != b.blacks ||
            a.temperature != b.temperature || a.tint != b.tint ||
            a.vibrance != b.vibrance || a.saturation != b.saturation ||
            a.curve != b.curve || a.hsl != b.hsl ||
            a.levelsBlack != b.levelsBlack || a.levelsMid != b.levelsMid ||
            a.levelsWhite != b.levelsWhite ||
            a.cbShadows != b.cbShadows || a.cbMidtones != b.cbMidtones ||
            a.cbHighlights != b.cbHighlights || a.hueShift != b.hueShift ||
            a.rgbR != b.rgbR || a.rgbG != b.rgbG || a.rgbB != b.rgbB

    private fun round1(value: Float): Float =
        (value * 10f).roundToInt() / 10f
}
