package app.lume.imaging

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Modelo do Apagar objeto: MI-GAN-512 Places2, pipeline ONNX
 * oficial dos autores (Picsart AI Research, ICCV 2023).
 *
 * O arquivo (~28 MB) NÃO vai dentro do APK: baixa na primeira
 * abertura da ferramenta, da fonte oficial (Hugging Face do
 * primeiro autor, linkado pelo README do repo oficial
 * github.com/Picsart-AI-Research/MI-GAN), com a revisão
 * pinada, e só é usado depois de conferir tamanho + SHA-256.
 * Fica no armazenamento interno do app; corrompido ou
 * trocado = baixa de novo. A foto nunca sai do aparelho —
 * a rede aqui é só o download do modelo.
 *
 * Licença MIT (código e pesos; aviso de copyright da Picsart
 * AI Research mantido neste arquivo). Ressalva: treinado no
 * Places2 (termos de pesquisa não comercial) — recurso em
 * teste; confirmar antes de cobrar por ele.
 */
object MiganModel {

    const val FILE_NAME: String = "migan_pipeline_v2.onnx"
    const val SIZE_BYTES: Long = 28_079_181L
    const val SHA256: String =
        "6f1f3530a1a2324b19752018ce756088b07973cda8d7d890034ace5c8a48c40b"

    /** URL oficial com revisão pinada (imutável). */
    const val DOWNLOAD_URL: String =
        "https://huggingface.co/andraniksargsyan/migan/resolve/" +
            "406830d0fa60666da0071c342ad2fbc8f30c5c64/" +
            "migan_pipeline_v2.onnx"

    sealed interface EnsureResult {
        data class Ready(val file: File) : EnsureResult
        data object Failed : EnsureResult
    }

    /** Arquivo do modelo no armazenamento interno do app. */
    fun modelFile(context: Context): File =
        File(File(context.filesDir, "models"), FILE_NAME)

    /** true se o arquivo existe com tamanho e hash certos. */
    fun isVerified(file: File): Boolean {
        if (!file.isFile || file.length() != SIZE_BYTES) return false
        return sha256Hex(file) == SHA256
    }

    /**
     * Garante o modelo pronto: se já está baixado e íntegro,
     * devolve na hora; senão baixa com progresso (0..1),
     * confere tamanho + SHA-256 e só então promove o arquivo.
     * Qualquer falha (sem internet, hash errado) = [Failed],
     * sem deixar arquivo parcial valendo como modelo.
     * Chamar fora da thread de UI.
     */
    fun ensure(
        context: Context,
        onProgress: (Float) -> Unit = {}
    ): EnsureResult {
        val target = modelFile(context)
        if (isVerified(target)) {
            onProgress(1f)
            return EnsureResult.Ready(target)
        }
        val dir = target.parentFile ?: return EnsureResult.Failed
        if (!dir.exists() && !dir.mkdirs()) return EnsureResult.Failed
        val part = File(dir, "$FILE_NAME.part")
        return try {
            download(part, onProgress)
            if (!isVerified(part)) {
                part.delete()
                return EnsureResult.Failed
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            if (isVerified(target)) {
                EnsureResult.Ready(target)
            } else {
                target.delete()
                EnsureResult.Failed
            }
        } catch (e: Exception) {
            part.delete()
            EnsureResult.Failed
        }
    }

    private fun download(part: File, onProgress: (Float) -> Unit) {
        val connection = URL(DOWNLOAD_URL)
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        try {
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        onProgress(
                            (done.toFloat() / SIZE_BYTES)
                                .coerceIn(0f, 1f)
                        )
                        if (done > SIZE_BYTES) {
                            throw IllegalStateException(
                                "modelo maior que o esperado"
                            )
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256Hex(file: File): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        null
    }
}
