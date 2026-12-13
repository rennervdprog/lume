package app.lume.core

import app.lume.R
import kotlinx.serialization.Serializable

/**
 * Fontes do Texto na foto: as 5 da Fase 1 + 6 da 0.15.10, todas
 * SIL Open Font License 1.1, embutidas em res/font — funcionam
 * offline, sem baixar nada.
 *
 * As variáveis (Oswald, Montserrat, Caveat, Playfair, Dancing,
 * Roboto Condensed, Manrope) rendem a instância padrão sem
 * variação de peso — o negrito é sintético (FontWeight.Bold na
 * tela, setFakeBoldText na exportação) e vale para as 11.
 *
 * Serializa pelo nome (0.15.7): o rascunho guarda a fonte do texto.
 */
@Serializable
enum class TextFont(val displayName: String, val fontRes: Int) {
    BEBAS_NEUE("Bebas Neue", R.font.bebas_neue),
    PLAYFAIR_DISPLAY("Playfair Display", R.font.playfair_display),
    DANCING_SCRIPT("Dancing Script", R.font.dancing_script),
    ROBOTO_CONDENSED("Roboto Condensed", R.font.roboto_condensed),
    MANROPE("Manrope", R.font.manrope),
    OSWALD("Oswald", R.font.oswald),
    MONTSERRAT("Montserrat", R.font.montserrat),
    ANTON("Anton", R.font.anton),
    ARCHIVO_BLACK("Archivo Black", R.font.archivo_black),
    PACIFICO("Pacifico", R.font.pacifico),
    CAVEAT("Caveat", R.font.caveat)
}

/** Alinhamento das linhas (só aparece com mais de uma linha). */
@Serializable
enum class TextAlign {
    LEFT, CENTER, RIGHT
}

/**
 * Texto sobre a foto. Uma foto pode ter até [MAX_LAYERS] camadas
 * (0.15.10); cada uma é um [TextOverlay] com texto, fonte e estilo
 * próprios. A posição é o CENTRO do texto em frações da foto final
 * (geometria aplicada): 0..1 nos dois eixos. Fração, e não pixel,
 * para a tela e a exportação baterem — a tela desenha sobre o
 * preview e a exportação sobre o bitmap final, que têm tamanhos
 * diferentes. O tamanho também é fração: da largura da foto final.
 *
 * Persistência (0.15.7, lista na 0.15.10): o rascunho guarda a
 * lista inteira; rascunho antigo com um único objeto ainda abre
 * (o decode aceita os dois formatos). Não entra na receita:
 * preset nenhum carrega um texto.
 */
