package app.lume.ui.editor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import app.lume.R
import app.lume.core.BackgroundKind
import app.lume.core.BackgroundRemoval
import app.lume.core.BackgroundToolStatus
import app.lume.core.BuiltInLuts
import app.lume.core.CurvePoint
import app.lume.core.Feature
import app.lume.core.HslChannel
import app.lume.core.HslChannels
import app.lume.core.Geometry
import app.lume.core.Preset
import app.lume.core.PresetCatalog
import app.lume.core.ProPolicy
import app.lume.core.Recipe
import app.lume.core.RecipeColorMatrix
import app.lume.core.ToneCurve
import app.lume.core.ToneCurveLut
import app.lume.data.UserLut
import app.lume.imaging.ArtisticEffect
import app.lume.imaging.BlendMode
import app.lume.imaging.GlEngine
import app.lume.imaging.LutGrids
import app.lume.ui.components.PresetSwatch
import app.lume.ui.theme.LumeSpacing
import app.lume.ui.theme.SolarizeColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Formata valores de slider com sinal: "+12", "-5", "0". */
internal fun formatSigned(value: Float): String {
    val rounded = value.roundToInt()
    return when {
        rounded > 0 -> "+$rounded"
        rounded < 0 -> "$rounded"
        else -> "0"
    }
}

/** Formata exposição com uma casa decimal: "+0.3", "-0.4", "0.0". */
internal fun formatExposure(value: Float): String {
    val text = String.format(Locale.US, "%.1f", value)
    return if (value > 0f) "+$text" else text
}

/** Ordem canônica dos grupos do Editar (redesenho passo 1, 11/12):
 * os mesmos da sub-aba acima do trilho, na ordem do vídeo. */
internal val ADJUST_GROUP_ORDER: List<String> = listOf("Luz", "Cor", "Efeitos", "Detalhe")

/**
 * Ordem canônica das 23 sub-ferramentas do Editar, grupo a grupo
 * (Luz → Cor → Efeitos → Detalhe): é ela que o gesto vertical na foto
 * percorre (dentro do grupo, passando ao próximo no fim).
 * Reagrupado no redesenho: Curva e Níveis moram na Luz (como no
 * vídeo), Desvio de matiz na Cor, Névoa/Gama/Vinheta/Fade nos
 * Efeitos e Nitidez/Ruído/Grão/Claridade/Desfoque/Pele no Detalhe
 * (Detalhe completo, 11/12).
 */
internal val ADJUST_TOOL_ORDER: List<String> = listOf(
    "exposure", "contrast", "highlights", "shadows", "whites", "blacks",
    "curve", "levels",
    "temperature", "tint", "vibrance", "saturation", "hsl", "rgb", "balance",
    "hueShift",
    "haze", "gamma", "vignette", "fade",
    "sharpness", "noise", "grain", "clarity", "blur", "smooth"
)

/** Grupo de uma sub-ferramenta do Editar, pela ordem canônica. */
internal fun adjustGroupOf(subId: String): String = when (subId) {
    "exposure", "contrast", "highlights", "shadows", "whites", "blacks",
    "curve", "levels" -> "Luz"
    "temperature", "tint", "vibrance", "saturation", "hsl", "rgb", "balance",
    "hueShift" -> "Cor"
    "haze", "gamma", "vignette", "fade" -> "Efeitos"
    else -> "Detalhe"
}

/** Rótulo visível de um grupo do Editar (a chave interna segue "Luz"/"Cor"/"Efeitos"/"Detalhe"). */
@Composable
private fun adjustGroupLabel(group: String): String = when (group) {
    "Luz" -> stringResource(R.string.editor_group_light)
    "Cor" -> stringResource(R.string.editor_group_color)
    "Efeitos" -> stringResource(R.string.editor_group_effect)
    else -> stringResource(R.string.editor_group_detail)
}

enum class EditorTool {
    CROP, FILTER, ADJUST, TEXT, BLEND, REMOVE_BG, HISTORY
}

/** Um item do trilho/sub-aba do redesenho: ícone desenhado que
 * recebe a cor animada do item e a cor da superfície atrás dele. */
private data class RailEntry(
    val testTag: String,
    val label: String,
    val icon: (Color, Color) -> ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit
)

/**
 * Rótulo do trilho que nunca quebra o item (preview aprovado em
 * 11/12): uma linha centrada, peso 600, começa em 10.5sp e
 * encolhe em passos de 0.4sp até caber na largura fixa do item
 * (piso 7.3sp; depois disso, reticências). Cada nome ajusta
 * sozinho, medido com o TextMeasurer real e recalculado quando
 * a largura ou o idioma muda — vale para qualquer língua, sem
 * tamanho por idioma. O ícone fica sempre em 24dp: nome nenhum
 * empurra ou encolhe o ícone.
 */
@Composable
private fun RailLabel(text: String, color: Color) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val maxWidthPx = constraints.maxWidth
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val fontSize = remember(text, maxWidthPx, density) {
            var size = 10.5f
            while (size > 7.3f) {
                val measured = textMeasurer.measure(
                    text = AnnotatedString(text),
                    style = TextStyle(
                        fontSize = size.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1
                )
                if (measured.size.width <= maxWidthPx) break
                size -= 0.4f
            }
            size.coerceAtLeast(7.3f)
        }
        Text(
            text = text,
            style = TextStyle(
                fontSize = fontSize.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Trilho de largura fixa (preview aprovado em 11/12), usado pelo
 * trilho principal e pela sub-aba do Editar: 64dp, divisor no
 * topo, itens com largura igual (weight 1) e ícone fixo em
 * 24dp — nome comprido encolhe a fonte do rótulo (ver
 * [RailLabel]), nunca o ícone. SEM pílula atrás do selecionado:
 * o destaque é ícone + rótulo em laranja com uma barrinha fixa
 * de 26×2.5dp centrada no item — no topo do trilho principal,
 * na base da sub-aba ([indicatorAtBottom]) — que DESLIZA até o
 * item novo em 480ms. A cor do item transiciona em 300ms, o
 * ícone selecionado sobe 1.5dp com escala 1.08 em 380ms e
 * encolhe para 0.9 ao pressionar, tudo no mesmo easing. Com
 * [cascade], os itens entram subindo 12dp com fade, 40ms de
 * atraso entre um e outro (a abertura da sub-aba); na saída não
 * há cascata.
 */
@Composable
private fun SolarizeRail(
    entries: List<RailEntry>,
    background: Color,
    testTag: String,
    indicatorTestTag: String,
    modifier: Modifier = Modifier,
    cascade: Boolean = false,
    indicatorAtBottom: Boolean = false,
    rowModifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    // Posição/tamanho medidos de cada item (px, relativos à
    // fileira): a barrinha desliza entre os centros deles.
    val itemBounds = remember {
        mutableStateMapOf<Int, Pair<Float, Float>>()
    }
    val selectedIndex = entries.indexOfFirst { it.selected }
    val indicatorX = remember { Animatable(0f) }
    val indicatorAlpha = remember { Animatable(0f) }
    var indicatorPlaced by remember { mutableStateOf(false) }
    val targetBounds = itemBounds[selectedIndex]
    val indicatorTargetX = targetBounds?.let { bounds ->
        bounds.first + bounds.second / 2f -
            with(density) { 13.dp.toPx() }
    }
    LaunchedEffect(selectedIndex, indicatorTargetX) {
        if (selectedIndex < 0 || indicatorTargetX == null) {
            indicatorAlpha.animateTo(
                0f,
                tween(SOLARIZE_MOTION_MS, easing = SolarizeEasing)
            )
        } else if (!indicatorPlaced) {
            // Primeira medição: a barrinha nasce no item, sem
            // deslizar desde a esquerda.
            indicatorX.snapTo(indicatorTargetX)
            indicatorAlpha.snapTo(1f)
            indicatorPlaced = true
        } else {
            launch {
                indicatorX.animateTo(
                    indicatorTargetX,
                    tween(SOLARIZE_MOTION_MS, easing = SolarizeEasing)
                )
            }
            indicatorAlpha.animateTo(
                1f,
                tween(SOLARIZE_MOTION_MS, easing = SolarizeEasing)
            )
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(background)
            .testTag(testTag)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Row(
                modifier = rowModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                entries.forEachIndexed { index, entry ->
                    val color by animateColorAsState(
                        targetValue = if (entry.selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            SolarizeColors.railInactive
                        },
                        animationSpec = tween(300, easing = SolarizeEasing),
                        label = "railItemColor"
                    )
                    val emphasis by animateFloatAsState(
                        targetValue = if (entry.selected) 1f else 0f,
                        animationSpec = tween(380, easing = SolarizeEasing),
                        label = "railItemEmphasis"
                    )
                    val interactionSource = remember {
                        MutableInteractionSource()
                    }
                    val pressed by interactionSource
                        .collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.9f else 1f,
                        animationSpec = tween(120, easing = SolarizeEasing),
                        label = "railItemPress"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { coordinates ->
                                itemBounds[index] =
                                    coordinates.positionInParent().x to
                                        coordinates.size.width.toFloat()
                            }
                            .then(
                                if (cascade) {
                                    Modifier.cascadeIn(
                                        delayMs = 40 + index * 40
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) { entry.onClick() }
                            .testTag(entry.testTag)
                            .padding(vertical = LumeSpacing.xxs)
                    ) {
                        Column(
                            horizontalAlignment =
                                Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = entry.icon(color, background),
                                contentDescription = entry.label,
                                tint = Color.Unspecified,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        translationY = with(density) {
                                            (-1.5f * emphasis).dp.toPx()
                                        }
                                        val scale =
                                            (1f + 0.08f * emphasis) *
                                                pressScale
                                        scaleX = scale
                                        scaleY = scale
                                    }
                            )
                            RailLabel(text = entry.label, color = color)
                        }
                    }
                }
            }
            // Barrinha fixa de 26×2.5dp do selecionado, centrada
            // no item e deslizando entre eles. Sem seleção, ela
            // some com fade.
            Box(
                modifier = Modifier
                    .align(
                        if (indicatorAtBottom) {
                            Alignment.BottomStart
                        } else {
                            Alignment.TopStart
                        }
                    )
                    .offset {
                        IntOffset(indicatorX.value.roundToInt(), 0)
                    }
                    .width(26.dp)
                    .height(2.5.dp)
                    .alpha(indicatorAlpha.value)
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag(indicatorTestTag)
            )
        }
    }
}

/**
 * Trilho principal do editor (redesenho passo 1, 11/12): barra de
 * 64dp na ordem aprovada no preview — Predefinições, Cortar,
 * Editar, Texto, Mistura, Histórico — com os ícones desenhados do
 * redesenho e o destaque de barrinha laranja (ver [SolarizeRail]).
 * [selected] nulo = nenhum destaque (editor recém-aberto, só foto
 * e trilho). Deslizar o dedo sobre o trilho troca de ferramenta
 * sem soltar, com o destaque seguindo o dedo ([onDragSelect]); o
 * toque simples continua selecionando ([onSelect]).
 */
@Composable
internal fun EditorToolRail(
    selected: EditorTool?,
    onSelect: (EditorTool) -> Unit,
    onDragSelect: ((EditorTool) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tools = listOf(
        EditorTool.FILTER to stringResource(R.string.editor_tool_filter),
        EditorTool.CROP to stringResource(R.string.editor_tool_crop),
        EditorTool.ADJUST to stringResource(R.string.editor_tool_adjust),
        EditorTool.TEXT to stringResource(R.string.editor_tool_text),
        EditorTool.BLEND to stringResource(R.string.editor_tool_blend),
        EditorTool.REMOVE_BG to stringResource(R.string.editor_tool_remove_bg),
        EditorTool.HISTORY to stringResource(R.string.editor_tool_history)
    )
    val icons: List<(Color, Color) -> ImageVector> = listOf(
        SolarizeIcons::presets,
        SolarizeIcons::crop,
        SolarizeIcons::edit,
        SolarizeIcons::text,
        SolarizeIcons::blend,
        SolarizeIcons::removeBackground,
        SolarizeIcons::history
    )
    val latestOnDragSelect by rememberUpdatedState(onDragSelect)
    SolarizeRail(
        entries = tools.mapIndexed { index, (tool, label) ->
            RailEntry(
                testTag = "editor_tool_${tool.name}",
                label = label,
                icon = icons[index],
                selected = tool == selected,
                onClick = { onSelect(tool) }
            )
        },
        background = MaterialTheme.colorScheme.surfaceContainerLow,
        testTag = "editor_tool_rail",
        indicatorTestTag = "editor_rail_indicator",
        modifier = modifier,
        rowModifier = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val slopChange = awaitTouchSlopOrCancellation(down.id) { _, _ -> }
                if (slopChange == null) return@awaitEachGesture
                val dx = slopChange.position.x - down.position.x
                val dy = slopChange.position.y - down.position.y
                if (abs(dx) <= abs(dy)) return@awaitEachGesture
                var lastIndex = ((down.position.x / size.width) * tools.size)
                    .toInt().coerceIn(0, tools.size - 1)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    if (!change.pressed) break
                    val index = ((change.position.x / size.width) * tools.size)
                        .toInt().coerceIn(0, tools.size - 1)
                    if (index != lastIndex) {
                        lastIndex = index
                        latestOnDragSelect?.invoke(tools[index].first)
                    }
                    change.consume()
                }
            }
        }
    )
}

