package app.lume.core

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Retoque de rosto (receita v8): Pele / Dentes / Olhos /
 * Corretor + Auto, aprovados no preview interativo de 13/12.
 *
 * A ESCOLHA mora aqui (valores + correções em coordenadas
 * normalizadas da foto ORIGINAL, antes de corte/giro — o mesmo
 * espaço da máscara do Remover fundo e dos traços da borracha);
 * rosto e máscaras NÃO moram na receita: são recalculados no
 * aparelho ao reabrir (ML Kit Face Detection, ver
 * imaging/FaceDetectionEngine), igual à máscara de fundo.
 * Guardar máscara no rascunho pesaria MBs e envelheceria mal.
 *
 * Como mora na [Recipe], rascunho, desfazer/refazer, Histórico,
 * sessão X/✓ e exportação herdam sem código novo. Preset NÃO
 * carrega retoque de rosto: [Recipe.interpolatedTo] preserva o
 * atual (correção é da foto, não é look).
 *
 * Duas correções do Renner no preview são regra dura aqui:
 * 1. Correção de espinha/mancha NÃO pode parecer borrão nem
 *    remendo claro — [FaceRetouchMath.heal] copia textura de
 *    pele vizinha, acerta o tom local, mantém o grão e funde a
 *    borda, com raio justo.
 * 2. Suavizar pele NÃO pode pegar as orelhas — a máscara de
 *    pele nasce do oval do rosto encolhido e ainda subtrai os
 *    discos das orelhas; orelha/brinco ficam fora por construção
 *    (testado em FaceRetouchTest).
 */

/** Estado da ferramenta na tela (detecção é assíncrona). */
enum class FaceToolStatus {
    IDLE, WORKING, DOWNLOADING_MODEL, READY, NO_FACE, FAILED
}

/** Uma correção do Corretor (ou do Auto) sobre uma mancha. */
@Serializable
data class FaceCorrection(
    /** Centro, normalizado 0..1 da foto original. */
    val x: Float = 0f,
    val y: Float = 0f,
    /** Raio, fração do lado maior da foto (raio justo). */
    val radiusFraction: Float = DEFAULT_RADIUS_FRACTION,
    /** true = achada pelo Auto (o Desfazer do Auto tira só elas). */
    val auto: Boolean = false
) {
    fun clamped(): FaceCorrection = copy(
        x = x.coerceIn(0f, 1f),
        y = y.coerceIn(0f, 1f),
        radiusFraction = radiusFraction.coerceIn(
            MIN_RADIUS_FRACTION, MAX_RADIUS_FRACTION
        )
    )

    companion object {
        const val DEFAULT_RADIUS_FRACTION: Float = 0.016f
        const val MIN_RADIUS_FRACTION: Float = 0.004f
        const val MAX_RADIUS_FRACTION: Float = 0.05f
    }
}

@Serializable
data class FaceRetouch(
    /** Suavizar pele, 0..100 (só pele do rosto; orelha fora). */
    val skin: Float = 0f,
    /** Clarear dentes, 0..100 (só dentes dentro da boca). */
    val teeth: Float = 0f,
    /** Olhos (brilho/realce), 0..100 (só nos olhos, sem halo). */
    val eyes: Float = 0f,
    /** Correções do Corretor + do Auto, em ordem de aplicação. */
    val corrections: List<FaceCorrection> = emptyList()
) {
    val isApplied: Boolean
        get() = skin > 0f || teeth > 0f || eyes > 0f ||
            corrections.isNotEmpty()

    fun clamped(): FaceRetouch = copy(
        skin = skin.coerceIn(0f, 100f),
        teeth = teeth.coerceIn(0f, 100f),
        eyes = eyes.coerceIn(0f, 100f),
        corrections = corrections
            .takeLast(MAX_CORRECTIONS)
            .map { it.clamped() }
    )

    companion object {
        const val MAX_CORRECTIONS: Int = 200
        val IDENTITY: FaceRetouch = FaceRetouch()

        /** Slider de tamanho do pincel (1..100) → raio na foto. */
        fun brushRadiusFraction(brushSize: Float): Float =
            0.005f + brushSize.coerceIn(1f, 100f) / 100f * 0.035f
    }
}

/** Ponto normalizado 0..1 da foto original (contorno do rosto). */
data class FacePoint(val x: Float, val y: Float)

/**
 * Geometria de UM rosto detectado, em coordenadas normalizadas
 * da foto original. Nasce dos contornos do ML Kit (oval, olhos,
 * sobrancelhas, lábios, nariz) + landmarks das orelhas. Vive só
 * na sessão: recalculada ao reabrir, nunca vai à receita.
 */
