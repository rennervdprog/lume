package app.lume.imaging

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import app.lume.core.BackgroundMaskMath
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Máscara de assunto pronta para compor: alfa 0..1 por pixel. */
class AlphaMask(
    val width: Int,
    val height: Int,
    val alpha: FloatArray
)

/** Resultado da segmentação — a UI mostra estado, nunca crash. */
sealed interface SubjectSegmentationOutcome {
    data class Ready(val mask: AlphaMask) : SubjectSegmentationOutcome
    /** Nenhum assunto reconhecível na foto. */
    data object NoSubject : SubjectSegmentationOutcome
    /** Modelo ainda baixando (1ª vez, precisa de internet). */
    data object ModelDownloading : SubjectSegmentationOutcome
    /** Falhou (sem Play services, erro do modelo...). Tentar de novo pode resolver. */
    data object Failed : SubjectSegmentationOutcome
}

/**
 * Remover fundo no aparelho com o ML Kit Subject Segmentation do
 * Google (grátis, sem chave, sem custo por foto; a foto nunca sai
 * do aparelho). O modelo NÃO vai no APK: o Play services baixa na
 * primeira vez (meta-data `subject_segment` no manifest pede o
 * download já na instalação; aqui a gente confere e pede de novo
 * se faltar, com estado próprio em vez de travar).
 *
 * A segmentação roda sobre uma cópia reduzida (lado maior
 * [SEGMENT_MAX_DIMENSION]): rápido em celular comum e a máscara
 * suave amplia de volta na composição. A máscara crua passa pela
 * limpeza de ilhas ([BackgroundMaskMath.removeSmallIslands])
 * antes de voltar.
 */
object SubjectSegmentationEngine {

    const val SEGMENT_MAX_DIMENSION: Int = 1024
    private const val SEGMENT_MIN_DIMENSION: Int = 512
    private const val MODEL_DOWNLOAD_TIMEOUT_MS: Long = 90_000L

    suspend fun segment(
        context: Context,
        source: Bitmap
    ): SubjectSegmentationOutcome {
        if (source.isRecycled) return SubjectSegmentationOutcome.Failed
        val input = scaledForSegmentation(source)
        var segmenter: SubjectSegmenter? = null
        return try {
            val options = SubjectSegmenterOptions.Builder()
                .enableForegroundConfidenceMask()
                .build()
            val client = SubjectSegmentation.getClient(options)
            segmenter = client
            if (!ensureModelAvailable(context, client)) {
                return SubjectSegmentationOutcome.ModelDownloading
            }
            val result = client.process(InputImage.fromBitmap(input, 0)).await()
            val maskBuffer = result.foregroundConfidenceMask
                ?: return SubjectSegmentationOutcome.Failed
            val total = input.width * input.height
            if (maskBuffer.capacity() < total) {
                return SubjectSegmentationOutcome.Failed
            }
            val raw = FloatArray(total)
            maskBuffer.rewind()
            maskBuffer.get(raw, 0, total)
            val cleaned = BackgroundMaskMath.removeSmallIslands(
                raw, input.width, input.height
            )
            if (BackgroundMaskMath.coverage(cleaned) < 0.001f) {
                SubjectSegmentationOutcome.NoSubject
            } else {
                SubjectSegmentationOutcome.Ready(
                    AlphaMask(input.width, input.height, cleaned)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SubjectSegmentationOutcome.Failed
        } finally {
            try {
                segmenter?.close()
            } catch (ignored: Exception) {
                // Fechar é limpeza; falhar aqui não muda o resultado.
            }
            if (input !== source && !input.isRecycled) {
                input.recycle()
            }
        }
    }

    /**
     * true = modelo no aparelho e pode segmentar. false = ainda
     * baixando (ou download falhou/sem internet): a UI mostra o
     * estado e o botão de tentar de novo. Qualquer erro na
     * conferência cai para "tentar segmentar mesmo assim" — o
     * process() é a prova final.
     */
    private suspend fun ensureModelAvailable(
        context: Context,
        segmenter: SubjectSegmenter
    ): Boolean {
        val installClient = try {
            ModuleInstall.getClient(context)
        } catch (e: Exception) {
            return true
        }
        val available = try {
            installClient.areModulesAvailable(segmenter).await()
                .areModulesAvailable()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return true
        }
        if (available) return true
        // Pede o download agora e espera o fim (com teto): na 1ª
        // vez com internet ele chega e a ferramenta já funciona;
        // sem internet, o estado "baixando" explica e oferece retry.
        val completed = withTimeoutOrNull(MODEL_DOWNLOAD_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val listener = InstallStatusListener { update ->
                    when (update.installState) {
                        ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> {
                            if (continuation.isActive) continuation.resume(true)
                        }
                        ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                        ModuleInstallStatusUpdate.InstallState.STATE_CANCELED -> {
                            if (continuation.isActive) continuation.resume(false)
                        }
                    }
                }
                val request = ModuleInstallRequest.Builder()
                    .addApi(segmenter)
                    .setListener(listener)
                    .build()
                installClient.installModules(request)
                    .addOnSuccessListener { response ->
                        if (response.areModulesAlreadyInstalled() &&
                            continuation.isActive
                        ) {
                            continuation.resume(true)
                        }
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(false)
                    }
                continuation.invokeOnCancellation {
                    try {
                        installClient.unregisterListener(listener)
                    } catch (ignored: Exception) {
                        // Melhor esforço.
                    }
                }
            }
        }
        return completed == true
    }

    /** Cópia no tamanho de segmentação (nunca o [source] reciclado). */
    private fun scaledForSegmentation(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val longest = maxOf(width, height)
        val shortest = minOf(width, height)
        val scale = when {
            longest > SEGMENT_MAX_DIMENSION ->
                SEGMENT_MAX_DIMENSION.toFloat() / longest
            shortest < SEGMENT_MIN_DIMENSION && shortest > 0 ->
                SEGMENT_MIN_DIMENSION.toFloat() / shortest
            else -> 1f
        }
        if (scale == 1f) return source
        val targetWidth = (width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
    }

    /** Task do Play services como suspend, sem dependência extra. */
    private suspend fun <T> Task<T>.await(): T =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value ->
                if (continuation.isActive) continuation.resume(value)
            }
            addOnFailureListener { error ->
                if (continuation.isActive) {
                    continuation.resumeWithException(error)
                }
            }
            addOnCanceledListener {
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        CancellationException("ML Kit task cancelada")
                    )
                }
            }
        }
}
