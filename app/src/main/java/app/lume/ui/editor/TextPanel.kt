package app.lume.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.lume.R
import app.lume.core.TextAlign as CoreTextAlign
import app.lume.core.TextFont
import app.lume.core.TextOverlay
import app.lume.core.TextStylePreset
import app.lume.core.TextStylePreset.Companion.matches
import app.lume.ui.theme.LumeSpacing
import kotlin.math.roundToInt

private enum class TextPanelTab { STYLES, FONT, COLOR, EFFECT }

/**
 * Painel Texto (0.15.10, Blocos 1+2+3): campo multi-linha, lista
 * de camadas (até 5, toque para selecionar, + para adicionar) e
 * abas Estilos | Fonte | Cor | Efeito.
 *
 * Estilos: 8 looks prontos de 1 toque (não mudam o texto nem a
 * posição). Fonte: as 11 fontes em grade — a fonte SÓ muda no
 * toque (a fileira antiga trocava sozinha ao rolar; acabou) — +
 * negrito, tamanho, espaçamento e alinhamento. Cor: bolinhas da
 * foto + branco + preto (segurar mostra o hex, pinta ao vivo e
 * copia ao soltar dentro; soltar fora cancela) + seletor de cores
 * (quadrado, matiz, hex, recentes — 0.15.11). Efeito: contorno,
 * fundo em pílula e sombra usam o mesmo seletor; girar e curva.
 */