data class FaceGeometry(
    val oval: List<FacePoint>,
    val leftEye: List<FacePoint> = emptyList(),
    val rightEye: List<FacePoint> = emptyList(),
    val leftBrow: List<FacePoint> = emptyList(),
    val rightBrow: List<FacePoint> = emptyList(),
    /** Contorno externo dos lábios (boca inteira). */
    val lipsOuter: List<FacePoint> = emptyList(),
    /** Linha interna superior (borda de cima dos dentes). */
    val upperLipInner: List<FacePoint> = emptyList(),
    /** Linha interna inferior (borda de baixo dos dentes). */
    val lowerLipInner: List<FacePoint> = emptyList(),
    val noseBottom: List<FacePoint> = emptyList(),
    val leftEar: FacePoint? = null,
    val rightEar: FacePoint? = null
) {
    val centerX: Float get() = oval.map { it.x }.average().toFloat()
    val centerY: Float get() = oval.map { it.y }.average().toFloat()
    val width: Float
        get() = (oval.maxOfOrNull { it.x } ?: 0f) -
            (oval.minOfOrNull { it.x } ?: 0f)
    val height: Float
        get() = (oval.maxOfOrNull { it.y } ?: 0f) -
            (oval.minOfOrNull { it.y } ?: 0f)
}

/** Máscaras alfa 0..1 (pele/dentes/olhos) numa resolução de trabalho. */
class FaceMasks(
    val width: Int,
    val height: Int,
    val skin: FloatArray,
    val teeth: FloatArray,
    val eyes: FloatArray
)

/**
 * Construção das máscaras a partir dos contornos (puro,
 * testável em JVM). Roda em resolução de trabalho (lado maior
 * ≤ [WORK_MAX_DIMENSION]); na exportação a alfa é ampliada com
 * bilinear — a borda já nasce fundida, então preview e arquivo
 * coincidem.
 */
object FaceMaskMath {

    const val WORK_MAX_DIMENSION: Int = 1024

    fun build(faces: List<FaceGeometry>, width: Int, height: Int): FaceMasks {
        val total = width * height
        val skin = FloatArray(total)
        val teeth = FloatArray(total)
        val eyes = FloatArray(total)
        if (total <= 0) return FaceMasks(width, height, skin, teeth, eyes)
        for (face in faces) {
            if (face.oval.size < 3) continue
            // Pele: oval ENCOLHIDO (mais no eixo x, onde moram
            // orelhas/cabelo) menos olhos/sobrancelhas/boca/nariz
            // dilatados e menos os discos das orelhas. A orelha
            // fica fora por construção, mesmo se o oval do ML
            // Kit abraçar a lateral da cabeça.
            val skinPoly = scalePolygon(face.oval, 0.92f, 0.96f)
            fillPolygon(skin, width, height, skinPoly, 1f)
            subtractPolygon(
                skin, width, height,
                scalePolygon(face.leftEye, 2.0f, 2.4f)
            )
            subtractPolygon(
                skin, width, height,
                scalePolygon(face.rightEye, 2.0f, 2.4f)
            )
            subtractPolygon(
                skin, width, height,
                scalePolygon(face.leftBrow, 1.5f, 2.2f)
            )
            subtractPolygon(
                skin, width, height,
                scalePolygon(face.rightBrow, 1.5f, 2.2f)
            )
            subtractPolygon(
                skin, width, height,
                scalePolygon(face.lipsOuter, 1.22f, 1.45f)
            )
            subtractPolygon(
                skin, width, height,
                scalePolygon(face.noseBottom, 1.7f, 1.9f)
            )
            val earRadius = face.width * 0.11f
            face.leftEar?.let {
                subtractDisc(skin, width, height, it, earRadius)
            }
            face.rightEar?.let {
                subtractDisc(skin, width, height, it, earRadius)
            }
            // Dentes: só o interior da boca (entre as linhas
            // internas dos lábios), encolhido para não encostar
            // no lábio. O portão de cor no render ainda segura
            // gengiva/língua.
            val mouthInner = mouthInnerPolygon(face)
            if (mouthInner.size >= 3) {
                fillPolygon(
                    teeth, width, height,
                    scalePolygon(mouthInner, 0.94f, 0.88f), 1f
                )
            }
            // Olhos: o contorno do olho, levemente dilatado; a
            // borda fundida evita halo.
            fillPolygon(
                eyes, width, height,
                scalePolygon(face.leftEye, 1.18f, 1.3f), 1f
            )
            fillPolygon(
                eyes, width, height,
                scalePolygon(face.rightEye, 1.18f, 1.3f), 1f
            )
        }
        // Borda fundida proporcional ao tamanho (mesma fração da
        // foto no preview e na exportação).
        val feather = max(1f, max(width, height) * 0.004f)
        return FaceMasks(
            width, height,
            boxBlurAlpha(skin, width, height, feather),
            boxBlurAlpha(teeth, width, height, feather * 0.7f),
            boxBlurAlpha(eyes, width, height, feather * 0.7f)
        )
    }

    /** Interior da boca: linha interna de cima + a de baixo ao contrário. */
    fun mouthInnerPolygon(face: FaceGeometry): List<FacePoint> {
        if (face.upperLipInner.size < 2 || face.lowerLipInner.size < 2) {
            return emptyList()
        }
        return face.upperLipInner + face.lowerLipInner.reversed()
    }

