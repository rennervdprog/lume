package app.lume.ui.editor

import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import app.lume.core.TextFont
import app.lume.core.TextOverlay
import app.lume.core.fitScale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Saver por nome para [TextFont]: enum não é Bundle-saveable, e o
 * rememberSaveable sem Saver explícito estoura na hora de salvar
 * (mesma lição da 0.15.4 com EditorTool e CropTab). Sem isso, a
 * fonte escolhida morria ao ir ao paywall e voltar.
 */
internal val textFontSaver = Saver<TextFont, String>(
    save = { it.name },
    restore = { runCatching { TextFont.valueOf(it) }.getOrDefault(TextFont.MANROPE) }
)

/**
 * Saver da lista de camadas de texto (0.15.10): JSON na String
 * (o mesmo formato do rascunho). Sem ele, as camadas morriam ao
 * ir ao paywall e voltar.
 */
internal val textLayersSaver = Saver<List<TextOverlay>, String>(
    save = { app.lume.core.RecipeJson.encodeTextOverlays(it) },
    restore = { app.lume.core.RecipeJson.decodeTextOverlays(it) }
)

/** A fonte do Compose para o preview do texto sobre a foto. */
internal fun TextFont.fontFamily(): FontFamily = FontFamily(Font(fontRes))

/**
 * Medida de uma camada de texto na tela (0.15.10): a largura é a
 * da linha mais larga, a altura é a do bloco inteiro (linhas
 * somadas). A mesma regra de encolhimento da exportação
 * ([fitScale]) — a tela e o arquivo batem.
 */
internal data class TextLayerLayout(
    val widthPx: Float,
    val heightPx: Float,
    val scale: Float,
    val fontSize: TextUnit,
    val fontSizePx: Float
)

internal fun measureTextLayer(
    measurer: TextMeasurer,
    density: Density,
    layer: TextOverlay,
    photoWidthPx: Int
): TextLayerLayout {
    val baseSizePx = layer.sizeFraction * photoWidthPx
    val baseFontSize = with(density) { baseSizePx.toInt().toSp() }
    if (layer.isEmpty || baseSizePx <= 0f) {
        return TextLayerLayout(0f, 0f, 1f, baseFontSize, baseSizePx)
    }
    val measured = measurer.measure(
        text = AnnotatedString(layer.displayText),
        style = TextStyle(
            fontFamily = layer.font.fontFamily(),
            fontSize = baseFontSize,
            fontWeight = if (layer.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (layer.italic) FontStyle.Italic else FontStyle.Normal,
            letterSpacing = layer.letterSpacingEm.em
        )
    )
    val scale = fitScale(
        measured.size.width.toFloat(),
        TextOverlay.MAX_WIDTH_FRACTION * photoWidthPx
    )
    val fontSizePx = baseSizePx * scale
    return TextLayerLayout(
        widthPx = measured.size.width * scale,
        heightPx = measured.size.height * scale,
        scale = scale,
        fontSize = with(density) { fontSizePx.toInt().toSp() },
        fontSizePx = fontSizePx
    )
}

/**
 * Caixa envolvente de um retângulo girado [degrees] graus em torno
 * de ([centerX], [centerY]): a área de toque de uma camada com
 * rotação. Sem rotação, devolve o próprio retângulo.
 */
internal fun rotatedRectBounds(
    rect: Rect,
    centerX: Float,
    centerY: Float,
    degrees: Float
): Rect {
    if (degrees == 0f) return rect
    val radians = Math.toRadians(degrees.toDouble())
    val cosA = cos(radians).toFloat()
    val sinA = sin(radians).toFloat()
    fun rotate(point: Offset): Offset {
        val dx = point.x - centerX
        val dy = point.y - centerY
        return Offset(
            centerX + dx * cosA - dy * sinA,
            centerY + dx * sinA + dy * cosA
        )
    }
    val corners = listOf(
        rotate(rect.topLeft),
        rotate(rect.topRight),
        rotate(rect.bottomLeft),
        rotate(rect.bottomRight)
    )
    return Rect(
        left = corners.minOf { it.x },
        top = corners.minOf { it.y },
        right = corners.maxOf { it.x },
        bottom = corners.maxOf { it.y }
    )
}
