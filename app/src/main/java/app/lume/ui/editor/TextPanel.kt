package app.lume.ui.editor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import app.lume.ui.theme.SolarizeColors
import kotlin.math.roundToInt

private enum class TextSection { TEXT, FONT, STYLE, SETTINGS }

/**
 * Aba Texto reorganizada (preview aprovado em 11/12): camadas
 * fixas no topo e quatro seções — Texto, Fonte, Estilo e
 * Ajustes — uma decisão por vez, no padrão novo do editor.
 *
 * O teclado NUNCA abre sozinho ao entrar na aba, trocar de
 * camada/seção ou adicionar camada: só ao tocar no campo de
 * conteúdo ou direto num texto da foto (o EditorScreen pede a
 * edição por [editing]). Digitar atualiza foto, campo e chips em
 * tempo real, como antes.
 *
 * Nenhum recurso antigo sumiu: os 8 presets de estilo abrem a
 * seção Estilo, as 11 fontes seguem na grade da Fonte, a cor da
 * foto (segurar mostra o hex, pinta ao vivo e copia ao soltar
 * dentro; soltar fora cancela) e o seletor completo seguem na
 * cor do texto, e contorno/fundo/sombra mantêm os seletores de
 * cor próprios. Itálico, caixa alta, olho de visibilidade,
 * opacidade e as ações de camada são os recursos novos do
 * preview.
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
    editing: Boolean = false,
    onEditingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var sectionName by rememberSaveable {
        mutableStateOf(TextSection.TEXT.name)
    }
    val section = runCatching { TextSection.valueOf(sectionName) }
        .getOrDefault(TextSection.TEXT)
    var heldColorArgb by remember { mutableStateOf<Int?>(null) }
    var customColorOpen by remember { mutableStateOf(false) }
    val clampedIndex = selectedIndex.coerceIn(0, (layers.size - 1).coerceAtLeast(0))
    val layer = layers.getOrNull(clampedIndex) ?: TextOverlay()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Editar (campo ou texto da foto) sempre cai na seção Texto,
    // onde o campo vive; o foco e o teclado só são pedidos aqui,
    // depois que o campo já compôs — nunca na abertura da aba.
    LaunchedEffect(editing, section) {
        if (editing && section != TextSection.TEXT) {
            sectionName = TextSection.TEXT.name
        } else if (editing) {
            focusRequester.requestFocus()
            keyboardController?.show()
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    fun update(transform: (TextOverlay) -> TextOverlay) {
        onLayersChange(
            layers.mapIndexed { i, item ->
                if (i == clampedIndex) transform(item).clamped() else item
            }
        )
    }

    fun selectSection(next: TextSection) {
        // Trocar de seção nunca abre o teclado; se ele estava
        // aberto editando, sair da seção Texto o fecha.
        if (next != TextSection.TEXT && editing) {
            onEditingChange(false)
        }
        sectionName = next.name
    }

    fun addLayer() {
        if (layers.size >= TextOverlay.MAX_LAYERS) return
        onLayersChange(layers + TextOverlay())
        onSelectLayer(layers.size)
        // Camada nova nasce selecionada SEM teclado.
        onEditingChange(false)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 340.dp)
            .padding(horizontal = LumeSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        if (layers.isEmpty()) {
            TextButton(
                onClick = {
                    onLayersChange(listOf(TextOverlay()))
                    onSelectLayer(0)
                    onEditingChange(false)
                },
                modifier = Modifier.testTag("text_add_layer")
            ) {
                Text(stringResource(R.string.text_add_text))
            }
            return@Column
        }

        LayersRow(
            layers = layers,
            selectedIndex = clampedIndex,
            onSelectLayer = onSelectLayer,
            onToggleVisible = {
                update { it.copy(visible = !it.visible) }
            },
            onAddLayer = { addLayer() }
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
            modifier = Modifier.fillMaxWidth()
        ) {
            TextTab(
                label = stringResource(R.string.editor_tool_text),
                selected = section == TextSection.TEXT,
                onClick = { selectSection(TextSection.TEXT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_section_text")
            )
            TextTab(
                label = stringResource(R.string.text_tab_font),
                selected = section == TextSection.FONT,
                onClick = { selectSection(TextSection.FONT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_section_font")
            )
            TextTab(
                label = stringResource(R.string.text_section_style),
                selected = section == TextSection.STYLE,
                onClick = { selectSection(TextSection.STYLE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_section_style")
            )
            TextTab(
                label = stringResource(R.string.text_section_settings),
                selected = section == TextSection.SETTINGS,
                onClick = { selectSection(TextSection.SETTINGS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_section_settings")
            )
        }

        // Painel rolável abaixo das camadas e das seções; trocar
        // de seção volta o scroll ao topo (estado novo por seção).
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(remember(section) { ScrollState(0) })
                .padding(bottom = LumeSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
        ) {
            when (section) {
                TextSection.TEXT -> TextSectionContent(
                    layer = layer,
                    editing = editing,
                    focusRequester = focusRequester,
                    onEditingChange = onEditingChange,
                    onTextChange = { newText ->
                        update { it.copy(text = newText) }
                    },
                    onAlignChange = { align ->
                        update { it.copy(align = align) }
                    },
                    onUppercaseChange = { uppercase ->
                        update { it.copy(uppercase = uppercase) }
                    }
                )
                TextSection.FONT -> FontSectionContent(
                    layer = layer,
                    onFontChange = { font -> update { it.copy(font = font) } },
                    onBoldChange = { bold -> update { it.copy(bold = bold) } },
                    onItalicChange = { italic ->
                        update { it.copy(italic = italic) }
                    },
                    onSizeChange = { size ->
                        update { it.copy(sizeFraction = size) }
                    },
                    onSpacingChange = { spacing ->
                        update { it.copy(letterSpacingEm = spacing) }
                    }
                )
                TextSection.STYLE -> StyleSectionContent(
                    layer = layer,
                    paletteColors = paletteColors,
                    heldColorArgb = heldColorArgb,
                    onHeldChange = { heldColorArgb = it },
                    customColorOpen = customColorOpen,
                    onCustomColorToggle = { customColorOpen = !customColorOpen },
                    onStyleSelect = { style -> update { style.apply(it) } },
                    onColorChange = { argb ->
                        update { it.copy(colorArgb = argb) }
                    },
                    onColorHoldCopy = onColorHoldCopy,
                    recentColorHexes = recentColorHexes,
                    onColorCommit = onColorCommit,
                    onOutlineChange = { width, color ->
                        update {
                            it.copy(
                                outlineWidthFraction = width,
                                outlineColorArgb = color
                            )
                        }
                    },
                    onBackgroundChange = { enabled, color ->
                        update {
                            it.copy(
                                backgroundEnabled = enabled,
                                backgroundColorArgb = color
                            )
                        }
                    },
                    onShadowChange = { intensity, color ->
                        update {
                            it.copy(
                                shadowIntensity = intensity,
                                shadowColorArgb = color
                            )
                        }
                    },
                    onOpacityChange = { opacity ->
                        update { it.copy(opacity = opacity) }
                    }
                )
                TextSection.SETTINGS -> SettingsSectionContent(
                    layer = layer,
                    canDuplicate = layers.size < TextOverlay.MAX_LAYERS,
                    canBringToFront = clampedIndex < layers.lastIndex,
                    canDelete = layers.size > 1,
                    onCurveChange = { degrees ->
                        update { it.copy(curveArcDegrees = degrees) }
                    },
                    onRotateChange = { degrees ->
                        update { it.copy(rotationDegrees = degrees) }
                    },
                    onDuplicate = {
                        if (layers.size < TextOverlay.MAX_LAYERS) {
                            // A cópia nasce um pouco deslocada para
                            // não ficar escondida atrás da original,
                            // já selecionada e sem abrir o teclado.
                            val copy = layer.copy(
                                centerX = (layer.centerX + 0.03f)
                                    .coerceIn(0f, 1f),
                                centerY = (layer.centerY + 0.03f)
                                    .coerceIn(0f, 1f)
                            ).clamped()
                            onLayersChange(layers + copy)
                            onSelectLayer(layers.size)
                            onEditingChange(false)
                        }
                    },
                    onBringToFront = {
                        if (clampedIndex < layers.lastIndex) {
                            val reordered = layers.toMutableList()
                            val moved = reordered.removeAt(clampedIndex)
                            reordered.add(moved)
                            onLayersChange(reordered)
                            onSelectLayer(reordered.lastIndex)
                        }
                    },
                    onResetStyle = { update { it.resetStyle() } },
                    onDelete = {
                        if (layers.size > 1) {
                            onLayersChange(
                                layers.filterIndexed { i, _ -> i != clampedIndex }
                            )
                            onSelectLayer(
                                (clampedIndex - 1).coerceAtLeast(0)
                            )
                            onEditingChange(false)
                        }
                    }
                )
            }
        }
    }
}

/**
 * Camadas fixas no topo da aba: um chip por camada (só o nome),
 * o olho único da selecionada e o + tracejado. Tocar num chip
 * seleciona e sincroniza as quatro seções, sem teclado.
 */