/**
 * Sub-aba do Editar (redesenho passo 1, 11/12): fileira colada
 * acima do trilho principal, um degrau mais clara que ele, na
 * ordem do vídeo — Automático, Luz, Cor, Efeitos, Detalhe — com
 * os ícones desenhados do redesenho e a entrada em cascata. Tocar
 * num grupo abre as configurações dele num painel acima da
 * sub-aba (um grupo por vez); tocar de novo no grupo aberto
 * fecha. Sem texto explicativo: só ícone e rótulo. O Automático
 * (11/12) ajusta Luz/Cor de um toque e mostra o selo com
 * Desfazer sobre a foto; tocar de novo desfaz.
 */
@Composable
internal fun EditSubTab(
    selectedGroup: String?,
    onGroupSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    autoApplied: Boolean = false,
    onAutoTap: () -> Unit = {}
) {
    val groupIcons: Map<String, (Color, Color) -> ImageVector> = mapOf(
        "Luz" to SolarizeIcons::light,
        "Cor" to SolarizeIcons::colorWheel,
        "Efeitos" to SolarizeIcons::effects,
        "Detalhe" to SolarizeIcons::detail
    )
    val entries = buildList {
        add(
            RailEntry(
                testTag = "editor_subtab_auto",
                label = stringResource(R.string.editor_group_auto),
                icon = SolarizeIcons::auto,
                selected = autoApplied,
                onClick = onAutoTap
            )
        )
        ADJUST_GROUP_ORDER.forEach { group ->
            add(
                RailEntry(
                    testTag = "editor_subtab_$group",
                    label = adjustGroupLabel(group),
                    icon = groupIcons.getValue(group),
                    selected = group == selectedGroup,
                    onClick = { onGroupSelect(group) }
                )
            )
        }
    }
    SolarizeRail(
        entries = entries,
        background = MaterialTheme.colorScheme.surfaceContainer,
        testTag = "editor_edit_subtab",
        indicatorTestTag = "editor_subtab_indicator",
        modifier = modifier,
        cascade = true,
        indicatorAtBottom = true
    )
}

/**
 * Painel do grupo do Editar (redesenho passo 1, 11/12): mostra SÓ
 * o grupo aberto na sub-aba (Luz/Cor/Efeitos/Detalhe), com todas
 * as ferramentas dele empilhadas (sliders em linha, seções
 * inline). As antigas abas de texto dentro do painel saíram — quem
 * troca de grupo é a sub-aba acima do trilho. "Redefinir" no topo
 * zera só o grupo atual, só quando há mudança, num só passo do
 * desfazer. A Curva vira uma linha ("Curva de tons ›") que abre a
 * seção. Ferramenta Pro travada vira linha com selo e o toque abre
 * o paywall. O painel aplica ao vivo (sem X/✓): cada gesto
 * confirmado é um passo do desfazer ([onCommit]).
 */
@Composable
internal fun AdjustPanel(
    recipe: Recipe,
    isPro: Boolean,
    selectedSub: String,
    onSubSelect: (String) -> Unit,
    hslChannel: Int,
    onHslChannelSelect: (Int) -> Unit,
    hslAttr: String,
    onHslAttrSelect: (String) -> Unit,
    onDraft: (Recipe) -> Unit,
    onCommit: () -> Unit,
    onRequestPaywall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adjustProLocked = !ProPolicy.isUnlocked(Feature.ADJUST_PRO, isPro)
    val blurSkinLocked = !ProPolicy.isUnlocked(Feature.BLUR_SKIN, isPro)
    val effectiveSub = if (selectedSub in ADJUST_TOOL_ORDER) selectedSub else "exposure"
    val currentGroup = adjustGroupOf(effectiveSub)
    var curveExpanded by remember { mutableStateOf(false) }
    // "Redefinir" só aparece quando o grupo atual difere da
    // identidade — e zera só ele, num só passo do desfazer.
    val groupChanged = recipe.withGroupReset(currentGroup) != recipe
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        if (groupChanged) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        onDraft(recipe.withGroupReset(currentGroup))
                        onCommit()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.editor_reset_group),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        when (currentGroup) {
            "Luz" -> {
                AdjustSliderRow(
                    id = "exposure", label = stringResource(R.string.editor_exposure), value = recipe.exposure,
                    valueRange = -2f..2f, formatValue = ::formatExposure,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(exposure = v) }
                )
                AdjustSliderRow(
                    id = "contrast", label = stringResource(R.string.editor_contrast), value = recipe.contrast,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(contrast = v) }
                )
                AdjustSliderRow(
                    id = "highlights", label = stringResource(R.string.editor_highlights), value = recipe.highlights,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(highlights = v) }
                )
                AdjustSliderRow(
                    id = "shadows", label = stringResource(R.string.editor_shadows), value = recipe.shadows,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(shadows = v) }
                )
                AdjustSliderRow(
                    id = "whites", label = stringResource(R.string.editor_whites), value = recipe.whites,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(whites = v) }
                )
                AdjustSliderRow(
                    id = "blacks", label = stringResource(R.string.editor_blacks), value = recipe.blacks,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(blacks = v) }
                )
                val curveName =
                    ToneCurve.presetNameFor(recipe.curve.master) ?: stringResource(R.string.editor_curve_custom)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            curveExpanded = !curveExpanded
                            onSubSelect("curve")
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.editor_tone_curve),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = curveName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = if (curveExpanded) {
                            Icons.Filled.KeyboardArrowDown
                        } else {
                            Icons.Filled.ChevronRight
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (curveExpanded) {
                    CurveSection(
                        recipe = recipe,
                        onDraft = onDraft,
                        onCommit = onCommit,
                        onSelect = { onSubSelect("curve") }
                    )
                }
                if (adjustProLocked) {
                    LockedAdjustRow(
                        label = stringResource(R.string.editor_levels),
                        onRequestPaywall = onRequestPaywall
                    )
                } else {
                    LevelsSection(
                        recipe = recipe,
                        onDraft = onDraft,
                        onCommit = onCommit,
                        onSelect = { onSubSelect("levels") }
                    )
                }
            }
            "Cor" -> {
                AdjustSliderRow(
                    id = "temperature", label = stringResource(R.string.editor_temperature),
                    value = recipe.temperature,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(temperature = v) },
                    gradient = SolarizeColors.temperatureGradient
                )
                AdjustSliderRow(
                    id = "tint", label = stringResource(R.string.editor_hue), value = recipe.tint,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(tint = v) },
                    gradient = SolarizeColors.tintGradient
                )
                AdjustSliderRow(
                    id = "vibrance", label = stringResource(R.string.editor_vibrance), value = recipe.vibrance,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(vibrance = v) }
                )
                AdjustSliderRow(
                    id = "saturation", label = stringResource(R.string.editor_saturation),
                    value = recipe.saturation,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(saturation = v) },
                    gradient = SolarizeColors.saturationGradient
                )
                HslSection(
                    recipe = recipe,
                    isPro = isPro,
                    selectedChannel = hslChannel,
                    onChannelSelect = onHslChannelSelect,
                    selectedAttr = hslAttr,
                    onAttrSelect = onHslAttrSelect,
                    onDraft = onDraft,
                    onCommit = onCommit,
                    onRequestPaywall = onRequestPaywall,
                    onSelect = { onSubSelect("hsl") }
                )
                RgbSection(
                    recipe = recipe,
                    onDraft = onDraft,
                    onCommit = onCommit,
                    onSelect = { onSubSelect("rgb") }
                )
                if (adjustProLocked) {
                    LockedAdjustRow(
                        label = stringResource(R.string.editor_balance),
                        onRequestPaywall = onRequestPaywall
                    )
                } else {
                    BalanceSection(
                        recipe = recipe,
                        onDraft = onDraft,
                        onCommit = onCommit,
                        onSelect = { onSubSelect("balance") }
                    )
                }
                if (adjustProLocked) {
                    LockedAdjustRow(
                        label = stringResource(R.string.editor_hue_shift),
                        onRequestPaywall = onRequestPaywall
                    )
                } else {
                    AdjustSliderRow(
                        id = "hueShift", label = stringResource(R.string.editor_hue_shift),
                        value = recipe.hueShift,
                        valueRange = -100f..100f, formatValue = ::formatSigned,
                        recipe = recipe, onSubSelect = onSubSelect,
                        onDraft = onDraft, onCommit = onCommit,
                        update = { r, v -> r.copy(hueShift = v) }
                    )
                }
            }
            "Efeitos" -> {
                if (adjustProLocked) {
                    LockedAdjustRow(
                        label = stringResource(R.string.editor_haze),
                        onRequestPaywall = onRequestPaywall
                    )
                    LockedAdjustRow(
                        label = stringResource(R.string.editor_gamma),
                        onRequestPaywall = onRequestPaywall
                    )
                } else {
                    AdjustSliderRow(
                        id = "haze", label = stringResource(R.string.editor_haze), value = recipe.haze,
                        valueRange = -100f..100f, formatValue = ::formatSigned,
                        recipe = recipe, onSubSelect = onSubSelect,
                        onDraft = onDraft, onCommit = onCommit,
                        update = { r, v -> r.copy(haze = v) }
                    )
                    AdjustSliderRow(
                        id = "gamma", label = stringResource(R.string.editor_gamma), value = recipe.gamma,
                        valueRange = -100f..100f, formatValue = ::formatSigned,
                        recipe = recipe, onSubSelect = onSubSelect,
                        onDraft = onDraft, onCommit = onCommit,
                        update = { r, v -> r.copy(gamma = v) }
                    )
                }
                AdjustSliderRow(
                    id = "vignette", label = stringResource(R.string.editor_vignette),
                    value = recipe.vignette.coerceAtLeast(0f),
                    valueRange = 0f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(vignette = v) }
                )
                AdjustSliderRow(
                    id = "fade", label = stringResource(R.string.editor_fade), value = recipe.fade,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(fade = v) }
                )
            }
            else -> {
                AdjustSliderRow(
                    id = "sharpness", label = stringResource(R.string.editor_sharpness),
                    value = recipe.sharpness,
                    valueRange = 0f..100f,
                    formatValue = { "${it.roundToInt()}%" },
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(sharpness = v) }
                )
                AdjustSliderRow(
                    id = "noise", label = stringResource(R.string.editor_noise_reduction),
                    value = recipe.noiseReduction,
                    valueRange = 0f..100f,
                    formatValue = { "${it.roundToInt()}%" },
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(noiseReduction = v) }
                )
                AdjustSliderRow(
                    id = "grain", label = stringResource(R.string.editor_grain),
                    value = recipe.grain,
                    valueRange = 0f..100f,
                    formatValue = { "${it.roundToInt()}%" },
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(grain = v) }
                )
                AdjustSliderRow(
                    id = "clarity", label = stringResource(R.string.editor_clarity), value = recipe.clarity,
                    valueRange = -100f..100f, formatValue = ::formatSigned,
                    recipe = recipe, onSubSelect = onSubSelect,
                    onDraft = onDraft, onCommit = onCommit,
                    update = { r, v -> r.copy(clarity = v) }
                )
                if (blurSkinLocked) {
                    LockedAdjustRow(
                        label = stringResource(R.string.editor_blur),
                        onRequestPaywall = onRequestPaywall
                    )
                    LockedAdjustRow(
                        label = stringResource(R.string.editor_skin),
                        onRequestPaywall = onRequestPaywall
                    )
                } else {
                    AdjustSliderRow(
                        id = "blur", label = stringResource(R.string.editor_blur), value = recipe.blur,
                        valueRange = 0f..100f,
                        formatValue = { "${it.roundToInt()}%" },
                        recipe = recipe, onSubSelect = onSubSelect,
                        onDraft = onDraft, onCommit = onCommit,
                        update = { r, v -> r.copy(blur = v) }
                    )
                    AdjustSliderRow(
                        id = "smooth", label = stringResource(R.string.editor_skin), value = recipe.smoothSkin,
                        valueRange = 0f..100f,
                        formatValue = { "${it.roundToInt()}%" },
                        recipe = recipe, onSubSelect = onSubSelect,
                        onDraft = onDraft, onCommit = onCommit,
                        update = { r, v -> r.copy(smoothSkin = v) }
                    )
                }
            }
        }
    }
}

/** Um slider do Ajustar empilhado: rótulo + valor + trilho.
 * Entra em cascata (redesenho 11/12): sobe 10dp com fade, atraso
 * pela posição no grupo — 50/90/130/170/210ms nas cinco primeiras
 * linhas. */
