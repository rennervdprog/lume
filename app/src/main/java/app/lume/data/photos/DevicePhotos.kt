package app.lume.data.photos

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import app.lume.imaging.BitmapLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Uma foto da galeria do aparelho, lida pela MediaStore. A largura
 * e a altura alimentam o mosaico (0.15.15); a pasta e o caminho
 * relativo alimentam o filtro por tipo.
 */
data class DevicePhoto(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val dateAddedSeconds: Long,
    val width: Int = 0,
    val height: Int = 0,
    val bucketName: String = "",
    val relativePath: String = ""
) {
    /** Tipo para o filtro (Foto, Print, Documento). */
    val type: PhotoType get() = classifyPhoto(displayName, bucketName, relativePath)

    /** Proporção da miniatura no mosaico (aparada, nunca estoura). */
    val aspectRatio: Float get() = aspectRatioFor(width, height)
}

/**
 * Fotos do aparelho, pela MediaStore. Só funciona com a permissão
 * de fotos concedida (total ou parcial): sem ela, a consulta volta
 * vazia — o chamador mostra o estado de permissão, nunca uma grade
 * vazia fingindo que não há fotos.
 *
 * Sem permissão nenhuma, o caminho continua sendo o seletor de
 * fotos do sistema (Photo Picker), que não precisa de permissão.
 */
object DevicePhotos {

    /** Quantidade máxima de fotos listadas na grade (as mais recentes). */
    private const val LIMIT = 200

    /**
     * Miniaturas em memória: evita redecodificar ao rolar a grade.
     * Por tamanho (32 MB), não por quantidade: o cache antigo de 40
     * entradas evaporava no meio da rolagem — a grade mostra até 200
     * fotos e cada miniatura de 256px pesa ~256 KB, então cabem ~128.
     */
    private val thumbCache = object : LruCache<Long, Bitmap>(32 * 1024) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun query(context: Context): List<DevicePhoto> {
        return withContext(Dispatchers.IO) {
            try {
                queryInternal(context)
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    private fun queryInternal(context: Context): List<DevicePhoto> {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        )
        val photos = ArrayList<DevicePhoto>(LIMIT)
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val widthColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val bucketColumn =
                cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            // RELATIVE_PATH só existe na API 29+: coluna ausente volta -1.
            val pathColumn = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            while (cursor.moveToNext() && photos.size < LIMIT) {
                val id = cursor.getLong(idColumn)
                photos.add(
                    DevicePhoto(
                        id = id,
                        uri = ContentUris.withAppendedId(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            id
                        ),
                        displayName = cursor.getString(nameColumn).orEmpty(),
                        dateAddedSeconds = cursor.getLong(dateColumn),
                        width = cursor.getInt(widthColumn),
                        height = cursor.getInt(heightColumn),
                        bucketName = cursor.getString(bucketColumn).orEmpty(),
                        relativePath = if (pathColumn >= 0) {
                            cursor.getString(pathColumn).orEmpty()
                        } else {
                            ""
                        }
                    )
                )
            }
        }
        return photos
    }

    /** Miniatura da foto (cache em memória + decodificação reduzida). */
    suspend fun thumbnail(context: Context, photo: DevicePhoto): Bitmap? {
        synchronized(thumbCache) {
            thumbCache.get(photo.id)?.let { return it }
        }
        val bitmap = withContext(Dispatchers.IO) {
            loadSystemThumbnail(context, photo.uri)
                ?: BitmapLoader.decodeThumbnail(context, photo.uri)
        } ?: return null
        synchronized(thumbCache) {
            thumbCache.put(photo.id, bitmap)
        }
        return bitmap
    }

    /**
     * Miniatura do próprio sistema (API 29+): a MediaStore já guarda
     * uma, então é uma chamada só — sem abrir o arquivo 3 vezes
     * (limites, decodificação e EXIF) como o caminho de fallback.
     * Falha (URI fora da MediaStore, por exemplo) volta nulo e o
     * chamador cai no decode reduzido.
     */
    private fun loadSystemThumbnail(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            context.contentResolver.loadThumbnail(uri, Size(256, 256), null)
        } catch (e: Exception) {
            null
        }
    }
}