@Composable
private fun LayersRow(
    layers: List<TextOverlay>,
    selectedIndex: Int,
    onSelectLayer: (Int) -> Unit,
    onToggleVisible: () -> Unit,
    onAddLayer: () -> Unit
) {
    val selected = layers.getOrNull(selectedIndex)
    Row(
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(layers) { index, item ->
                val isSelected = index == selectedIndex
                val label = item.text.lineSequence().firstOrNull()
                    ?.take(24)?.ifBlank { null }
                    ?: stringResource(R.string.text_layer_fallback, index + 1)
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectLayer(index) }
                        .padding(horizontal = LumeSpacing.sm, vertical = LumeSpacing.xs)
                        .semantics { this.selected = isSelected }
                        .testTag("text_layer_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(
                            alpha = if (item.visible) 1f else 0.45f
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        // Olho único: age sobre a camada selecionada.
        val visible = selected?.visible ?: true
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(12.dp)
                )
                .clickable { onToggleVisible() }
                .testTag("text_layer_visibility"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (visible) {
                    Icons.Filled.Visibility
                } else {
                    Icons.Filled.VisibilityOff
                },
                contentDescription = stringResource(
                    if (visible) {
                        R.string.text_hide_layer
                    } else {
                        R.string.text_show_layer
                    }
                ),
                tint = if (visible) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(22.dp)
            )
        }
        // + tracejado: cria camada já selecionada, sem teclado.
        val canAdd = layers.size < TextOverlay.MAX_LAYERS
        val outlineColor = MaterialTheme.colorScheme.outline
        Box(
            modifier = Modifier
                .size(40.dp)
                .alpha(if (canAdd) 1f else 0.32f)
                .clip(RoundedCornerShape(12.dp))
                .drawBehind {
                    drawRoundRect(
                        color = outlineColor,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(6.dp.toPx(), 4.dp.toPx())
                            )
                        ),
                        cornerRadius = CornerRadius(12.dp.toPx())
                    )
                }
                .clickable(enabled = canAdd) { onAddLayer() }
                .testTag("text_add_layer"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.text_add_layer),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** Seção Texto: campo, dica do teclado, alinhamento e caixa alta. */
