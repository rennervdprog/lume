package app.lume.imaging

import android.graphics.Bitmap
import app.lume.core.BackgroundKind
import app.lume.core.BackgroundMaskMath
import app.lume.core.BackgroundRemoval
import app.lume.core.BackgroundRetouchMath
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

/**
 * Composição do Remover fundo: assunto (foto já com cor e
 * geometria aplicadas) sobre o fundo escolhido, usando a máscara
 * do ML Kit ampliada com bilinear. É o MESMO caminho no preview e
 * na exportação — o que se vê é o que sai no arquivo. A única
 * diferença é [checkerboard]: no preview, o transparente aparece
 * como xadrez (como no preview aprovado); no arquivo, é alfa de
 * verdade (PNG).
 *
 * Melhorias sobre a máscara crua, aqui e em [BackgroundMaskMath]:
 * aperto de borda (tira o halo da cor do fundo antigo) e feather
 * dosável pelo slider Suavizar borda. O raio do feather é
 * proporcional ao lado maior da máscara
 * ([BackgroundMaskMath.featherRadiusPx]), então preview e
 * exportação suavizam a mesma fração da foto.
 */
object BackgroundComposer {

    fun compose(
        source: Bitmap,
        mask: AlphaMask,
        settings: BackgroundRemoval,
        checkerboard: Boolean,
        shouldCancel: () -> Boolean = { false }
    ): Bitmap {
        val width = source.width
        val height = source.height
        val tightened = BackgroundMaskMath.tighten(mask.alpha)
        val radius = BackgroundMaskMath.featherRadiusPx(
            settings.feather, mask.width, mask.height
        )
        val alpha = BackgroundMaskMath.feather(
            tightened, mask.width, mask.height, radius
        )
        val backgroundPixels = backgroundPixels(source, settings, checkerboard)
        val sourcePixels = IntArray(width * height)
        source.getPixels(sourcePixels, 0, width, 0, 0, width, height)
        val output = IntArray(width * height)

        // Mapas x pré-calculados: a ampliação bilinear da máscara é
        // o laço quente (preview de 2048px a cada movimento do
        // slider), então nada de divisão por pixel aqui dentro.
        val maskWidth = mask.width
        val maskHeight = mask.height
        val x0Map = IntArray(width)
        val x1Map = IntArray(width)
        val fxMap = FloatArray(width)
        for (x in 0 until width) {
            val maskX = if (width <= 1) {
                0f
            } else {
                x.toFloat() / (width - 1) * (maskWidth - 1)
            }
            val x0 = maskX.toInt().coerceIn(0, maskWidth - 1)
            x0Map[x] = x0
            x1Map[x] = minOf(x0 + 1, maskWidth - 1)
            fxMap[x] = maskX - x0
        }
        val transparent = settings.kind == BackgroundKind.TRANSPARENT &&
            !checkerboard
        val checkerCell = maxOf(8, minOf(width, height) / 48)

        for (y in 0 until height) {
            // Arrasto de slider cancela o render anterior: sem esta
            // checagem o laço (milhões de pixels) rodava até o fim
            // competindo com o render novo e um resultado velho
            // podia pousar depois do novo na tela.
            if (y % 32 == 0 && shouldCancel()) {
                throw CancellationException("compose cancelado")
            }
            val maskY = if (height <= 1) {
                0f
            } else {
                y.toFloat() / (height - 1) * (maskHeight - 1)
            }
            val y0 = maskY.toInt().coerceIn(0, maskHeight - 1)
            val y1 = minOf(y0 + 1, maskHeight - 1)
            val fy = maskY - y0
            val rowTop = y0 * maskWidth
            val rowBottom = y1 * maskWidth
            val row = y * width
            for (x in 0 until width) {
                val fx = fxMap[x]
                val top = alpha[rowTop + x0Map[x]] * (1f - fx) +
                    alpha[rowTop + x1Map[x]] * fx
                val bottom = alpha[rowBottom + x0Map[x]] * (1f - fx) +
                    alpha[rowBottom + x1Map[x]] * fx
                val a = (top * (1f - fy) + bottom * fy).coerceIn(0f, 1f)
                val index = row + x
                val bg = if (backgroundPixels != null) {
                    backgroundPixels[index]
                } else {
                    checkerColor(x, y, checkerCell)
                }
                output[index] = blendOver(sourcePixels[index], bg, a, transparent)
            }
        }
        return Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * Pixels do fundo no tamanho da foto, ou null quando o fundo é
     * o xadrez do preview (calculado por célula no laço) ou o
     * transparente do arquivo (o alfa sai no blend).
     */
    private fun backgroundPixels(
        source: Bitmap,
        settings: BackgroundRemoval,
        checkerboard: Boolean
    ): IntArray? {
        val width = source.width
        val height = source.height
        return when (settings.kind) {
            BackgroundKind.TRANSPARENT -> null
            BackgroundKind.WHITE -> IntArray(width * height) { 0xFFFFFFFF.toInt() }
            BackgroundKind.BLACK -> IntArray(width * height) { 0xFF000000.toInt() }
            BackgroundKind.COLOR -> IntArray(width * height) {
                settings.colorArgb or 0xFF000000.toInt()
            }
            BackgroundKind.BLUR -> {
                val blurred = blurredCopy(source)
                val pixels = IntArray(width * height)
                blurred.getPixels(pixels, 0, width, 0, 0, width, height)
                if (blurred !== source) blurred.recycle()
                pixels
            }
        }
    }

    /**
     * Fundo desfocado a partir da própria foto: reduz bem pequeno
     * e amplia com filtro, duas vezes — desfoque forte e barato,
     * sem depender do motor GL (vale igual no fallback de CPU).
     */
    private fun blurredCopy(source: Bitmap): Bitmap {
        val smallWidth = maxOf(8, source.width / 24)
        val smallHeight = maxOf(8, source.height / 24)
        val small = Bitmap.createScaledBitmap(
            source, smallWidth, smallHeight, true
        )
        val mid = Bitmap.createScaledBitmap(
            small,
            maxOf(16, source.width / 6),
            maxOf(16, source.height / 6),
            true
        )
        if (small !== source && small !== mid) small.recycle()
        val full = Bitmap.createScaledBitmap(
            mid, source.width, source.height, true
        )
        if (mid !== full && mid !== source) mid.recycle()
        return full
    }

    /**
     * Máscara com os traços do retoque aplicados, ainda no espaço
     * da foto original (antes da geometria e do feather, que roda
     * no [compose] — ordem única no preview e na exportação).
     * [source] é a foto original (preview ou resolução total): o
     * Cor parecida lê a cor dela reduzida ao tamanho da máscara,
     * nunca a da receita de cor, para o resultado ser o mesmo
     * reabrindo o rascunho ou exportando. Sem traços, devolve a
     * própria [mask] sem copiar.
     */
    fun retouchedMask(
        mask: AlphaMask,
        settings: BackgroundRemoval,
        source: Bitmap
    ): AlphaMask {
        if (settings.retouch.isEmpty()) return mask
        val scaled = if (source.width == mask.width &&
            source.height == mask.height
        ) {
            source
        } else {
            Bitmap.createScaledBitmap(
                source, mask.width, mask.height, true
            )
        }
        val pixels = IntArray(mask.width * mask.height)
        scaled.getPixels(
            pixels, 0, mask.width, 0, 0, mask.width, mask.height
        )
        if (scaled !== source) scaled.recycle()
        val alpha = BackgroundRetouchMath.applyStrokes(
            mask.alpha, mask.width, mask.height,
            settings.retouch, pixels
        )
        return AlphaMask(mask.width, mask.height, alpha)
    }

    /**
     * Máscara como bitmap branco com alfa = confiança, para a
     * geometria (corte/giro/endireitar) transformar a máscara com
     * a MESMA [app.lume.core.Geometry] da foto — o recorte acompanha
     * o corte em vez de ficar na posição da foto cheia.
     */
    fun maskBitmap(mask: AlphaMask): Bitmap {
        val pixels = IntArray(mask.width * mask.height) { index ->
            val a = (mask.alpha[index].coerceIn(0f, 1f) * 255f)
                .roundToInt().coerceIn(0, 255)
            (a shl 24) or 0x00FFFFFF
        }
        return Bitmap.createBitmap(
            pixels, mask.width, mask.height, Bitmap.Config.ARGB_8888
        )
    }

    /** Volta do bitmap transformado para alfa 0..1 por pixel. */
    fun alphaMaskFrom(bitmap: Bitmap): AlphaMask {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val alpha = FloatArray(pixels.size) { index ->
            ((pixels[index] ushr 24) and 0xFF) / 255f
        }
        return AlphaMask(bitmap.width, bitmap.height, alpha)
    }

    private fun checkerColor(x: Int, y: Int, cell: Int): Int {
        val dark = ((x / cell) + (y / cell)) % 2 == 0
        return if (dark) 0xFF3A3A40.toInt() else 0xFFC9C9CF.toInt()
    }

    private fun blendOver(
        subject: Int,
        background: Int,
        alpha: Float,
        transparent: Boolean
    ): Int {
        if (alpha >= 0.999f) {
            return subject or 0xFF000000.toInt()
        }
        if (transparent) {
            if (alpha <= 0.001f) return 0
            val a = (alpha * 255f).roundToInt().coerceIn(0, 255)
            return (a shl 24) or (subject and 0x00FFFFFF)
        }
        if (alpha <= 0.001f) return background or 0xFF000000.toInt()
        val inverse = 1f - alpha
        val r = (((subject shr 16) and 0xFF) * alpha +
            ((background shr 16) and 0xFF) * inverse).roundToInt()
        val g = (((subject shr 8) and 0xFF) * alpha +
            ((background shr 8) and 0xFF) * inverse).roundToInt()
        val b = ((subject and 0xFF) * alpha +
            (background and 0xFF) * inverse).roundToInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