    /** Escala um polígono em volta do próprio centroide. */
    fun scalePolygon(
        polygon: List<FacePoint>,
        scaleX: Float,
        scaleY: Float
    ): List<FacePoint> {
        if (polygon.isEmpty()) return polygon
        val cx = polygon.map { it.x }.average().toFloat()
        val cy = polygon.map { it.y }.average().toFloat()
        return polygon.map {
            FacePoint(
                cx + (it.x - cx) * scaleX,
                cy + (it.y - cy) * scaleY
            )
        }
    }

    private fun fillPolygon(
        alpha: FloatArray,
        width: Int,
        height: Int,
        polygon: List<FacePoint>,
        value: Float
    ) {
        rasterize(alpha, width, height, polygon) { current ->
            max(current, value)
        }
    }

    private fun subtractPolygon(
        alpha: FloatArray,
        width: Int,
        height: Int,
        polygon: List<FacePoint>
    ) {
        if (polygon.size < 3) return
        rasterize(alpha, width, height, polygon) { 0f }
    }

    private fun subtractDisc(
        alpha: FloatArray,
        width: Int,
        height: Int,
        center: FacePoint,
        radiusFractionOfWidth: Float
    ) {
        // Raio em fração da LARGURA da foto; em y converte pela
        // proporção para o disco sair redondo em pixels.
        val rx = radiusFractionOfWidth
        val ry = radiusFractionOfWidth * width / max(1, height)
        val left = floor((center.x - rx) * (width - 1)).toInt()
            .coerceIn(0, width - 1)
        val right = ceil((center.x + rx) * (width - 1)).toInt()
            .coerceIn(0, width - 1)
        val top = floor((center.y - ry) * (height - 1)).toInt()
            .coerceIn(0, height - 1)
        val bottom = ceil((center.y + ry) * (height - 1)).toInt()
            .coerceIn(0, height - 1)
        for (y in top..bottom) {
            val v = if (height > 1) y.toFloat() / (height - 1) else 0f
            for (x in left..right) {
                val u = if (width > 1) x.toFloat() / (width - 1) else 0f
                val dx = (u - center.x) / rx
                val dy = (v - center.y) / ry
                if (dx * dx + dy * dy <= 1f) alpha[y * width + x] = 0f
            }
        }
    }

    /** Preenche o polígono (scanline par-ímpar) aplicando [op]. */
    private fun rasterize(
        alpha: FloatArray,
        width: Int,
        height: Int,
        polygon: List<FacePoint>,
        op: (Float) -> Float
    ) {
        if (polygon.size < 3 || width <= 0 || height <= 0) return
        val minY = polygon.minOf { it.y }
        val maxY = polygon.maxOf { it.y }
        val top = floor(minY * (height - 1)).toInt().coerceIn(0, height - 1)
        val bottom = ceil(maxY * (height - 1)).toInt()
            .coerceIn(0, height - 1)
        val crossings = ArrayList<Float>(polygon.size)
        for (y in top..bottom) {
            val v = if (height > 1) y.toFloat() / (height - 1) else 0f
            crossings.clear()
            var j = polygon.size - 1
            for (i in polygon.indices) {
                val a = polygon[i]
                val b = polygon[j]
                if ((a.y > v) != (b.y > v)) {
                    val t = (v - a.y) / (b.y - a.y)
                    crossings.add(a.x + t * (b.x - a.x))
                }
                j = i
            }
            if (crossings.size < 2) continue
            crossings.sort()
            var k = 0
            while (k + 1 < crossings.size) {
                val left = ceil(crossings[k] * (width - 1)).toInt()
                    .coerceIn(0, width - 1)
                val right = floor(crossings[k + 1] * (width - 1)).toInt()
                    .coerceIn(0, width - 1)
                for (x in left..right) {
                    val index = y * width + x
                    alpha[index] = op(alpha[index])
                }
                k += 2
            }
        }
    }

