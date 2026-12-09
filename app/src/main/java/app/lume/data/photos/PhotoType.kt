package app.lume.data.photos

import app.lume.R

/** O tipo de uma foto da galeria, para o filtro da Biblioteca (0.15.15). */
enum class PhotoType { FOTO, PRINT, DOCUMENTO }

/** Filtro da Biblioteca (0.15.15): Todas, Fotos, Prints ou Documentos. */
enum class PhotoFilter(val labelRes: Int, val type: PhotoType?) {
    TODAS(R.string.photo_filter_all, null),
    FOTOS(R.string.photo_filter_photos, PhotoType.FOTO),
    PRINTS(R.string.photo_filter_screenshots, PhotoType.PRINT),
    DOCUMENTOS(R.string.photo_filter_documents, PhotoType.DOCUMENTO)
}

/** Pastas de scanner: foto de documento quase sempre nasce numa delas. */
private val SCANNER_BUCKETS = setOf(
    "camscanner",
    "adobe scan",
    "microsoft lens",
    "office lens",
    "scan",
    "documents",
    "documentos"
)

/**
 * Classifica uma foto da galeria pelo nome do arquivo, pela pasta
 * (bucket) e pelo caminho relativo. Pura (sem Context) para poder
 * ser testada na JVM.
 *
 * - PRINT: pasta Screenshots, ou "screenshot" no nome.
 * - DOCUMENTO: pasta de scanner, ou "scan"/"doc" no nome.
 * - O resto é FOTO.
 */
fun classifyPhoto(displayName: String, bucketName: String, relativePath: String): PhotoType {
    val name = displayName.lowercase()
    val bucket = bucketName.lowercase()
    val path = relativePath.lowercase()
    if (bucket == "screenshots" || "screenshot" in name || "screenshots" in path) {
        return PhotoType.PRINT
    }
    if (bucket in SCANNER_BUCKETS || "scan" in name || "doc" in name ||
        "scan" in bucket || "scan" in path
    ) {
        return PhotoType.DOCUMENTO
    }
    return PhotoType.FOTO
}

/**
 * Proporção largura/altura da miniatura no mosaico, aparada para a
 * parede não estourar: retrato muito comprido e panorama muito
 * largo viram 1:2 e 2:1. Sem dimensão conhecida, quadrado.
 */
fun aspectRatioFor(width: Int, height: Int): Float {
    if (width <= 0 || height <= 0) return 1f
    return (width.toFloat() / height.toFloat()).coerceIn(0.5f, 2.0f)
}
