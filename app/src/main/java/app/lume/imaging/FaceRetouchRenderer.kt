package app.lume.imaging

import android.graphics.Bitmap
import app.lume.core.FaceAutoMath
import app.lume.core.FaceCorrection
import app.lume.core.FaceGeometry
import app.lume.core.FaceMaskMath
import app.lume.core.FaceMasks
import app.lume.core.FaceRetouch
import app.lume.core.FaceRetouchMath
import kotlin.math.max

/**
 * Aplica o Retoque de rosto sobre um bitmap (preview ou
 * exportação em resolução total — o MESMO caminho, para o
 * arquivo sair igual à tela).
 *
 * As máscaras nascem em resolução de trabalho (lado maior
 * [FaceMaskMath.WORK_MAX_DIMENSION]) e ficam em cache por
 * conjunto de rostos: arrastar o slider não reconstrói
 * máscara, só reaplica a matemática sobre os pixels. O
 * healing e o desfoque da pele rodam na resolução do bitmap
 * com raios proporcionais ao tamanho da foto.
 *
 * Roda fora da thread de UI (quem chama garante). Devolve um
 * bitmap NOVO; o [source] nunca é alterado nem reciclado aqui.
 */
object FaceRetouchRenderer {

    private var cachedFaces: List<FaceGeometry>? = null
    private var cachedMasks: FaceMasks? = null
    private var cachedAspect: Float = 0f

    /** Máscaras dos [faces] para uma foto [width]×[height] (cache). */
    @Synchronized
    fun masksFor(
        faces: List<FaceGeometry>,
        width: Int,
        height: Int
    ): FaceMasks {
        val aspect = if (height > 0) width.toFloat() / height else 1f
        val cached = cachedMasks
        if (cached != null && cachedFaces === faces &&
            cachedAspect == aspect
        ) {
            return cached
        }
        val longest = max(width, height)
        val scale = if (longest > FaceMaskMath.WORK_MAX_DIMENSION) {
            FaceMaskMath.WORK_MAX_DIMENSION.toFloat() / longest
        } else {
            1f
        }
        val workWidth = (width * scale).toInt().coerceAtLeast(1)
        val workHeight = (height * scale).toInt().coerceAtLeast(1)
        val masks = FaceMaskMath.build(faces, workWidth, workHeight)
        cachedFaces = faces
        cachedMasks = masks
        cachedAspect = aspect
        return masks
    }

    /** Bitmap novo com o retoque aplicado (ou cópia, se identidade). */
    fun apply(
        source: Bitmap,
        settings: FaceRetouch,
        faces: List<FaceGeometry>
    ): Bitmap {
        if (!settings.isApplied || faces.isEmpty()) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
                ?: Bitmap.createBitmap(
                    source.width, source.height,
                    Bitmap.Config.ARGB_8888
                )
        }
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val masks = masksFor(faces, width, height)
        val result = FaceRetouchMath.apply(
            pixels, width, height, settings, faces, masks
        )
        val output = Bitmap.createBitmap(
            width, height, Bitmap.Config.ARGB_8888
        )
        output.setPixels(result, 0, width, 0, 0, width, height)
        return output
    }

    /**
     * Análise do Auto sobre o bitmap atual: dose medida +
     * correções conservadoras. Roda em resolução de trabalho
     * (rápido e suficiente para medir tom/aspereza/mancha).
     */
    fun analyzeAuto(
        source: Bitmap,
        faces: List<FaceGeometry>
    ): Pair<FaceAutoMath.Dose, List<FaceCorrection>> {
        val longest = max(source.width, source.height)
        val scale = if (longest > FaceMaskMath.WORK_MAX_DIMENSION) {
            FaceMaskMath.WORK_MAX_DIMENSION.toFloat() / longest
        } else {
            1f
        }
        val work = if (scale == 1f) {
            source
        } else {
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1),
                true
            )
        }
        try {
            val pixels = IntArray(work.width * work.height)
            work.getPixels(
                pixels, 0, work.width, 0, 0, work.width, work.height
            )
            val masks = masksFor(faces, work.width, work.height)
            val dose = FaceAutoMath.dose(
                pixels, work.width, work.height, masks
            )
            val blemishes = FaceAutoMath.blemishes(
                pixels, work.width, work.height, masks
            )
            return dose to blemishes
        } finally {
            if (work !== source && !work.isRecycled) work.recycle()
        }
    }
}
