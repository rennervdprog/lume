package app.lume.imaging

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import app.lume.core.FaceGeometry
import app.lume.core.FacePoint
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Resultado da detecção de rostos — a UI mostra estado, nunca crash. */
sealed interface FaceDetectionOutcome {
    data class Ready(val faces: List<FaceGeometry>) : FaceDetectionOutcome
    /** Nenhum rosto reconhecível na foto. */
    data object NoFace : FaceDetectionOutcome
    /** Modelo ainda baixando (1ª vez, precisa de internet). */
    data object ModelDownloading : FaceDetectionOutcome
    /** Falhou (sem Play services, erro do modelo...). Tentar de novo pode resolver. */
    data object Failed : FaceDetectionOutcome
}

/**
 * Detecção de rosto no aparelho com o ML Kit Face Detection
 * (grátis, sem chave; a foto nunca sai do celular).
 *
 * Escolha da API (pesquisa 13/12): Face Detection UNBUNDLED
 * (`play-services-mlkit-face-detection:17.1.0`, modelo baixado
 * pelo Play services, ~0,6 MB no APK) em vez do Face Mesh
 * Detection — o Mesh é beta, só existe bundled (+~6,4 MB no
 * APK) e é pensado para selfie a ~2 m. Os contornos do Face
 * Detection (oval/olhos/sobrancelhas/lábios/nariz) são o que
 * as máscaras de pele/dentes/olhos precisam.
 *
 * Limite conhecido: contorno só vem para o rosto mais
 * proeminente de cada imagem. Para aplicar em TODOS os rostos,
 * a 1ª passada acha todos (landmarks) e, havendo mais de um,
 * cada rosto ganha uma passada própria de contorno sobre o
 * recorte dele (ampliado), com os pontos mapeados de volta
 * para a foto. Se o contorno de um rosto falhar, ele entra com
 * geometria derivada dos landmarks/caixa — nunca fica de fora
 * em silêncio.
 *
 * O modelo NÃO vai no APK: o Play services baixa na primeira
 * vez (meta-data `face` no manifest pede o download já na
 * instalação; aqui a gente confere e pede de novo se faltar,
 * com estado próprio, igual ao Remover fundo).
 */
object FaceDetectionEngine {

    /** Lado maior da cópia de detecção (contorno pede rosto ≥200px). */
    const val DETECT_MAX_DIMENSION: Int = 1600
    private const val DETECT_MIN_DIMENSION: Int = 640
    private const val MODEL_DOWNLOAD_TIMEOUT_MS: Long = 90_000L
    private const val MAX_FACES: Int = 8

