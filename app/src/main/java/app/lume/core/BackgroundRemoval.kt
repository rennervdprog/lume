package app.lume.core

import kotlinx.serialization.Serializable

/**
 * Remover fundo (receita v6): a ESCOLHA do usuário — aplicado ou
 * não, tipo de fundo, cor e suavização da borda. A máscara em si
 * NÃO mora aqui nem no rascunho: ela é recalculada no aparelho
 * (ML Kit, ver imaging/SubjectSegmentationEngine) ao reabrir a
 * foto, do mesmo jeito que a segunda foto da Mistura vive só na
 * sessão. Guardar bitmap de máscara no rascunho pesaria MBs por
 * foto e envelheceria mal; a escolha pesa bytes e basta.
 *
 * Como mora na [Recipe], o rascunho, o histórico (desfazer/
 * refazer), a sessão X/✓ da ferramenta e a exportação herdam o
 * comportamento sem código novo. Preset NÃO carrega remoção de
 * fundo: [Recipe.interpolatedTo] preserva a escolha atual.
 */
enum class BackgroundKind {
    TRANSPARENT, WHITE, BLACK, COLOR, BLUR
}

/** Estado da ferramenta na tela (segmentação é assíncrona). */
enum class BackgroundToolStatus {
    IDLE, WORKING, DOWNLOADING_MODEL, READY, NO_SUBJECT, FAILED
}

@Serializable
data class BackgroundRemoval(
    /** true = fundo removido/trocado na foto. false = foto como está. */
    val applied: Boolean = false,
    val kind: BackgroundKind = BackgroundKind.TRANSPARENT,
    /** Cor do fundo quando [kind] é COLOR (ARGB). Padrão: laranja da marca. */
    val colorArgb: Int = DEFAULT_COLOR_ARGB,
    /** Suavizar borda, 0..100 (feather da máscara). */
    val feather: Float = DEFAULT_FEATHER,
    /**
     * Traços do retoque do recorte (v7, borracha/restaurar/cor
     * parecida), em coordenadas da foto original — ver
     * [BackgroundRetouch.kt]. Vazia = recorte como o ML Kit deu.
     */
    val retouch: List<RetouchStroke> = emptyList()
) {
    fun clamped(): BackgroundRemoval = copy(
        feather = feather.coerceIn(0f, 100f),
        retouch = retouch
            .takeLast(RetouchStroke.MAX_STROKES)
            .map { it.clamped() }
            .filter { it.points.isNotEmpty() }
    )

    companion object {
        const val DEFAULT_COLOR_ARGB: Int = 0xFFFF6A1A.toInt()
        const val DEFAULT_FEATHER: Float = 35f
        val IDENTITY: BackgroundRemoval = BackgroundRemoval()
    }
}
