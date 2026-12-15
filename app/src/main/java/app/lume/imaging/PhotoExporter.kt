package app.lume.imaging

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import app.lume.R
import app.lume.core.BackgroundKind
import app.lume.core.Geometry
import app.lume.core.Recipe
import app.lume.core.RecipeColorMatrix
import app.lume.core.TextOverlay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exportação em resolução total, sem marca d'água e sem limite — para
 * todo mundo, sem Pro (regra dura do estudo §4.4).
 *
 * Renderiza com o MESMO motor do preview ([GlEngine], cadeia de
 * filtros da GPUImage): o que o usuário vê é o que sai no arquivo.
 * Se o motor falhar (foto acima do limite de textura da GPU, EGL
 * indisponível), cai para a matriz ([render], CPU) — a exportação
 * continua funcionando, sem os ajustes de HSL/curva/efeitos da
 * receita v2. A renderização acontece fora da thread de UI.
 *
 * TODO (Fase 1+): preservar EXIF (com opção de remover localização),
 * HEIC/PNG/TIFF (Pro), tiles para texturas acima do limite da GPU, e
 * fila de lote com WorkManager.
 */
object PhotoExporter {

    const val JPEG_QUALITY: Int = 92

    /**
     * Renderiza [recipe] sobre a foto [photoUri] em resolução total,
     * aplica a [geometry] e salva o JPEG na galeria (Pasta "Solarize").
     * Retorna a Uri do arquivo. A geometria roda depois da cor, igual
     * ao preview — o que o usuário vê é o que sai no arquivo.
     * [blendBitmap] é a segunda foto da mistura, decodificada pelo
     * chamador (o motor não lê arquivo).
     */
    suspend fun exportJpeg(
        context: Context,
        photoUri: Uri,
        recipe: Recipe,
        geometry: Geometry = Geometry.IDENTITY,
        lutGrid: Bitmap? = null,
        blendBitmap: Bitmap? = null,
        /** Textos sobre a foto (Fase 1, lista na 0.15.10): vazia não desenha nada. */
        textOverlays: List<TextOverlay> = emptyList()
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val source = BitmapLoader.decodeFull(context, photoUri)
                ?: return@withContext Result.failure(
                    IllegalStateException(context.getString(R.string.export_open_original_failed))
                )
            // Remover fundo: segmenta a foto ORIGINAL (reduzida por
            // dentro do motor) antes de qualquer render — a máscara
            // nasce no espaço da foto cheia e a geometria a
            // transforma junto, igual ao preview. Se o recorte não
            // sair (modelo baixando, nenhum assunto), a exportação
            // falha com mensagem acionável em vez de entregar a
            // foto com fundo fingindo que removeu.
            val backgroundMask = if (recipe.background.applied) {
                when (val outcome = SubjectSegmentationEngine.segment(context, source)) {
                    // Retoque do recorte: traços aplicados na
                    // máscara crua (espaço da foto original),
                    // antes da geometria — igual ao preview.
                    is SubjectSegmentationOutcome.Ready ->
                        BackgroundComposer.retouchedMask(
                            outcome.mask, recipe.background, source
                        )
                    else -> {
                        source.recycle()
                        return@withContext Result.failure(
                            IllegalStateException(
                                context.getString(R.string.export_background_failed)
                            )
                        )
                    }
                }
            } else {
                null
            }
            // Retoque de rosto: detecta na foto ORIGINAL (reduzida
            // por dentro do motor; geometria normalizada) e aplica
            // depois da cor, antes da geometria — mesma ordem do
            // preview. Sem rosto/modelo, a exportação falha com
            // mensagem acionável em vez de entregar sem retoque
            // fingindo que aplicou.
            val faceGeometries = if (recipe.face.isApplied) {
                when (val outcome =
                    FaceDetectionEngine.detect(context, source)) {
                    is FaceDetectionOutcome.Ready -> outcome.faces
                    else -> {
                        source.recycle()
                        return@withContext Result.failure(
                            IllegalStateException(
                                context.getString(
                                    R.string.export_face_failed
                                )
                            )
                        )
                    }
                }
            } else {
                null
            }
            // Apagar objeto primeiro, sobre a foto original em
            // resolução total (recorte com teto por dentro do
            // motor) — mesma ordem do preview. Sem modelo
            // (download falhou) ou área grande demais, a
            // exportação falha com mensagem em vez de entregar
            // a foto com o objeto fingindo que apagou.
            val erased = if (recipe.objectErase.isApplied) {
                when (val outcome = ObjectEraseEngine.applyAll(
                    context, source, recipe.objectErase
                )) {
                    is ObjectEraseEngine.Outcome.Ready ->
                        outcome.bitmap
                    else -> {
                        source.recycle()
                        return@withContext Result.failure(
                            IllegalStateException(
                                context.getString(
                                    R.string.export_object_failed
                                )
                            )
                        )
                    }
                }
            } else {
                source
            }
            val rendered = renderWithEngine(erased, recipe, lutGrid, blendBitmap)
            if (rendered !== erased) {
                erased.recycle()
            }
            if (erased !== source) {
                source.recycle()
            }
            val faced = if (faceGeometries != null) {
                val applied = FaceRetouchRenderer.apply(
                    rendered, recipe.face, faceGeometries
                )
                rendered.recycle()
                applied
            } else {
                rendered
            }
            val geometryApplied = GeometryTransform.apply(faced, geometry)
            if (geometryApplied !== faced) {
                faced.recycle()
            }
            // Fundo removido/trocado: mesma composição do preview
            // (sem o xadrez — aqui o transparente é alfa de verdade).
            val final = if (backgroundMask != null) {
                val maskBitmap = BackgroundComposer.maskBitmap(backgroundMask)
                val transformedMaskBitmap =
                    GeometryTransform.apply(maskBitmap, geometry)
                val transformedMask =
                    BackgroundComposer.alphaMaskFrom(transformedMaskBitmap)
                if (transformedMaskBitmap !== maskBitmap) {
                    transformedMaskBitmap.recycle()
                }
                maskBitmap.recycle()
                val composed = BackgroundComposer.compose(
                    geometryApplied, transformedMask, recipe.background,
                    checkerboard = false
                )
                if (composed !== geometryApplied) {
                    geometryApplied.recycle()
                }
                composed
            } else {
                geometryApplied
            }
            // O texto é a última camada: fica por cima de tudo, nas
            // frações da foto final — as mesmas da tela.
            TextOverlayDraw.drawAll(context, final, textOverlays)
            val png = recipe.background.applied &&
                recipe.background.kind == BackgroundKind.TRANSPARENT
            val savedUri = saveToGallery(context, final, png)
            final.recycle()
            if (savedUri == null) {
                Result.failure(IllegalStateException(context.getString(R.string.export_save_failed)))
            } else {
                Result.success(savedUri)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Renderiza a receita sobre [source] com o motor GL; em qualquer
     * falha do motor, cai para [render] (matriz, CPU). Devolve um
     * bitmap novo (nunca o [source]). [lutGrid] é a grade do LUT da
     * receita; o fallback de matriz ignora o LUT, igual a HSL/curva.
     * [blendBitmap] é a segunda foto da mistura; o fallback também a
     * ignora (a mistura só existe no motor GL).
     */
    suspend fun renderWithEngine(
        source: Bitmap,
        recipe: Recipe,
        lutGrid: Bitmap? = null,
        blendBitmap: Bitmap? = null
    ): Bitmap {
        return GlEngine.render(source, recipe, lutGrid, blendBitmap) ?: render(source, recipe)
    }

    /**
     * Renderiza a receita sobre [source] pela matriz de cor (CPU) e
     * devolve um bitmap novo. É o fallback do motor GL — e o caminho
     * que a tira de presets e as amostras da Biblioteca usam. Aplica
     * só os campos de luz/cor global (v1); HSL, curva, efeitos e LUT
     * são ignorados aqui.
     */
    fun render(source: Bitmap, recipe: Recipe): Bitmap {
        val values = RecipeColorMatrix.values(recipe)
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(values))
        }
        val canvas = Canvas(output)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun saveToGallery(context: Context, bitmap: Bitmap, png: Boolean): Uri? {
        val fileName = buildFileName(png)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(
                    MediaStore.Images.Media.MIME_TYPE,
                    if (png) "image/png" else "image/jpeg"
                )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/Solarize"
                )
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return null
        return try {
            var written = false
            resolver.openOutputStream(uri)?.use { stream ->
                written = if (png) {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                } else {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
                }
            }
            if (!written) {
                resolver.delete(uri, null, null)
                return null
            }
            uri
        } catch (e: Exception) {
            try {
                resolver.delete(uri, null, null)
            } catch (ignored: Exception) {
                // Melhor esforço: a entrada parcial fica para o sistema limpar.
            }
            null
        }
    }

    private fun buildFileName(png: Boolean): String {
        // Nunca java.time (minSdk 24). SimpleDateFormat + catch (Throwable),
        // conforme a regra do projeto (java.time apagou tela em API 24/25).
        val stamp = try {
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        } catch (t: Throwable) {
            System.currentTimeMillis().toString()
        }
        return if (png) "Solarize_$stamp.png" else "Solarize_$stamp.jpg"
    }
}