@Composable
private fun AdjustSliderRow(
    id: String,
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    formatValue: (Float) -> String,
    recipe: Recipe,
    onSubSelect: (String) -> Unit,
    onDraft: (Recipe) -> Unit,
    onCommit: () -> Unit,
    update: (Recipe, Float) -> Recipe,
    modifier: Modifier = Modifier,
    gradient: List<Color>? = null,
    fillColor: Color = MaterialTheme.colorScheme.primary
) {
    val group = adjustGroupOf(id)
    val indexInGroup = ADJUST_TOOL_ORDER
        .filter { adjustGroupOf(it) == group }
        .indexOf(id)
        .coerceIn(0, 4)
    SlimSliderRow(
        caption = label,
        value = value,
        valueRange = valueRange,
        onValueChange = { onDraft(update(recipe, it)) },
        onValueChangeFinished = onCommit,
        formatValue = formatValue,
        onSelect = { onSubSelect(id) },
        gradient = gradient,
        fillColor = fillColor,
        modifier = modifier.cascadeIn(
            delayMs = 50 + indexInGroup * 40,
            riseDp = 10f,
            fadeMs = 320,
            moveMs = 380,
            key = group
        )
    )
}

/** Ferramenta Pro travada no grupo empilhado: linha com selo ★. */
@Composable
private fun LockedAdjustRow(
    label: String,
    onRequestPaywall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onRequestPaywall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        ProSealBadge(size = 14.dp)
    }
}

/** Receita com os campos do grupo zerados (o resto intacto). */
private fun Recipe.withGroupReset(group: String): Recipe = when (group) {
    "Luz" -> copy(
        exposure = 0f, contrast = 0f, highlights = 0f,
        shadows = 0f, whites = 0f, blacks = 0f,
        curve = ToneCurve(),
        levelsBlack = 0f, levelsMid = 0f, levelsWhite = 0f
    )
    "Cor" -> copy(
        temperature = 0f, tint = 0f, vibrance = 0f, saturation = 0f,
        hsl = List(HslChannels.COUNT) { HslChannel() },
        rgbR = 0f, rgbG = 0f, rgbB = 0f,
        cbShadows = 0f, cbMidtones = 0f, cbHighlights = 0f,
        hueShift = 0f
    )
    "Efeitos" -> copy(
        haze = 0f, gamma = 0f, vignette = 0f, fade = 0f
    )
    else -> copy(
        sharpness = 0f, noiseReduction = 0f, grain = 0f,
        clarity = 0f, blur = 0f, smoothSkin = 0f
    )
}

/**
 * Níveis (Ajustar Pro): ponto preto, meio-tom e ponto branco — o
 * mesmo trio do Lightroom. Preto e branco são 0..100 (janela que
 * corta as pontas); meio-tom é -100..100 (clareia/escurece o meio).
 * Um só zerar e um só comparar para a seção inteira.
 */
@Composable
private fun LevelsSection(
    recipe: Recipe,
    onDraft: (Recipe) -> Unit,
    onCommit: () -> Unit,
    onSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        SlimSliderRow(
            caption = stringResource(R.string.editor_levels_black_point),
            value = recipe.levelsBlack,
            valueRange = 0f..100f,
            onValueChange = { onDraft(recipe.copy(levelsBlack = it)) },
            onValueChangeFinished = onCommit,
            formatValue = { "${it.roundToInt()}%" },
            onSelect = onSelect,
        )
        SlimSliderRow(
            caption = stringResource(R.string.editor_levels_midtone),
            value = recipe.levelsMid,
            valueRange = -100f..100f,
            onValueChange = { onDraft(recipe.copy(levelsMid = it)) },
            onValueChangeFinished = onCommit,
            formatValue = ::formatSigned,
            onSelect = onSelect
        )
        SlimSliderRow(
            caption = stringResource(R.string.editor_levels_white_point),
            value = recipe.levelsWhite,
            valueRange = 0f..100f,
            onValueChange = { onDraft(recipe.copy(levelsWhite = it)) },
            onValueChangeFinished = onCommit,
            formatValue = { "${it.roundToInt()}%" },
            onSelect = onSelect,
        )
    }
}

/**
 * Balanço de cor por faixa (Ajustar Pro): quente (+) ou frio (-)
 * só nas sombras, só nos meios-tons ou só nos realces. A
 * luminosidade de cada faixa é preservada (ver o motor). Um só
 * zerar e um só comparar para a seção inteira; os valores ficam
 * alinhados numa coluna.
 */
@Composable
private fun BalanceSection(
    recipe: Recipe,
    onDraft: (Recipe) -> Unit,
    onCommit: () -> Unit,
    onSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        SlimSliderRow(
            caption = stringResource(R.string.editor_shadows),
            value = recipe.cbShadows,
            valueRange = -100f..100f,
            onValueChange = { onDraft(recipe.copy(cbShadows = it)) },
            onValueChangeFinished = onCommit,
            formatValue = ::formatSigned,
            onSelect = onSelect
        )
        SlimSliderRow(
            caption = stringResource(R.string.editor_balance_midtones),
            value = recipe.cbMidtones,
            valueRange = -100f..100f,
            onValueChange = { onDraft(recipe.copy(cbMidtones = it)) },
            onValueChangeFinished = onCommit,
            formatValue = ::formatSigned,
            onSelect = onSelect
        )
        SlimSliderRow(
            caption = stringResource(R.string.editor_highlights),
            value = recipe.cbHighlights,
            valueRange = -100f..100f,
            onValueChange = { onDraft(recipe.copy(cbHighlights = it)) },
            onValueChangeFinished = onCommit,
            formatValue = ::formatSigned,
            onSelect = onSelect
        )
    }
}

/**
 * RGB (grátis, como a tabela aprovada): ganho por canal, 1 é
 * neutro. Vermelho +, verde +, azul + deixam a foto mais quente
 * ou mais fria sem tocar na temperatura global. Um só zerar e um
 * só comparar para a seção inteira; cada trilho leva a cor do canal.
 */
@Composable
private fun RgbSection(
    recipe: Recipe,
    onDraft: (Recipe) -> Unit,
    onCommit: () -> Unit,
    onSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        SlimSliderRow(
            caption = stringResource(R.string.editor_red),
            value = recipe.rgbR,
            valueRange = -100f..100f,
            onValueChange = { onDraft(recipe.copy(rgbR = it)) },
            onValueChangeFinished = onCommit,
            formatValue = ::formatSigned,
            fillColor = Color(0xFFF44336),
            onSelect = onSelect
        )
        SlimSliderRow(
            caption = stringResource(R.string.editor_green),
            value = recipe.rgbG,
            valueRange = -100f..100f,
            onValueChange = { onDraft(recipe.copy(rgbG = it)) },
            onValueChangeFinished = onCommit,
            formatValue = ::formatSigned,
            fillColor = Color(0xFF4CAF50),
            onSelect = onSelect
        )
        SlimSliderRow(
            caption = stringResource(R.string.editor_blue),
            value = recipe.rgbB,
            valueRange = -100f..100f,
            onValueChange = { onDraft(recipe.copy(rgbB = it)) },
            onValueChangeFinished = onCommit,
            formatValue = ::formatSigned,
            fillColor = Color(0xFF2196F3),
            onSelect = onSelect
        )
    }
}

/**
 * Curva de tons: a prévia vira o editor — tocar cria um ponto onde
 * o dedo está, arrastar move colado no dedo, arrastar o ponto para
 * fora da área remove (só pontos interiores, nunca menos de 2).
 * Na soltura, a posição projetada (velocidade * 150ms) encaixa na
 * grade de 0.25 com vibração curta. Os 4 chips de preset continuam
 * como atalho. Os pontos são gerenciados manualmente: chamar
 * [ToneCurve.clamped()] às cegas resetaria para a identidade com
 * menos de 2 pontos.
 */
@Composable
internal fun CurveSection(
    recipe: Recipe,
    onDraft: (Recipe) -> Unit,
    onCommit: () -> Unit,
    onSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val masterPoints = recipe.curve.master
    val selectedName = ToneCurve.presetNameFor(masterPoints)
    val pointsState = remember { mutableStateOf(masterPoints) }
    val draggingIndexState = remember { mutableStateOf<Int?>(null) }
    val points = pointsState.value
    LaunchedEffect(masterPoints) {
        if (draggingIndexState.value == null) pointsState.value = masterPoints
    }
    val latestRecipe by rememberUpdatedState(recipe)
    val latestOnDraft by rememberUpdatedState(onDraft)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val lut = remember(points) { ToneCurveLut.build(points) }
    val curveChips = listOf(
        "Linear" to ToneCurve.PRESET_LINEAR,
        "Contraste" to ToneCurve.PRESET_CONTRAST,
        "Fade" to ToneCurve.PRESET_FADE,
        "Suave" to ToneCurve.PRESET_GENTLE
    )
    val primary = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        latestOnSelect?.invoke()
                        val paddingPx = 8.dp.toPx()
                        val plotWidth = size.width - paddingPx * 2
                        val plotHeight = size.height - paddingPx * 2
                        fun toPoint(position: Offset): Offset {
                            val x = ((position.x - paddingPx) / plotWidth).coerceIn(0f, 1f)
                            val y = (1f - (position.y - paddingPx) / plotHeight).coerceIn(0f, 1f)
                            return Offset(x, y)
                        }
                        fun toScreen(point: CurvePoint): Offset =
                            Offset(
                                paddingPx + point.x * plotWidth,
                                paddingPx + (1f - point.y) * plotHeight
                            )
                        val touchPx = 32.dp.toPx()
                        val current = pointsState.value
                        val tap = toPoint(down.position)
                        val nearestIndex = current.indices.minByOrNull { index ->
                            (toScreen(current[index]) - down.position).getDistance()
                        }
                        val nearestDistance = nearestIndex?.let { index ->
                            (toScreen(current[index]) - down.position).getDistance()
                        } ?: Float.MAX_VALUE
                        val dragIndex: Int
                        if (nearestIndex != null && nearestDistance <= touchPx) {
                            dragIndex = nearestIndex
                        } else {
                            val tapX = tap.x.coerceIn(0.02f, 0.98f)
                            val insertAt = current.indexOfFirst { it.x > tapX }
                                .takeIf { it >= 0 } ?: current.size
                            val created = current.toMutableList().also {
                                it.add(insertAt, CurvePoint(tapX, tap.y))
                            }
                            dragIndex = insertAt
                            pointsState.value = created
                            latestOnDraft(
                                latestRecipe.copy(curve = latestRecipe.curve.copy(master = created))
                            )
                        }
                        draggingIndexState.value = dragIndex
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var lastInside = tap
                        var outside = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val position = change.position
                            val isOutside = position.x < 0f || position.x > size.width ||
                                position.y < 0f || position.y > size.height
                            if (!change.pressed) {
                                outside = isOutside
                                break
                            }
                            change.consume()
                            if (isOutside) {
                                outside = true
                            } else {
                                outside = false
                                lastInside = toPoint(position)
                                val list = pointsState.value.toMutableList()
                                if (dragIndex > list.lastIndex) break
                                val moved = when (dragIndex) {
                                    0 -> CurvePoint(0f, lastInside.y.coerceIn(0f, 1f))
                                    list.lastIndex -> CurvePoint(1f, lastInside.y.coerceIn(0f, 1f))
                                    else -> CurvePoint(
                                        lastInside.x.coerceIn(
                                            list[dragIndex - 1].x + 0.01f,
                                            list[dragIndex + 1].x - 0.01f
                                        ),
                                        lastInside.y.coerceIn(0f, 1f)
                                    )
                                }
                                if (moved != list[dragIndex]) {
                                    list[dragIndex] = moved
                                    pointsState.value = list
                                    latestOnDraft(
                                        latestRecipe.copy(curve = latestRecipe.curve.copy(master = list))
                                    )
                                }
                            }
                        }
                        val finalList = pointsState.value.toMutableList()
                        var snapped = false
                        if (dragIndex <= finalList.lastIndex) {
                            val interior = dragIndex > 0 && dragIndex < finalList.lastIndex
                            if (outside && interior && finalList.size > 2) {
                                finalList.removeAt(dragIndex)
                            } else {
                                val velocity = tracker.calculateVelocity()
                                val projectedX = finalList[dragIndex].x + velocity.x * 0.15f / plotWidth
                                val projectedY = finalList[dragIndex].y - velocity.y * 0.15f / plotHeight
                                val gridLines = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
                                fun snap(value: Float): Float {
                                    val near = gridLines.minByOrNull { line ->
                                        val d = line - value
                                        if (d < 0f) -d else d
                                    } ?: return value
                                    val d = near - value
                                    return if (d < 0.05f && d > -0.05f) near else value
                                }
                                val snappedX = snap(projectedX)
                                val snappedY = snap(projectedY)
                                val clampedX = when (dragIndex) {
                                    0 -> 0f
                                    finalList.lastIndex -> 1f
                                    else -> snappedX.coerceIn(
                                        finalList[dragIndex - 1].x + 0.01f,
                                        finalList[dragIndex + 1].x - 0.01f
                                    )
                                }
                                val snappedPoint = CurvePoint(clampedX, snappedY.coerceIn(0f, 1f))
                                if (snappedPoint != finalList[dragIndex]) {
                                    finalList[dragIndex] = snappedPoint
                                    snapped = true
                                }
                            }
                        }
                        pointsState.value = finalList
                        draggingIndexState.value = null
                        latestOnDraft(
                            latestRecipe.copy(curve = latestRecipe.curve.copy(master = finalList))
                        )
                        latestOnCommit()
                        if (snapped) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
        ) {
            val padding = 8.dp.toPx()
            val plotWidth = size.width - padding * 2
            val plotHeight = size.height - padding * 2
            // Grade a cada 0.25 + diagonal.
            for (step in 1..3) {
                val fraction = step * 0.25f
                drawLine(
                    color = gridColor.copy(alpha = 0.25f),
                    start = Offset(padding + fraction * plotWidth, padding),
                    end = Offset(padding + fraction * plotWidth, size.height - padding),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = gridColor.copy(alpha = 0.25f),
                    start = Offset(padding, size.height - padding - fraction * plotHeight),
                    end = Offset(size.width - padding, size.height - padding - fraction * plotHeight),
                    strokeWidth = 1.dp.toPx()
                )
            }
            drawLine(
                color = gridColor.copy(alpha = 0.4f),
                start = Offset(padding, size.height - padding),
                end = Offset(size.width - padding, padding),
                strokeWidth = 1.dp.toPx()
            )
            val path = Path()
            lut.forEachIndexed { index, value ->
                val x = padding + (index.toFloat() / (lut.size - 1)) * plotWidth
                val y = size.height - padding - value * plotHeight
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = primary,
                style = Stroke(width = 2.dp.toPx())
            )
            val draggingIndex = draggingIndexState.value
            points.forEachIndexed { index, point ->
                val center = Offset(
                    padding + point.x * plotWidth,
                    size.height - padding - point.y * plotHeight
                )
                val radius = if (index == draggingIndex) 9.dp.toPx() else 7.dp.toPx()
                drawCircle(
                    color = if (index == draggingIndex) primary else Color.White,
                    radius = radius,
                    center = center
                )
                drawCircle(
                    color = primary,
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            curveChips.forEach { (name, points) ->
                FilterChip(
                    selected = selectedName == name,
                    onClick = {
                        latestOnSelect?.invoke()
                        onDraft(recipe.copy(curve = recipe.curve.copy(master = points)))
                        onCommit()
                    },
                    label = { Text(name) }
                )
            }
        }
    }
}

