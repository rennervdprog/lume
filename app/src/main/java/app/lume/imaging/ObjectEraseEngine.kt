package app.lume.imaging

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import app.lume.core.ObjectErase
import app.lume.core.ObjectEraseMath
import app.lume.core.ObjectErasure
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Motor do Apagar objeto: MI-GAN (pipeline ONNX oficial) via
 * ONNX Runtime, tudo no aparelho. O pipeline já faz recorte
 * em volta da máscara, resize 512, normalização e blending
 * por dentro; aqui a gente ainda recorta antes (contexto +
 * teto de resolução) para foto grande não estourar memória
 * nem tempo, e compõe o resultado com alfa de costura —
 * fora da máscara o pixel é idêntico ao original por
 * construção ([ObjectEraseMath.composite]).
 *
 * Entradas do modelo: `image` uint8 [1,3,H,W] RGB planar e
 * `mask` uint8 [1,1,H,W] binária com polaridade invertida
 * (255 = manter, 0 = buraco). Saída `result` uint8 planar.
 *
 * A sessão é preguiçosa e reutilizada; inferência sempre
 * fora da thread de UI (quem chama garante). Cancelamento:
 * quem chama descarta o resultado se a foto/sessão mudou —
 * a inferência em si (~1s) não é interrompível no meio.
 */
object ObjectEraseEngine {

    /** Teto do lado maior do recorte entregue ao modelo. */
    const val MAX_CROP_DIMENSION: Int = 1280

    private var environment: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var sessionPath: String? = null

    sealed interface Outcome {
        data class Ready(val bitmap: Bitmap) : Outcome
        data object TooBig : Outcome
        data object Failed : Outcome
    }

    /**
     * Aplica todas as apagadas em ordem sobre [source] (foto
     * original, preview ou resolução total). Devolve bitmap
     * novo; [source] nunca é mutado nem reciclado aqui.
     * Máscara cobrindo demais = [Outcome.TooBig] sem aplicar
     * nada (resultado lixo não entra).
     */
    fun applyAll(
        context: Context,
        source: Bitmap,
        settings: ObjectErase,
        onModelProgress: (Float) -> Unit = {}
    ): Outcome {
        if (!settings.isApplied) {
            return Outcome.Ready(
                source.copy(Bitmap.Config.ARGB_8888, false)
            )
        }
        val model = when (
            val ensured = MiganModel.ensure(context, onModelProgress)
        ) {
            is MiganModel.EnsureResult.Ready -> ensured.file
            MiganModel.EnsureResult.Failed -> return Outcome.Failed
        }
        var current = source
        var owned = false
        try {
            for (erasure in settings.erasures) {
                when (val step = applyOne(model.absolutePath, current, erasure)) {
                    is Outcome.Ready -> {
                        if (owned) current.recycle()
                        current = step.bitmap
                        owned = true
                    }
                    else -> {
                        if (owned) current.recycle()
                        return step
                    }
                }
            }
            return Outcome.Ready(current)
        } catch (e: Exception) {
            if (owned) current.recycle()
            return Outcome.Failed
        }
    }