@Composable
private fun TextSectionContent(
    layer: TextOverlay,
    editing: Boolean,
    focusRequester: FocusRequester,
    onEditingChange: (Boolean) -> Unit,
    onTextChange: (String) -> Unit,
    onAlignChange: (CoreTextAlign) -> Unit,
    onUppercaseChange: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)) {
        if (editing) {
            BasicTextField(
                value = layer.text,
                onValueChange = { newText ->
                    // Multi-linha até o limite real do app.
                    onTextChange(
                        newText.lines()
                            .take(TextOverlay.MAX_LINES)
                            .joinToString("\n")
                    )
                },
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                maxLines = TextOverlay.MAX_LINES,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("text_content_field"),
                decorationBox = { innerTextField ->
                    TextFieldShell(
                        text = layer.text,
                        editing = true,
                        onClear = { onTextChange("") },
                        onTap = null
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (layer.text.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.text_field_placeholder
                                    ),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SolarizeColors.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                }
            )
        } else {
            // Repouso: uma linha com reticências e lápis laranja.
            // O toque é o gesto que abre o teclado — nunca a
            // abertura da aba.
            TextFieldShell(
                text = layer.text,
                editing = false,
                onClear = { onTextChange("") },
                onTap = { onEditingChange(true) }
            ) {
                Text(
                    text = layer.text.lineSequence().firstOrNull()
                        ?.ifBlank { null }
                        ?: stringResource(R.string.text_field_placeholder),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (layer.text.isBlank()) {
                        SolarizeColors.textTertiary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Text(
            text = stringResource(R.string.text_keyboard_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.text_alignment),
            style = MaterialTheme.typography.labelLarge,
            color = SolarizeColors.adjustLabel
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(12.dp)
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AlignButton(
                icon = Icons.Filled.FormatAlignLeft,
                label = stringResource(R.string.text_align_left),
                selected = layer.align == CoreTextAlign.LEFT,
                onClick = { onAlignChange(CoreTextAlign.LEFT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_align_left")
            )
            AlignButton(
                icon = Icons.Filled.FormatAlignCenter,
                label = stringResource(R.string.text_align_center),
                selected = layer.align == CoreTextAlign.CENTER,
                onClick = { onAlignChange(CoreTextAlign.CENTER) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_align_center")
            )
            AlignButton(
                icon = Icons.Filled.FormatAlignRight,
                label = stringResource(R.string.text_align_right),
                selected = layer.align == CoreTextAlign.RIGHT,
                onClick = { onAlignChange(CoreTextAlign.RIGHT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_align_right")
            )
        }
        SwitchRow(
            label = stringResource(R.string.text_uppercase),
            checked = layer.uppercase,
            onCheckedChange = onUppercaseChange,
            testTag = "text_uppercase"
        )
        Text(
            text = stringResource(R.string.text_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Casca do campo de conteúdo: 56dp, raio 14, lápis laranja. */
@Composable
private fun TextFieldShell(
    text: String,
    editing: Boolean,
    onClear: () -> Unit,
    onTap: (() -> Unit)?,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp, max = if (editing) 96.dp else 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(
                1.dp,
                if (editing) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                RoundedCornerShape(14.dp)
            )
            .then(
                if (onTap != null) {
                    Modifier
                        .clickable { onTap() }
                        .testTag("text_content_field")
                } else {
                    Modifier
                }
            )
            .padding(horizontal = LumeSpacing.sm, vertical = LumeSpacing.xs)
    ) {
        content()
        if (text.isNotEmpty()) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.text_clear_text),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = stringResource(R.string.text_field_label),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun AlignButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    Color.Transparent
                }
            )
            .border(
                1.dp,
                if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                RoundedCornerShape(9.dp)
            )
            .clickable { onClick() }
            .semantics { this.selected = selected }
            .padding(horizontal = LumeSpacing.xs, vertical = LumeSpacing.xs)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

/** Seção Fonte: as 11 fontes reais, tamanho, espaçamento, N/I. */
@Composable
private fun FontSectionContent(
    layer: TextOverlay,
    onFontChange: (TextFont) -> Unit,
    onBoldChange: (Boolean) -> Unit,
    onItalicChange: (Boolean) -> Unit,
    onSizeChange: (Float) -> Unit,
    onSpacingChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)) {
        TextFont.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
                row.forEach { font ->
                    val selected = font == layer.font
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onFontChange(font) }
                            .padding(
                                horizontal = LumeSpacing.xs,
                                vertical = LumeSpacing.sm
                            )
                            .semantics { this.selected = selected }
                            .testTag("text_font_${font.name.lowercase()}")
                    ) {
                        Text(
                            text = "Ag",
                            fontFamily = font.fontFamily(),
                            fontSize = 24.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            text = font.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(3 - row.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
        SlimSliderRow(
            caption = stringResource(R.string.text_size),
            value = layer.sizeFraction * 100f,
            valueRange = TextOverlay.MIN_SIZE_FRACTION * 100f..
                TextOverlay.MAX_SIZE_FRACTION * 100f,
            onValueChange = {
                onSizeChange(
                    (it / 100f).coerceIn(
                        TextOverlay.MIN_SIZE_FRACTION,
                        TextOverlay.MAX_SIZE_FRACTION
                    )
                )
            },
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
            ToggleButton(
                label = stringResource(R.string.text_bold),
                active = layer.bold,
                bold = true,
                italic = false,
                onClick = { onBoldChange(!layer.bold) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_bold")
            )
            ToggleButton(
                label = stringResource(R.string.text_italic),
                active = layer.italic,
                bold = false,
                italic = true,
                onClick = { onItalicChange(!layer.italic) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_italic")
            )
        }
    }
}

@Composable
private fun ToggleButton(
    label: String,
    active: Boolean,
    bold: Boolean,
    italic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (active) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            )
            .border(
                1.dp,
                if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .semantics { selected = active }
            .padding(horizontal = LumeSpacing.sm, vertical = LumeSpacing.xs)
    ) {
        Text(
            text = label,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            color = if (active) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Seção Estilo: presets no topo, cor do texto, contorno, sombra,
 * fundo e opacidade — com os seletores de cor que já existiam.
 */
@Composable
private fun StyleSectionContent(
    layer: TextOverlay,
    paletteColors: List<Int>,
    heldColorArgb: Int?,
    onHeldChange: (Int?) -> Unit,
    customColorOpen: Boolean,
    onCustomColorToggle: () -> Unit,
    onStyleSelect: (TextStylePreset) -> Unit,
    onColorChange: (Int) -> Unit,
    onColorHoldCopy: (Int) -> Unit,
    recentColorHexes: List<String>,
    onColorCommit: (Int) -> Unit,
    onOutlineChange: (Float, Int) -> Unit,
    onBackgroundChange: (Boolean, Int) -> Unit,
    onShadowChange: (Float, Int) -> Unit,
    onOpacityChange: (Float) -> Unit
) {
    val outlineOn = layer.outlineWidthFraction > 0f
    val shadowOn = layer.shadowIntensity > 0f
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)) {
        StylesGrid(layer, onStyleSelect)

        Text(
            text = stringResource(R.string.text_color_label),
            style = MaterialTheme.typography.labelLarge,
            color = SolarizeColors.adjustLabel
        )
        if (heldColorArgb != null) {
            Text(
                text = hexString(heldColorArgb),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
            modifier = Modifier.fillMaxWidth()
        ) {
            ColorDots(
                colors = paletteColors + listOf(
                    TextOverlay.DEFAULT_COLOR_ARGB,
                    0xFF000000.toInt()
                ),
                selectedArgb = layer.colorArgb,
                onColorChange = onColorChange,
                onColorHoldCopy = onColorHoldCopy,
                onHeldChange = onHeldChange,
                modifier = Modifier.weight(1f)
            )
            // Personalizada: abre o seletor completo que já existia.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.sweepGradient(
                            listOf(
                                Color.Red,
                                Color.Yellow,
                                Color.Green,
                                Color.Cyan,
                                Color.Blue,
                                Color.Magenta,
                                Color.Red
                            )
                        )
                    )
                    .border(
                        width = if (customColorOpen) 2.dp else 1.dp,
                        color = if (customColorOpen) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        shape = CircleShape
                    )
                    .clickable { onCustomColorToggle() }
                    .testTag("text_custom_color")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(
                        R.string.text_custom_color
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (customColorOpen) {
            Text(
                text = stringResource(R.string.text_color_picker),
                style = MaterialTheme.typography.labelLarge,
                color = SolarizeColors.adjustLabel
            )
            ColorPickerSection(
                selectedArgb = layer.colorArgb,
                onColorChange = onColorChange,
                onColorCommit = onColorCommit,
                recentHexes = recentColorHexes
            )
        }

        SwitchRow(
            label = stringResource(R.string.text_outline),
            checked = outlineOn,
            onCheckedChange = { on ->
                onOutlineChange(
                    if (on && !outlineOn) {
                        0.06f
                    } else if (on) {
                        layer.outlineWidthFraction
                    } else {
                        0f
                    },
                    layer.outlineColorArgb
                )
            },
            testTag = "text_outline_switch"
        )
        SlimSliderRow(
            caption = stringResource(R.string.text_outline_thickness),
            value = layer.outlineWidthFraction * 100f,
            valueRange = 0f..(TextOverlay.MAX_OUTLINE_FRACTION * 100f),
            onValueChange = {
                onOutlineChange(it / 100f, layer.outlineColorArgb)
            },
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}%" },
            enabled = outlineOn
        )
        if (outlineOn) {
            ColorPickerSection(
                selectedArgb = layer.outlineColorArgb,
                onColorChange = {
                    onOutlineChange(layer.outlineWidthFraction, it)
                },
                onColorCommit = onColorCommit,
                recentHexes = recentColorHexes,
                testTagPrefix = "outline_color"
            )
        }

        SwitchRow(
            label = stringResource(R.string.text_shadow),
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
            },
            testTag = "text_shadow_switch"
        )
        SlimSliderRow(
            caption = stringResource(R.string.common_intensity),
            value = layer.shadowIntensity * 100f,
            valueRange = 0f..100f,
            onValueChange = {
                onShadowChange(it / 100f, layer.shadowColorArgb)
            },
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}%" },
            defaultValue = TextOverlay.DEFAULT_SHADOW_INTENSITY * 100f,
            enabled = shadowOn
        )
        if (shadowOn) {
            ColorPickerSection(
                selectedArgb = layer.shadowColorArgb,
                onColorChange = {
                    onShadowChange(layer.shadowIntensity, it)
                },
                onColorCommit = onColorCommit,
                recentHexes = recentColorHexes,
                testTagPrefix = "shadow_color"
            )
        }

        SwitchRow(
            label = stringResource(R.string.text_background_pill),
            checked = layer.backgroundEnabled,
            onCheckedChange = { on ->
                onBackgroundChange(on, layer.backgroundColorArgb)
            },
            testTag = "text_background_switch"
        )
        if (layer.backgroundEnabled) {
            ColorPickerSection(
                selectedArgb = layer.backgroundColorArgb,
                onColorChange = { onBackgroundChange(true, it) },
                onColorCommit = onColorCommit,
                recentHexes = recentColorHexes,
                testTagPrefix = "bg_color"
            )
        }

        SlimSliderRow(
            caption = stringResource(R.string.editor_opacity),
            value = layer.opacity * 100f,
            valueRange = 0f..100f,
            onValueChange = { onOpacityChange(it / 100f) },
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}%" },
            defaultValue = 100f
        )
    }
}

/** Presets de estilo: grade 2 colunas com os 8 looks prontos. */
@Composable
private fun StylesGrid(
    layer: TextOverlay,
    onStyleSelect: (TextStylePreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
        TextStylePreset.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
                row.forEach { style ->
                    val preview = style.apply(layer)
                    val active = layer.matches(style)
                    val previewText = preview.displayText
                        .lineSequence().firstOrNull()?.take(14)
                        ?.ifBlank { null }
                        ?: stringResource(R.string.text_preview_fallback)
                    val fillTransparent = (preview.colorArgb ushr 24) == 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onStyleSelect(style) }
                            .padding(
                                horizontal = LumeSpacing.sm,
                                vertical = LumeSpacing.xs
                            )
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
                                    fontStyle = if (preview.italic) {
                                        FontStyle.Italic
                                    } else {
                                        FontStyle.Normal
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
                                color = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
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

/** Seção Ajustes: curva, rotação e ações da camada. */
@Composable
private fun SettingsSectionContent(
    layer: TextOverlay,
    canDuplicate: Boolean,
    canBringToFront: Boolean,
    canDelete: Boolean,
    onCurveChange: (Float) -> Unit,
    onRotateChange: (Float) -> Unit,
    onDuplicate: () -> Unit,
    onBringToFront: () -> Unit,
    onResetStyle: () -> Unit,
    onDelete: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)) {
        SlimSliderRow(
            caption = stringResource(R.string.text_curve),
            value = layer.curveArcDegrees,
            valueRange = TextOverlay.MIN_CURVE_DEGREES..
                TextOverlay.MAX_CURVE_DEGREES,
            onValueChange = { onCurveChange(it) },
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}°" }
        )
        SlimSliderRow(
            caption = stringResource(R.string.common_rotate),
            value = layer.rotationDegrees,
            valueRange = TextOverlay.MIN_ROTATION_DEGREES..
                TextOverlay.MAX_ROTATION_DEGREES,
            onValueChange = { onRotateChange(it) },
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}°" }
        )
        TextButton(onClick = { onRotateChange(0f) }) {
            Text(stringResource(R.string.text_reset_rotation))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
            LayerActionButton(
                icon = Icons.Filled.ContentCopy,
                label = stringResource(R.string.text_duplicate),
                enabled = canDuplicate,
                destructive = false,
                onClick = onDuplicate,
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_duplicate_layer")
            )
            LayerActionButton(
                icon = Icons.Filled.FlipToFront,
                label = stringResource(R.string.text_bring_to_front),
                enabled = canBringToFront,
                destructive = false,
                onClick = onBringToFront,
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_bring_to_front")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
            LayerActionButton(
                icon = Icons.Filled.RestartAlt,
                label = stringResource(R.string.text_reset_style),
                enabled = true,
                destructive = false,
                onClick = onResetStyle,
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_reset_style")
            )
            LayerActionButton(
                icon = Icons.Filled.Delete,
                label = stringResource(R.string.text_delete_layer),
                enabled = canDelete,
                destructive = true,
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_delete_layer")
            )
        }
    }
}

@Composable
private fun LayerActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    destructive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.32f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline,
                RoundedCornerShape(12.dp)
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = LumeSpacing.xs, vertical = LumeSpacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = LumeSpacing.xs)
        )
    }
}

/** Linha de switch no padrão do preview: rótulo + trilho 48×28. */
@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = SolarizeColors.adjustLabel,
            modifier = Modifier.weight(1f)
        )
        SolarizeSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDescription = label,
            modifier = Modifier.testTag(testTag)
        )
    }
}

/**
 * Switch do preview aprovado: trilho 48×28dp, ligado laranja com
 * bolinha branca, desligado em superfície elevada com bolinha
 * cinza. Um só componente para os quatro switches da aba.
 */
@Composable
private fun SolarizeSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = tween(180, easing = SolarizeEasing),
        label = "solarizeSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(180, easing = SolarizeEasing),
        label = "solarizeSwitchThumb"
    )
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor)
            .border(
                1.dp,
                if (checked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                RoundedCornerShape(14.dp)
            )
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 3.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    if (checked) {
                        Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
        )
    }
}

/**
 * Bolinhas de cor (0.15.6): segurar mostra o hex, pinta ao vivo e
 * copia ao soltar dentro; soltar fora cancela (volta a cor anterior).
 * No padrão novo têm 40dp e a selecionada leva anel duplo laranja.
 */
@Composable
private fun ColorDots(
    colors: List<Int>,
    selectedArgb: Int,
    onColorChange: (Int) -> Unit,
    onColorHoldCopy: (Int) -> Unit,
    onHeldChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnColorChange by rememberUpdatedState(onColorChange)
    val latestOnColorHoldCopy by rememberUpdatedState(onColorHoldCopy)
    val latestOnHeldChange by rememberUpdatedState(onHeldChange)
    val latestSelectedArgb by rememberUpdatedState(selectedArgb)
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        itemsIndexed(colors) { _, argb ->
            val selected = argb == selectedArgb
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) Color.White else Color.Transparent
                    )
                    .padding(if (selected) 3.dp else 0.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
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