    /** Desfoque de caixa separável sobre alfa (borda fundida). */
    fun boxBlurAlpha(
        alpha: FloatArray,
        width: Int,
        height: Int,
        radiusPx: Float
    ): FloatArray {
        val radius = radiusPx.roundToInt().coerceAtLeast(0)
        if (radius == 0 || width <= 0 || height <= 0) return alpha.copyOf()
        val tmp = FloatArray(alpha.size)
        val out = FloatArray(alpha.size)
        // Horizontal com soma deslizante.
        for (y in 0 until height) {
            val row = y * width
            var sum = 0f
            for (x in -radius..radius) {
                sum += alpha[row + x.coerceIn(0, width - 1)]
            }
            val window = (2 * radius + 1).toFloat()
            for (x in 0 until width) {
                tmp[row + x] = sum / window
                val leaving = alpha[row + (x - radius).coerceIn(0, width - 1)]
                val entering =
                    alpha[row + (x + radius + 1).coerceIn(0, width - 1)]
                sum += entering - leaving
            }
        }
        for (x in 0 until width) {
            var sum = 0f
            for (y in -radius..radius) {
                sum += tmp[y.coerceIn(0, height - 1) * width + x]
            }
            val window = (2 * radius + 1).toFloat()
            for (y in 0 until height) {
                out[y * width + x] = sum / window
                val leaving =
                    tmp[(y - radius).coerceIn(0, height - 1) * width + x]
                val entering =
                    tmp[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                sum += entering - leaving
            }
        }
        return out
    }

    /** Amplia/reduz alfa com bilinear (máscara de trabalho → foto). */
    fun resizeAlpha(
        alpha: FloatArray,
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int
    ): FloatArray {
        if (srcWidth == dstWidth && srcHeight == dstHeight) {
            return alpha.copyOf()
        }
        val out = FloatArray(dstWidth * dstHeight)
        for (y in 0 until dstHeight) {
            val sy = if (dstHeight > 1) {
                y.toFloat() / (dstHeight - 1) * (srcHeight - 1)
            } else {
                0f
            }
            val y0 = floor(sy).toInt().coerceIn(0, srcHeight - 1)
            val y1 = min(y0 + 1, srcHeight - 1)
            val fy = sy - y0
            for (x in 0 until dstWidth) {
                val sx = if (dstWidth > 1) {
                    x.toFloat() / (dstWidth - 1) * (srcWidth - 1)
                } else {
                    0f
                }
                val x0 = floor(sx).toInt().coerceIn(0, srcWidth - 1)
                val x1 = min(x0 + 1, srcWidth - 1)
                val fx = sx - x0
                val top = alpha[y0 * srcWidth + x0] * (1f - fx) +
                    alpha[y0 * srcWidth + x1] * fx
                val bottom = alpha[y1 * srcWidth + x0] * (1f - fx) +
                    alpha[y1 * srcWidth + x1] * fx
                out[y * dstWidth + x] = top * (1f - fy) + bottom * fy
            }
        }
        return out
    }
}

/**
 * Render do retoque sobre pixels ARGB (puro). Ordem: healing
 * primeiro (textura da foto como está), depois pele, dentes e
 * olhos. As máscaras vêm em resolução de trabalho e são
 * ampliadas aqui; o desfoque da pele e o healing rodam na
 * resolução da foto (preview ou exportação) com raios
 * proporcionais — o arquivo sai igual à tela.
 */
object FaceRetouchMath {

    fun apply(
        pixels: IntArray,
        width: Int,
        height: Int,
        settings: FaceRetouch,
        faces: List<FaceGeometry>,
        masks: FaceMasks
    ): IntArray {
        val total = width * height
        if (total <= 0 || pixels.size < total || !settings.isApplied) {
            return pixels.copyOf()
        }
        val out = pixels.copyOf(total)
        val skinMask = FaceMaskMath.resizeAlpha(
            masks.skin, masks.width, masks.height, width, height
        )
        // 1) Corretor: healing com textura vizinha.
        for (correction in settings.corrections) {
            heal(out, width, height, correction, skinMask)
        }
        // 2) Pele: separação de frequência — suaviza o tom sem
        // apagar o grão (máximo sem boneco de cera: 35% do
        // detalhe fino sempre fica).
        if (settings.skin > 0f) {
            val dose = settings.skin / 100f
            val faceWidthPx = faces.maxOfOrNull { it.width }?.times(width)
                ?: (width * 0.4f)
            val radius = (faceWidthPx * (0.008f + 0.02f * dose))
                .roundToInt().coerceIn(2, 64)
            val blurred = boxBlurPixels(out, width, height, radius)
            val keepDetail = 1f - 0.65f * dose
            val strength = 0.85f * dose
            for (i in 0 until total) {
                val a = skinMask[i] * strength
                if (a <= 0.003f) continue
                val orig = out[i]
                val blur = blurred[i]
                out[i] = blendPixel(orig, smoothPixel(orig, blur, keepDetail), a)
            }
        }
        // 3) Dentes: clareia + dessatura só onde a cor é de
        // dente (clara, pouca saturação) dentro da boca — lábio
        // e gengiva não estouram.
        if (settings.teeth > 0f) {
            val dose = settings.teeth / 100f
            val teethMask = FaceMaskMath.resizeAlpha(
                masks.teeth, masks.width, masks.height, width, height
            )
            for (i in 0 until total) {
                val m = teethMask[i]
                if (m <= 0.003f) continue
                val gate = teethColorGate(out[i])
                val a = m * gate * dose
                if (a <= 0.003f) continue
                out[i] = whitenPixel(out[i], a)
            }
        }
        // 4) Olhos: realce local (unsharp suave + levante de
        // sombra + saturação) só dentro do contorno do olho.
        if (settings.eyes > 0f) {
            val dose = settings.eyes / 100f
            val eyesMask = FaceMaskMath.resizeAlpha(
                masks.eyes, masks.width, masks.height, width, height
            )
            val radius = (max(width, height) * 0.004f)
                .roundToInt().coerceIn(1, 16)
            val blurred = boxBlurPixels(out, width, height, radius)
            for (i in 0 until total) {
                val a = eyesMask[i] * dose
                if (a <= 0.003f) continue
                out[i] = blendPixel(
                    out[i], enhanceEyePixel(out[i], blurred[i], dose), a
                )
            }
        }
        return out
    }