/** Resumo compacto de um canal HSL: só os componentes diferentes de zero. */
internal fun formatHslSummary(channel: HslChannel): String {
    val parts = buildList {
        if (channel.hue != 0f) add("M ${formatSigned(channel.hue)}")
        if (channel.saturation != 0f) add("S ${formatSigned(channel.saturation)}")
        if (channel.luminance != 0f) add("L ${formatSigned(channel.luminance)}")
    }
    return parts.joinToString(" · ")
}

/**
 * Cores dos pontos de canal HSL. São dados (a identidade de cada cor),
 * não cores de tema — um ponto vermelho precisa ser vermelho.
 */
private val HslDotColors: List<Color> = listOf(
    Color(0xFFF44336),
    Color(0xFFFF9800),
    Color(0xFFFFEB3B),
    Color(0xFF4CAF50),
    Color(0xFF00BCD4),
    Color(0xFF2196F3),
    Color(0xFF9C27B0),
    Color(0xFFE91E63)
)

/**
 * HSL por cor (v3): fileira de pontos de 48dp (um por canal) +
 * chips Matiz/Saturação/Luminância + UM slider fino do atributo
 * selecionado. Arrastar o dedo na horizontal sobre a fileira troca
 * de canal sem soltar (só canais livres — os Pro travados são
 * ignorados no arrastar); o toque simples num canal Pro travado
 * abre o paywall. Os 4 primeiros canais são grátis; os outros 4
 * ficam com a cor cheia e o selo ★ (regra em [ProPolicy]).
 */
@Composable
internal fun HslSection(
    recipe: Recipe,
    isPro: Boolean,
    selectedChannel: Int,
    onChannelSelect: (Int) -> Unit,
    selectedAttr: String,
    onAttrSelect: (String) -> Unit,
    onDraft: (Recipe) -> Unit,
    onCommit: () -> Unit,
    onRequestPaywall: () -> Unit,
    onSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val channels = HslChannels.normalize(recipe.hsl)
    val channel = channels[selectedChannel]
    fun updateChannel(index: Int, updated: HslChannel): Recipe {
        val list = channels.toMutableList()
        list[index] = updated
        return recipe.copy(hsl = list)
    }
    val latestChannel by rememberUpdatedState(selectedChannel)
    val latestOnChannelSelect by rememberUpdatedState(onChannelSelect)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(isPro) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var horizontal = false
                        val slopChange = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            horizontal = abs(dx) > abs(dy)
                            if (horizontal) {
                                val index = ((change.position.x / size.width) * 8)
                                    .toInt().coerceIn(0, 7)
                                if (index != latestChannel &&
                                    ProPolicy.hslChannelUnlocked(index, isPro)
                                ) {
                                    latestOnChannelSelect(index)
                                }
                            }
                        }
                        if (slopChange == null || !horizontal) return@awaitEachGesture
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            val index = ((change.position.x / size.width) * 8)
                                .toInt().coerceIn(0, 7)
                            if (index != latestChannel &&
                                ProPolicy.hslChannelUnlocked(index, isPro)
                            ) {
                                latestOnChannelSelect(index)
                            }
                            change.consume()
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            channels.indices.forEach { index ->
                val locked = !ProPolicy.hslChannelUnlocked(index, isPro)
                val isSelected = index == selectedChannel
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.TopEnd,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(HslDotColors[index])
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.primary,
                                        CircleShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                if (locked) {
                                    onRequestPaywall()
                                } else {
                                    onChannelSelect(index)
                                }
                            }
                    ) {
                        if (locked) {
                            ProSealBadge(
                                modifier = Modifier.offset(x = 4.dp, y = (-4).dp),
                                contentDescription = stringResource(R.string.editor_pro_channel)
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                LumeSpacing.xs,
                Alignment.CenterHorizontally
            )
        ) {
            listOf(
                "hue" to stringResource(R.string.editor_hue),
                "saturation" to stringResource(R.string.editor_saturation),
                "luminance" to stringResource(R.string.editor_luminance)
            ).forEach { (id, label) ->
                FilterChip(
                    selected = selectedAttr == id,
                    onClick = { onAttrSelect(id) },
                    label = { Text(label) }
                )
            }
        }
        val attrLabel: String
        val attrValue: Float
        val attrUpdate: (Float) -> Recipe
        when (selectedAttr) {
            "saturation" -> {
                attrLabel = stringResource(R.string.editor_saturation)
                attrValue = channel.saturation
                attrUpdate = { updateChannel(selectedChannel, channel.copy(saturation = it)) }
            }
            "luminance" -> {
                attrLabel = stringResource(R.string.editor_luminance)
                attrValue = channel.luminance
                attrUpdate = { updateChannel(selectedChannel, channel.copy(luminance = it)) }
            }
            else -> {
                attrLabel = stringResource(R.string.editor_hue)
                attrValue = channel.hue
                attrUpdate = { updateChannel(selectedChannel, channel.copy(hue = it)) }
            }
        }
        SlimSliderRow(
            caption = "${HslChannels.NAMES[selectedChannel]} · $attrLabel",
            value = attrValue,
            valueRange = -100f..100f,
            onValueChange = { onDraft(attrUpdate(it)) },
            onValueChangeFinished = onCommit,
            formatValue = ::formatSigned,
            onSelect = onSelect
        )
    }
}

/**
 * Ferramenta Mistura (0.14.0; cartão grande desde 0.15.6): dupla
 * exposição — uma segunda foto sobre a primeira, com 8 modos e
 * opacidade. Recurso Pro: no plano grátis tudo fica visível com o
 * selo ★ e o toque abre o paywall (o gesto do Lightroom). A segunda
 * foto vive só na sessão: o rascunho guarda o modo e a opacidade,
 * não a foto. Cada modo mostra a mistura de verdade numa miniatura
 * ao vivo; sem a segunda foto, os modos ficam desativados.
 */
@Composable
private fun rememberBlendThumb(
    source: ImageBitmap?,
    blend: ImageBitmap?,
    modeId: String
): ImageBitmap? {
    var thumb by remember(source, blend, modeId) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(source, blend, modeId) {
        thumb = null
        val src = source?.asAndroidBitmap() ?: return@LaunchedEffect
        val blendBitmap = blend?.asAndroidBitmap() ?: return@LaunchedEffect
        val rendered = withContext(Dispatchers.Default) {
            GlEngine.render(
                src,
                Recipe(blendMode = modeId, blendOpacity = 1f),
                null,
                blendBitmap = blendBitmap
            )
        }
        val base = rendered ?: src
        val scaled = downscaleThumb(base, 144)
        if (rendered != null && scaled !== rendered) {
            rendered.recycle()
        }
        thumb = scaled.asImageBitmap()
    }
    return thumb
}

/** Rótulo do tipo de fundo (painel e histórico). */
@Composable
private fun backgroundKindLabel(kind: BackgroundKind): String =
    stringResource(
        when (kind) {
            BackgroundKind.TRANSPARENT ->
                R.string.editor_background_transparent
            BackgroundKind.WHITE -> R.string.editor_background_white
            BackgroundKind.BLACK -> R.string.editor_background_black
            BackgroundKind.COLOR -> R.string.editor_background_color
            BackgroundKind.BLUR -> R.string.editor_background_blur
        }
    )

/**
 * Painel do Remover fundo (preview aprovado): fundos trocando ao
 * tocar (transparente xadrez, branco, preto, cor com amostras,
 * desfocado), slider Suavizar borda e selo Pro com os usos de
 * prova restantes. Sem texto explicativo: só rótulos e estados
 * (recortando, baixando o modelo, nenhum assunto, falhou) com
 * tentar de novo. Trancado (sem Pro e sem prova) o toque abre o
 * paywall, no padrão das outras ferramentas Pro.
 */