@Serializable
data class TextOverlay(
    val text: String = "",
    val font: TextFont = TextFont.MANROPE,
    val sizeFraction: Float = DEFAULT_SIZE_FRACTION,
    /** Cor em ARGB (android.graphics.Color). Branco por padrão. */
    val colorArgb: Int = DEFAULT_COLOR_ARGB,
    val centerX: Float = DEFAULT_CENTER_X,
    val centerY: Float = DEFAULT_CENTER_Y,
    /** Negrito sintético (vale para as 11 fontes). */
    val bold: Boolean = false,
    /** Itálico sintético (vale para as 11 fontes). */
    val italic: Boolean = false,
    /** Caixa alta só na renderização; o texto guardado não muda. */
    val uppercase: Boolean = false,
    /** Camada escondida não desenha na tela nem na exportação. */
    val visible: Boolean = true,
    /** Opacidade da camada inteira (0..1). */
    val opacity: Float = 1f,
    /** Espaçamento entre letras, em em (-0,05..0,30). */
    val letterSpacingEm: Float = 0f,
    /** Rotação em graus (-45..45). */
    val rotationDegrees: Float = 0f,
    val align: TextAlign = TextAlign.CENTER,
    /** Contorno: espessura como fração do tamanho (0 = desligado). */
    val outlineWidthFraction: Float = 0f,
    val outlineColorArgb: Int = DEFAULT_COLOR_ARGB,
    /** Fundo em pílula atrás do texto. */
    val backgroundEnabled: Boolean = false,
    val backgroundColorArgb: Int = DEFAULT_BACKGROUND_ARGB,
    /** Sombra: 0 = desligada, 0,6 = a sombra fixa da Fase 1. */
    val shadowIntensity: Float = DEFAULT_SHADOW_INTENSITY,
    val shadowColorArgb: Int = DEFAULT_SHADOW_ARGB,
    /** Curva: arco total em graus (-100..100, 0 = reto, + = ∩). */
    val curveArcDegrees: Float = 0f
) {
    val isEmpty: Boolean get() = text.isBlank()

    /** Texto como ele aparece na foto (caixa alta sem reescrever). */
    val displayText: String
        get() = if (uppercase) text.uppercase() else text

    /**
     * Volta ao visual padrão mantendo conteúdo, posição, rotação e
     * visibilidade da camada. É a ação "Resetar estilo" da aba
     * Texto: nome/texto e lugar na foto nunca pulam.
     */
    fun resetStyle(): TextOverlay = TextOverlay(
        text = text,
        centerX = centerX,
        centerY = centerY,
        rotationDegrees = rotationDegrees,
        visible = visible
    ).clamped()

    /** Prende tamanho, posição e estilo nos limites válidos. */
    fun clamped(): TextOverlay = copy(
        opacity = opacity.coerceIn(0f, 1f),
        sizeFraction = sizeFraction.coerceIn(MIN_SIZE_FRACTION, MAX_SIZE_FRACTION),
        centerX = centerX.coerceIn(0f, 1f),
        centerY = centerY.coerceIn(0f, 1f),
        letterSpacingEm = letterSpacingEm.coerceIn(MIN_LETTER_SPACING_EM, MAX_LETTER_SPACING_EM),
        rotationDegrees = rotationDegrees.coerceIn(MIN_ROTATION_DEGREES, MAX_ROTATION_DEGREES),
        outlineWidthFraction = outlineWidthFraction.coerceIn(0f, MAX_OUTLINE_FRACTION),
        shadowIntensity = shadowIntensity.coerceIn(0f, 1f),
        curveArcDegrees = curveArcDegrees.coerceIn(MIN_CURVE_DEGREES, MAX_CURVE_DEGREES)
    )

    companion object {
        /** Tamanho padrão: 8% da largura da foto. */
        const val DEFAULT_SIZE_FRACTION: Float = 0.08f
        const val MIN_SIZE_FRACTION: Float = 0.03f
        const val MAX_SIZE_FRACTION: Float = 0.20f
        /** Branco opaco. */
        const val DEFAULT_COLOR_ARGB: Int = -1
        /** Preto quase opaco (pílula de fundo). */
        const val DEFAULT_BACKGROUND_ARGB: Int = 0xCC000000.toInt()
        /** Sombra da Fase 1: preta, alpha 0xB3. */
        const val DEFAULT_SHADOW_ARGB: Int = 0xB3000000.toInt()
        /** Intensidade que reproduz a sombra fixa da Fase 1. */
        const val DEFAULT_SHADOW_INTENSITY: Float = 0.6f
        /** Centro horizontal; 35% da altura (como o preview). */
        const val DEFAULT_CENTER_X: Float = 0.5f
        const val DEFAULT_CENTER_Y: Float = 0.35f
        /** O texto nunca passa de 92% da largura da foto. */
        const val MAX_WIDTH_FRACTION: Float = 0.92f
        /** Linhas por texto (o campo aceita até 3). */
        const val MAX_LINES: Int = 3
        /** Camadas de texto por foto. */
        const val MAX_LAYERS: Int = 5
        const val MIN_LETTER_SPACING_EM: Float = -0.05f
        const val MAX_LETTER_SPACING_EM: Float = 0.30f
        const val MIN_ROTATION_DEGREES: Float = -45f
        const val MAX_ROTATION_DEGREES: Float = 45f
        const val MAX_OUTLINE_FRACTION: Float = 0.15f
        const val MIN_CURVE_DEGREES: Float = -100f
        const val MAX_CURVE_DEGREES: Float = 100f
    }
}

/**
 * Estilos prontos de 1 toque (0.15.10, Bloco 1): um look completo
 * — fonte, tamanho, negrito, espaçamento, contorno, fundo, sombra
 * e curva. Aplicar um estilo NUNCA muda o texto, a posição nem a
 * rotação da camada; só o visual. A rotação só muda pelo slider
 * Girar — o estilo a preserva (antes o Carimbo impunha -8° e os
 * demais zeravam, e o texto "pulava" a cada toque de estilo).
 */