    /**
     * Healing de verdade (correção do Renner: nada de borrão/
     * remendo claro):
     * - escolhe um doador de pele vizinha (8 direções) cujo anel
     *   casa com o tom do anel da mancha e que está dentro da
     *   máscara de pele;
     * - copia a TEXTURA do doador (grão/poros de verdade),
     *   deslocando só o tom médio para o tom local (o detalhe
     *   fino vem do doador, a cor média vem do entorno);
     * - funde a borda com smoothstep e teto de 0,92 no centro;
     * - sem doador válido, sintetiza tom local + grão com o
     *   desvio medido no anel (nunca um disco liso claro).
     */
    fun heal(
        pixels: IntArray,
        width: Int,
        height: Int,
        correction: FaceCorrection,
        skinMask: FloatArray?
    ) {
        val longest = max(width, height).toFloat()
        val radius = (correction.radiusFraction * longest)
            .coerceAtLeast(2f)
        val cx = correction.x * (width - 1)
        val cy = correction.y * (height - 1)
        val local = annulusStats(pixels, width, height, cx, cy, radius)
            ?: return
        val donorChoice = chooseDonor(
            pixels, width, height, cx, cy, radius, local, skinMask
        )
        val donor = donorChoice?.first
        val donorStats = donorChoice?.second
        val left = floor(cx - radius).toInt().coerceIn(0, width - 1)
        val right = ceil(cx + radius).toInt().coerceIn(0, width - 1)
        val top = floor(cy - radius).toInt().coerceIn(0, height - 1)
        val bottom = ceil(cy + radius).toInt().coerceIn(0, height - 1)
        val source = pixels.copyOf()
        for (y in top..bottom) {
            for (x in left..right) {
                val dx = x - cx
                val dy = y - cy
                val dist = sqrt(dx * dx + dy * dy)
                if (dist > radius) continue
                // Borda fundida: 1 no miolo, 0 na borda.
                val t = (dist / radius).coerceIn(0f, 1f)
                val feather = 1f - smoothstep(0.55f, 1f, t)
                val alpha = feather * 0.92f
                if (alpha <= 0.003f) continue
                val patch = if (donor != null) {
                    val sx = (donor.first + dx).roundToInt()
                        .coerceIn(0, width - 1)
                    val sy = (donor.second + dy).roundToInt()
                        .coerceIn(0, height - 1)
                    shiftTone(
                        source[sy * width + sx],
                        donorToneShift(local, donorStats)
                    )
                } else {
                    grainPixel(local, x, y)
                }
                val index = y * width + x
                pixels[index] = blendPixel(pixels[index], patch, alpha)
            }
        }
    }

    private fun donorToneShift(
        local: AnnulusStats,
        donor: AnnulusStats?
    ): FloatArray {
        if (donor == null) return floatArrayOf(0f, 0f, 0f)
        return floatArrayOf(
            local.meanR - donor.meanR,
            local.meanG - donor.meanG,
            local.meanB - donor.meanB
        )
    }

    private data class AnnulusStats(
        val meanR: Float,
        val meanG: Float,
        val meanB: Float,
        val sigma: Float
    )

    /** Tom médio + grão (desvio) do anel 1,15r..2,1r da mancha. */
    private fun annulusStats(
        pixels: IntArray,
        width: Int,
        height: Int,
        cx: Float,
        cy: Float,
        radius: Float
    ): AnnulusStats? {
        val outer = radius * 2.1f
        val inner = radius * 1.15f
        val left = floor(cx - outer).toInt().coerceIn(0, width - 1)
        val right = ceil(cx + outer).toInt().coerceIn(0, width - 1)
        val top = floor(cy - outer).toInt().coerceIn(0, height - 1)
        val bottom = ceil(cy + outer).toInt().coerceIn(0, height - 1)
        var count = 0
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumSq = 0.0
        for (y in top..bottom) {
            for (x in left..right) {
                val dx = x - cx
                val dy = y - cy
                val dist = sqrt(dx * dx + dy * dy)
                if (dist < inner || dist > outer) continue
                val p = pixels[y * width + x]
                val r = red(p).toDouble()
                val g = green(p).toDouble()
                val b = blue(p).toDouble()
                sumR += r
                sumG += g
                sumB += b
                val lum = 0.299 * r + 0.587 * g + 0.114 * b
                sumSq += lum * lum
                count++
            }
        }
        if (count < 12) return null
        val meanR = (sumR / count).toFloat()
        val meanG = (sumG / count).toFloat()
        val meanB = (sumB / count).toFloat()
        val meanLum = 0.299 * meanR + 0.587 * meanG + 0.114 * meanB
        val variance = (sumSq / count - meanLum * meanLum)
            .coerceAtLeast(0.0)
        return AnnulusStats(
            meanR, meanG, meanB, sqrt(variance).toFloat()
        )
    }