@Composable
internal fun BackgroundPanel(
    settings: BackgroundRemoval,
    status: BackgroundToolStatus,
    isPro: Boolean,
    trialRemaining: Int,
    onSettingsChange: (BackgroundRemoval, Boolean) -> Unit,
    onFeatherFinished: () -> Unit,
    onRetry: () -> Unit,
    onRequestPaywall: () -> Unit,
    onOpenRetouch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val locked = !isPro && trialRemaining <= 0 && !settings.applied
    val options = listOf(
        BackgroundKind.TRANSPARENT to stringResource(
            R.string.editor_background_transparent
        ),
        BackgroundKind.WHITE to stringResource(R.string.editor_background_white),
        BackgroundKind.BLACK to stringResource(R.string.editor_background_black),
        BackgroundKind.COLOR to stringResource(R.string.editor_background_color),
        BackgroundKind.BLUR to stringResource(R.string.editor_background_blur)
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md)
            .testTag("background_panel"),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            Icon(
                imageVector = SolarizeIcons.ProSparkle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isPro) {
                    stringResource(R.string.paywall_table_header_pro)
                } else if (trialRemaining == 1) {
                    stringResource(R.string.editor_background_trial_one)
                } else {
                    stringResource(
                        R.string.editor_background_trial,
                        trialRemaining
                    )
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("background_trial_seal")
            )
            if (settings.applied) {
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        onSettingsChange(
                            settings.copy(applied = false),
                            true
                        )
                    },
                    modifier = Modifier.testTag("background_remove_effect")
                ) {
                    Text(stringResource(R.string.editor_background_remove_effect))
                }
            }
        }
        when (status) {
            BackgroundToolStatus.WORKING -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
                modifier = Modifier.testTag("background_working")
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(R.string.editor_background_working),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BackgroundToolStatus.DOWNLOADING_MODEL,
            BackgroundToolStatus.NO_SUBJECT,
            BackgroundToolStatus.FAILED -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("background_status_message")
            ) {
                Text(
                    text = stringResource(
                        when (status) {
                            BackgroundToolStatus.DOWNLOADING_MODEL ->
                                R.string.editor_background_downloading
                            BackgroundToolStatus.NO_SUBJECT ->
                                R.string.editor_background_no_subject
                            else -> R.string.editor_background_failed
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("background_retry")
                ) {
                    Text(stringResource(R.string.editor_background_retry))
                }
            }
            else -> Unit
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            options.forEach { (kind, label) ->
                val selected = settings.applied && settings.kind == kind
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (locked) {
                                onRequestPaywall()
                            } else {
                                onSettingsChange(
                                    settings.copy(applied = true, kind = kind),
                                    true
                                )
                            }
                        }
                        .semantics { this.selected = selected }
                        .testTag("background_option_${kind.name}")
                        .padding(vertical = LumeSpacing.xxs)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(12.dp)
                                    )
                                } else {
                                    Modifier.border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(12.dp)
                                    )
                                }
                            )
                    ) {
                        BackgroundOptionThumb(kind, settings.colorArgb)
                        if (locked) {
                            ProSealBadge(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                            )
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (settings.applied && settings.kind == BackgroundKind.COLOR) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
            ) {
                BACKGROUND_COLOR_SAMPLES.forEach { argb ->
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .then(
                                if (settings.colorArgb == argb) {
                                    Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.primary,
                                        CircleShape
                                    )
                                } else {
                                    Modifier.border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        CircleShape
                                    )
                                }
                            )
                            .clickable {
                                onSettingsChange(
                                    settings.copy(colorArgb = argb),
                                    true
                                )
                            }
                            .semantics {
                                selected = settings.colorArgb == argb
                            }
                            .testTag(
                                "background_color_" +
                                    argb.toUInt().toString(16)
                            )
                    )
                }
            }
        }
        SlimSliderRow(
            caption = stringResource(R.string.editor_background_feather),
            value = settings.feather,
            valueRange = 0f..100f,
            onValueChange = { value ->
                onSettingsChange(settings.copy(feather = value), false)
            },
            onValueChangeFinished = onFeatherFinished,
            formatValue = { "${it.roundToInt()}" },
            enabled = settings.applied && !locked,
            defaultValue = BackgroundRemoval.DEFAULT_FEATHER,
            onDoubleTap = {
                onSettingsChange(
                    settings.copy(
                        feather = BackgroundRemoval.DEFAULT_FEATHER
                    ),
                    true
                )
            }
        )
        // Retoque do recorte (borracha): só com o fundo aplicado
        // e a máscara pronta — sem recorte não há o que retocar.
        if (settings.applied && !locked &&
            status == BackgroundToolStatus.READY
        ) {
            TextButton(
                onClick = onOpenRetouch,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("background_open_retouch")
            ) {
                Text(
                    text = stringResource(
                        R.string.editor_retouch_open
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Amostras de cor do fundo (sem âmbar/amarelo, regra do Renner). */
private val BACKGROUND_COLOR_SAMPLES: List<Int> = listOf(
    0xFFFF6A1A.toInt(),
    0xFFE5484D.toInt(),
    0xFFE04FD0.toInt(),
    0xFF7C5CFF.toInt(),
    0xFF3F7DFF.toInt(),
    0xFF2FBF71.toInt(),
    0xFF8B8B94.toInt()
)

/** Miniatura de cada fundo: xadrez, sólidos, cor escolhida, degradê desfocado. */
@Composable
private fun BackgroundOptionThumb(kind: BackgroundKind, colorArgb: Int) {
    when (kind) {
        BackgroundKind.TRANSPARENT -> Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = size.minDimension / 6f
            val dark = Color(0xFF3A3A40)
            val light = Color(0xFFC9C9CF)
            var row = 0
            var y = 0f
            while (y < size.height) {
                var col = 0
                var x = 0f
                while (x < size.width) {
                    drawRect(
                        color = if ((row + col) % 2 == 0) dark else light,
                        topLeft = Offset(x, y),
                        size = Size(cell, cell)
                    )
                    x += cell
                    col++
                }
                y += cell
                row++
            }
        }
        BackgroundKind.WHITE -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
        )
        BackgroundKind.BLACK -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        )
        BackgroundKind.COLOR -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(colorArgb))
        )
        BackgroundKind.BLUR -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF5B7FA6),
                            Color(0xFF9DB4C8),
                            Color(0xFF4A5A48)
                        )
                    )
                )
        )
    }
}

@Composable
internal fun BlendPanel(
    recipe: Recipe,
    isPro: Boolean,
    hasBlendPhoto: Boolean,
    onPickBlendPhoto: () -> Unit,
    onClearBlendPhoto: () -> Unit,
    onApplyBlendMode: (String?) -> Unit,
    onBlendOpacityChange: (Float) -> Unit,
    onBlendOpacityFinished: () -> Unit,
    onRequestPaywall: () -> Unit,
    preview: ImageBitmap? = null,
    blendPreview: ImageBitmap? = null,
    modifier: Modifier = Modifier
) {
    val locked = !ProPolicy.isUnlocked(Feature.BLEND_MODES, isPro)
    val pulseScale = remember { Animatable(1f) }
    if (!hasBlendPhoto) {
        LaunchedEffect(Unit) {
            pulseScale.animateTo(1.05f, animationSpec = tween(durationMillis = 300))
            pulseScale.animateTo(1f, animationSpec = tween(durationMillis = 300))
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        Text(
            text = stringResource(R.string.editor_blend_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // Cartão da segunda foto: o conteúdo é o botão. Sem foto,
        // pulsa uma vez ao abrir para apontar o próximo passo.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .graphicsLayer {
                    scaleX = pulseScale.value
                    scaleY = pulseScale.value
                }
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { if (locked) onRequestPaywall() else onPickBlendPhoto() }
        ) {
            if (blendPreview != null) {
                Image(
                    bitmap = blendPreview,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = stringResource(R.string.editor_blend_change_photo),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (locked) {
                        Icon(
                            imageVector = SolarizeIcons.ProSparkle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.editor_blend_choose_photo),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
        if (hasBlendPhoto) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onClearBlendPhoto) {
                    Text(stringResource(R.string.common_remove))
                }
            }
        }
        // Modos: cada um mostra a mistura de verdade numa miniatura
        // ao vivo; sem a segunda foto, ficam desativados — nunca um
        // toque morto.
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            item {
                LutThumbSquare(
                    label = stringResource(R.string.editor_blend_none),
                    selected = recipe.blendMode == null,
                    enabled = hasBlendPhoto,
                    onClick = { onApplyBlendMode(null) }
                ) {
                    if (preview != null) {
                        Image(
                            bitmap = preview,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            items(items = BlendMode.entries, key = { it.id }) { mode ->
                val thumb = rememberBlendThumb(preview, blendPreview, mode.id)
                LutThumbSquare(
                    label = mode.label,
                    selected = recipe.blendMode == mode.id,
                    sealed = locked,
                    enabled = hasBlendPhoto,
                    onClick = {
                        if (locked) {
                            onRequestPaywall()
                        } else {
                            onApplyBlendMode(mode.id)
                        }
                    }
                ) {
                    val shown = thumb ?: preview
                    if (shown != null) {
                        Image(
                            bitmap = shown,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
        // Opacidade sempre visível; desativada sem modo aplicado.
        SlimSliderRow(
            caption = stringResource(R.string.editor_opacity),
            value = if (recipe.blendMode != null) recipe.blendOpacity * 100f else 100f,
            valueRange = 0f..100f,
            onValueChange = { onBlendOpacityChange(it / 100f) },
            onValueChangeFinished = onBlendOpacityFinished,
            formatValue = { "${it.roundToInt()}%" },
            enabled = recipe.blendMode != null,
            defaultValue = 100f,
            onDoubleTap = {
                onBlendOpacityChange(1f)
                onBlendOpacityFinished()
            }
        )
        if (!hasBlendPhoto) {
            Text(
                text = stringResource(R.string.editor_blend_no_photo_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Uma linha do Histórico: a linha inteira é o botão (toque limpa o
 * passo) e deslizar para o lado remove o passo. O deslize só consome
 * o movimento predominantemente horizontal, para não bloquear o
 * scroll vertical da lista; na soltura, a projeção (velocidade *
 * 150ms) decide: passou de 35% da largura, a linha sai com mola e
 * o passo é limpo; senão, volta a 0 com mola.
 */
@Composable
private fun HistoryStepRow(
    label: String,
    value: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    var rowWidthPx by remember { mutableIntStateOf(0) }
    val latestOnClear by rememberUpdatedState(onClear)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width }
            .offset { IntOffset(offset.value.x.roundToInt(), 0) }
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable { latestOnClear() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var horizontal = false
                    val slopChange = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        horizontal = abs(dx) > abs(dy)
                        if (horizontal) change.consume()
                    }
                    if (slopChange == null || !horizontal) return@awaitEachGesture
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        tracker.addPosition(change.uptimeMillis, change.position)
                        change.consume()
                        scope.launch {
                            offset.snapTo(Offset(change.position.x - down.position.x, 0f))
                        }
                    }
                    val velocity = tracker.calculateVelocity().x
                    val projected = offset.value.x + velocity * 0.15f
                    val threshold = rowWidthPx * 0.35f
                    if (rowWidthPx > 0 && abs(projected) > threshold) {
                        val target = if (projected > 0f) {
                            rowWidthPx.toFloat()
                        } else {
                            -rowWidthPx.toFloat()
                        }
                        scope.launch {
                            offset.animateTo(Offset(target, 0f), animationSpec = spring())
                            latestOnClear()
                        }
                    } else {
                        scope.launch { offset.animateTo(Offset.Zero, animationSpec = spring()) }
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Pilha de edição: cada ajuste ativo vira uma linha removível.
 * Remover uma linha zera só aquele campo (com desfazer). O preset
 * aplicado aparece como o primeiro passo e volta à base anterior.
 */
@Composable
internal fun HistoryPanel(
    recipe: Recipe,
    geometry: Geometry,
    photoWidth: Int,
    photoHeight: Int,
    appliedPresetName: String?,
    presetIntensity: Float,
    onClearField: (Recipe) -> Unit,
    onClearPreset: () -> Unit,
    onClearGeometry: () -> Unit,
    onCopyEdit: () -> Unit,
    onReset: () -> Unit,
    lutDisplayName: String? = null,
    modifier: Modifier = Modifier
) {
    val steps = buildList {
        if (appliedPresetName != null) {
            add(
                Triple(
                    stringResource(R.string.editor_history_preset, appliedPresetName),
                    "${(presetIntensity * 100f).roundToInt()}%",
                    null as Recipe?
                )
            )
        }
        if (recipe.lutId != null) {
            add(
                Triple(
                    stringResource(R.string.editor_history_lut, lutDisplayName ?: "LUT"),
                    "${(recipe.lutIntensity * 100f).roundToInt()}%",
                    recipe.copy(lutId = null, lutIntensity = 0f)
                )
            )
        }
        if (recipe.levelsBlack != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_history_levels_black),
                    "${recipe.levelsBlack.roundToInt()}%",
                    recipe.copy(levelsBlack = 0f)
                )
            )
        }
        if (recipe.levelsMid != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_history_levels_mid),
                    formatSigned(recipe.levelsMid),
                    recipe.copy(levelsMid = 0f)
                )
            )
        }
        if (recipe.levelsWhite != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_history_levels_white),
                    "${recipe.levelsWhite.roundToInt()}%",
                    recipe.copy(levelsWhite = 0f)
                )
            )
        }
        if (recipe.cbShadows != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_history_balance_shadows),
                    formatSigned(recipe.cbShadows),
                    recipe.copy(cbShadows = 0f)
                )
            )
        }
        if (recipe.cbMidtones != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_history_balance_midtones),
                    formatSigned(recipe.cbMidtones),
                    recipe.copy(cbMidtones = 0f)
                )
            )
        }
        if (recipe.cbHighlights != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_history_balance_highlights),
                    formatSigned(recipe.cbHighlights),
                    recipe.copy(cbHighlights = 0f)
                )
            )
        }
        if (recipe.haze != 0f) {
            add(Triple(stringResource(R.string.editor_haze), formatSigned(recipe.haze), recipe.copy(haze = 0f)))
        }
        if (recipe.gamma != 0f) {
            add(Triple(stringResource(R.string.editor_gamma), formatSigned(recipe.gamma), recipe.copy(gamma = 0f)))
        }
        if (recipe.hueShift != 0f) {
            add(Triple(stringResource(R.string.editor_hue_shift), formatSigned(recipe.hueShift), recipe.copy(hueShift = 0f)))
        }
        if (recipe.rgbR != 0f) {
            add(Triple(stringResource(R.string.editor_history_rgb_red), formatSigned(recipe.rgbR), recipe.copy(rgbR = 0f)))
        }
        if (recipe.rgbG != 0f) {
            add(Triple(stringResource(R.string.editor_history_rgb_green), formatSigned(recipe.rgbG), recipe.copy(rgbG = 0f)))
        }
        if (recipe.rgbB != 0f) {
            add(Triple(stringResource(R.string.editor_history_rgb_blue), formatSigned(recipe.rgbB), recipe.copy(rgbB = 0f)))
        }
        if (recipe.sharpness != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_sharpness),
                    "${recipe.sharpness.roundToInt()}%",
                    recipe.copy(sharpness = 0f)
                )
            )
        }
        if (recipe.noiseReduction != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_noise_reduction),
                    "${recipe.noiseReduction.roundToInt()}%",
                    recipe.copy(noiseReduction = 0f)
                )
            )
        }
        if (recipe.blur != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_blur),
                    "${recipe.blur.roundToInt()}%",
                    recipe.copy(blur = 0f)
                )
            )
        }
        if (recipe.smoothSkin != 0f) {
            add(
                Triple(
                    stringResource(R.string.editor_smooth_skin),
                    "${recipe.smoothSkin.roundToInt()}%",
                    recipe.copy(smoothSkin = 0f)
                )
            )
        }
        if (recipe.artisticEffect != null) {
            val effect = ArtisticEffect.fromId(recipe.artisticEffect)
            add(
                Triple(
                    stringResource(R.string.editor_history_effect, effect?.label ?: stringResource(R.string.editor_group_effect)),
                    "${(recipe.artisticIntensity * 100f).roundToInt()}%",
                    recipe.copy(artisticEffect = null, artisticIntensity = 1f)
                )
            )
        }
        if (recipe.blendMode != null) {
            val mode = BlendMode.fromId(recipe.blendMode)
            add(
                Triple(
                    stringResource(R.string.editor_history_blend, mode?.label ?: stringResource(R.string.editor_tool_blend)),
                    "${(recipe.blendOpacity * 100f).roundToInt()}%",
                    recipe.copy(blendMode = null, blendOpacity = 1f)
                )
            )
        }
        if (recipe.background.applied) {
            add(
                Triple(
                    stringResource(
                        R.string.editor_background_history,
                        backgroundKindLabel(recipe.background.kind)
                    ),
                    "${recipe.background.feather.roundToInt()}",
                    recipe.copy(background = BackgroundRemoval.IDENTITY)
                )
            )
        }
        if (recipe.background.retouch.isNotEmpty()) {
            add(
                Triple(
                    stringResource(
                        R.string.editor_retouch_history,
                        recipe.background.retouch.size
                    ),
                    "${recipe.background.retouch.size}",
                    recipe.copy(
                        background = recipe.background.copy(
                            retouch = emptyList()
                        )
                    )
                )
            )
        }
        if (recipe.exposure != 0f) {
            add(Triple(stringResource(R.string.editor_exposure), formatExposure(recipe.exposure), recipe.copy(exposure = 0f)))
        }
        if (recipe.contrast != 0f) {
            add(Triple(stringResource(R.string.editor_contrast), formatSigned(recipe.contrast), recipe.copy(contrast = 0f)))
        }
        if (recipe.highlights != 0f) {
            add(Triple(stringResource(R.string.editor_highlights), formatSigned(recipe.highlights), recipe.copy(highlights = 0f)))
        }
        if (recipe.shadows != 0f) {
            add(Triple(stringResource(R.string.editor_shadows), formatSigned(recipe.shadows), recipe.copy(shadows = 0f)))
        }
        if (recipe.whites != 0f) {
            add(Triple(stringResource(R.string.editor_whites), formatSigned(recipe.whites), recipe.copy(whites = 0f)))
        }
        if (recipe.blacks != 0f) {
            add(Triple(stringResource(R.string.editor_blacks), formatSigned(recipe.blacks), recipe.copy(blacks = 0f)))
        }
        if (recipe.temperature != 0f) {
            add(Triple(stringResource(R.string.editor_temperature), formatSigned(recipe.temperature), recipe.copy(temperature = 0f)))
        }
        if (recipe.tint != 0f) {
            add(Triple(stringResource(R.string.editor_hue), formatSigned(recipe.tint), recipe.copy(tint = 0f)))
        }
        if (recipe.vibrance != 0f) {
            add(Triple(stringResource(R.string.editor_vibrance), formatSigned(recipe.vibrance), recipe.copy(vibrance = 0f)))
        }
        if (recipe.saturation != 0f) {
            add(Triple(stringResource(R.string.editor_saturation), formatSigned(recipe.saturation), recipe.copy(saturation = 0f)))
        }
        if (recipe.clarity != 0f) {
            add(Triple(stringResource(R.string.editor_clarity), formatSigned(recipe.clarity), recipe.copy(clarity = 0f)))
        }
        if (recipe.vignette != 0f) {
            add(Triple(stringResource(R.string.editor_vignette), formatSigned(recipe.vignette), recipe.copy(vignette = 0f)))
        }
        if (recipe.grain != 0f) {
            add(Triple(stringResource(R.string.editor_grain), formatSigned(recipe.grain), recipe.copy(grain = 0f)))
        }
        if (recipe.fade != 0f) {
            add(Triple(stringResource(R.string.editor_fade), formatSigned(recipe.fade), recipe.copy(fade = 0f)))
        }
        if (!recipe.curve.isEffectiveIdentity()) {
            val curveName = ToneCurve.presetNameFor(recipe.curve.master) ?: stringResource(R.string.editor_curve_custom)
            add(Triple(stringResource(R.string.editor_tone_curve), curveName, recipe.copy(curve = ToneCurve())))
        }
        HslChannels.normalize(recipe.hsl).forEachIndexed { index, channel ->
            if (!channel.isIdentity()) {
                val clearedHsl = HslChannels.normalize(recipe.hsl).toMutableList()
                clearedHsl[index] = HslChannel()
                add(
                    Triple(
                        stringResource(R.string.editor_history_hsl, HslChannels.NAMES[index]),
                        formatHslSummary(channel),
                        recipe.copy(hsl = clearedHsl)
                    )
                )
            }
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        val hasGeometry = !geometry.isIdentity()
        // "Limpar tudo" no topo, alinhado à direita, só com passos:
        // segurar 500ms confirma (o gesto destrutivo custa mais que
        // o toque); sem passos, o toque confirma direto.
        if (steps.isNotEmpty() || hasGeometry) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = {},
                    modifier = Modifier.holdToConfirm(
                        durationMs = 1000L,
                        requireHold = steps.isNotEmpty(),
                        onConfirm = onReset
                    )
                ) {
                    Text(stringResource(R.string.editor_history_clear_all))
                }
            }
        }
        if (steps.isEmpty() && !hasGeometry) {
            Text(
                text = stringResource(R.string.editor_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            // A pilha rola por dentro, com teto: o painel não pode
            // crescer e roubar a foto quando há muitos passos.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
            ) {
            if (hasGeometry) {
                // O corte vive na foto já girada: o resumo usa as
                // dimensões giradas.
                val (rotatedWidth, rotatedHeight) = geometry.rotatedSize(
                    photoWidth, photoHeight
                )
                HistoryStepRow(
                    label = stringResource(R.string.editor_geometry),
                    value = geometry.summary(rotatedWidth, rotatedHeight),
                    onClear = onClearGeometry
                )
            }
            steps.forEach { (label, value, cleared) ->
                HistoryStepRow(
                    label = label,
                    value = value,
                    onClear = {
                        if (cleared == null) {
                            onClearPreset()
                        } else {
                            onClearField(cleared)
                        }
                    }
                )
            }
            }
            OutlinedButton(onClick = onCopyEdit) {
                Text(stringResource(R.string.editor_copy_edit))
            }
        }
    }
}