@Serializable
enum class TextStylePreset(val displayName: String) {
    TITULO("Título"),
    CITACAO("Citação"),
    ETIQUETA("Etiqueta"),
    CONTORNO("Contorno"),
    MANUSCRITO("Manuscrito"),
    CARIMBO("Carimbo"),
    MINIMAL("Minimal"),
    SOMBRA("Sombra");

    fun apply(base: TextOverlay): TextOverlay {
        val styled = when (this) {
        TITULO -> base.copy(
            font = TextFont.ANTON,
            sizeFraction = 0.14f,
            bold = false,
            letterSpacingEm = 0.02f,
            rotationDegrees = base.rotationDegrees,
            align = TextAlign.CENTER,
            outlineWidthFraction = 0f,
            backgroundEnabled = false,
            shadowIntensity = 0.8f,
            shadowColorArgb = TextOverlay.DEFAULT_SHADOW_ARGB,
            curveArcDegrees = 0f,
            colorArgb = TextOverlay.DEFAULT_COLOR_ARGB
        )
        CITACAO -> base.copy(
            font = TextFont.PLAYFAIR_DISPLAY,
            sizeFraction = 0.10f,
            bold = false,
            letterSpacingEm = 0f,
            rotationDegrees = base.rotationDegrees,
            align = TextAlign.CENTER,
            outlineWidthFraction = 0f,
            backgroundEnabled = false,
            shadowIntensity = 0.5f,
            shadowColorArgb = TextOverlay.DEFAULT_SHADOW_ARGB,
            curveArcDegrees = 0f,
            colorArgb = TextOverlay.DEFAULT_COLOR_ARGB
        )
        ETIQUETA -> base.copy(
            font = TextFont.MANROPE,
            sizeFraction = 0.08f,
            bold = true,
            letterSpacingEm = 0.02f,
            rotationDegrees = base.rotationDegrees,
            align = TextAlign.CENTER,
            outlineWidthFraction = 0f,
            backgroundEnabled = true,
            backgroundColorArgb = TextOverlay.DEFAULT_BACKGROUND_ARGB,
            shadowIntensity = 0f,
            shadowColorArgb = TextOverlay.DEFAULT_SHADOW_ARGB,
            curveArcDegrees = 0f,
            colorArgb = TextOverlay.DEFAULT_COLOR_ARGB
        )
        CONTORNO -> base.copy(
            font = TextFont.BEBAS_NEUE,
            sizeFraction = 0.12f,
            bold = false,
            letterSpacingEm = 0.02f,
            rotationDegrees = base.rotationDegrees,
            align = TextAlign.CENTER,
            outlineWidthFraction = 0.06f,
            outlineColorArgb = TextOverlay.DEFAULT_COLOR_ARGB,
            backgroundEnabled = false,
            shadowIntensity = 0f,
            shadowColorArgb = TextOverlay.DEFAULT_SHADOW_ARGB,
            curveArcDegrees = 0f,
            colorArgb = 0x00000000
        )
        MANUSCRITO -> base.copy(
            font = TextFont.CAVEAT,
            sizeFraction = 0.12f,
            bold = false,
            letterSpacingEm = 0f,
            rotationDegrees = base.rotationDegrees,
            align = TextAlign.CENTER,
            outlineWidthFraction = 0f,
            backgroundEnabled = false,
            shadowIntensity = 0.5f,
            shadowColorArgb = TextOverlay.DEFAULT_SHADOW_ARGB,
            curveArcDegrees = 0f,
            colorArgb = TextOverlay.DEFAULT_COLOR_ARGB
        )
        CARIMBO -> base.copy(
            font = TextFont.ARCHIVO_BLACK,
            sizeFraction = 0.11f,
            bold = false,
            letterSpacingEm = 0.02f,
            rotationDegrees = base.rotationDegrees,
            align = TextAlign.CENTER,
            outlineWidthFraction = 0.05f,
            outlineColorArgb = TextOverlay.DEFAULT_COLOR_ARGB,
            backgroundEnabled = false,
            shadowIntensity = 0f,
            shadowColorArgb = TextOverlay.DEFAULT_SHADOW_ARGB,
            curveArcDegrees = 0f,
            colorArgb = 0x00000000
        )
        MINIMAL -> base.copy(
            font = TextFont.MONTSERRAT,
            sizeFraction = 0.06f,
            bold = false,
            letterSpacingEm = 0.25f,
            rotationDegrees = base.rotationDegrees,
            align = TextAlign.CENTER,
            outlineWidthFraction = 0f,
            backgroundEnabled = false,
            shadowIntensity = 0f,
            shadowColorArgb = TextOverlay.DEFAULT_SHADOW_ARGB,
            curveArcDegrees = 0f,
            colorArgb = TextOverlay.DEFAULT_COLOR_ARGB
        )
        SOMBRA -> base.copy(
            font = TextFont.OSWALD,
            sizeFraction = 0.13f,
            bold = true,
            letterSpacingEm = 0.02f,
            rotationDegrees = base.rotationDegrees,
            align = TextAlign.CENTER,
            outlineWidthFraction = 0f,
            backgroundEnabled = false,
            shadowIntensity = 1f,
            shadowColorArgb = TextOverlay.DEFAULT_SHADOW_ARGB,
            curveArcDegrees = 0f,
            colorArgb = TextOverlay.DEFAULT_COLOR_ARGB
        )
        }
        // O look é completo: itálico, caixa alta e opacidade de
        // antes não vazam para o estilo tocado. Visibilidade é da
        // camada, não do estilo, e fica como estava.
        return styled.copy(
            italic = false,
            uppercase = false,
            visible = base.visible,
            opacity = 1f
        )
    }