    /**
     * Doador: centro vizinho a 2,6r numa de 8 direções, dentro
     * da foto e (se houver máscara) dentro da pele, com o anel
     * mais parecido com o anel da mancha. Null = sintetizar.
     */
    private fun chooseDonor(
        pixels: IntArray,
        width: Int,
        height: Int,
        cx: Float,
        cy: Float,
        radius: Float,
        local: AnnulusStats,
        skinMask: FloatArray?
    ): Pair<Pair<Float, Float>, AnnulusStats>? {
        var best: Pair<Pair<Float, Float>, AnnulusStats>? = null
        var bestScore = Float.MAX_VALUE
        val step = radius * 2.6f
        val directions = arrayOf(
            1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f,
            0.707f to 0.707f, -0.707f to 0.707f,
            0.707f to -0.707f, -0.707f to -0.707f
        )
        for ((dx, dy) in directions) {
            val donorX = cx + dx * step
            val donorY = cy + dy * step
            if (donorX - radius < 0 || donorY - radius < 0 ||
                donorX + radius > width - 1 ||
                donorY + radius > height - 1
            ) {
                continue
            }
            if (skinMask != null) {
                val index = donorY.roundToInt() * width +
                    donorX.roundToInt()
                if (skinMask[index] < 0.5f) continue
            }
            val stats = annulusStats(
                pixels, width, height, donorX, donorY, radius
            ) ?: continue
            val score = abs(stats.meanR - local.meanR) +
                abs(stats.meanG - local.meanG) +
                abs(stats.meanB - local.meanB)
            if (score < bestScore) {
                bestScore = score
                best = (donorX to donorY) to stats
            }
        }
        // Doador com tom muito diferente vira remendo: descarta.
        if (bestScore > 90f) return null
        return best
    }

    /** Tom local + grão determinístico com o desvio do entorno. */
    private fun grainPixel(stats: AnnulusStats, x: Int, y: Int): Int {
        val noise = (hashNoise(x, y) - 0.5f) * 2f *
            stats.sigma.coerceIn(1.5f, 14f)
        return argb(
            (stats.meanR + noise).roundToInt(),
            (stats.meanG + noise * 0.9f).roundToInt(),
            (stats.meanB + noise * 0.8f).roundToInt()
        )
    }

    private fun hashNoise(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h shr 13)) * 1274126177
        h = h xor (h shr 16)
        return (h and 0xFFFF) / 65535f
    }

    private fun shiftTone(pixel: Int, shift: FloatArray): Int = argb(
        (red(pixel) + shift[0]).roundToInt(),
        (green(pixel) + shift[1]).roundToInt(),
        (blue(pixel) + shift[2]).roundToInt()
    )

    /** Pele: tom do desfoque + detalhe fino preservado em parte. */
    private fun smoothPixel(orig: Int, blur: Int, keepDetail: Float): Int {
        fun channel(o: Int, b: Int): Int =
            (b + (o - b) * keepDetail).roundToInt()
        return argb(
            channel(red(orig), red(blur)),
            channel(green(orig), green(blur)),
            channel(blue(orig), blue(blur))
        )
    }

    /**
     * Portão de cor do dente: 1 para pixel claro e dessaturado,
     * 0 para lábio/gengiva (saturado) e sombra da boca (escuro).
     */
    fun teethColorGate(pixel: Int): Float {
        val r = red(pixel)
        val g = green(pixel)
        val b = blue(pixel)
        val maxC = max(r, max(g, b)).toFloat()
        val minC = min(r, min(g, b)).toFloat()
        val saturation = if (maxC <= 0f) 0f else (maxC - minC) / maxC
        val bright = smoothstep(70f, 150f, maxC)
        val pale = 1f - smoothstep(0.18f, 0.42f, saturation)
        return bright * pale
    }

    private fun whitenPixel(pixel: Int, amount: Float): Int {
        val r = red(pixel).toFloat()
        val g = green(pixel).toFloat()
        val b = blue(pixel).toFloat()
        val lum = 0.299f * r + 0.587f * g + 0.114f * b
        // Dessatura em direção à luminância e levanta sem estourar.
        fun channel(c: Float): Int {
            val desat = c + (lum - c) * 0.55f * amount
            val lifted = desat + (255f - desat) * 0.38f * amount
            return lifted.roundToInt()
        }
        return argb(channel(r), channel(g), channel(b))
    }

    private fun enhanceEyePixel(orig: Int, blur: Int, dose: Float): Int {
        fun channel(o: Int, b: Int): Int {
            val sharpened = o + (o - b) * 0.7f * dose
            val lifted = sharpened + (255f - sharpened) * 0.10f * dose *
                (1f - o / 255f)
            return lifted.roundToInt()
        }
        val r = channel(red(orig), red(blur)).toFloat()
        val g = channel(green(orig), green(blur)).toFloat()
        val b = channel(blue(orig), blue(blur)).toFloat()
        val lum = 0.299f * r + 0.587f * g + 0.114f * b
        fun saturate(c: Float): Int =
            (lum + (c - lum) * (1f + 0.25f * dose)).roundToInt()
        return argb(saturate(r), saturate(g), saturate(b))
    }

    /** Desfoque de caixa separável sobre pixels ARGB. */
    fun boxBlurPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ): IntArray {
        if (radius <= 0 || width <= 0 || height <= 0) {
            return pixels.copyOf()
        }
        val tmp = IntArray(pixels.size)
        val out = IntArray(pixels.size)
        val window = 2 * radius + 1
        for (y in 0 until height) {
            val row = y * width
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (x in -radius..radius) {
                val p = pixels[row + x.coerceIn(0, width - 1)]
                sumR += red(p)
                sumG += green(p)
                sumB += blue(p)
            }
            for (x in 0 until width) {
                tmp[row + x] = argb(sumR / window, sumG / window, sumB / window)
                val leaving = pixels[row + (x - radius).coerceIn(0, width - 1)]
                val entering =
                    pixels[row + (x + radius + 1).coerceIn(0, width - 1)]
                sumR += red(entering) - red(leaving)
                sumG += green(entering) - green(leaving)
                sumB += blue(entering) - blue(leaving)
            }
        }
        for (x in 0 until width) {
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (y in -radius..radius) {
                val p = tmp[y.coerceIn(0, height - 1) * width + x]
                sumR += red(p)
                sumG += green(p)
                sumB += blue(p)
            }
            for (y in 0 until height) {
                out[y * width + x] =
                    argb(sumR / window, sumG / window, sumB / window)
                val leaving = tmp[(y - radius).coerceIn(0, height - 1) * width + x]
                val entering =
                    tmp[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                sumR += red(entering) - red(leaving)
                sumG += green(entering) - green(leaving)
                sumB += blue(entering) - blue(leaving)
            }
        }
        return out
    }

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun blendPixel(from: Int, to: Int, alpha: Float): Int {
        val a = alpha.coerceIn(0f, 1f)
        fun channel(f: Int, t: Int): Int =
            (f + (t - f) * a).roundToInt()
        return argb(
            channel(red(from), red(to)),
            channel(green(from), green(to)),
            channel(blue(from), blue(to))
        )
    }

    fun red(pixel: Int): Int = (pixel shr 16) and 0xFF
    fun green(pixel: Int): Int = (pixel shr 8) and 0xFF
    fun blue(pixel: Int): Int = pixel and 0xFF

    fun argb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
}