    /** Uma apagada sobre [source]. */
    private fun applyOne(
        modelPath: String,
        source: Bitmap,
        erasure: ObjectErasure
    ): Outcome {
        val width = source.width
        val height = source.height
        val mask = ObjectEraseMath.rasterize(
            erasure.strokes, width, height
        )
        if (ObjectEraseMath.coverage(mask) > ObjectErase.MAX_COVERAGE) {
            return Outcome.TooBig
        }
        val rect = ObjectEraseMath.cropRect(mask, width, height)
            ?: return Outcome.Ready(
                source.copy(Bitmap.Config.ARGB_8888, false)
            )
        // Recorte com contexto, reduzido ao teto se for enorme
        // (exportação em resolução total): o modelo trabalha
        // em 512 por dentro; entregar 1280 já é folga.
        val cropBitmap = Bitmap.createBitmap(
            source, rect.left, rect.top, rect.width, rect.height
        )
        val scale = minOf(
            1f,
            MAX_CROP_DIMENSION.toFloat() /
                max(rect.width, rect.height)
        )
        val workWidth = max(8, (rect.width * scale).roundToInt())
        val workHeight = max(8, (rect.height * scale).roundToInt())
        val workBitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                cropBitmap, workWidth, workHeight, true
            )
        } else {
            cropBitmap
        }
        val workMask = ObjectEraseMath.rasterize(
            erasure.strokes.map { stroke ->
                stroke.copy(
                    radiusFraction = stroke.radiusFraction *
                        max(width, height) /
                        max(rect.width, rect.height),
                    points = stroke.points.map { point ->
                        app.lume.core.RetouchPoint(
                            x = (point.x * (width - 1) - rect.left) /
                                rect.width,
                            y = (point.y * (height - 1) - rect.top) /
                                rect.height
                        )
                    }
                )
            },
            workWidth, workHeight
        )
        val pixels = IntArray(workWidth * workHeight)
        workBitmap.getPixels(
            pixels, 0, workWidth, 0, 0, workWidth, workHeight
        )
        val resultPixels = runModel(
            modelPath, pixels, workMask, workWidth, workHeight
        ) ?: run {
            if (workBitmap !== cropBitmap) workBitmap.recycle()
            cropBitmap.recycle()
            return Outcome.Failed
        }
        // Costura: alfa suavizado da máscara de trabalho.
        val featherRadius = max(
            2, (minOf(workWidth, workHeight) * 0.006f).roundToInt()
        )
        val alpha = ObjectEraseMath.featherAlpha(
            workMask, workWidth, workHeight, featherRadius
        )
        val composedWork = ObjectEraseMath.composite(
            pixels, resultPixels, alpha
        )
        val composedBitmap = Bitmap.createBitmap(
            composedWork, workWidth, workHeight,
            Bitmap.Config.ARGB_8888
        )
        // De volta ao tamanho do recorte original e colado
        // sobre uma cópia da foto: fora do recorte, idêntico.
        val patch = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                composedBitmap, rect.width, rect.height, true
            )
        } else {
            composedBitmap
        }
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = android.graphics.Canvas(output)
        // Só a região da máscara (com a costura) pode mudar:
        // o patch já vem composto com o original do recorte,
        // então colar o recorte inteiro preserva o resto.
        canvas.drawBitmap(
            patch, rect.left.toFloat(), rect.top.toFloat(), null
        )
        if (patch !== composedBitmap) patch.recycle()
        composedBitmap.recycle()
        if (workBitmap !== cropBitmap) workBitmap.recycle()
        cropBitmap.recycle()
        return Outcome.Ready(output)
    }

    /**
     * Inferência crua: pixels ARGB + máscara (1 = apagar) →
     * pixels ARGB do resultado. Null em qualquer falha.
     * Separado para o teste com modelo falso do caminho.
     */
    internal fun runModel(
        modelPath: String,
        pixels: IntArray,
        mask: FloatArray,
        width: Int,
        height: Int
    ): IntArray? = try {
        val env = environment ?: OrtEnvironment.getEnvironment()
            .also { environment = it }
        val activeSession = session?.takeIf {
            sessionPath == modelPath
        } ?: run {
            session?.close()
            val options = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(
                    Runtime.getRuntime().availableProcessors()
                        .coerceIn(1, 4)
                )
            }
            env.createSession(modelPath, options).also {
                session = it
                sessionPath = modelPath
            }
        }
        val imageTensor = OnnxTensor.createTensor(
            env,
            ByteBuffer.wrap(ObjectEraseMath.toPlanarRgb(pixels)),
            longArrayOf(1, 3, height.toLong(), width.toLong()),
            OnnxJavaType.UINT8
        )
        val maskTensor = OnnxTensor.createTensor(
            env,
            ByteBuffer.wrap(ObjectEraseMath.toModelMask(mask)),
            longArrayOf(1, 1, height.toLong(), width.toLong()),
            OnnxJavaType.UINT8
        )
        val result = activeSession.run(
            mapOf("image" to imageTensor, "mask" to maskTensor)
        )
        val output = result.get(0) as OnnxTensor
        val buffer = output.byteBuffer
        val bytes = ByteArray(width * height * 3)
        buffer.get(bytes)
        imageTensor.close()
        maskTensor.close()
        result.close()
        ObjectEraseMath.fromPlanarRgb(bytes, width * height)
    } catch (e: Exception) {
        null
    }
}