    companion object {
        /** true quando a camada já está exatamente neste estilo. */
        fun TextOverlay.matches(style: TextStylePreset): Boolean =
            style.apply(this) == this
    }
}

/**
 * Geometria do arco do texto curvado, sem nenhuma classe Android:
 * testável na JVM. O arco passa pelo ponto médio da linha e as
 * pontas caem a [sagittaPx] dele (para cima, ∩, quando
 * [archUp] é true; para baixo, ∪, quando false).
 *
 * [radiusPx] sai da corda (a largura do texto) e do ângulo total:
 * R = (W/2) / sen(θ/2). [startAngleDegrees] e [sweepDegrees]
 * seguem a convenção do Canvas Android (0° = leste, 90° = sul,
 * varredura positiva = sentido horário).
 */
data class CurveArc(
    val radiusPx: Float,
    val sagittaPx: Float,
    val startAngleDegrees: Float,
    val sweepDegrees: Float,
    val archUp: Boolean
)

/**
 * Calcula o arco para um texto de [textWidthPx] com um arco total
 * de [sweepDegrees] graus. Null quando o arco é reto demais para
 * existir (|ângulo| < 0,5°) ou a largura é inválida.
 */
fun curveArcGeometry(textWidthPx: Float, sweepDegrees: Float): CurveArc? {
    if (textWidthPx <= 0f) return null
    val absSweep = kotlin.math.abs(sweepDegrees)
    if (absSweep < 0.5f) return null
    val halfTheta = Math.toRadians(absSweep.toDouble() / 2.0)
    val radius = (textWidthPx / 2.0) / kotlin.math.sin(halfTheta)
    val sagitta = radius * (1.0 - kotlin.math.cos(halfTheta))
    val archUp = sweepDegrees > 0f
    return CurveArc(
        radiusPx = radius.toFloat(),
        sagittaPx = sagitta.toFloat(),
        startAngleDegrees = if (archUp) 270f - absSweep / 2f else 90f + absSweep / 2f,
        sweepDegrees = if (archUp) absSweep else -absSweep,
        archUp = archUp
    )
}

/**
 * Escala do tamanho para o texto caber em [maxWidthPx]: 1 quando
 * cabe, menor quando não. A mesma regra na tela (TextMeasurer) e
 * na exportação (Paint.measureText), para as duas baterem.
 */
fun fitScale(textWidthPx: Float, maxWidthPx: Float): Float {
    if (textWidthPx <= 0f || maxWidthPx <= 0f) return 1f
    return (maxWidthPx / textWidthPx).coerceIn(0f, 1f)
}

/**
 * Deslocamento da baseline para o texto ficar centrado na vertical
 * em torno de [centerYPx]: o drawText recebe a baseline, não o
 * centro — sem isso o texto sai meio tamanho para baixo.
 */
fun centeredBaselineOffset(fontMetricsAscent: Float, fontMetricsDescent: Float): Float {
    return -(fontMetricsAscent + fontMetricsDescent) / 2f
}