    suspend fun detect(
        context: Context,
        source: Bitmap
    ): FaceDetectionOutcome {
        if (source.isRecycled) return FaceDetectionOutcome.Failed
        val input = scaledForDetection(source)
        var landmarkDetector: FaceDetector? = null
        var contourDetector: FaceDetector? = null
        val crops = ArrayList<Bitmap>()
        return try {
            val landmarks = FaceDetection.getClient(
                FaceDetectorOptions.Builder()
                    .setPerformanceMode(
                        FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE
                    )
                    .setLandmarkMode(
                        FaceDetectorOptions.LANDMARK_MODE_ALL
                    )
                    .setContourMode(
                        FaceDetectorOptions.CONTOUR_MODE_NONE
                    )
                    .setClassificationMode(
                        FaceDetectorOptions.CLASSIFICATION_MODE_NONE
                    )
                    .setMinFaceSize(0.05f)
                    .build()
            )
            landmarkDetector = landmarks
            if (!ensureModelAvailable(context, landmarks)) {
                return FaceDetectionOutcome.ModelDownloading
            }
            val found = landmarks.process(
                InputImage.fromBitmap(input, 0)
            ).await().take(MAX_FACES)
            if (found.isEmpty()) return FaceDetectionOutcome.NoFace

            val contours = FaceDetection.getClient(
                FaceDetectorOptions.Builder()
                    .setPerformanceMode(
                        FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE
                    )
                    .setLandmarkMode(
                        FaceDetectorOptions.LANDMARK_MODE_ALL
                    )
                    .setContourMode(
                        FaceDetectorOptions.CONTOUR_MODE_ALL
                    )
                    .setClassificationMode(
                        FaceDetectorOptions.CLASSIFICATION_MODE_NONE
                    )
                    .setMinFaceSize(0.05f)
                    .build()
            )
            contourDetector = contours

            val faces = ArrayList<FaceGeometry>()
            if (found.size == 1) {
                val withContour = contours.process(
                    InputImage.fromBitmap(input, 0)
                ).await().firstOrNull()
                faces.add(
                    geometryOf(
                        withContour ?: found.first(),
                        input.width, input.height,
                        offsetX = 0f, offsetY = 0f,
                        scaleX = 1f, scaleY = 1f
                    ) ?: fallbackGeometry(
                        found.first(), input.width, input.height
                    )
                )
            } else {
                for (face in found) {
                    faces.add(
                        contourForFace(
                            contours, input, face, crops
                        )
                    )
                }
            }
            val valid = faces.filter { it.oval.size >= 3 }
            if (valid.isEmpty()) {
                FaceDetectionOutcome.NoFace
            } else {
                FaceDetectionOutcome.Ready(valid)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FaceDetectionOutcome.Failed
        } finally {
            try {
                landmarkDetector?.close()
            } catch (ignored: Exception) {
                // Fechar é limpeza; falhar aqui não muda o resultado.
            }
            try {
                contourDetector?.close()
            } catch (ignored: Exception) {
                // Idem.
            }
            for (crop in crops) {
                if (!crop.isRecycled) crop.recycle()
            }
            if (input !== source && !input.isRecycled) input.recycle()
        }
    }

    /**
     * Contorno de um rosto entre vários: recorta a caixa dele
     * com folga, amplia se preciso (contorno pede rosto grande)
     * e roda a passada de contorno só ali — o rosto do recorte
     * é o proeminente dele. Pontos voltam normalizados da foto.
     */
    private suspend fun contourForFace(
        detector: FaceDetector,
        input: Bitmap,
        face: Face,
        crops: MutableList<Bitmap>
    ): FaceGeometry {
        val box = face.boundingBox
        val padX = (box.width() * 0.45f).toInt()
        val padY = (box.height() * 0.45f).toInt()
        val left = max(0, box.left - padX)
        val top = max(0, box.top - padY)
        val right = min(input.width, box.right + padX)
        val bottom = min(input.height, box.bottom + padY)
        if (right - left < 32 || bottom - top < 32) {
            return fallbackGeometry(face, input.width, input.height)
        }
        var crop = Bitmap.createBitmap(
            input, left, top, right - left, bottom - top
        )
        crops.add(crop)
        // Amplia o recorte para o rosto passar de ~256px.
        val longest = max(crop.width, crop.height)
        if (longest < 512) {
            val scale = 512f / longest
            val scaled = Bitmap.createScaledBitmap(
                crop,
                (crop.width * scale).toInt().coerceAtLeast(1),
                (crop.height * scale).toInt().coerceAtLeast(1),
                true
            )
            crops.add(scaled)
            crop = scaled
        }
        val detected = try {
            detector.process(InputImage.fromBitmap(crop, 0)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        // O rosto certo do recorte é o mais perto do centro dele.
        val centerX = crop.width / 2f
        val centerY = crop.height / 2f
        val best = detected.minByOrNull { candidate ->
            val b = candidate.boundingBox
            val dx = b.centerX() - centerX
            val dy = b.centerY() - centerY
            dx * dx + dy * dy
        }
        if (best == null) {
            return fallbackGeometry(face, input.width, input.height)
        }
        // Ponto do recorte → foto: fração do recorte na foto.
        val cropFractionW = (right - left).toFloat() / input.width
        val cropFractionH = (bottom - top).toFloat() / input.height
        return geometryOf(
            best, crop.width, crop.height,
            offsetX = left.toFloat() / input.width,
            offsetY = top.toFloat() / input.height,
            scaleX = cropFractionW,
            scaleY = cropFractionH
        ) ?: fallbackGeometry(face, input.width, input.height)
    }

    /**
     * Face do ML Kit → [FaceGeometry] normalizada. [offsetX]/
     * [scaleX] mapeiam a fração da imagem analisada (foto ou
     * recorte) para a fração da foto original.
     */
    private fun geometryOf(
        face: Face,
        imageWidth: Int,
        imageHeight: Int,
        offsetX: Float,
        offsetY: Float,
        scaleX: Float,
        scaleY: Float
    ): FaceGeometry? {
        fun points(type: Int): List<FacePoint> =
            face.getContour(type)?.points.orEmpty().map { point ->
                FacePoint(
                    offsetX + point.x / imageWidth * scaleX,
                    offsetY + point.y / imageHeight * scaleY
                )
            }
        fun landmark(type: Int): FacePoint? =
            face.getLandmark(type)?.position?.let { point ->
                FacePoint(
                    offsetX + point.x / imageWidth * scaleX,
                    offsetY + point.y / imageHeight * scaleY
                )
            }
        val oval = points(FaceContour.FACE_OVAL)
        if (oval.size < 3) return null
        return FaceGeometry(
            oval = oval,
            leftEye = points(FaceContour.LEFT_EYE),
            rightEye = points(FaceContour.RIGHT_EYE),
            leftBrow = points(FaceContour.LEFT_EYEBROW_TOP) +
                points(FaceContour.LEFT_EYEBROW_BOTTOM).reversed(),
            rightBrow = points(FaceContour.RIGHT_EYEBROW_TOP) +
                points(FaceContour.RIGHT_EYEBROW_BOTTOM).reversed(),
            lipsOuter = points(FaceContour.UPPER_LIP_TOP) +
                points(FaceContour.LOWER_LIP_BOTTOM).reversed(),
            upperLipInner = points(FaceContour.UPPER_LIP_BOTTOM),
            lowerLipInner = points(FaceContour.LOWER_LIP_TOP),
            noseBottom = points(FaceContour.NOSE_BOTTOM),
            leftEar = landmark(FaceLandmark.LEFT_EAR),
            rightEar = landmark(FaceLandmark.RIGHT_EAR)
        )
    }

    /**
     * Sem contorno (rosto pequeno/de perfil): oval elíptico da
     * caixa + olhos/boca dos landmarks como discos pequenos. O
     * retoque ainda aplica — pele dentro do oval encolhido,
     * orelha fora — só com menos precisão de borda.
     */
    private fun fallbackGeometry(
        face: Face,
        imageWidth: Int,
        imageHeight: Int
    ): FaceGeometry {
        val box = face.boundingBox
        val cx = box.centerX().toFloat() / imageWidth
        val cy = box.centerY().toFloat() / imageHeight
        val rx = box.width() / 2f / imageWidth * 0.92f
        val ry = box.height() / 2f / imageHeight * 0.96f
        val oval = (0 until 24).map { i ->
            val angle = i / 24f * 2f * Math.PI.toFloat()
            FacePoint(
                cx + rx * kotlin.math.cos(angle),
                cy + ry * kotlin.math.sin(angle)
            )
        }
        fun landmark(type: Int): FacePoint? =
            face.getLandmark(type)?.position?.let {
                FacePoint(it.x / imageWidth, it.y / imageHeight)
            }
        fun disc(center: FacePoint?, radius: Float): List<FacePoint> {
            if (center == null) return emptyList()
            return (0 until 12).map { i ->
                val angle = i / 12f * 2f * Math.PI.toFloat()
                FacePoint(
                    center.x + radius * kotlin.math.cos(angle),
                    center.y + radius * imageWidth / imageHeight *
                        kotlin.math.sin(angle)
                )
            }
        }
        val eyeRadius = rx * 0.22f
        val mouthLeft = landmark(FaceLandmark.MOUTH_LEFT)
        val mouthRight = landmark(FaceLandmark.MOUTH_RIGHT)
        val mouthBottom = landmark(FaceLandmark.MOUTH_BOTTOM)
        val lips = listOfNotNull(mouthLeft, mouthRight, mouthBottom)
        return FaceGeometry(
            oval = oval,
            leftEye = disc(landmark(FaceLandmark.LEFT_EYE), eyeRadius),
            rightEye = disc(landmark(FaceLandmark.RIGHT_EYE), eyeRadius),
            lipsOuter = if (lips.size >= 2) {
                val mx = lips.map { it.x }.average().toFloat()
                val my = lips.map { it.y }.average().toFloat()
                disc(FacePoint(mx, my), rx * 0.34f)
            } else {
                emptyList()
            },
            leftEar = landmark(FaceLandmark.LEFT_EAR),
            rightEar = landmark(FaceLandmark.RIGHT_EAR)
        )
    }

    /**
     * true = modelo no aparelho. false = ainda baixando (ou
     * download falhou/sem internet): a UI mostra o estado e o
     * botão de tentar de novo. Erro na conferência cai para
     * "tentar mesmo assim" — o process() é a prova final.
     * Mesmo padrão do SubjectSegmentationEngine.
     */
    private suspend fun ensureModelAvailable(
        context: Context,
        detector: FaceDetector
    ): Boolean {
        val installClient = try {
            ModuleInstall.getClient(context)
        } catch (e: Exception) {
            return true
        }
        val available = try {
            installClient.areModulesAvailable(detector).await()
                .areModulesAvailable()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return true
        }
        if (available) return true
        val completed = withTimeoutOrNull(MODEL_DOWNLOAD_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val listener = InstallStatusListener { update ->
                    when (update.installState) {
                        ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> {
                            if (continuation.isActive) {
                                continuation.resume(true)
                            }
                        }
                        ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                        ModuleInstallStatusUpdate.InstallState.STATE_CANCELED -> {
                            if (continuation.isActive) {
                                continuation.resume(false)
                            }
                        }
                    }
                }
                val request = ModuleInstallRequest.Builder()
                    .addApi(detector)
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
                        if (continuation.isActive) {
                            continuation.resume(false)
                        }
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

    /** Cópia no tamanho de detecção (nunca o [source] reciclado). */
    private fun scaledForDetection(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val longest = max(width, height)
        val shortest = min(width, height)
        val scale = when {
            longest > DETECT_MAX_DIMENSION ->
                DETECT_MAX_DIMENSION.toFloat() / longest
            shortest < DETECT_MIN_DIMENSION && shortest > 0 ->
                DETECT_MIN_DIMENSION.toFloat() / shortest
            else -> 1f
        }
        if (scale == 1f) return source
        return Bitmap.createScaledBitmap(
            source,
            (width * scale).toInt().coerceAtLeast(1),
            (height * scale).toInt().coerceAtLeast(1),
            true
        )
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
