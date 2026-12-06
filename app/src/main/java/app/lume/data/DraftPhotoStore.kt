package app.lume.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.security.MessageDigest

/**
 * Cópia local da foto do rascunho (0.15.14).
 *
 * O rascunho guardava só a URI da galeria, e a permissão do seletor
 * de fotos expira — horas depois a foto não abria mais ("Não foi
 * possível abrir esta foto"), embora o cartão ainda mostrasse a
 * miniatura salva. Agora, ao abrir uma foto vinda de `content://`,
 * os bytes originais são copiados para o armazenamento do app e o
 * rascunho passa a apontar para a cópia: o rascunho nunca mais
 * depende da galeria nem da permissão. A cópia guarda os bytes
 * originais (a exportação em resolução total lê dela).
 *
 * Falha na cópia = devolve a URI original (a sessão continua
 * funcionando como antes); nunca estoura. Rodar em Dispatchers.IO.
 */
object DraftPhotoStore {

    private const val DIR_NAME = "draft_photos"

    fun fileFor(context: Context, sourceUri: Uri): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(sourceUri.toString().toByteArray(Charsets.UTF_8))
        val name = digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) } + ".jpg"
        return File(File(context.filesDir, DIR_NAME), name)
    }

    /** É uma cópia guardada por este store (não uma URI da galeria). */
    fun isStoredCopy(context: Context, uri: Uri): Boolean {
        if (uri.scheme != "file") return false
        val dir = File(context.filesDir, DIR_NAME)
        return uri.path?.startsWith(dir.absolutePath) == true
    }

    /**
     * Garante a cópia local e devolve a URI a usar. Só copia URIs
     * `content://` (galeria/seletor); foto de exemplo
     * (`android.resource`) e arquivo local voltam como estão. Se a
     * cópia já existe, reusa sem reescrever.
     */
    fun ensureCopy(context: Context, sourceUri: Uri): Uri {
        if (sourceUri.scheme != "content") return sourceUri
        val file = fileFor(context, sourceUri)
        if (file.exists() && file.length() > 0) return Uri.fromFile(file)
        return try {
            file.parentFile?.mkdirs()
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return sourceUri
            if (file.exists() && file.length() > 0) Uri.fromFile(file) else sourceUri
        } catch (e: Exception) {
            // Sem a cópia a sessão continua com a URI original.
            try {
                if (file.exists()) file.delete()
            } catch (_: Exception) {
            }
            sourceUri
        }
    }

    /** Apaga a cópia (e a miniatura) de um rascunho apagado. */
    fun delete(context: Context, photoUri: String) {
        try {
            val uri = Uri.parse(photoUri)
            if (isStoredCopy(context, uri)) {
                File(uri.path ?: return).delete()
            }
        } catch (_: Exception) {
        }
        DraftThumbnails.delete(context, photoUri)
    }

    /** Apaga todas as cópias (limpeza total de rascunhos). */
    fun deleteAll(context: Context) {
        try {
            File(context.filesDir, DIR_NAME).deleteRecursively()
        } catch (_: Exception) {
        }
    }
}