/**
 * Chips do painel Predefinições (11/12): Todas, Favoritos, Recentes,
 * uma chip por coleção (as categorias reais dos presets, incluindo a
 * dos presets do usuário), LUTs, Meus LUTs e Efeitos. Nada do painel
 * antigo some — só muda a organização: grade em vez de lista.
 */
sealed interface FilterTab {
    data object All : FilterTab
    data object Favorites : FilterTab
    data object Recents : FilterTab
    data object Luts : FilterTab
    data object MyLuts : FilterTab
    data object Effects : FilterTab
    data class Collection(val name: String) : FilterTab
}

@Composable
internal fun FilterPanel(
    presets: List<Preset>,
    preview: ImageBitmap?,
    appliedPresetName: String?,
    presetIntensity: Float,
    onApplyPreset: (Preset) -> Unit,
    onClearPreset: () -> Unit,
    onIntensityChange: (Float) -> Unit,
    onIntensityFinished: () -> Unit,
    onSavePresetClick: () -> Unit,
    onSharePresetClick: (Preset) -> Unit,
    onShuffleClick: () -> Unit,
    userLuts: List<UserLut> = emptyList(),
    selectedLutId: String? = null,
    lutIntensity: Float = 1f,
    onApplyLut: (String?) -> Unit = {},
    onLutIntensityChange: (Float) -> Unit = {},
    onLutIntensityFinished: () -> Unit = {},
    onImportLutClick: () -> Unit = {},
    onDeleteLut: (String) -> Unit = {},
    isPro: Boolean = false,
    selectedArtisticId: String? = null,
    artisticIntensity: Float = 1f,
    onApplyArtistic: (String?) -> Unit = {},
    onArtisticIntensityChange: (Float) -> Unit = {},
    onArtisticIntensityFinished: () -> Unit = {},
    onRequestPaywall: () -> Unit = {},
    initialTab: FilterTab = FilterTab.All,
    recentPresets: List<Preset> = emptyList(),
    favoritePresetIds: List<String> = emptyList(),
    onToggleFavorite: (String) -> Unit = {},
    onPeekPreset: (Preset, Boolean) -> Unit = { _, _ -> },
    onPeekLut: (String?, Boolean) -> Unit = { _, _ -> },
    scrollToPresetName: String? = null,
    shuffleNonce: Int = 0,
    modifier: Modifier = Modifier
) {
    val appliedPreset = presets.firstOrNull { it.name == appliedPresetName }
    var selectedTab by remember(presets) { mutableStateOf(initialTab) }
    val collections = remember(presets) { PresetCatalog.categories(presets) }
    val favoriteIds = remember(favoritePresetIds) { favoritePresetIds.toSet() }
    val visiblePresets = when (val tab = selectedTab) {
        is FilterTab.Collection -> PresetCatalog.inCategory(presets, tab.name)
        is FilterTab.Favorites -> PresetCatalog.favorites(presets, favoriteIds)
        is FilterTab.Recents -> recentPresets
        else -> presets
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        // Chips de categoria roláveis, fixos no topo: selecionada
        // laranja com texto escuro (secondaryContainer do tema).
        // Row (não LazyRow): são ~12 chips leves e todos compõem
        // sempre — chip fora da dobra existe na árvore.
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = LumeSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            FilterChip(
                selected = selectedTab == FilterTab.All,
                onClick = { selectedTab = FilterTab.All },
                label = { Text(stringResource(R.string.editor_filter_all)) },
                modifier = Modifier.testTag("preset_chip_all")
            )
            FilterChip(
                selected = selectedTab == FilterTab.Favorites,
                onClick = { selectedTab = FilterTab.Favorites },
                label = { Text(stringResource(R.string.editor_filter_favorites)) },
                modifier = Modifier.testTag("preset_chip_favorites")
            )
            if (recentPresets.isNotEmpty()) {
                FilterChip(
                    selected = selectedTab == FilterTab.Recents,
                    onClick = { selectedTab = FilterTab.Recents },
                    label = { Text(stringResource(R.string.common_recents)) },
                    modifier = Modifier.testTag("preset_chip_recents")
                )
            }
            collections.forEach { collection ->
                FilterChip(
                    selected = selectedTab == FilterTab.Collection(collection),
                    onClick = { selectedTab = FilterTab.Collection(collection) },
                    label = { Text(collection) },
                    modifier = Modifier.testTag("preset_chip_collection_$collection")
                )
            }
            FilterChip(
                selected = selectedTab == FilterTab.Luts,
                onClick = { selectedTab = FilterTab.Luts },
                label = { Text(stringResource(R.string.editor_filter_luts)) },
                modifier = Modifier.testTag("preset_chip_luts")
            )
            FilterChip(
                selected = selectedTab == FilterTab.MyLuts,
                onClick = { selectedTab = FilterTab.MyLuts },
                label = { Text(stringResource(R.string.editor_filter_my_luts)) },
                modifier = Modifier.testTag("preset_chip_my_luts")
            )
            FilterChip(
                selected = selectedTab == FilterTab.Effects,
                onClick = { selectedTab = FilterTab.Effects },
                label = { Text(stringResource(R.string.editor_filter_effects)) },
                modifier = Modifier.testTag("preset_chip_effects")
            )
        }
        when (selectedTab) {
            is FilterTab.Luts -> LutFilmstrip(
                preview = preview,
                selectedLutId = selectedLutId,
                onApplyLut = onApplyLut,
                onImportLutClick = onImportLutClick,
                onPeekLut = onPeekLut
            )
            is FilterTab.MyLuts -> MyLutFilmstrip(
                preview = preview,
                userLuts = userLuts,
                selectedLutId = selectedLutId,
                onApplyLut = onApplyLut,
                onImportLutClick = onImportLutClick,
                onDeleteLut = onDeleteLut,
                onPeekLut = onPeekLut
            )
            is FilterTab.Effects -> EffectsFilmstrip(
                preview = preview,
                isPro = isPro,
                selectedArtisticId = selectedArtisticId,
                onApplyArtistic = onApplyArtistic,
                onRequestPaywall = onRequestPaywall
            )
            else -> {
                if (selectedTab == FilterTab.Favorites && visiblePresets.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_no_favorites_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            horizontal = LumeSpacing.md,
                            vertical = LumeSpacing.md
                        )
                    )
                } else {
                    PresetGrid(
                        presets = visiblePresets,
                        preview = preview,
                        appliedPresetName = appliedPresetName,
                        favoriteIds = favoriteIds,
                        onApplyPreset = onApplyPreset,
                        onClearPreset = onClearPreset,
                        onToggleFavorite = onToggleFavorite,
                        onPeekPreset = onPeekPreset,
                        scrollToPresetName = scrollToPresetName,
                        shuffleNonce = shuffleNonce,
                        onShuffleOutsideTab = { selectedTab = FilterTab.All }
                    )
                }
            }
        }
        // Ações na própria linha, sempre no mesmo lugar: o QR fica
        // desativado (não some) sem preset aplicado.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LumeSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            OutlinedButton(
                onClick = onShuffleClick,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.editor_shuffle),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
            OutlinedButton(
                onClick = { appliedPreset?.let(onSharePresetClick) },
                enabled = appliedPreset != null,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.QrCode2,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "QR",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
            OutlinedButton(
                onClick = onSavePresetClick,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.common_save),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
        // Intensidade só aparece com o preset aplicado, fixa embaixo
        // da grade (preview aprovado): Original limpa e ela some;
        // ajuste manual aposenta o vínculo e ela some também.
        // Duplo toque volta a 100%.
        if (appliedPreset != null) {
            SlimSliderRow(
                caption = stringResource(R.string.common_intensity),
                value = presetIntensity * 100f,
                valueRange = 0f..100f,
                onValueChange = { onIntensityChange(it / 100f) },
                onValueChangeFinished = onIntensityFinished,
                formatValue = { "${it.roundToInt()}%" },
                defaultValue = 100f,
                onDoubleTap = {
                    onIntensityChange(1f)
                    onIntensityFinished()
                },
                modifier = Modifier.padding(horizontal = LumeSpacing.md)
            )
        }
        if (selectedLutId != null) {
            SlimSliderRow(
                caption = stringResource(R.string.editor_lut_intensity),
                value = lutIntensity * 100f,
                valueRange = 0f..100f,
                onValueChange = { onLutIntensityChange(it / 100f) },
                onValueChangeFinished = onLutIntensityFinished,
                formatValue = { "${it.roundToInt()}%" },
                defaultValue = 100f,
                onDoubleTap = {
                    onLutIntensityChange(1f)
                    onLutIntensityFinished()
                },
                modifier = Modifier.padding(horizontal = LumeSpacing.md)
            )
        }
        // Intensidade do efeito artístico (o Esboço não tem
        // intensidade — liga/desliga, sem slider).
        val selectedEffect = ArtisticEffect.fromId(selectedArtisticId)
        if (selectedEffect != null && selectedEffect.hasIntensity) {
            SlimSliderRow(
                caption = stringResource(R.string.editor_effect_intensity),
                value = artisticIntensity * 100f,
                valueRange = 0f..100f,
                onValueChange = { onArtisticIntensityChange(it / 100f) },
                onValueChangeFinished = onArtisticIntensityFinished,
                formatValue = { "${it.roundToInt()}%" },
                defaultValue = 100f,
                onDoubleTap = {
                    onArtisticIntensityChange(1f)
                    onArtisticIntensityFinished()
                },
                modifier = Modifier.padding(horizontal = LumeSpacing.md)
            )
        }
    }
}