/**
 * Dose do Auto, medida da foto (referência do preview: Pele
 * ~55, Dentes ~50, Olhos ~45 — ajustada pela análise: pele já
 * lisa dose menor, dente já claro clareia menos) + correções
 * automáticas conservadoras.
 */
object FaceAutoMath {

    const val MAX_AUTO_CORRECTIONS: Int = 12

    data class Dose(val skin: Float, val teeth: Float, val eyes: Float)

    fun dose(
        pixels: IntArray,
        width: Int,
        height: Int,
        masks: FaceMasks
    ): Dose {
        val skinMask = FaceMaskMath.resizeAlpha(
            masks.skin, masks.width, masks.height, width, height
        )
        val teethMask = FaceMaskMath.resizeAlpha(
            masks.teeth, masks.width, masks.height, width, height
        )
        val eyesMask = FaceMaskMath.resizeAlpha(
            masks.eyes, masks.width, masks.height, width, height
        )
        // Pele: aspereza = detalhe fino médio dentro da máscara.
        val blurred = FaceRetouchMath.boxBlurPixels(
            pixels, width, height,
            (max(width, height) * 0.006f).roundToInt().coerceIn(2, 24)
        )
        var skinWeight = 0.0
        var skinDetail = 0.0
        var teethWeight = 0.0
        var teethBright = 0.0
        var eyesWeight = 0.0
        var eyesDetail = 0.0
        for (i in pixels.indices) {
            val detail = abs(
                luminance(pixels[i]) - luminance(blurred[i])
            ).toDouble()
            val sw = skinMask[i].toDouble()
            if (sw > 0.5) {
                skinWeight += sw
                skinDetail += detail * sw
            }
            val tw = teethMask[i].toDouble() *
                teethMeasureGate(pixels[i])
            if (tw > 0.05) {
                teethWeight += tw
                teethBright += luminance(pixels[i]) * tw
            }
            val ew = eyesMask[i].toDouble()
            if (ew > 0.5) {
                eyesWeight += ew
                eyesDetail += detail * ew
            }
        }
        val roughness = if (skinWeight > 0) {
            (skinDetail / skinWeight).toFloat()
        } else {
            6f
        }
        // Lisa (aspereza ~2) → ~35; típica (~6) → ~55; áspera
        // (~12) → teto 70. Nunca dose de boneco.
        val skin = (28f + roughness * 4.5f).coerceIn(25f, 70f)
        val teeth = if (teethWeight < 20.0) {
            // Boca fechada/sem dente visível: não clareia no escuro.
            0f
        } else {
            val bright = (teethBright / teethWeight).toFloat()
            // Já claro (≥215) → 18; típico (~170) → ~50; escuro → 68.
            (95f - bright * 0.36f).coerceIn(18f, 68f)
        }
        val eyeDetail = if (eyesWeight > 0) {
            (eyesDetail / eyesWeight).toFloat()
        } else {
            8f
        }
        // Olho já contrastado dose menor; apagado dose maior.
        val eyes = (62f - eyeDetail * 1.6f).coerceIn(28f, 62f)
        return Dose(
            skin.roundToInt().toFloat(),
            teeth.roundToInt().toFloat(),
            eyes.roundToInt().toFloat()
        )
    }