@Composable
internal fun TextPanel(
    layers: List<TextOverlay>,
    selectedIndex: Int,
    onLayersChange: (List<TextOverlay>) -> Unit,
    onSelectLayer: (Int) -> Unit,
    paletteColors: List<Int>,
    onColorHoldCopy: (Int) -> Unit = {},
    recentColorHexes: List<String> = emptyList(),
    onColorCommit: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    var tab by remember { mutableStateOf(TextPanelTab.STYLES) }
    var heldColorArgb by remember { mutableStateOf<Int?>(null) }
    val clampedIndex = selectedIndex.coerceIn(0, (layers.size - 1).coerceAtLeast(0))
    val layer = layers.getOrNull(clampedIndex) ?: TextOverlay()

    fun update(transform: (TextOverlay) -> TextOverlay) {
        onLayersChange(
            layers.mapIndexed { i, item ->
                if (i == clampedIndex) transform(item).clamped() else item
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
    ) {
        if (layers.isEmpty()) {
            TextButton(
                onClick = { onLayersChange(listOf(TextOverlay())) },
                modifier = Modifier.testTag("text_add_layer")
            ) {
                Text(stringResource(R.string.text_add_text))
            }
            return@Column
        }
        OutlinedTextField(
            value = layer.text,
            onValueChange = { newText -> update { it.copy(text = newText) } },
            label = { Text(stringResource(R.string.text_field_label)) },
            placeholder = { Text(stringResource(R.string.text_field_placeholder)) },
            singleLine = false,
            maxLines = TextOverlay.MAX_LINES,
            trailingIcon = {
                if (layer.text.isNotEmpty()) {
                    IconButton(
                        onClick = { update { it.copy(text = "") } },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.text_clear_text)
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
        )
        // Camadas: chip por texto, + para adicionar, Excluir tira a
        // selecionada (nunca a última).
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(layers) { index, item ->
                    val selected = index == clampedIndex
                    val label = item.text.take(10).ifBlank {
                        stringResource(R.string.text_layer_fallback, index + 1)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectLayer(index) }
                            .padding(horizontal = LumeSpacing.sm, vertical = LumeSpacing.xs)
                            .testTag("text_layer_$index"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (layers.size < TextOverlay.MAX_LAYERS) {
                    item {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    onLayersChange(layers + TextOverlay())
                                    onSelectLayer(layers.size)
                                }
                                .padding(
                                    horizontal = LumeSpacing.sm,
                                    vertical = LumeSpacing.xs
                                )
                                .testTag("text_add_layer"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.text_add_layer),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            if (layers.size > 1) {
                TextButton(
                    onClick = {
                        onLayersChange(
                            layers.filterIndexed { i, _ -> i != clampedIndex }
                        )
                        onSelectLayer((clampedIndex - 1).coerceAtLeast(0))
                    },
                    modifier = Modifier.testTag("text_delete_layer")
                ) {
                    Text(stringResource(R.string.common_delete))
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
            modifier = Modifier.fillMaxWidth()
        ) {
            TextTab(
                label = stringResource(R.string.text_tab_styles),
                selected = tab == TextPanelTab.STYLES,
                onClick = { tab = TextPanelTab.STYLES },
                modifier = Modifier.weight(1f)
            )
            TextTab(
                label = stringResource(R.string.text_tab_font),
                selected = tab == TextPanelTab.FONT,
                onClick = { tab = TextPanelTab.FONT },
                modifier = Modifier.weight(1f)
            )
            TextTab(
                label = stringResource(R.string.text_tab_color),
                selected = tab == TextPanelTab.COLOR,
                onClick = { tab = TextPanelTab.COLOR },
                modifier = Modifier.weight(1f)
            )
            TextTab(
                label = stringResource(R.string.text_tab_effect),
                selected = tab == TextPanelTab.EFFECT,
                onClick = { tab = TextPanelTab.EFFECT },
                modifier = Modifier.weight(1f)
            )
        }
        when (tab) {
            TextPanelTab.STYLES -> StylesTab(layer) { style ->
                update { style.apply(it) }
            }
            TextPanelTab.FONT -> FontTab(layer, onFontChange = { font ->
                update { it.copy(font = font) }
            }, onBoldChange = { bold ->
                update { it.copy(bold = bold) }
            }, onSizeChange = { size ->
                update { it.copy(sizeFraction = size) }
            }, onSpacingChange = { spacing ->
                update { it.copy(letterSpacingEm = spacing) }
            }, onAlignChange = { align ->
                update { it.copy(align = align) }
            })
            TextPanelTab.COLOR -> ColorTab(
                layer = layer,
                paletteColors = paletteColors,
                heldColorArgb = heldColorArgb,
                onHeldChange = { heldColorArgb = it },
                onColorChange = { argb -> update { it.copy(colorArgb = argb) } },
                onColorHoldCopy = onColorHoldCopy,
                recentColorHexes = recentColorHexes,
                onColorCommit = onColorCommit
            )
            TextPanelTab.EFFECT -> EffectTab(
                layer = layer,
                recentColorHexes = recentColorHexes,
                onColorCommit = onColorCommit,
                onOutlineChange = { width, color ->
                    update { it.copy(outlineWidthFraction = width, outlineColorArgb = color) }
                },
                onBackgroundChange = { enabled, color ->
                    update {
                        it.copy(backgroundEnabled = enabled, backgroundColorArgb = color)
                    }
                },
                onShadowChange = { intensity, color ->
                    update {
                        it.copy(shadowIntensity = intensity, shadowColorArgb = color)
                    }
                },
                onRotateChange = { degrees ->
                    update { it.copy(rotationDegrees = degrees) }
                },
                onCurveChange = { degrees ->
                    update { it.copy(curveArcDegrees = degrees) }
                }
            )
        }
        Text(
            text = stringResource(R.string.text_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Aba Estilos: grade 2 colunas com os 8 looks prontos. */
@Composable
private fun StylesTab(
    layer: TextOverlay,
    onStyleSelect: (TextStylePreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
        TextStylePreset.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
                row.forEach { style ->
                    val preview = style.apply(layer)
                    val active = layer.matches(style)
                    val previewText = layer.text.take(14).ifBlank {
                        stringResource(R.string.text_preview_fallback)
                    }
                    val fillTransparent = (preview.colorArgb ushr 24) == 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onStyleSelect(style) }
                            .padding(
                                horizontal = LumeSpacing.sm,
                                vertical = LumeSpacing.xs
                            )
                            // Estado selecionado na semântica (0.15.13):
                            // o teste do tremor afirma que o estilo
                            // tocado CONTINUA selecionado; o TalkBack
                            // também anuncia o estilo ativo.
                            .semantics { selected = active }
                            .testTag("text_style_${style.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier.then(
                                    if (preview.backgroundEnabled) {
                                        Modifier
                                            .background(
                                                Color(preview.backgroundColorArgb),
                                                CircleShape
                                            )
                                            .padding(
                                                horizontal = LumeSpacing.sm,
                                                vertical = 2.dp
                                            )
                                    } else {
                                        Modifier
                                    }
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = previewText,
                                    fontFamily = preview.font.fontFamily(),
                                    fontWeight = if (preview.bold) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    letterSpacing = preview.letterSpacingEm.em,
                                    fontSize = 18.sp,
                                    color = if (fillTransparent) {
                                        Color(preview.outlineColorArgb)
                                    } else {
                                        Color(preview.colorArgb)
                                    },
                                    style = if (fillTransparent) {
                                        TextStyle(
                                            drawStyle = Stroke(
                                                width = 2f,
                                                join = StrokeJoin.Round
                                            )
                                        )
                                    } else {
                                        TextStyle.Default
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = style.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Aba Fonte: as 11 fontes em grade, negrito, tamanho, espaçamento e alinhamento. */
@Composable
private fun FontTab(
    layer: TextOverlay,
    onFontChange: (TextFont) -> Unit,
    onBoldChange: (Boolean) -> Unit,
    onSizeChange: (Float) -> Unit,
    onSpacingChange: (Float) -> Unit,
    onAlignChange: (CoreTextAlign) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)) {
        TextFont.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
                row.forEach { font ->
                    val selected = font == layer.font
                    val previewText = layer.text.take(12).ifBlank { "Aa" }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onFontChange(font) }
                            .padding(horizontal = LumeSpacing.sm, vertical = LumeSpacing.xs)
                            .testTag("text_font_${font.name.lowercase()}")
                    ) {
                        Text(
                            text = previewText,
                            fontFamily = font.fontFamily(),
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = font.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
                // Completa a fileira quando a última tem menos de 3.
                repeat(3 - row.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (layer.bold) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    )
                    .border(
                        1.dp,
                        if (layer.bold) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onBoldChange(!layer.bold) }
                    .padding(horizontal = LumeSpacing.md, vertical = LumeSpacing.xs)
                    .testTag("text_bold"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "N",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (layer.bold) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            Text(
                text = stringResource(R.string.text_bold),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SlimSliderRow(
            caption = stringResource(R.string.text_size),
            value = layer.sizeFraction * 100f,
            valueRange = TextOverlay.MIN_SIZE_FRACTION * 100f..
                TextOverlay.MAX_SIZE_FRACTION * 100f,
            onValueChange = { onSizeChange((it / 100f).coerceIn(
                TextOverlay.MIN_SIZE_FRACTION,
                TextOverlay.MAX_SIZE_FRACTION
            )) },
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}%" },
            defaultValue = TextOverlay.DEFAULT_SIZE_FRACTION * 100f
        )
        SlimSliderRow(
            caption = stringResource(R.string.text_letter_spacing),
            value = layer.letterSpacingEm,
            valueRange = TextOverlay.MIN_LETTER_SPACING_EM..
                TextOverlay.MAX_LETTER_SPACING_EM,
            onValueChange = { onSpacingChange(it) },
            onValueChangeFinished = {},
            formatValue = { "%.2f em".format(it) }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
            TextTab(
                label = stringResource(R.string.text_align_left),
                selected = layer.align == CoreTextAlign.LEFT,
                onClick = { onAlignChange(CoreTextAlign.LEFT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_align_left")
            )
            TextTab(
                label = stringResource(R.string.text_align_center),
                selected = layer.align == CoreTextAlign.CENTER,
                onClick = { onAlignChange(CoreTextAlign.CENTER) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_align_center")
            )
            TextTab(
                label = stringResource(R.string.text_align_right),
                selected = layer.align == CoreTextAlign.RIGHT,
                onClick = { onAlignChange(CoreTextAlign.RIGHT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_align_right")
            )
        }
    }
}

/** Aba Cor: a cor do texto em bolinhas (paleta da foto + branco + preto). */
@Composable
private fun ColorTab(
    layer: TextOverlay,
    paletteColors: List<Int>,
    heldColorArgb: Int?,
    onHeldChange: (Int?) -> Unit,
    onColorChange: (Int) -> Unit,
    onColorHoldCopy: (Int) -> Unit,
    recentColorHexes: List<String>,
    onColorCommit: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)) {
        Text(
            text = stringResource(R.string.text_color_from_photo),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        val heldHex = heldColorArgb
        if (heldHex != null) {
            Text(
                text = hexString(heldHex),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        ColorDots(
            colors = paletteColors + listOf(
                TextOverlay.DEFAULT_COLOR_ARGB,
                0xFF000000.toInt()
            ),
            selectedArgb = layer.colorArgb,
            onColorChange = onColorChange,
            onColorHoldCopy = onColorHoldCopy,
            onHeldChange = onHeldChange
        )
        Text(
            text = stringResource(R.string.text_color_picker),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        ColorPickerSection(
            selectedArgb = layer.colorArgb,
            onColorChange = onColorChange,
            onColorCommit = onColorCommit,
            recentHexes = recentColorHexes
        )
    }
}

/** Aba Efeito: contorno, fundo, sombra, girar e curva. */
@Composable
private fun EffectTab(
    layer: TextOverlay,
    recentColorHexes: List<String>,
    onColorCommit: (Int) -> Unit,
    onOutlineChange: (Float, Int) -> Unit,
    onBackgroundChange: (Boolean, Int) -> Unit,
    onShadowChange: (Float, Int) -> Unit,
    onRotateChange: (Float) -> Unit,
    onCurveChange: (Float) -> Unit
) {
    val outlineOn = layer.outlineWidthFraction > 0f
    val shadowOn = layer.shadowIntensity > 0f
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.text_outline),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = outlineOn,
                onCheckedChange = { on ->
                    onOutlineChange(
                        if (on && !outlineOn) 0.06f else if (on) {
                            layer.outlineWidthFraction
                        } else {
                            0f
                        },
                        layer.outlineColorArgb
                    )
                }
            )
        }
        if (outlineOn) {
            SlimSliderRow(
                caption = stringResource(R.string.text_outline_thickness),
                value = layer.outlineWidthFraction * 100f,
                valueRange = 0f..(TextOverlay.MAX_OUTLINE_FRACTION * 100f),
                onValueChange = { onOutlineChange(it / 100f, layer.outlineColorArgb) },
                onValueChangeFinished = {},
                formatValue = { "${it.roundToInt()}%" }
            )
            ColorPickerSection(
                selectedArgb = layer.outlineColorArgb,
                onColorChange = { onOutlineChange(layer.outlineWidthFraction, it) },
                onColorCommit = onColorCommit,
                recentHexes = recentColorHexes
            )
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.text_background_pill),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = layer.backgroundEnabled,
                onCheckedChange = { on ->
                    onBackgroundChange(on, layer.backgroundColorArgb)
                }
            )
        }
        if (layer.backgroundEnabled) {
            ColorPickerSection(
                selectedArgb = layer.backgroundColorArgb,
                onColorChange = { onBackgroundChange(true, it) },
                onColorCommit = onColorCommit,
                recentHexes = recentColorHexes
            )
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.text_shadow),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = shadowOn,
                onCheckedChange = { on ->
                    onShadowChange(
                        if (on && !shadowOn) {
                            TextOverlay.DEFAULT_SHADOW_INTENSITY
                        } else if (on) {
                            layer.shadowIntensity
                        } else {
                            0f
                        },
                        layer.shadowColorArgb
                    )
                }
            )
        }
        if (shadowOn) {
            SlimSliderRow(
                caption = stringResource(R.string.common_intensity),
                value = layer.shadowIntensity * 100f,
                valueRange = 0f..100f,
                onValueChange = { onShadowChange(it / 100f, layer.shadowColorArgb) },
                onValueChangeFinished = {},
                formatValue = { "${it.roundToInt()}%" },
                defaultValue = TextOverlay.DEFAULT_SHADOW_INTENSITY * 100f
            )
            ColorPickerSection(
                selectedArgb = layer.shadowColorArgb,
                onColorChange = { onShadowChange(layer.shadowIntensity, it) },
                onColorCommit = onColorCommit,
                recentHexes = recentColorHexes
            )
        }
        SlimSliderRow(
            caption = stringResource(R.string.common_rotate),
            value = layer.rotationDegrees,
            valueRange = TextOverlay.MIN_ROTATION_DEGREES..
                TextOverlay.MAX_ROTATION_DEGREES,
            onValueChange = { onRotateChange(it) },
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}°" }
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { onRotateChange(0f) }) {
                Text(stringResource(R.string.text_reset_rotation))
            }
        }
        SlimSliderRow(
            caption = stringResource(R.string.text_curve),
            value = layer.curveArcDegrees,
            valueRange = TextOverlay.MIN_CURVE_DEGREES..
                TextOverlay.MAX_CURVE_DEGREES,
            onValueChange = { onCurveChange(it) },
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}°" }
        )
    }
}

/**
 * Bolinhas de cor (0.15.6): segurar mostra o hex, pinta ao vivo e
 * copia ao soltar dentro; soltar fora cancela (volta a cor anterior).
 */
@Composable
private fun ColorDots(
    colors: List<Int>,
    selectedArgb: Int,
    onColorChange: (Int) -> Unit,
    onColorHoldCopy: (Int) -> Unit,
    onHeldChange: (Int?) -> Unit
) {
    val latestOnColorChange by rememberUpdatedState(onColorChange)
    val latestOnColorHoldCopy by rememberUpdatedState(onColorHoldCopy)
    val latestOnHeldChange by rememberUpdatedState(onHeldChange)
    val latestSelectedArgb by rememberUpdatedState(selectedArgb)
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        items(colors.size) { index ->
            val argb = colors[index]
            val selected = argb == selectedArgb
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) Color.White else Color.Transparent
                    )
                    .padding(if (selected) 2.dp else 0.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        shape = CircleShape
                    )
                    .pointerInput(argb) {
                        val boxSize = size
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val previousColor = latestSelectedArgb
                            latestOnHeldChange(argb)
                            latestOnColorChange(argb)
                            var releasedInside = false
                            var done = false
                            while (!done) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                val position = change.position
                                if (!change.pressed) {
                                    releasedInside = position.x in 0f..boxSize.width.toFloat() &&
                                        position.y in 0f..boxSize.height.toFloat()
                                    done = true
                                } else if (position.x < 0f || position.y < 0f ||
                                    position.x > boxSize.width ||
                                    position.y > boxSize.height
                                ) {
                                    releasedInside = false
                                    done = true
                                }
                                change.consume()
                            }
                            latestOnHeldChange(null)
                            if (releasedInside) {
                                latestOnColorHoldCopy(argb)
                            } else {
                                latestOnColorChange(previousColor)
                            }
                        }
                    }
            )
        }
    }
}