/**
 * Grade de miniaturas vivas (11/12): 3 colunas, cada célula é a foto
 * aberta com a receita do preset aplicada pelo motor, nome embaixo.
 * A primeira célula é o Original. A grade rola dentro do painel;
 * chips e intensidade ficam fixos fora dela.
 */
@Composable
private fun PresetGrid(
    presets: List<Preset>,
    preview: ImageBitmap?,
    appliedPresetName: String?,
    favoriteIds: Set<String>,
    onApplyPreset: (Preset) -> Unit,
    onClearPreset: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPeekPreset: (Preset, Boolean) -> Unit,
    scrollToPresetName: String? = null,
    shuffleNonce: Int = 0,
    onShuffleOutsideTab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(scrollToPresetName, shuffleNonce) {
        val name = scrollToPresetName ?: return@LaunchedEffect
        val index = presets.indexOfFirst { it.name == name }
        if (index >= 0) {
            // +1: a célula Original ocupa a primeira posição.
            gridState.animateScrollToItem(index + 1)
        } else if (shuffleNonce > 0) {
            // O embaralhar sorteou um preset fora da categoria aberta:
            // volta pra Todas pra ele aparecer selecionado na grade.
            onShuffleOutsideTab()
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        contentPadding = PaddingValues(horizontal = LumeSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .testTag("preset_grid")
    ) {
        item(key = "original") {
            PresetCell(
                label = stringResource(R.string.editor_original),
                selected = appliedPresetName == null,
                favorite = null,
                onClick = onClearPreset,
                onPeek = null,
                onToggleFavorite = null,
                testTag = "preset_cell_original"
            ) {
                if (preview != null) {
                    Image(
                        bitmap = preview,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        items(items = presets, key = { it.id }) { preset ->
            val selected = preset.name == appliedPresetName
            PresetCell(
                label = preset.name,
                selected = selected,
                favorite = preset.id in favoriteIds,
                onClick = {
                    if (selected) onClearPreset() else onApplyPreset(preset)
                },
                onPeek = { peeking -> onPeekPreset(preset, peeking) },
                onToggleFavorite = { onToggleFavorite(preset.id) },
                favoriteTestTag = "preset_favorite_${preset.id}",
                testTag = "preset_cell_${preset.id}"
            ) {
                PresetCellThumb(preset = preset, preview = preview)
            }
        }
    }
}

/**
 * Uma célula da grade: miniatura quadrada + nome embaixo (1 linha,
 * encolhe com reticências sem quebrar a grade) + coração de favorito
 * no canto. Toque aplica (ou tira, se já aplicado); segurar espreita
 * o preset na foto grande; o coração favorita sem aplicar.
 */
@Composable
private fun PresetCell(
    label: String,
    selected: Boolean,
    favorite: Boolean?,
    onClick: () -> Unit,
    onPeek: ((Boolean) -> Unit)?,
    onToggleFavorite: (() -> Unit)?,
    testTag: String,
    favoriteTestTag: String? = null,
    modifier: Modifier = Modifier,
    thumbnail: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .then(holdPeekModifier(onClick, onPeek))
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .then(
                    if (selected) {
                        Modifier.border(
                            2.dp,
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(12.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            thumbnail()
            if (favorite != null && onToggleFavorite != null) {
                // Área de toque de 48dp no canto (o desenho é 20dp),
                // longe o bastante do toque que aplica o preset.
                Box(
                    contentAlignment = Alignment.TopEnd,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clickable(onClick = onToggleFavorite)
                        .then(
                            if (favoriteTestTag != null) {
                                Modifier.testTag(favoriteTestTag)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(26.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            imageVector = if (favorite) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Filled.FavoriteBorder
                            },
                            contentDescription = stringResource(
                                if (favorite) {
                                    R.string.editor_favorite_remove
                                } else {
                                    R.string.editor_favorite_add
                                },
                                label
                            ),
                            tint = if (favorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            // Nome do selecionado no laranja claro (texto pequeno
            // sobre escuro); a borda fica no laranja vivo.
            color = if (selected) {
                SolarizeColors.accentInk
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = LumeSpacing.xxs)
        )
    }
}

/** Miniatura da célula: o motor, ou a prévia com a matriz como reserva. */
@Composable
private fun PresetCellThumb(preset: Preset, preview: ImageBitmap?) {
    val engineThumb = rememberPresetThumb(preview, preset)
    val filter = remember(preset.recipe) {
        ColorFilter.colorMatrix(
            ColorMatrix(RecipeColorMatrix.values(preset.recipe))
        )
    }
    if (engineThumb != null) {
        Image(
            bitmap = engineThumb,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else if (preview != null) {
        Image(
            bitmap = preview,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = filter,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        PresetSwatch(
            preset = preset,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Cache das miniaturas vivas: (foto, preset, receita) -> bitmap
 * pequeno. Sem ele, cada célula que sai e volta na rolagem
 * renderizaria de novo no motor (thread GL única, disputando com o
 * render da foto grande). Limite de 64 miniaturas de ~160px — pouca
 * memória, e trocar de foto despeja as antigas pelo LRU. Bitmap
 * despejado NÃO é reciclado: pode estar desenhado numa célula em
 * voo; quem libera é o GC.
 */
private object PresetThumbCache {
    private val cache = android.util.LruCache<String, Bitmap>(64)
    private var smallSourceKey: Int? = null
    private var smallSource: Bitmap? = null

    fun get(key: String): Bitmap? = synchronized(cache) { cache.get(key) }

    fun put(key: String, bitmap: Bitmap) {
        synchronized(cache) { cache.put(key, bitmap) }
    }

    /** Cópia reduzida da foto (~288px) da qual as miniaturas renderizam. */
    fun smallSource(source: Bitmap): Bitmap = synchronized(cache) {
        val key = System.identityHashCode(source)
        val current = smallSource
        if (smallSourceKey == key && current != null && !current.isRecycled) {
            current
        } else {
            downscaleThumb(source, 288).also {
                smallSourceKey = key
                smallSource = it
            }
        }
    }
}

/**
 * Miniatura de um preset sobre a foto aberta, renderizada pelo motor
 * (a matriz antiga mentia: HSL, curva e efeito do preset não
 * apareciam nela), a partir de uma cópia reduzida da foto e com
 * cache por (foto, preset). Enquanto renderiza, a célula mostra a
 * foto com a matriz de reserva — nunca um cartão vazio nem trava a
 * rolagem. Sem foto aberta não há o que renderizar (null).
 */
@Composable
private fun rememberPresetThumb(source: ImageBitmap?, preset: Preset): ImageBitmap? {
    val context = LocalContext.current
    val cacheKey = remember(source, preset) {
        val src = source?.asAndroidBitmap() ?: return@remember null
        "${System.identityHashCode(src)}|${preset.id}|${preset.recipe.hashCode()}"
    }
    var thumb by remember(cacheKey) {
        mutableStateOf(cacheKey?.let { PresetThumbCache.get(it)?.asImageBitmap() })
    }
    LaunchedEffect(cacheKey) {
        val key = cacheKey ?: return@LaunchedEffect
        if (thumb != null) return@LaunchedEffect
        val src = source?.asAndroidBitmap() ?: return@LaunchedEffect
        val rendered = withContext(Dispatchers.Default) {
            val lutGrid = preset.recipe.lutId?.let { LutGrids.bitmapFor(context, it) }
            GlEngine.render(PresetThumbCache.smallSource(src), preset.recipe, lutGrid)
        }
        val base = rendered ?: PresetThumbCache.smallSource(src)
        val scaled = downscaleThumb(base, 160)
        if (rendered != null && scaled !== rendered) {
            rendered.recycle()
        }
        if (scaled !== base || rendered != null) {
            PresetThumbCache.put(key, scaled)
        }
        thumb = scaled.asImageBitmap()
    }
    return thumb
}

/** Tira da aba LUTs: "Sem LUT" + os 6 LUTs próprios do Lume. */
@Composable
private fun LutFilmstrip(
    preview: ImageBitmap?,
    selectedLutId: String?,
    onApplyLut: (String?) -> Unit,
    onImportLutClick: () -> Unit,
    onPeekLut: (String?, Boolean) -> Unit = { _, _ -> }
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = LumeSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
    ) {
        item {
            LutImportCard(onClick = onImportLutClick)
        }
        item {
            LutThumbSquare(
                label = stringResource(R.string.editor_no_lut),
                selected = selectedLutId == null,
                onClick = { onApplyLut(null) }
            ) {
                if (preview != null) {
                    Image(
                        bitmap = preview,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        bitmap = lutFallbackBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        items(items = BuiltInLuts.all, key = { it.id }) { lut ->
            val thumb = rememberLutThumb(preview, lut.id)
            val selected = lut.id == selectedLutId
            LutThumbSquare(
                label = lut.name,
                selected = selected,
                onClick = { if (selected) onApplyLut(null) else onApplyLut(lut.id) },
                onPeek = { peeking -> onPeekLut(lut.id, peeking) }
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

/** Tira da aba Meus LUTs: importar + os .cube do usuário, com ✕. */
@Composable
private fun MyLutFilmstrip(
    preview: ImageBitmap?,
    userLuts: List<UserLut>,
    selectedLutId: String?,
    onApplyLut: (String?) -> Unit,
    onImportLutClick: () -> Unit,
    onDeleteLut: (String) -> Unit,
    onPeekLut: (String?, Boolean) -> Unit = { _, _ -> }
) {
    Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = LumeSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
        ) {
            item {
                LutImportCard(onClick = onImportLutClick)
            }
            items(items = userLuts, key = { it.id }) { lut ->
                val thumb = rememberLutThumb(preview, lut.id)
                val selected = lut.id == selectedLutId
                LutThumbSquare(
                    label = lut.name,
                    selected = selected,
                    onClick = { if (selected) onApplyLut(null) else onApplyLut(lut.id) },
                    onDeleteClick = { onDeleteLut(lut.id) },
                    onPeek = { peeking -> onPeekLut(lut.id, peeking) }
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
        if (userLuts.isEmpty()) {
            Text(
                text = stringResource(R.string.editor_no_luts_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = LumeSpacing.md)
            )
        }
    }
}

/** Tira da aba Efeitos: "Sem efeito" + os 10 efeitos artísticos (Pro). */
@Composable
private fun EffectsFilmstrip(
    preview: ImageBitmap?,
    isPro: Boolean,
    selectedArtisticId: String?,
    onApplyArtistic: (String?) -> Unit,
    onRequestPaywall: () -> Unit
) {
    val locked = !ProPolicy.isUnlocked(Feature.ARTISTIC_EFFECTS, isPro)
    LazyRow(
        contentPadding = PaddingValues(horizontal = LumeSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
    ) {
        item {
            LutThumbSquare(
                label = stringResource(R.string.editor_no_effect),
                selected = selectedArtisticId == null,
                onClick = { onApplyArtistic(null) }
            ) {
                if (preview != null) {
                    Image(
                        bitmap = preview,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        items(items = ArtisticEffect.entries, key = { it.id }) { effect ->
            val thumb = rememberArtisticThumb(preview, effect.id)
            LutThumbSquare(
                label = effect.label,
                selected = effect.id == selectedArtisticId,
                sealed = locked,
                onClick = {
                    if (locked) {
                        onRequestPaywall()
                    } else {
                        onApplyArtistic(effect.id)
                    }
                }
            ) {
                val shown = thumb ?: preview
                if (shown != null) {
                    Image(
                        bitmap = shown,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

/**
 * Miniatura de um efeito artístico sobre a foto aberta: o efeito
 * de verdade, renderizado pelo motor numa cópia reduzida. O render
 * é assíncrono (o motor vive numa thread só e o grupo é
 * reconstruído a cada efeito) — enquanto não chega, o cartão
 * mostra a foto sem efeito. Se o motor falhar, fica a foto sem
 * efeito (nunca um cartão vazio).
 */
@Composable
private fun rememberArtisticThumb(preview: ImageBitmap?, effectId: String): ImageBitmap? {
    var thumb by remember(preview, effectId) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(preview, effectId) {
        thumb = null
        val source = preview?.asAndroidBitmap() ?: return@LaunchedEffect
        val rendered = withContext(Dispatchers.Default) {
            GlEngine.render(source, Recipe(artisticEffect = effectId, artisticIntensity = 1f))
        }
        val base = rendered ?: source
        val scaled = downscaleThumb(base, 144)
        if (rendered != null && scaled !== rendered) {
            rendered.recycle()
        }
        thumb = scaled.asImageBitmap()
    }
    return thumb
}

/**
 * Miniatura de um LUT sobre a foto aberta (ou sobre as faixas de cor,
 * sem foto): a grade é aplicada em CPU numa cópia reduzida — a
 * miniatura é o LUT de verdade, não uma aproximação de matriz. O
 * cálculo roda uma vez por (foto, LUT) e fica no remember.
 */
@Composable
private fun rememberLutThumb(preview: ImageBitmap?, lutId: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(preview, lutId) {
        val grid = LutGrids.gridFor(context, lutId) ?: return@remember null
        val source = preview?.asAndroidBitmap()?.let { downscaleThumb(it) }
            ?: lutFallbackBitmap
        grid.applyTo(source).asImageBitmap()
    }
}

private fun downscaleThumb(source: Bitmap, targetWidth: Int = 144): Bitmap {
    if (source.width <= targetWidth) return source
    val height = (source.height * targetWidth / source.width).coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, targetWidth, height, true)
}

/**
 * Faixas de cor de reserva para as miniaturas sem foto aberta: pele,
 * céu, folha, calor, neutro — as mesmas cores da amostra de preset.
 * Uma única instância compartilhada (a aplicação do LUT só lê).
 */
private val lutFallbackBitmap: Bitmap by lazy {
    val width = 144
    val height = 144
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        val bands = arrayOf(
            Triple(217, 160, 122),
            Triple(127, 168, 217),
            Triple(123, 160, 91),
            Triple(217, 179, 106),
            Triple(138, 143, 148)
        )
        for (y in 0 until height) {
            val shade = 1f - (y.toFloat() / height) * 0.45f
            for (x in 0 until width) {
                val (r0, g0, b0) = bands[(x * bands.size) / width]
                val r = (r0 * shade).toInt()
                val g = (g0 * shade).toInt()
                val b = (b0 * shade).toInt()
                setPixel(x, y, (0xFF shl 24) or (r shl 16) or (g shl 8) or b)
            }
        }
    }
}

/**
 * Toque = clique; com [onPeek], segurar espia (onPress) e o toque
 * aplica (onTap). O onPress chama onPeek(true) no down e
 * onPeek(false) no awaitRelease — o gesto é cancelado pelo scroll
 * da tira sem deixar o peek travado.
 */
@Composable
private fun holdPeekModifier(
    onClick: () -> Unit,
    onPeek: ((Boolean) -> Unit)?,
    enabled: Boolean = true
): Modifier {
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnPeek by rememberUpdatedState(onPeek)
    if (!enabled) return Modifier
    return if (onPeek == null) {
        Modifier.clickable(onClick = { latestOnClick() })
    } else {
        Modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    latestOnPeek?.invoke(true)
                    try {
                        awaitRelease()
                    } finally {
                        latestOnPeek?.invoke(false)
                    }
                },
                onTap = { latestOnClick() }
            )
        }
    }
}

@Composable
private fun LutThumbSquare(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onDeleteClick: (() -> Unit)? = null,
    sealed: Boolean = false,
    enabled: Boolean = true,
    onPeek: ((Boolean) -> Unit)? = null,
    thumbnail: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clip(MaterialTheme.shapes.small)
            .then(holdPeekModifier(onClick, onPeek, enabled))
            .then(if (enabled) Modifier else Modifier.alpha(0.45f))
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .then(
                    if (selected) {
                        Modifier.border(
                            2.dp,
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(12.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            thumbnail()
            if (sealed) {
                ProSealBadge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                )
            }
            if (onDeleteClick != null) {
                // Área de toque de 48dp (o desenho continua 22dp),
                // longe o bastante do toque que aplica o LUT.
                Box(
                    contentAlignment = Alignment.TopEnd,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clickable(onClick = onDeleteClick)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(22.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.editor_delete_lut, label),
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            // Nome do selecionado no laranja claro (texto pequeno
            // sobre escuro); a borda fica no laranja vivo.
            color = if (selected) {
                SolarizeColors.accentInk
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = LumeSpacing.xxs)
        )
    }
}

@Composable
private fun LutImportCard(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = stringResource(R.string.editor_import),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = LumeSpacing.xxs)
        )
    }
}

@Composable
private fun PresetThumbSquare(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onPeek: ((Boolean) -> Unit)? = null,
    thumbnail: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clip(MaterialTheme.shapes.small)
            .then(holdPeekModifier(onClick, onPeek))
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .then(
                    if (selected) {
                        Modifier.border(
                            2.dp,
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(12.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            thumbnail()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            // Nome do selecionado no laranja claro (texto pequeno
            // sobre escuro); a borda fica no laranja vivo.
            color = if (selected) {
                SolarizeColors.accentInk
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = LumeSpacing.xxs)
        )
    }
}

/** A receita do preset como pilha: cada campo ativo vira uma linha. */
@Composable
internal fun PresetRecipeStack(preset: Preset, modifier: Modifier = Modifier) {
    val recipe = preset.recipe
    val rows = buildList {
        if (recipe.exposure != 0f) add(stringResource(R.string.editor_exposure) to formatExposure(recipe.exposure))
        if (recipe.contrast != 0f) add(stringResource(R.string.editor_contrast) to formatSigned(recipe.contrast))
        if (recipe.highlights != 0f) add(stringResource(R.string.editor_highlights) to formatSigned(recipe.highlights))
        if (recipe.shadows != 0f) add(stringResource(R.string.editor_shadows) to formatSigned(recipe.shadows))
        if (recipe.whites != 0f) add(stringResource(R.string.editor_whites) to formatSigned(recipe.whites))
        if (recipe.blacks != 0f) add(stringResource(R.string.editor_blacks) to formatSigned(recipe.blacks))
        if (recipe.temperature != 0f) add(stringResource(R.string.editor_temperature) to formatSigned(recipe.temperature))
        if (recipe.tint != 0f) add(stringResource(R.string.editor_hue) to formatSigned(recipe.tint))
        if (recipe.vibrance != 0f) add(stringResource(R.string.editor_vibrance) to formatSigned(recipe.vibrance))
        if (recipe.saturation != 0f) add(stringResource(R.string.editor_saturation) to formatSigned(recipe.saturation))
        if (recipe.clarity != 0f) add(stringResource(R.string.editor_clarity) to formatSigned(recipe.clarity))
        if (recipe.vignette != 0f) add(stringResource(R.string.editor_vignette) to formatSigned(recipe.vignette))
        if (recipe.grain != 0f) add(stringResource(R.string.editor_grain) to formatSigned(recipe.grain))
        if (recipe.fade != 0f) add(stringResource(R.string.editor_fade) to formatSigned(recipe.fade))
        if (recipe.lutId != null) {
            add("LUT" to (BuiltInLuts.displayName(recipe.lutId) ?: "LUT importado"))
        }
        if (recipe.levelsBlack != 0f) {
            add(stringResource(R.string.editor_history_levels_black) to "${recipe.levelsBlack.roundToInt()}%")
        }
        if (recipe.levelsMid != 0f) {
            add(stringResource(R.string.editor_history_levels_mid) to formatSigned(recipe.levelsMid))
        }
        if (recipe.levelsWhite != 0f) {
            add(stringResource(R.string.editor_history_levels_white) to "${recipe.levelsWhite.roundToInt()}%")
        }
        if (recipe.cbShadows != 0f) {
            add(stringResource(R.string.editor_history_balance_shadows) to formatSigned(recipe.cbShadows))
        }
        if (recipe.cbMidtones != 0f) {
            add(stringResource(R.string.editor_history_balance_midtones) to formatSigned(recipe.cbMidtones))
        }
        if (recipe.cbHighlights != 0f) {
            add(stringResource(R.string.editor_history_balance_highlights) to formatSigned(recipe.cbHighlights))
        }
        if (recipe.haze != 0f) add(stringResource(R.string.editor_haze) to formatSigned(recipe.haze))
        if (recipe.gamma != 0f) add(stringResource(R.string.editor_gamma) to formatSigned(recipe.gamma))
        if (recipe.hueShift != 0f) add(stringResource(R.string.editor_hue_shift) to formatSigned(recipe.hueShift))
        if (recipe.rgbR != 0f) add(stringResource(R.string.editor_history_rgb_red) to formatSigned(recipe.rgbR))
        if (recipe.rgbG != 0f) add(stringResource(R.string.editor_history_rgb_green) to formatSigned(recipe.rgbG))
        if (recipe.rgbB != 0f) add(stringResource(R.string.editor_history_rgb_blue) to formatSigned(recipe.rgbB))
        if (recipe.sharpness != 0f) {
            add(stringResource(R.string.editor_sharpness) to "${recipe.sharpness.roundToInt()}%")
        }
        if (recipe.noiseReduction != 0f) {
            add(stringResource(R.string.editor_noise_reduction) to "${recipe.noiseReduction.roundToInt()}%")
        }
        if (recipe.blur != 0f) add(stringResource(R.string.editor_blur) to "${recipe.blur.roundToInt()}%")
        if (recipe.smoothSkin != 0f) {
            add(stringResource(R.string.editor_smooth_skin) to "${recipe.smoothSkin.roundToInt()}%")
        }
        if (recipe.artisticEffect != null) {
            val effect = ArtisticEffect.fromId(recipe.artisticEffect)
            add(
                stringResource(R.string.editor_history_effect, effect?.label ?: stringResource(R.string.editor_group_effect)) to
                    "${(recipe.artisticIntensity * 100f).roundToInt()}%"
            )
        }
        if (recipe.blendMode != null) {
            val mode = BlendMode.fromId(recipe.blendMode)
            add(
                stringResource(R.string.editor_history_blend, mode?.label ?: stringResource(R.string.editor_tool_blend)) to
                    "${(recipe.blendOpacity * 100f).roundToInt()}%"
            )
        }
        if (recipe.background.applied) {
            add(
                stringResource(
                    R.string.editor_background_history,
                    backgroundKindLabel(recipe.background.kind)
                ) to "${recipe.background.feather.roundToInt()}"
            )
        }
        if (!recipe.curve.isEffectiveIdentity()) {
            val curveName = ToneCurve.presetNameFor(recipe.curve.master) ?: stringResource(R.string.editor_curve_custom)
            add(stringResource(R.string.editor_tone_curve) to curveName)
        }
        HslChannels.normalize(recipe.hsl).forEachIndexed { index, channel ->
            if (!channel.isIdentity()) {
                add(stringResource(R.string.editor_history_hsl, HslChannels.NAMES[index]) to formatHslSummary(channel))
            }
        }
    }
    if (rows.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.xxs)
    ) {
        Text(
            text = stringResource(R.string.editor_preset_recipe),
            style = MaterialTheme.typography.titleSmall
        )
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