    /**
     * Espinhas/manchas CLARAMENTE evidentes dentro da pele:
     * excesso de vermelho contra o entorno local, sem ser ponto
     * escuro (pinta/sarda NÃO se apaga). Conservador de
     * propósito: limiar alto, teto de [MAX_AUTO_CORRECTIONS],
     * distância mínima entre correções e longe da borda da
     * máscara (olho/boca/sobrancelha já estão fora dela).
     */
    fun blemishes(
        pixels: IntArray,
        width: Int,
        height: Int,
        masks: FaceMasks
    ): List<FaceCorrection> {
        val skinMask = FaceMaskMath.resizeAlpha(
            masks.skin, masks.width, masks.height, width, height
        )
        val longest = max(width, height)
        val localRadius = (longest * 0.02f).roundToInt().coerceIn(6, 48)
        val local = FaceRetouchMath.boxBlurPixels(
            pixels, width, height, localRadius
        )
        // Grade de candidatos: passo ~0,6% do lado maior.
        val step = max(2, (longest * 0.006f).roundToInt())
        data class Candidate(val x: Int, val y: Int, val score: Float)
        val candidates = ArrayList<Candidate>()
        var y = step
        while (y < height - step) {
            var x = step
            while (x < width - step) {
                val i = y * width + x
                if (skinMask[i] > 0.85f) {
                    val p = pixels[i]
                    val l = local[i]
                    val redExcess = FaceRetouchMath.red(p) -
                        FaceRetouchMath.red(l)
                    val rednessExcess =
                        (FaceRetouchMath.red(p) - FaceRetouchMath.green(p)) -
                            (FaceRetouchMath.red(l) -
                                FaceRetouchMath.green(l))
                    val lumDrop = luminance(l) - luminance(p)
                    val score = redExcess + rednessExcess * 1.4f
                    val redness = FaceRetouchMath.red(p) -
                        FaceRetouchMath.green(p)
                    // Espinha: vermelha de verdade no próprio
                    // pixel e levantada. Pinta/sarda: escura
                    // (lumDrop grande) — fica; e o anel de pele
                    // em volta dela não passa, porque a
                    // vermelhidão absoluta dele é a da pele.
                    if (score > 48f && redExcess > 14 &&
                        redness > 70 && lumDrop < 45f
                    ) {
                        candidates.add(Candidate(x, y, score))
                    }
                }
                x += step
            }
            y += step
        }
        candidates.sortByDescending { it.score }
        val minDistance = longest * 0.035f
        val chosen = ArrayList<FaceCorrection>()
        for (candidate in candidates) {
            if (chosen.size >= MAX_AUTO_CORRECTIONS) break
            val nx = candidate.x.toFloat() / max(1, width - 1)
            val ny = candidate.y.toFloat() / max(1, height - 1)
            val tooClose = chosen.any { other ->
                val dx = (other.x - nx) * width
                val dy = (other.y - ny) * height
                sqrt(dx * dx + dy * dy) < minDistance
            }
            if (tooClose) continue
            chosen.add(
                FaceCorrection(
                    x = nx,
                    y = ny,
                    radiusFraction = 0.014f,
                    auto = true
                )
            )
        }
        return chosen
    }

    /**
     * Portão de MEDIÇÃO do dente (dose do Auto): mais largo que
     * o portão de clarear — dente amarelado/escuro precisa
     * entrar na medição para a dose subir; lábio/gengiva
     * (saturação alta) e sombra da boca ficam fora.
     */
    private fun teethMeasureGate(pixel: Int): Float {
        val r = FaceRetouchMath.red(pixel)
        val g = FaceRetouchMath.green(pixel)
        val b = FaceRetouchMath.blue(pixel)
        val maxC = max(r, max(g, b)).toFloat()
        val minC = min(r, min(g, b)).toFloat()
        val saturation = if (maxC <= 0f) 0f else (maxC - minC) / maxC
        val bright = FaceRetouchMath.smoothstep(55f, 115f, maxC)
        val pale = 1f - FaceRetouchMath.smoothstep(
            0.45f, 0.65f, saturation
        )
        return bright * pale
    }

    private fun luminance(pixel: Int): Float =
        0.299f * FaceRetouchMath.red(pixel) +
            0.587f * FaceRetouchMath.green(pixel) +
            0.114f * FaceRetouchMath.blue(pixel)
}
