package app.lume.ui.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lume.R
import app.lume.core.BackgroundKind
import app.lume.core.BuiltInLuts
import app.lume.core.CropRatio
import app.lume.core.FaceCorrection
import app.lume.core.FaceRetouch
import app.lume.core.FaceToolStatus
import app.lume.core.Feature
import app.lume.core.HslChannel
import app.lume.core.HslChannels
import app.lume.core.ObjectErase
import app.lume.core.ObjectPaintStroke
import app.lume.core.ObjectToolStatus
import app.lume.core.Preset
import app.lume.core.ProPolicy
import app.lume.core.Recipe
import app.lume.core.RecipeJson
import app.lume.core.RetouchMode
import app.lume.core.RetouchStroke
import app.lume.core.RetouchZoom
import app.lume.core.TextFont
import app.lume.core.TextOverlay
import app.lume.imaging.TextOverlayDraw
import app.lume.imaging.PresetQr
import app.lume.imaging.ShareHelper
import app.lume.ui.components.ShowMessageAsSnackbar
import app.lume.ui.components.SupportingText
import app.lume.ui.components.rememberPhotoPickerLauncher
import app.lume.ui.theme.LumeSpacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Savers por nome para os enums da seleção do Editor: o
 * rememberSaveable só guarda tipos que o Bundle entende, e enum
 * não é um deles. Sem isso, o `remember` puro morre ao navegar
 * para o Pro e voltar — a tela renasce no padrão (Ajustar, na
 * Exposição) em vez da ferramenta que estava aberta.
 */
private val editorToolSaver = Saver<EditorTool, String>(
    save = { it.name },
    restore = { runCatching { EditorTool.valueOf(it) }.getOrDefault(EditorTool.ADJUST) }
)

private val cropTabSaver = Saver<CropTab, String>(
    save = { it.name },
    restore = { runCatching { CropTab.valueOf(it) }.getOrDefault(CropTab.CROP) }
)

/** Modos do gesto na foto (um por gesto; o modo trava no 1º movimento). */
private enum class PhotoGestureMode { VALUE, TOOL, SPLIT, PAN, PINCH }

/**
 * A ferramenta atual como alvo do gesto na foto (arrastar horizontal
 * muda o valor): rótulo para o valor gigante, valor inicial, faixa,
 * formato e como aplicar o rascunho. null = a ferramenta não tem
 * valor de slider (Curva, ferramenta Pro travada, canal HSL Pro).
 */
private data class AdjustGestureSpec(
    val label: String,
    val value: Float,
    val range: ClosedFloatingPointRange<Float>,
    val format: (Float) -> String,
    val applyDraft: (Float) -> Unit
)

private fun adjustGestureSpec(
    context: Context,
    recipe: Recipe,
    subId: String,
    hslChannel: Int,
    hslAttr: String,
    isPro: Boolean,
    onDraft: (Recipe) -> Unit
): AdjustGestureSpec? {
    val adjustLocked = !ProPolicy.isUnlocked(Feature.ADJUST_PRO, isPro)
    val blurLocked = !ProPolicy.isUnlocked(Feature.BLUR_SKIN, isPro)
    fun single(
        label: String,
        value: Float,
        range: ClosedFloatingPointRange<Float>,
        format: (Float) -> String,
        copy: (Float) -> Recipe
    ): AdjustGestureSpec = AdjustGestureSpec(
        label = label,
        value = value,
        range = range,
        format = format,
        applyDraft = { onDraft(copy(it)) }
    )
    return when (subId) {
        "exposure" -> single(
            context.getString(R.string.editor_adjust_exposure), recipe.exposure, -2f..2f, ::formatExposure
        ) { recipe.copy(exposure = it) }
        "contrast" -> single(
            context.getString(R.string.editor_adjust_contrast), recipe.contrast, -100f..100f, ::formatSigned
        ) { recipe.copy(contrast = it) }
        "highlights" -> single(
            context.getString(R.string.editor_adjust_highlights), recipe.highlights, -100f..100f, ::formatSigned
        ) { recipe.copy(highlights = it) }
        "shadows" -> single(
            context.getString(R.string.editor_adjust_shadows), recipe.shadows, -100f..100f, ::formatSigned
        ) { recipe.copy(shadows = it) }
        "whites" -> single(
            context.getString(R.string.editor_adjust_whites), recipe.whites, -100f..100f, ::formatSigned
        ) { recipe.copy(whites = it) }
        "blacks" -> single(
            context.getString(R.string.editor_adjust_blacks), recipe.blacks, -100f..100f, ::formatSigned
        ) { recipe.copy(blacks = it) }
        "temperature" -> single(
            context.getString(R.string.editor_adjust_temperature), recipe.temperature, -100f..100f, ::formatSigned
        ) { recipe.copy(temperature = it) }
        "tint" -> single(
            context.getString(R.string.editor_adjust_tint), recipe.tint, -100f..100f, ::formatSigned
        ) { recipe.copy(tint = it) }
        "vibrance" -> single(
            context.getString(R.string.editor_adjust_vibrance), recipe.vibrance, -100f..100f, ::formatSigned
        ) { recipe.copy(vibrance = it) }
        "saturation" -> single(
            context.getString(R.string.editor_adjust_saturation), recipe.saturation, -100f..100f, ::formatSigned
        ) { recipe.copy(saturation = it) }
        "sharpness" -> single(
            context.getString(R.string.editor_sharpness), recipe.sharpness, 0f..100f, { "${it.roundToInt()}%" }
        ) { recipe.copy(sharpness = it) }
        "noise" -> single(
            context.getString(R.string.editor_noise_reduction), recipe.noiseReduction, 0f..100f, { "${it.roundToInt()}%" }
        ) { recipe.copy(noiseReduction = it) }
        "grain" -> single(
            context.getString(R.string.editor_grain), recipe.grain, 0f..100f, { "${it.roundToInt()}%" }
        ) { recipe.copy(grain = it) }
        "clarity" -> single(
            context.getString(R.string.editor_adjust_clarity), recipe.clarity, -100f..100f, ::formatSigned
        ) { recipe.copy(clarity = it) }
        "vignette" -> single(
            context.getString(R.string.editor_adjust_vignette), recipe.vignette.coerceAtLeast(0f), 0f..100f, ::formatSigned
        ) { recipe.copy(vignette = it) }
        "fade" -> single(
            context.getString(R.string.editor_adjust_fade), recipe.fade, -100f..100f, ::formatSigned
        ) { recipe.copy(fade = it) }
        "haze" -> if (adjustLocked) {
            null
        } else {
            single(
                context.getString(R.string.editor_adjust_haze), recipe.haze, -100f..100f, ::formatSigned
            ) { recipe.copy(haze = it) }
        }
        "gamma" -> if (adjustLocked) {
            null
        } else {
            single(
                context.getString(R.string.editor_adjust_gamma), recipe.gamma, -100f..100f, ::formatSigned
            ) { recipe.copy(gamma = it) }
        }
        "hueShift" -> if (adjustLocked) {
            null
        } else {
            single(
                context.getString(R.string.editor_adjust_hue_shift), recipe.hueShift, -100f..100f, ::formatSigned
            ) { recipe.copy(hueShift = it) }
        }
        "blur" -> if (blurLocked) {
            null
        } else {
            single(
                context.getString(R.string.editor_adjust_blur), recipe.blur, 0f..100f, { "${it.roundToInt()}%" }
            ) { recipe.copy(blur = it) }
        }
        "smooth" -> if (blurLocked) {
            null
        } else {
            single(
                context.getString(R.string.editor_adjust_smooth_skin), recipe.smoothSkin, 0f..100f, { "${it.roundToInt()}%" }
            ) { recipe.copy(smoothSkin = it) }
        }
        "levels" -> if (adjustLocked) {
            null
        } else {
            single(
                context.getString(R.string.editor_adjust_levels_black_point), recipe.levelsBlack, 0f..100f, { "${it.roundToInt()}%" }
            ) { recipe.copy(levelsBlack = it) }
        }
        "balance" -> if (adjustLocked) {
            null
        } else {
            single(
                context.getString(R.string.editor_adjust_shadows), recipe.cbShadows, -100f..100f, ::formatSigned
            ) { recipe.copy(cbShadows = it) }
        }
        "rgb" -> single(
            context.getString(R.string.editor_adjust_rgb_red), recipe.rgbR, -100f..100f, ::formatSigned
        ) { recipe.copy(rgbR = it) }
        "hsl" -> {
            if (!ProPolicy.hslChannelUnlocked(hslChannel, isPro)) {
                null
            } else {
                val channels = HslChannels.normalize(recipe.hsl)
                val channel = channels[hslChannel]
                fun updateChannel(updated: HslChannel): Recipe {
                    val list = channels.toMutableList()
                    list[hslChannel] = updated
                    return recipe.copy(hsl = list)
                }
                val (attrLabel, attrValue, attrUpdate) = when (hslAttr) {
                    "saturation" -> Triple(
                        context.getString(R.string.editor_adjust_saturation), channel.saturation
                    ) { v: Float -> updateChannel(channel.copy(saturation = v)) }
                    "luminance" -> Triple(
                        context.getString(R.string.editor_adjust_luminance), channel.luminance
                    ) { v: Float -> updateChannel(channel.copy(luminance = v)) }
                    else -> Triple(
                        context.getString(R.string.editor_adjust_tint), channel.hue
                    ) { v: Float -> updateChannel(channel.copy(hue = v)) }
                }
                single(
                    context.getString(
                        R.string.editor_hsl_channel_label,
                        HslChannels.NAMES[hslChannel],
                        attrLabel
                    ),
                    attrValue, -100f..100f, ::formatSigned, attrUpdate
                )
            }
        }
        // Curva não tem valor de slider — o gesto vertical só passa por ela.
        else -> null
    }
}

/** Delta de um gesto de pinça entre dois eventos consecutivos. */
private data class PinchDelta(
    val centroidDelta: Offset,
    val scaleFactor: Float,
    val angleDeltaDegrees: Float
)

/**
 * Rastreador de pinça: entre o primeiro evento de dois dedos e os
 * seguintes, devolve o deslocamento do centroide, o fator de escala
 * e a variação de ângulo (normalizada para ±180°, sem salto).
 */
private class PinchTracker {
    private var lastCentroid: Offset? = null
    private var lastDistance = 0f
    private var lastAngle = 0f

    fun update(p0: Offset, p1: Offset): PinchDelta? {
        val centroid = (p0 + p1) * 0.5f
        val distance = (p0 - p1).getDistance()
        val angle = (atan2(p1.y - p0.y, p1.x - p0.x) * 180.0 / PI).toFloat()
        val prevCentroid = lastCentroid
        val result = if (prevCentroid != null && lastDistance > 0f) {
            val rawDelta = angle - lastAngle
            val angleDelta = ((rawDelta + 540f) % 360f) - 180f
            PinchDelta(
                centroidDelta = centroid - prevCentroid,
                scaleFactor = distance / lastDistance,
                angleDeltaDegrees = angleDelta
            )
        } else {
            null
        }
        lastCentroid = centroid
        lastDistance = distance
        lastAngle = angle
        return result
    }

    fun reset() {
        lastCentroid = null
        lastDistance = 0f
        lastAngle = 0f
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Seleção da tela com rememberSaveable (não remember): ao
    // navegar para o Pro a tela sai da composição e o remember
    // puro morre — na volta ela renascia no padrão (Ajustar, na
    // Exposição) e a ferramenta escolhida se perdia. O
    // rememberSaveable sobrevive à ida e volta no back stack.
    // Diálogos e pedidos de entrada única ficam no remember:
    // não precisam sobreviver à navegação.
    var selectedTool by rememberSaveable(stateSaver = editorToolSaver) {
        mutableStateOf(EditorTool.ADJUST)
    }
    var splitMode by rememberSaveable { mutableStateOf(false) }
    var ratioMenuExpanded by remember { mutableStateOf(false) }
    var splitFraction by rememberSaveable { mutableFloatStateOf(0.5f) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var qrPreset by remember { mutableStateOf<Preset?>(null) }
    var showOriginal by rememberSaveable { mutableStateOf(false) }
    // Redesenho passo 1 (11/12): o editor abre só com a foto e o
    // trilho principal — nenhum painel aberto. Tocar em Editar
    // mostra só a sub-aba (editSubTabVisible) acima do trilho; as
    // configurações de um grupo só abrem ao tocar no item dele
    // (editGroup != null, com panelVisible). Tocar de novo no item
    // fecha as configurações; tocar de novo em Editar fecha a
    // sub-aba e volta pra só o trilho.
    var panelVisible by rememberSaveable { mutableStateOf(false) }
    var editSubTabVisible by rememberSaveable { mutableStateOf(false) }
    var editGroup by rememberSaveable { mutableStateOf<String?>(null) }
    // Foto cheia (duplo toque): esconde painel, trilho, top bar e o
    // resto do cromo — só a foto. O duplo toque volta.
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    // Histograma sobre a foto (chip): visível por padrão; o toque
    // alterna cinza/RGB, o segurar esconde.
    var histogramVisible by rememberSaveable { mutableStateOf(true) }
    var histogramRgb by rememberSaveable { mutableStateOf(false) }
    var cropTab by rememberSaveable(stateSaver = cropTabSaver) {
        mutableStateOf(CropTab.CROP)
    }
    var adjustSub by rememberSaveable { mutableStateOf("exposure") }
    var hslChannel by rememberSaveable { mutableIntStateOf(0) }
    var hslAttr by rememberSaveable { mutableStateOf("hue") }
    var pendingPresetId by remember { mutableStateOf<String?>(null) }
    var pendingFilterTab by remember { mutableStateOf<FilterTab?>(null) }

    // Texto sobre a foto (Fase 1, camadas na 0.15.10): a lista vive
    // em rememberSaveable como o resto da seleção — o remember puro
    // morre ao ir ao paywall e voltar. A lista guarda JSON (saver).
    // Sempre há pelo menos 1 camada na tela (mesmo vazia), para o
    // painel nunca ficar sem nada para editar.
    var textLayers by rememberSaveable(stateSaver = textLayersSaver) {
        mutableStateOf(listOf(TextOverlay()))
    }
    var selectedTextIndex by rememberSaveable { mutableIntStateOf(0) }
    // Editando o conteúdo de uma camada (teclado aberto): só vira
    // true ao tocar no campo da aba Texto ou direto num texto da
    // foto — abrir a aba nunca abre o teclado (11/12).
    var textEditing by remember { mutableStateOf(false) }
    var textImeSeen by remember { mutableStateOf(false) }
    // Índice da camada arrastada (para o deslocamento elástico só
    // valer nela); -1 = nenhuma.
    var textOvershootIndex by remember { mutableIntStateOf(-1) }
    // Gestos na foto (0.15.6): zoom/pan transitórios, valor gigante
    // durante o arrastar, alvo do embaralhador (rolar até o sorteado).
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var zoomOffset by remember { mutableStateOf(Offset.Zero) }
    // Retoque do recorte (borracha): aberto a partir do painel
    // Remover fundo; os traços da sessão vivem aqui e só entram
    // na receita no ✓ (o X cancela os desta entrada).
    var retouchOpen by rememberSaveable { mutableStateOf(false) }
    var retouchModeName by rememberSaveable {
        mutableStateOf(RetouchMode.ERASE.name)
    }
    var retouchBrushSize by rememberSaveable { mutableFloatStateOf(30f) }
    var retouchCursorOffset by rememberSaveable {
        mutableFloatStateOf(40f)
    }
    var retouchTolerance by rememberSaveable {
        mutableFloatStateOf(RetouchStroke.DEFAULT_TOLERANCE)
    }
    var retouchStrokes by remember {
        mutableStateOf<List<RetouchStroke>>(emptyList())
    }
    var retouchRedoStrokes by remember {
        mutableStateOf<List<RetouchStroke>>(emptyList())
    }
    // Retoque de rosto: sub-ferramenta, pincel do corretor e a
    // pilha de refazer das correções (a lista em si mora na
    // receita; desfazer tira a última, refazer devolve).
    var faceSubToolName by rememberSaveable {
        mutableStateOf(FaceSubTool.SKIN.name)
    }
    var faceBrushSize by rememberSaveable { mutableFloatStateOf(30f) }
    var faceRedoCorrections by remember {
        mutableStateOf<List<FaceCorrection>>(emptyList())
    }
    var faceHoldBefore by remember { mutableStateOf(false) }
    // Apagar objeto: aba do Remover, modo pincel/borracha e
    // os traços pintados ainda não apagados (vivem na tela;
    // só entram na receita quando o Apagar confirma).
    var removeTabName by rememberSaveable {
        mutableStateOf(RemoveTab.BACKGROUND.name)
    }
    var objectPaintMode by rememberSaveable { mutableStateOf(true) }
    var objectBrushSize by rememberSaveable { mutableFloatStateOf(35f) }
    var objectStrokes by remember {
        mutableStateOf<List<ObjectPaintStroke>>(emptyList())
    }
    var objectRedoStrokes by remember {
        mutableStateOf<List<ObjectPaintStroke>>(emptyList())
    }
    var objectHoldBefore by remember { mutableStateOf(false) }
    var gestureValue by remember { mutableStateOf<Pair<String, String>?>(null) }
    var shuffleTargetName by remember { mutableStateOf<String?>(null) }
    var shuffleNonce by remember { mutableIntStateOf(0) }
    val textOvershoot = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val haptics = LocalHapticFeedback.current
    // Edita a camada i sem tocar nas outras (o painel e os gestos
    // usam estas duas; a lista inteira vai ao ViewModel a cada
    // mudança, como a receita).
    fun updateTextLayer(index: Int, transform: (TextOverlay) -> TextOverlay) {
        textLayers = textLayers.mapIndexed { i, layer ->
            if (i == index) transform(layer).clamped() else layer
        }
    }
    fun updateSelectedText(transform: (TextOverlay) -> TextOverlay) {
        updateTextLayer(
            selectedTextIndex.coerceIn(0, (textLayers.size - 1).coerceAtLeast(0)),
            transform
        )
    }
    // Persistência do texto (0.15.7): a tela continua dona da lista
    // (giro de tela via rememberSaveable); o rascunho do banco é a
    // persistência de verdade (fechar o app). A ida persiste cada
    // mudança (tecla, arrasto, pinça); a volta aplica o restaurado
    // SÓ quando o ViewModel carrega um rascunho novo (versão) — e
    // só copia quando difere, para não brigar com a digitação.
    LaunchedEffect(textLayers) {
        viewModel.updateTextOverlays(textLayers)
    }
    // A volta dispara SÓ pela versão (0.15.13): abrir rascunho,
    // redefinir ou desfazer a limpeza. Disparar por qualquer
    // mudança de textOverlays desfazia o estilo tocado na hora
    // (o "tremendo"): a restauração escrevia a lista velha do
    // ViewModel por cima da tela.
    LaunchedEffect(state.textDraftVersion) {
        val restored = state.textOverlays
        if (restored != textLayers) {
            textLayers = restored.ifEmpty { listOf(TextOverlay()) }
            selectedTextIndex = 0
        }
    }
    // O dividido só vive em Ajustar/Filtro/Remover/Histórico: ao
    // trocar para Cortar ou Texto (trilho, arrastar no trilho ou
    // deep-link da Home), ele desliga sozinho — a top bar dessas
    // ferramentas é o modo "confirmar" e a moldura de corte é dona
    // dos gestos na foto.
    LaunchedEffect(selectedTool) {
        if (selectedTool == EditorTool.CROP || selectedTool == EditorTool.TEXT) {
            splitMode = false
        }
        if (selectedTool != EditorTool.TEXT) {
            textEditing = false
        }
    }
    // Se o teclado some por fora (voltar do sistema, gesto), a
    // edição fecha junto e o trilho volta — a barra Pronto não
    // fica órfã sem teclado.
    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(textEditing, imeBottomPx) {
        if (textEditing && imeBottomPx > 0) {
            textImeSeen = true
        } else if (textEditing && textImeSeen && imeBottomPx == 0) {
            textEditing = false
            textImeSeen = false
        } else if (!textEditing) {
            textImeSeen = false
        }
    }
    // Tamanho da área da foto em pixels: a foto exibida (Fit) vive
    // dentro dela com letterbox — o texto é posicionado sobre o
    // retângulo exibido, não sobre a área cheia.
    var photoAreaSize by remember { mutableStateOf(IntSize.Zero) }

    val openPicker = rememberPhotoPickerLauncher { uri ->
        // Foto nova pelo seletor do Editor: o preset do banner não
        // vale para ela (valia só para a foto que abriu o Editor).
        pendingPresetId = null
        viewModel.openPhoto(uri)
    }

    // Importar .cube: o formato não tem MIME registrado, então o
    // seletor abre sem filtro e a validação é do conteúdo.
    val importLutLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.importLut(uri)
        }
    }

    // Nome do LUT atual para o passo do Histórico.
    val lutDisplayName = state.recipe.lutId?.let { id ->
        BuiltInLuts.displayName(id)
            ?: state.userLuts.firstOrNull { it.id == id }?.name
    }

    ShowMessageAsSnackbar(
        message = state.message,
        snackbarHostState = snackbarHostState,
        onConsume = { viewModel.consumeMessage() }
    )

    // Abrir a foto falhou (rascunho com a permissão expirada, foto
    // apagada da galeria): mostra o erro e volta para a Biblioteca em
    // vez de deixar o editor aberto e vazio (0.15.14).
    LaunchedEffect(state.photoOpenFailed) {
        if (state.photoOpenFailed) {
            delay(1400)
            viewModel.consumePhotoOpenFailed()
            onBack()
        }
    }

    LaunchedEffect(state.paywallRequested) {
        if (state.paywallRequested) {
            viewModel.consumePaywallRequest()
            onOpenPaywall()
        }
    }

    // Alvo pendente da Home: a grade abre o Editor já na ferramenta
    // tocada (e na subferramenta do Editar, quando há: HSL, Curva —
    // aí a sub-aba já nasce aberta no grupo dela). Consumido uma
    // vez ao entrar; sem pedido, abre só com foto e trilho
    // (redesenho passo 1).
    LaunchedEffect(Unit) {
        PendingEditorTarget.take()?.let { target ->
            selectedTool = target.tool
            target.adjustSub?.let { adjustSub = it }
            target.presetId?.let { pendingPresetId = it }
            pendingFilterTab = target.filterTab
            if (target.tool == EditorTool.ADJUST) {
                editSubTabVisible = true
                editGroup = adjustGroupOf(adjustSub)
            }
            panelVisible = true
        }
    }

    // Preset pedido pelo banner da Home: aplica quando a foto já
    // carregou (o rascunho salvo, se houver, já foi restaurado).
    // O rascunho vence: o preset só entra em foto sem edição.
    LaunchedEffect(state.preview, state.presets, pendingPresetId) {
        val presetId = pendingPresetId ?: return@LaunchedEffect
        if (state.preview == null || state.presets.isEmpty()) return@LaunchedEffect
        pendingPresetId = null
        if (!state.recipe.isIdentity()) return@LaunchedEffect
        state.presets.find { it.id == presetId }?.let { preset ->
            viewModel.applyPreset(preset)
        }
    }

    // Abrir uma ferramenta marca a base do X/✓.
    LaunchedEffect(selectedTool) {
        viewModel.beginPanelSession(selectedTool)
    }
    // Remover fundo: abrir o painel segmenta e já mostra o recorte
    // (o desconto da prova é no ✓/sair da ferramenta, não aqui).
    LaunchedEffect(selectedTool, panelVisible, removeTabName) {
        val removeTab = RemoveTab.valueOf(removeTabName)
        if (selectedTool == EditorTool.REMOVE_BG && panelVisible &&
            removeTab == RemoveTab.BACKGROUND
        ) {
            viewModel.onBackgroundPanelOpened()
        } else {
            viewModel.onBackgroundPanelClosed()
        }
        // Apagar objeto: abrir a aba garante o modelo (baixa
        // na primeira vez, com progresso no painel).
        if (selectedTool == EditorTool.REMOVE_BG && panelVisible &&
            removeTab == RemoveTab.OBJECT
        ) {
            viewModel.onObjectPanelOpened()
        } else {
            viewModel.onObjectPanelClosed()
        }
        // Retoque de rosto: abrir o painel detecta os rostos.
        if (selectedTool == EditorTool.FACE && panelVisible) {
            viewModel.onFacePanelOpened()
        } else {
            viewModel.onFacePanelClosed()
        }
    }
    // Segurar a foto no Retoque mostra o ANTES do retoque (mesma
    // foto, mesma cor/corte — só sem pele/dentes/olhos/correções),
    // via receita de prévia. No Corretor quem avisa é o overlay.
    LaunchedEffect(showOriginal, faceHoldBefore, selectedTool) {
        if (selectedTool == EditorTool.FACE &&
            (showOriginal || faceHoldBefore)
        ) {
            viewModel.setCompareOverride(
                state.recipe.copy(face = FaceRetouch.IDENTITY)
            )
        } else if (selectedTool == EditorTool.FACE) {
            viewModel.setCompareOverride(null)
        }
    }

    // Segurar a foto na aba Objeto mostra o ANTES das
    // apagadas (mesma cor/corte, só sem apagar).
    LaunchedEffect(showOriginal, objectHoldBefore, selectedTool, removeTabName) {
        if (selectedTool == EditorTool.REMOVE_BG &&
            RemoveTab.valueOf(removeTabName) == RemoveTab.OBJECT &&
            (showOriginal || objectHoldBefore)
        ) {
            viewModel.setCompareOverride(
                state.recipe.copy(objectErase = ObjectErase.IDENTITY)
            )
        } else if (selectedTool == EditorTool.REMOVE_BG &&
            RemoveTab.valueOf(removeTabName) == RemoveTab.OBJECT
        ) {
            viewModel.setCompareOverride(null)
        }
    }

    // Apagada confirmada na receita: a pintura da tela sai
    // (o vermelho some e dá para pintar a próxima coisa).
    var lastErasureCount by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.recipe.objectErase.erasures.size) {
        val count = state.recipe.objectErase.erasures.size
        if (lastErasureCount >= 0 && count > lastErasureCount) {
            objectStrokes = emptyList()
            objectRedoStrokes = emptyList()
        }
        lastErasureCount = count
    }

    // A dica do segurar-pra-ver-original some para sempre depois do
    // primeiro uso real (o gesto marca; o toque na dica também marca).
    LaunchedEffect(showOriginal) {
        if (showOriginal && !state.originalHintShown) {
            viewModel.markOriginalHintShown()
        }
    }

    // Dimensões da foto já girada (o espaço onde o corte vive), para
    // a moldura, as proporções e o resumo da pilha de edição.
    val previewBitmap = state.preview
    val (photoWidth, photoHeight) = if (previewBitmap != null) {
        state.geometry.rotatedSize(previewBitmap.width, previewBitmap.height)
    } else {
        0 to 0
    }

    // Retângulo da foto exibida dentro da área (ContentScale.Fit
    // centraliza com letterbox): é nele que o texto vive — as
    // frações do overlay são frações DESTE retângulo, que é a foto.
    val displayedSize = if (photoAreaSize != IntSize.Zero && photoWidth > 0 && photoHeight > 0) {
        val scale = minOf(
            photoAreaSize.width / photoWidth.toFloat(),
            photoAreaSize.height / photoHeight.toFloat()
        )
        IntSize(
            (photoWidth * scale).roundToInt(),
            (photoHeight * scale).roundToInt()
        )
    } else {
        IntSize.Zero
    }
    val displayedOffset = IntOffset(
        (photoAreaSize.width - displayedSize.width) / 2,
        (photoAreaSize.height - displayedSize.height) / 2
    )

    // Tamanho de cada camada de texto na tela (Fase 1, lista na
    // 0.15.10): medido no tamanho base e encolhido só se não couber
    // na foto (mesma regra da exportação). Fora de qualquer `if`:
    // o remember nunca muda de posição entre recomposições.
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val textLayouts = remember(textLayers, displayedSize) {
        textLayers.map { layer ->
            measureTextLayer(textMeasurer, density, layer, displayedSize.width)
        }
    }
    // Typefaces das camadas curvadas (o Canvas nativo precisa delas;
    // uma por fonte, não por camada).
    val textTypefaces: Map<TextFont, android.graphics.Typeface> =
        remember(textLayers) {
            textLayers.map { it.font }.distinct().associateWith { font ->
                TextOverlayDraw.resolveTypeface(context, font)
                    ?: android.graphics.Typeface.DEFAULT
            }
        }

    // Cromo visível = painel aberto E fora da foto cheia. A foto cheia
    // não fecha o painel (panelVisible continua true) — só o esconde.
    val chromeVisible = panelVisible && !fullscreen

    // Título da top bar (0.15.9, layout elegante): só o nome da
    // ferramenta — sem "· grupo · sub" (o painel já mostra o grupo
    // e a ferramenta ativa). O Cortar usa a aba, só quando ela não
    // é a própria ferramenta, para não repetir.
    // A barra NÃO é gated por chromeVisible: ele é falso com o painel
    // fechado, e o estado fechado da barra (Voltar/desfazer/refazer/
    // Exportar) nunca apareceria. O portão dela é só !fullscreen —
    // na foto cheia ela some como o painel e o trilho, e volta com o
    // mesmo duplo toque; o conteúdo troca com panelVisible.
    val editorTitle = when (selectedTool) {
        EditorTool.ADJUST -> stringResource(R.string.editor_tool_adjust)
        EditorTool.CROP -> when (cropTab) {
            CropTab.CROP -> stringResource(R.string.editor_tool_crop)
            CropTab.STRAIGHTEN -> stringResource(R.string.editor_tool_crop_straighten)
            CropTab.ROTATE -> stringResource(R.string.editor_tool_crop_rotate)
        }
        EditorTool.FILTER -> stringResource(R.string.editor_tool_filter)
        EditorTool.TEXT -> stringResource(R.string.editor_tool_text)
        EditorTool.FACE -> stringResource(R.string.editor_face_title)
        EditorTool.REMOVE_BG -> if (retouchOpen) {
            stringResource(R.string.editor_retouch_title)
        } else if (RemoveTab.valueOf(removeTabName) ==
            RemoveTab.OBJECT
        ) {
            stringResource(R.string.editor_object_title)
        } else {
            stringResource(R.string.editor_background_title)
        }
        EditorTool.HISTORY -> stringResource(R.string.editor_tool_history)
    }

    // Alvo do gesto na foto: a ferramenta atual do Editar como valor
    // (null quando não há slider — Curva, Pro travado, canal HSL Pro,
    // ou quando só a sub-aba está aberta, sem grupo: aí o gesto na
    // foto não mexe em valor nenhum).
    // O loop de gestos lê via rememberUpdatedState (não reinicia o
    // gesto quando a ferramenta muda entre gestos).
    val adjustSpec = if (selectedTool == EditorTool.ADJUST && panelVisible) {
        adjustGestureSpec(context, state.recipe, adjustSub, hslChannel, hslAttr, state.isPro) {
            viewModel.updateRecipeDraft(it)
        }
    } else {
        null
    }
    val latestSpec by rememberUpdatedState(adjustSpec)
    val latestZoom by rememberUpdatedState(zoomScale)

    // Próxima ferramenta com valor de gesto, na ordem dos grupos
    // (Luz → Cor → Efeitos → Detalhe, circular): o arrastar vertical pula
    // as que não têm slider (Curva, Pro travado).
    val nextAdjustTool: (String, Int) -> String = { currentId, direction ->
        val order = ADJUST_TOOL_ORDER
        val size = order.size
        val start = order.indexOf(currentId).coerceAtLeast(0)
        var index = start
        var found = currentId
        var steps = 0
        while (steps < size) {
            index = (index + direction + size) % size
            steps++
            val candidate = order[index]
            val spec = adjustGestureSpec(
                context, state.recipe, candidate, hslChannel, hslAttr, state.isPro
            ) { viewModel.updateRecipeDraft(it) }
            if (spec != null) {
                found = candidate
                break
            }
        }
        found
    }
    val latestNextTool by rememberUpdatedState(nextAdjustTool)

    // Com a ferramenta Texto aberta, o gesto na foto é do texto
    // (arrastar move) — o segurar-para-comparar fica desligado.
    val textToolActive = selectedTool == EditorTool.TEXT

    // Retângulos das camadas de texto na foto (coordenadas da área
    // da foto, em px): glifo + folga, mais a alça abaixo dele. O
    // gesto na foto ignora toques aqui (o texto é dono do gesto);
    // o resto é do gesto de valor/ferramenta. A alça só existe com
    // a ferramenta Texto aberta. A camada de cima (última da lista)
    // ganha o toque quando duas se sobrepõem.
    val textHitBounds: List<Rect> =
        if (displayedSize != IntSize.Zero && textToolActive) {
            textLayers.mapIndexedNotNull { index, layer ->
                val layout = textLayouts.getOrNull(index)
                    ?: return@mapIndexedNotNull null
                if (layer.isEmpty || !layer.visible || layer.opacity <= 0f) {
                    return@mapIndexedNotNull null
                }
                val halfW = layout.widthPx / 2f + with(density) { 16.dp.toPx() }
                val halfH = layout.heightPx / 2f + with(density) { 16.dp.toPx() }
                val cx = displayedOffset.x + layer.centerX * displayedSize.width
                val cy = displayedOffset.y + layer.centerY * displayedSize.height
                val rect = Rect(
                    cx - halfW, cy - halfH,
                    cx + halfW, cy + halfH + with(density) { 48.dp.toPx() }
                )
                rotatedRectBounds(rect, cx, cy, layer.rotationDegrees)
            }
        } else {
            emptyList()
        }
    // Índice da camada tocada, ou -1: a de cima ganha.
    val textHitIndex: (Offset) -> Int = { pos ->
        textHitBounds.indexOfLast { it.contains(pos) }
    }

    // O gesto na foto ignora toques nestas duas pílulas (elas têm o
    // próprio gesto). Os limites são lidos via rememberUpdatedState
    // dentro do loop (a área da foto só é medida depois da 1ª
    // composição). Chip: canto inferior esquerdo, 136×40dp. Dica:
    // topo central, abaixo dos botões, 280×36dp.
    val histogramChipBounds: Rect? =
        if (state.histogram.isNotEmpty() && chromeVisible &&
            photoAreaSize != IntSize.Zero
        ) {
            val left = with(density) { 8.dp.toPx() }
            val top = photoAreaSize.height - with(density) { 48.dp.toPx() }
            Rect(
                left, top,
                left + with(density) { 136.dp.toPx() },
                photoAreaSize.height - with(density) { 8.dp.toPx() }
            )
        } else {
            null
        }
    val hintPillBounds: Rect? =
        if (!state.originalHintShown && chromeVisible && photoAreaSize != IntSize.Zero) {
            val width = with(density) { 280.dp.toPx() }
            val height = with(density) { 36.dp.toPx() }
            val left = (photoAreaSize.width - width) / 2f
            val top = with(density) { 56.dp.toPx() }
            Rect(left, top, left + width, top + height)
        } else {
            null
        }
    val latestHistogramChipBounds by rememberUpdatedState(histogramChipBounds)
    val latestHintPillBounds by rememberUpdatedState(hintPillBounds)
    val latestTextHitIndex by rememberUpdatedState(textHitIndex)
    val latestTextEditing by rememberUpdatedState(textEditing)

    // A moldura do Cortar só existe com o painel aberto na aba CORTAR:
    // o render suspende o corte e a moldura mostra o corte sobre a
    // foto cheia. Fora daqui, o render aplica a geometria completa.
    // Na foto cheia a moldura também some.
    val cropOverlayVisible = selectedTool == EditorTool.CROP &&
        cropTab == CropTab.CROP && chromeVisible && state.preview != null
    LaunchedEffect(cropOverlayVisible) {
        viewModel.setCropPreviewMode(cropOverlayVisible)
    }

    // Confirmar/descartar fecha o painel; no Editar, volta pra só a
    // sub-aba (o grupo fecha, a sub-aba fica).
    val onConfirmPanel: () -> Unit = {
        textEditing = false
        if (retouchOpen) {
            // ✓ do retoque: confirma os traços e volta ao painel
            // de fundos (a prova do Pro não desconta aqui).
            viewModel.confirmRetouchSession(retouchStrokes)
            retouchOpen = false
        } else {
            viewModel.confirmPanelSession()
            panelVisible = false
            editGroup = null
        }
    }
    val onDiscardPanel: () -> Unit = {
        textEditing = false
        if (retouchOpen) {
            // X do retoque: cancela só os traços desta entrada.
            viewModel.cancelRetouchSession()
            retouchOpen = false
        } else if (selectedTool == EditorTool.FILTER) {
            // Nas Predefinições, o X volta à receita de antes do preset.
            viewModel.clearPreset()
        } else {
            viewModel.discardPanelSession()
            panelVisible = false
            editGroup = null
        }
        if (selectedTool == EditorTool.FILTER && !retouchOpen) {
            panelVisible = false
            editGroup = null
        }
    }

    // Voltar do sistema fecha em camadas antes de sair (0.15.13 +
    // redesenho passo 1): painel aberto confirma e volta pra
    // sub-aba; só sub-aba aberta fecha a sub-aba; senão sai.
    BackHandler(
        enabled = panelVisible || editSubTabVisible || textEditing ||
            retouchOpen
    ) {
        if (retouchOpen) {
            onDiscardPanel()
        } else if (textEditing) {
            textEditing = false
        } else if (panelVisible) {
            onConfirmPanel()
        } else {
            editSubTabVisible = false
            editGroup = null
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // Fundo do editor #101013 (preview 11/12): o painel de
        // ajustes é transparente sobre ele, igual ao preview.
        containerColor = MaterialTheme.colorScheme.surface
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                // O teclado empurra o editor para cima (a foto
                // encolhe junto) em vez de cobrir o painel: é o
                // que deixa a barra Pronto colada acima dele.
                .imePadding()
        ) {
            if (state.photoUri == null || state.preview == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center
                ) {
                    FloatingPhotoButton(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(LumeSpacing.sm)
                    )
                    if (state.isLoadingPhoto) {
                        CircularProgressIndicator()
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
                            modifier = Modifier.padding(LumeSpacing.md)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.editor_no_photo_open),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            SupportingText(
                                text = stringResource(R.string.editor_no_photo_hint),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(onClick = openPicker) {
                                Text(stringResource(R.string.editor_open_photo))
                            }
                        }
                    }
                }
            } else {
                val preview = state.preview
                // Editado = último render do motor; sem render ainda,
                // mostra o original (primeiro quadro).
                val edited = state.editedPreview ?: preview
                // Top bar única (0.15.8) acima da foto: some na foto
                // cheia (!fullscreen); o conteúdo troca com o painel.
                if (!fullscreen) {
                    EditorTopBar(
                        title = editorTitle,
                        panelOpen = panelVisible,
                        panelLive = selectedTool != EditorTool.CROP &&
                            selectedTool != EditorTool.TEXT &&
                            selectedTool != EditorTool.FACE &&
                            selectedTool != EditorTool.REMOVE_BG,
                        onDiscard = onDiscardPanel,
                        discardRequireHold = viewModel.hasPanelChanges(),
                        onConfirm = onConfirmPanel,
                        // ← fecha em camadas antes de sair
                        // (0.15.13 + redesenho passo 1): painel
                        // aberto confirma a ferramenta; só sub-aba
                        // aberta fecha a sub-aba; senão sai.
                        onBack = {
                            when {
                                panelVisible -> onConfirmPanel()
                                editSubTabVisible -> {
                                    editSubTabVisible = false
                                    editGroup = null
                                }
                                else -> onBack()
                            }
                        },
                        canUndo = state.canUndo,
                        onUndoTap = { if (state.canUndo) viewModel.undo() },
                        canRedo = state.canRedo,
                        onRedoTap = { if (state.canRedo) viewModel.redo() },
                        onExport = { showExportSheet = true },
                        exportEnabled = !state.isExporting,
                        splitActive = splitMode,
                        onSplitTap = {
                            // Ao ligar, zera o zoom para o divisor
                            // responder no primeiro arrastar (com
                            // zoom o arrastar vira PAN, não SPLIT).
                            if (!splitMode) {
                                zoomScale = 1f
                                zoomOffset = Offset.Zero
                            }
                            splitMode = !splitMode
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .onSizeChanged { photoAreaSize = it }
                        .pointerInput(
                            splitMode, cropOverlayVisible, textToolActive,
                            fullscreen, retouchOpen, selectedTool,
                            panelVisible, removeTabName
                        ) {
                            if (selectedTool == EditorTool.REMOVE_BG &&
                                panelVisible &&
                                RemoveTab.valueOf(removeTabName) ==
                                RemoveTab.OBJECT
                            ) {
                                // O overlay do Apagar objeto é
                                // dono dos gestos na foto.
                                return@pointerInput
                            }
                            if (retouchOpen) {
                                // O overlay do retoque é dono dos
                                // gestos na foto (pincel × pinça).
                                return@pointerInput
                            }
                            if (cropOverlayVisible) {
                                // A moldura é dona dos gestos na foto.
                                return@pointerInput
                            }
                            val slopPx = with(density) { 8.dp.toPx() }
                            val doubleTapSlopPx = with(density) { 48.dp.toPx() }
                            val toolSwitchPx = with(density) { 48.dp.toPx() }
                            var lastTapUpTime = 0L
                            var lastTapPos = Offset.Zero
                            while (true) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val downPos = down.position
                                    val downTime = down.uptimeMillis
                                    // Dedo ativo do gesto (muda se, após
                                    // uma pinça, o dedo original levantar).
                                    var activeId = down.id
                                    // Toques no texto são do texto
                                    // (arrastar/pinça) — a foto ignora.
                                    if (latestTextHitIndex(downPos) >= 0) {
                                        return@awaitEachGesture
                                    }
                                    // Editando texto: tocar na foto
                                    // fora de um texto fecha o
                                    // teclado (e não dispara outro
                                    // gesto da foto nesse toque).
                                    if (textToolActive && latestTextEditing) {
                                        textEditing = false
                                        return@awaitEachGesture
                                    }
                                    val chipBounds = latestHistogramChipBounds
                                    if (chipBounds != null &&
                                        chipBounds.contains(downPos)
                                    ) {
                                        return@awaitEachGesture
                                    }
                                    val hintBounds = latestHintPillBounds
                                    if (hintBounds != null &&
                                        hintBounds.contains(downPos)
                                    ) {
                                        return@awaitEachGesture
                                    }
                                    val isDoubleTapCandidate =
                                        downTime - lastTapUpTime < 300L &&
                                            (downPos - lastTapPos).getDistance() <
                                            doubleTapSlopPx
                                    var mode: PhotoGestureMode? = null
                                    var originalShown = false
                                    var pressJob: Job? = null
                                    // Segurar 120ms mostra a original — o
                                    // arrastar não pisca a foto. Com Texto
                                    // aberto ou no dividido, não há o que
                                    // segurar: o gesto é do texto/divisor.
                                    // No 2º toque do duplo toque, também não.
                                    if (!isDoubleTapCandidate && !textToolActive &&
                                        !splitMode
                                    ) {
                                        pressJob = scope.launch {
                                            delay(120)
                                            showOriginal = true
                                            originalShown = true
                                        }
                                    }
                                    // Estado do arrastar de valor.
                                    var dragValue = 0f
                                    var dragSpec: AdjustGestureSpec? = null
                                    var lastValueTime = 0L
                                    var lastValuePos = 0f
                                    var prevValueTime = 0L
                                    var prevValuePos = 0f
                                    // Estado do trocar de ferramenta.
                                    var toolAccumY = 0f
                                    // Estado do dividido.
                                    var lastSplitTime = 0L
                                    var lastSplitPos = 0f
                                    var prevSplitTime = 0L
                                    var prevSplitPos = 0f
                                    // Estado do pan (foto com zoom).
                                    var lastPanPos = downPos
                                    // Estado da pinça.
                                    val pinchTracker = PinchTracker()
                                    var pinchStartStraighten = 0f
                                    var pinchAngleTotal = 0f
                                    var straightenActive = false

                                    fun cancelPress() {
                                        pressJob?.cancel()
                                        pressJob = null
                                        if (originalShown) {
                                            showOriginal = false
                                            originalShown = false
                                        }
                                    }

                                    fun finishGesture() {
                                        cancelPress()
                                        gestureValue = null
                                        when (mode) {
                                            PhotoGestureMode.VALUE -> {
                                                val spec = dragSpec
                                                if (spec != null) {
                                                    // Ímã no zero pela
                                                    // PROJEÇÃO do momento
                                                    // na soltura, não pelo
                                                    // ponto onde parou.
                                                    if (lastValueTime > prevValueTime) {
                                                        val dt = (
                                                            lastValueTime - prevValueTime
                                                            ).coerceAtLeast(1L)
                                                        val velocity =
                                                            (lastValuePos - prevValuePos) /
                                                                dt * 1000f
                                                        val span = spec.range.endInclusive -
                                                            spec.range.start
                                                        val projected = dragValue +
                                                            velocity * 0.15f / size.width *
                                                            span * 1.2f
                                                        if (abs(projected) <= span * 0.05f) {
                                                            spec.applyDraft(0f)
                                                            dragValue = 0f
                                                            haptics.performHapticFeedback(
                                                                HapticFeedbackType.TextHandleMove
                                                            )
                                                        }
                                                    }
                                                    viewModel.commitRecipe()
                                                }
                                            }
                                            PhotoGestureMode.SPLIT -> {
                                                if (lastSplitTime > prevSplitTime) {
                                                    val dt = (
                                                        lastSplitTime - prevSplitTime
                                                        ).coerceAtLeast(1L)
                                                    val velocity =
                                                        (lastSplitPos - prevSplitPos) /
                                                            dt * 1000f
                                                    val projected = splitFraction +
                                                        velocity * 0.15f / size.width
                                                    if (abs(projected - 0.5f) < 0.04f) {
                                                        splitFraction = 0.5f
                                                        haptics.performHapticFeedback(
                                                            HapticFeedbackType.TextHandleMove
                                                        )
                                                    }
                                                }
                                            }
                                            else -> Unit
                                        }
                                        mode = null
                                    }

                                    var gestureDone = false
                                    while (!gestureDone) {
                                        val event = awaitPointerEvent()
                                        val pressed =
                                            event.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) {
                                            if (mode == null) {
                                                cancelPress()
                                                if (isDoubleTapCandidate) {
                                                    // Duplo toque: com
                                                    // zoom, volta a
                                                    // encaixar; senão,
                                                    // alterna a foto cheia.
                                                    if (zoomScale > 1f) {
                                                        zoomScale = 1f
                                                        zoomOffset = Offset.Zero
                                                    } else {
                                                        fullscreen = !fullscreen
                                                    }
                                                } else {
                                                    lastTapUpTime = event.changes
                                                        .firstOrNull()?.uptimeMillis
                                                        ?: downTime
                                                    lastTapPos = downPos
                                                }
                                            } else {
                                                finishGesture()
                                            }
                                            gestureDone = true
                                            continue
                                        }
                                        if (pressed.size >= 2 &&
                                            mode != PhotoGestureMode.PINCH
                                        ) {
                                            // Segundo dedo: pinça (zoom;
                                            // girar endireita no Corrigir).
                                            cancelPress()
                                            gestureValue = null
                                            mode = PhotoGestureMode.PINCH
                                            pinchTracker.reset()
                                            pinchStartStraighten =
                                                state.geometry.straightenDegrees
                                            pinchAngleTotal = 0f
                                            straightenActive =
                                                selectedTool == EditorTool.CROP &&
                                                    cropTab == CropTab.STRAIGHTEN
                                            continue
                                        }
                                        when (mode) {
                                            null -> {
                                                val change = pressed.firstOrNull {
                                                    it.id == activeId
                                                } ?: continue
                                                val total =
                                                    (change.position - downPos).getDistance()
                                                if (total > slopPx) {
                                                    cancelPress()
                                                    mode = when {
                                                        zoomScale > 1f ->
                                                            PhotoGestureMode.PAN
                                                        splitMode ->
                                                            PhotoGestureMode.SPLIT
                                                        selectedTool == EditorTool.ADJUST &&
                                                            latestSpec != null -> {
                                                            val dx = change.position.x -
                                                                downPos.x
                                                            val dy = change.position.y -
                                                                downPos.y
                                                            if (abs(dx) >= abs(dy)) {
                                                                dragSpec = latestSpec
                                                                dragValue =
                                                                    dragSpec?.value ?: 0f
                                                                lastValueTime =
                                                                    change.uptimeMillis
                                                                lastValuePos =
                                                                    change.position.x
                                                                prevValueTime = lastValueTime
                                                                prevValuePos = lastValuePos
                                                                dragSpec?.let {
                                                                    gestureValue = it.label to
                                                                        it.format(dragValue)
                                                                }
                                                                PhotoGestureMode.VALUE
                                                            } else {
                                                                toolAccumY = 0f
                                                                PhotoGestureMode.TOOL
                                                            }
                                                        }
                                                        else -> null
                                                    }
                                                    // Sem modo (ferramenta
                                                    // sem slider): o gesto
                                                    // continua esperando —
                                                    // a pinça ainda pode
                                                    // entrar.
                                                }
                                            }
                                            PhotoGestureMode.VALUE -> {
                                                val change = pressed.firstOrNull {
                                                    it.id == activeId
                                                } ?: continue
                                                val spec = dragSpec ?: continue
                                                val dx = change.position.x - lastValuePos
                                                val span = spec.range.endInclusive -
                                                    spec.range.start
                                                val newValue = (
                                                    dragValue + dx / size.width *
                                                        span * 1.2f
                                                    ).coerceIn(
                                                    spec.range.start,
                                                    spec.range.endInclusive
                                                )
                                                prevValueTime = lastValueTime
                                                prevValuePos = lastValuePos
                                                lastValueTime = change.uptimeMillis
                                                lastValuePos = change.position.x
                                                if (newValue != dragValue) {
                                                    dragValue = newValue
                                                    spec.applyDraft(dragValue)
                                                    gestureValue = spec.label to
                                                        spec.format(dragValue)
                                                }
                                                change.consume()
                                            }
                                            PhotoGestureMode.TOOL -> {
                                                val change = pressed.firstOrNull {
                                                    it.id == activeId
                                                } ?: continue
                                                val dy = change.position.y - lastPanPos.y
                                                toolAccumY += dy
                                                lastPanPos = change.position
                                                if (abs(toolAccumY) >= toolSwitchPx) {
                                                    val direction =
                                                        if (toolAccumY > 0) 1 else -1
                                                    val next = latestNextTool(
                                                        adjustSub, direction
                                                    )
                                                    if (next != adjustSub) {
                                                        adjustSub = next
                                                        // O spec da ferramenta
                                                        // nova é calculado
                                                        // aqui (o latestSpec
                                                        // só atualiza na
                                                        // próxima recomposição).
                                                        adjustGestureSpec(
                                                            context, state.recipe, next,
                                                            hslChannel, hslAttr, state.isPro
                                                        ) {
                                                            viewModel.updateRecipeDraft(it)
                                                        }?.let {
                                                            gestureValue = it.label to
                                                                it.format(it.value)
                                                        }
                                                    }
                                                    toolAccumY = 0f
                                                }
                                                change.consume()
                                            }
                                            PhotoGestureMode.SPLIT -> {
                                                val change = pressed.firstOrNull {
                                                    it.id == activeId
                                                } ?: continue
                                                prevSplitTime = lastSplitTime
                                                prevSplitPos = lastSplitPos
                                                lastSplitTime = change.uptimeMillis
                                                lastSplitPos = change.position.x
                                                splitFraction =
                                                    (change.position.x / size.width)
                                                        .coerceIn(0.08f, 0.92f)
                                                change.consume()
                                            }
                                            PhotoGestureMode.PAN -> {
                                                val change = pressed.firstOrNull {
                                                    it.id == activeId
                                                } ?: continue
                                                val dx = change.position.x - lastPanPos.x
                                                val dy = change.position.y - lastPanPos.y
                                                lastPanPos = change.position
                                                val maxX = (zoomScale - 1f) *
                                                    size.width / 2f
                                                val maxY = (zoomScale - 1f) *
                                                    size.height / 2f
                                                zoomOffset = Offset(
                                                    (zoomOffset.x + dx)
                                                        .coerceIn(-maxX, maxX),
                                                    (zoomOffset.y + dy)
                                                        .coerceIn(-maxY, maxY)
                                                )
                                                change.consume()
                                            }
                                            PhotoGestureMode.PINCH -> {
                                                if (pressed.size < 2) {
                                                    // Um dedo levantou: o
                                                    // restante volta a
                                                    // classificar (pan se
                                                    // ainda há zoom).
                                                    mode = null
                                                    pinchTracker.reset()
                                                    pressed.firstOrNull()?.let {
                                                        activeId = it.id
                                                        lastPanPos = it.position
                                                    }
                                                    continue
                                                }
                                                val sorted = pressed.sortedBy {
                                                    it.id.value
                                                }
                                                val delta = pinchTracker.update(
                                                    sorted[0].position,
                                                    sorted[1].position
                                                )
                                                if (delta != null) {
                                                    zoomScale = (
                                                        zoomScale * delta.scaleFactor
                                                        ).coerceIn(1f, 4f)
                                                    if (zoomScale <= 1f) {
                                                        zoomOffset = Offset.Zero
                                                    } else {
                                                        val maxX = (zoomScale - 1f) *
                                                            size.width / 2f
                                                        val maxY = (zoomScale - 1f) *
                                                            size.height / 2f
                                                        zoomOffset = Offset(
                                                            (zoomOffset.x +
                                                                delta.centroidDelta.x)
                                                                .coerceIn(-maxX, maxX),
                                                            (zoomOffset.y +
                                                                delta.centroidDelta.y)
                                                                .coerceIn(-maxY, maxY)
                                                        )
                                                    }
                                                    if (straightenActive) {
                                                        pinchAngleTotal +=
                                                            delta.angleDeltaDegrees
                                                        val straightened =
                                                            (pinchStartStraighten +
                                                                pinchAngleTotal)
                                                                .coerceIn(-10f, 10f)
                                                        viewModel.updateStraighten(
                                                            straightened
                                                        )
                                                    }
                                                }
                                                pressed.forEach { it.consume() }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Zoom por pinça (0.15.6): só a foto + o texto
                    // escalam; moldura e botões ficam fora.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = zoomOffset.x
                                translationY = zoomOffset.y
                            },
                        contentAlignment = Alignment.Center
                    ) {
                    if (preview != null && edited != null) {
                        if (splitMode) {
                            Image(
                                bitmap = preview,
                                contentDescription = stringResource(
                                    R.string.editor_photo_split_desc
                                ),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawWithContent {
                                        clipRect(left = size.width * splitFraction) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                            ) {
                                Image(
                                    bitmap = edited,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val dividerX = maxWidth * splitFraction
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(2.dp)
                                        .offset(x = dividerX - 1.dp)
                                        .background(Color.White)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .offset(x = dividerX - 20.dp)
                                        .align(Alignment.CenterStart)
                                        .testTag("editor_split_handle")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Text(
                                            text = "◂ ▸",
                                            color = Color.Black,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(LumeSpacing.sm)
                            ) {
                                Text(
                                    text = stringResource(R.string.editor_compare_before),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(
                                        horizontal = LumeSpacing.xs,
                                        vertical = LumeSpacing.xxs
                                    )
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(LumeSpacing.sm)
                            ) {
                                Text(
                                    text = stringResource(R.string.editor_compare_after),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(
                                        horizontal = LumeSpacing.xs,
                                        vertical = LumeSpacing.xxs
                                    )
                                )
                            }
                        } else {
                            Image(
                                bitmap = if (showOriginal &&
                                    selectedTool != EditorTool.FACE
                                ) {
                                    preview
                                } else {
                                    edited
                                },
                                contentDescription = stringResource(
                                    R.string.editor_photo_hold_desc
                                ),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (textLayers.any { !it.isEmpty } && !showOriginal && displayedSize != IntSize.Zero) {
                        // Texto sobre a foto (Fase 1): por cima da
                        // imagem, abaixo dos botões flutuantes. No
                        // modo dividido, o texto é edição: só no
                        // lado "depois". Arrastar na foto move o
                        // texto (só com a ferramenta Texto aberta).
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (splitMode) {
                                        Modifier.drawWithContent {
                                            clipRect(left = size.width * splitFraction) {
                                                this@drawWithContent.drawContent()
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset { displayedOffset }
                                    .size(
                                        width = with(density) { displayedSize.width.toDp() },
                                        height = with(density) { displayedSize.height.toDp() }
                                    )
                                    .pointerInput(textToolActive, displayedSize) {
                                        if (!textToolActive) return@pointerInput
                                        while (true) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown()
                                                // Só o glifo e a alça
                                                // movem o texto; o resto
                                                // da foto é do gesto de
                                                // valor/ferramenta.
                                                val downInPhoto = down.position + Offset(
                                                    displayedOffset.x.toFloat(),
                                                    displayedOffset.y.toFloat()
                                                )
                                                val hitIndex = latestTextHitIndex(downInPhoto)
                                                if (hitIndex < 0) {
                                                    return@awaitEachGesture
                                                }
                                                selectedTextIndex = hitIndex
                                                textOvershootIndex = hitIndex
                                                var draggedIndex = hitIndex
                                                var unclampedX = textLayers.getOrNull(draggedIndex)?.centerX ?: 0.5f
                                                var unclampedY = textLayers.getOrNull(draggedIndex)?.centerY ?: 0.5f
                                                var lastPositions =
                                                    mapOf(down.id to down.position)
                                                val pinchTracker = PinchTracker()
                                                // Toque x arrasto: toque
                                                // curto sem sair do lugar
                                                // seleciona E abre o
                                                // teclado; arrastar move
                                                // (o deslocamento só é
                                                // aplicado depois do
                                                // slop, para o toque não
                                                // empurrar o texto).
                                                val downTime = down.uptimeMillis
                                                var upTime = downTime
                                                var maxPointers = 1
                                                var dragStarted = false
                                                var pendingDx = 0f
                                                var pendingDy = 0f
                                                val tapSlopPx =
                                                    viewConfiguration.touchSlop * 2f
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val pressed = event.changes.filter {
                                                        it.pressed
                                                    }
                                                    if (pressed.isEmpty()) {
                                                        upTime = event.changes
                                                            .firstOrNull()
                                                            ?.uptimeMillis
                                                            ?: upTime
                                                        break
                                                    }
                                                    if (pressed.size > maxPointers) {
                                                        maxPointers = pressed.size
                                                    }
                                                    // moveBy é extensão do
                                                    // escopo restrito do gesto
                                                    // (AwaitPointerEventScope):
                                                    // a função suspensa local
                                                    // pura não pode ser chamada
                                                    // de dentro do
                                                    // awaitEachGesture. O corpo
                                                    // continua restrito, então
                                                    // o snapTo (membro do
                                                    // Animatable, não do
                                                    // escopo) vai no
                                                    // scope.launch, como o
                                                    // animateTo da soltura.
                                                    suspend fun AwaitPointerEventScope.moveBy(dx: Float, dy: Float) {
                                                        val zoom = latestZoom
                                                            .coerceAtLeast(1f)
                                                        unclampedX += dx /
                                                            displayedSize.width / zoom
                                                        unclampedY += dy /
                                                            displayedSize.height / zoom
                                                        val cx = unclampedX
                                                            .coerceIn(0f, 1f)
                                                        val cy = unclampedY
                                                            .coerceIn(0f, 1f)
                                                        updateTextLayer(draggedIndex) {
                                                            it.copy(centerX = cx, centerY = cy)
                                                        }
                                                        // Limite elástico: o
                                                        // excesso vira
                                                        // deslocamento
                                                        // visual (volta com
                                                        // mola na soltura).
                                                        val ox = (unclampedX - cx) *
                                                            displayedSize.width * 0.35f
                                                        val oy = (unclampedY - cy) *
                                                            displayedSize.height * 0.35f
                                                        scope.launch {
                                                            textOvershoot.snapTo(Offset(ox, oy))
                                                        }
                                                    }
                                                    if (pressed.size == 1) {
                                                        val c = pressed[0]
                                                        val last = lastPositions[c.id]
                                                        if (last != null) {
                                                            val dx = c.position.x - last.x
                                                            val dy = c.position.y - last.y
                                                            if (dragStarted) {
                                                                moveBy(dx, dy)
                                                            } else {
                                                                pendingDx += dx
                                                                pendingDy += dy
                                                                val distance =
                                                                    (c.position - down.position)
                                                                        .getDistance()
                                                                if (distance > tapSlopPx) {
                                                                    dragStarted = true
                                                                    moveBy(
                                                                        pendingDx,
                                                                        pendingDy
                                                                    )
                                                                    pendingDx = 0f
                                                                    pendingDy = 0f
                                                                }
                                                            }
                                                        }
                                                        lastPositions =
                                                            mapOf(c.id to c.position)
                                                        pinchTracker.reset()
                                                    } else {
                                                        dragStarted = true
                                                        pendingDx = 0f
                                                        pendingDy = 0f
                                                        val sorted = pressed.sortedBy {
                                                            it.id.value
                                                        }
                                                        val delta = pinchTracker.update(
                                                            sorted[0].position,
                                                            sorted[1].position
                                                        )
                                                        if (delta != null) {
                                                            moveBy(
                                                                delta.centroidDelta.x,
                                                                delta.centroidDelta.y
                                                            )
                                                            // Pinça no texto
                                                            // muda o tamanho.
                                                            updateTextLayer(draggedIndex) {
                                                                it.copy(
                                                                    sizeFraction = (
                                                                        it.sizeFraction *
                                                                            delta.scaleFactor
                                                                        ).coerceIn(0.03f, 0.20f)
                                                                )
                                                            }
                                                        }
                                                        lastPositions = sorted.associate {
                                                            it.id to it.position
                                                        }
                                                    }
                                                    pressed.forEach { it.consume() }
                                                }
                                                // Toque direto no texto:
                                                // seleciona (já feito no
                                                // down) e abre o teclado
                                                // naquela camada.
                                                if (!dragStarted &&
                                                    maxPointers == 1 &&
                                                    upTime - downTime <= 500L
                                                ) {
                                                    panelVisible = true
                                                    textEditing = true
                                                }
                                            }
                                            textOvershootIndex = -1
                                            scope.launch {
                                                textOvershoot.animateTo(
                                                    Offset.Zero, spring()
                                                )
                                            }
                                        }
                                    }
                            ) {
                                // Camadas de texto (0.15.10): cada uma
                                // desenha no seu centro; a selecionada
                                // leva a alça. A curva sai pelo Canvas
                                // nativo (o Text do Compose não faz arco).
                                for ((index, layer) in textLayers.withIndex()) {
                                    if (layer.isEmpty || !layer.visible ||
                                        layer.opacity <= 0f
                                    ) {
                                        continue
                                    }
                                    val layout = textLayouts.getOrNull(index)
                                        ?: continue
                                    val overshoot = if (index == textOvershootIndex) {
                                        textOvershoot.value
                                    } else {
                                        Offset.Zero
                                    }
                                    val layerOffset = IntOffset(
                                        (
                                            (layer.centerX - 0.5f) *
                                                displayedSize.width + overshoot.x
                                            ).roundToInt(),
                                        (
                                            (layer.centerY - 0.5f) *
                                                displayedSize.height + overshoot.y
                                            ).roundToInt()
                                    )
                                    if (layer.curveArcDegrees != 0f) {
                                        val typeface = textTypefaces[layer.font]
                                            ?: android.graphics.Typeface.DEFAULT
                                        Canvas(
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            drawIntoCanvas { canvas ->
                                                TextOverlayDraw.drawOverlayOnCanvas(
                                                    canvas.nativeCanvas,
                                                    layer,
                                                    displayedSize.width,
                                                    displayedSize.height,
                                                    typeface
                                                )
                                            }
                                        }
                                    } else {
                                        val layerTextAlign = when (layer.align) {
                                            app.lume.core.TextAlign.LEFT -> TextAlign.Left
                                            app.lume.core.TextAlign.CENTER -> TextAlign.Center
                                            app.lume.core.TextAlign.RIGHT -> TextAlign.Right
                                        }
                                        val shadowK = layer.shadowIntensity /
                                            TextOverlay.DEFAULT_SHADOW_INTENSITY
                                        val layerStyle = TextStyle(
                                            fontFamily = layer.font.fontFamily(),
                                            fontSize = layout.fontSize,
                                            fontWeight = if (layer.bold) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            fontStyle = if (layer.italic) {
                                                FontStyle.Italic
                                            } else {
                                                FontStyle.Normal
                                            },
                                            letterSpacing = layer.letterSpacingEm.em,
                                            textAlign = layerTextAlign,
                                            shadow = if (layer.shadowIntensity > 0f) {
                                                Shadow(
                                                    color = Color(layer.shadowColorArgb).copy(
                                                        alpha = (0.7f * shadowK)
                                                            .coerceIn(0f, 1f)
                                                    ),
                                                    offset = Offset(0f, 2f * shadowK),
                                                    blurRadius = 12f * shadowK
                                                )
                                            } else {
                                                null
                                            }
                                        )
                                        val fillTransparent =
                                            (layer.colorArgb ushr 24) == 0
                                        val strokeWidth = layout.fontSizePx *
                                            layer.outlineWidthFraction
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .offset { layerOffset }
                                                .graphicsLayer {
                                                    rotationZ = layer.rotationDegrees
                                                    alpha = layer.opacity
                                                        .coerceIn(0f, 1f)
                                                }
                                                .then(
                                                    if (layer.backgroundEnabled) {
                                                        Modifier
                                                            .background(
                                                                Color(layer.backgroundColorArgb),
                                                                CircleShape
                                                            )
                                                            .padding(
                                                                horizontal = with(density) {
                                                                    (layout.fontSizePx * 0.35f)
                                                                        .toDp()
                                                                },
                                                                vertical = with(density) {
                                                                    (layout.fontSizePx * 0.25f)
                                                                        .toDp()
                                                                }
                                                            )
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        ) {
                                            if (layer.outlineWidthFraction > 0f &&
                                                fillTransparent
                                            ) {
                                                // Só contorno.
                                                Text(
                                                    text = layer.displayText,
                                                    style = layerStyle.copy(
                                                        drawStyle = Stroke(
                                                            width = strokeWidth,
                                                            join = StrokeJoin.Round
                                                        )
                                                    ),
                                                    color = Color(layer.outlineColorArgb),
                                                    maxLines = TextOverlay.MAX_LINES
                                                )
                                            } else if (layer.outlineWidthFraction > 0f) {
                                                // Contorno atrás, preenchimento na frente.
                                                Box {
                                                    Text(
                                                        text = layer.displayText,
                                                        style = layerStyle.copy(
                                                            drawStyle = Stroke(
                                                                width = strokeWidth,
                                                                join = StrokeJoin.Round
                                                            ),
                                                            shadow = null
                                                        ),
                                                        color = Color(layer.outlineColorArgb),
                                                        maxLines = TextOverlay.MAX_LINES
                                                    )
                                                    Text(
                                                        text = layer.displayText,
                                                        style = layerStyle,
                                                        color = Color(layer.colorArgb),
                                                        maxLines = TextOverlay.MAX_LINES
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    text = layer.displayText,
                                                    style = layerStyle,
                                                    color = Color(layer.colorArgb),
                                                    maxLines = TextOverlay.MAX_LINES
                                                )
                                            }
                                        }
                                    }
                                }
                                // Alça (0.15.6): círculo abaixo do texto
                                // selecionado para arrastar; 24dp visual,
                                // 48dp de toque.
                                if (textToolActive) {
                                    val selectedIndex = selectedTextIndex.coerceIn(
                                        0, (textLayers.size - 1).coerceAtLeast(0)
                                    )
                                    val selectedLayer = textLayers.getOrNull(selectedIndex)
                                    val selectedLayout = textLayouts.getOrNull(selectedIndex)
                                    if (selectedLayer != null && selectedLayout != null &&
                                        !selectedLayer.isEmpty &&
                                        selectedLayer.visible &&
                                        selectedLayer.opacity > 0f
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .offset {
                                                    IntOffset(
                                                        (
                                                            (selectedLayer.centerX - 0.5f) *
                                                                displayedSize.width
                                                            ).roundToInt(),
                                                        (
                                                            (selectedLayer.centerY - 0.5f) *
                                                                displayedSize.height +
                                                                selectedLayout.heightPx / 2f +
                                                                with(density) { 24.dp.toPx() }
                                                            ).roundToInt()
                                                    )
                                                }
                                                .size(48.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Color.White.copy(alpha = 0.9f)
                                                    )
                                                    .border(
                                                        2.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        CircleShape
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    } // Fim do Box de zoom (foto + texto).
                    if (cropOverlayVisible) {
                        CropOverlay(
                            bitmapWidth = photoWidth,
                            bitmapHeight = photoHeight,
                            geometry = state.geometry,
                            onCropChange = {
                                viewModel.updateGeometry(state.geometry.copy(crop = it))
                            }
                        )
                    }
                    // Histograma sobre a foto (0.15.6): chip pequeno no
                    // canto inferior esquerdo. Toque alterna cinza/RGB;
                    // segurar esconde (a pílula "Histograma" restaura).
                    if (histogramVisible && state.histogram.isNotEmpty() && chromeVisible) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(LumeSpacing.sm)
                                .size(width = 120.dp, height = 36.dp)
                                .pointerInput(histogramRgb) {
                                    detectTapGestures(
                                        onTap = { histogramRgb = !histogramRgb },
                                        onLongPress = { histogramVisible = false }
                                    )
                                }
                        ) {
                            HistogramStrip(
                                values = state.histogram,
                                rgbValues = state.histogramRgb,
                                rgb = histogramRgb,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        }
                    } else if (!histogramVisible && chromeVisible &&
                        state.histogram.isNotEmpty()
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(LumeSpacing.sm)
                        ) {
                            TextButton(onClick = { histogramVisible = true }) {
                                Text(
                                    text = stringResource(R.string.editor_histogram),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    // Dica do gesto segurar-pra-ver-original: aparece
                    // uma vez só; some para sempre depois do primeiro
                    // uso (ou do toque nela).
                    if (!state.originalHintShown && chromeVisible) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 56.dp)
                        ) {
                            TextButton(
                                onClick = { viewModel.markOriginalHintShown() }
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.editor_hold_original_hint
                                    ),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    // Selo do Automático (11/12): chip escuro
                    // translúcido sobre a foto com Desfazer em
                    // laranja. Some ao desfazer, ao tocar
                    // Automático de novo ou ao mexer em Luz/Cor.
                    // NÃO é gated por chromeVisible: o toque no
                    // Automático acontece com só a sub-aba aberta
                    // (panelVisible=false) e o selo precisa
                    // aparecer nesse estado — só some na foto
                    // cheia, como o resto do cromo.
                    if (state.autoApplied && !fullscreen) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 104.dp)
                                .testTag("editor_auto_badge")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(
                                    start = LumeSpacing.sm,
                                    end = LumeSpacing.xs
                                )
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.editor_auto_applied
                                    ),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                TextButton(
                                    onClick = { viewModel.toggleAuto() },
                                    modifier = Modifier.testTag(
                                        "editor_auto_undo"
                                    )
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.common_undo
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                    // Valor gigante sobre a foto enquanto arrasta
                    // (também na foto cheia: é o único retorno do gesto).
                    val gestureValueNow = gestureValue
                    if (gestureValueNow != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(
                                    horizontal = LumeSpacing.md,
                                    vertical = LumeSpacing.sm
                                )
                            ) {
                                Text(
                                    text = gestureValueNow.first,
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = gestureValueNow.second,
                                    color = Color.White,
                                    style = MaterialTheme.typography.displayMedium
                                )
                            }
                        }
                    }
                    // A top bar única (0.15.8, acima da foto) substitui
                    // os botões flutuantes X/✓ e Voltar/desfazer/
                    // refazer/Exportar, que viviam aqui. O comparar
                    // (split) e o chip de histograma/dica continuam.
                    if (selectedTool == EditorTool.CROP && chromeVisible) {
                        // Medida do corte (ou da foto cheia) no topo.
                        val crop = state.geometry.crop
                        val cropWidth = crop?.width ?: 1f
                        val cropHeight = crop?.height ?: 1f
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(LumeSpacing.sm)
                        ) {
                            Text(
                                text = "${(cropWidth * photoWidth).roundToInt()} × " +
                                    "${(cropHeight * photoHeight).roundToInt()}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(
                                    horizontal = LumeSpacing.sm,
                                    vertical = LumeSpacing.xs
                                )
                            )
                        }

                    // Pílula de proporção (0.15.9): o Cortar ganha a
                    // proporção no topo da foto; o toque abre o menu
                    // limpo de proporções. A medida (W × H) continua
                    // no centro; a pílula vive no canto superior
                    // esquerdo, sem cobrir a moldura.
                    if (selectedTool == EditorTool.CROP && chromeVisible) {
                        val currentRatio = CropRatio.entries.firstOrNull {
                            it.matches(state.geometry.crop, photoWidth, photoHeight)
                        } ?: CropRatio.FREE
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(LumeSpacing.sm)
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                TextButton(
                                    onClick = { ratioMenuExpanded = true },
                                    contentPadding = PaddingValues(
                                        horizontal = LumeSpacing.sm,
                                        vertical = 0.dp
                                    )
                                ) {
                                    Text(
                                        text = currentRatio.label,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = stringResource(
                                            R.string.editor_choose_ratio
                                        ),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = ratioMenuExpanded,
                                onDismissRequest = { ratioMenuExpanded = false }
                            ) {
                                CropRatio.entries.forEach { ratio ->
                                    DropdownMenuItem(
                                        text = { Text(ratio.label) },
                                        onClick = {
                                            viewModel.setCropRatio(ratio)
                                            ratioMenuExpanded = false
                                        },
                                        leadingIcon = if (ratio == currentRatio) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                        }
                    }
                    }
                    if (retouchOpen && preview != null) {
                        // Retângulo da foto exibida (Fit) pelo
                        // tamanho do render final — com corte, é
                        // ele que está na tela, não a foto cheia.
                        val finalBitmap = edited ?: preview
                        val fitScale = if (photoAreaSize.width > 0 &&
                            photoAreaSize.height > 0 &&
                            finalBitmap.width > 0 &&
                            finalBitmap.height > 0
                        ) {
                            minOf(
                                photoAreaSize.width /
                                    finalBitmap.width.toFloat(),
                                photoAreaSize.height /
                                    finalBitmap.height.toFloat()
                            )
                        } else {
                            0f
                        }
                        val retouchDisplayedSize = IntSize(
                            (finalBitmap.width * fitScale)
                                .roundToInt(),
                            (finalBitmap.height * fitScale)
                                .roundToInt()
                        )
                        val retouchDisplayedOffset = IntOffset(
                            (photoAreaSize.width -
                                retouchDisplayedSize.width) / 2,
                            (photoAreaSize.height -
                                retouchDisplayedSize.height) / 2
                        )
                        BackgroundRetouchOverlay(
                            mode = RetouchMode.valueOf(retouchModeName),
                            brushSize = retouchBrushSize,
                            cursorOffset = retouchCursorOffset,
                            tolerance = retouchTolerance,
                            strokes = retouchStrokes,
                            onPreviewStrokes = { strokes ->
                                viewModel.previewRetouchStrokes(strokes)
                            },
                            onStrokeFinished = { stroke ->
                                retouchStrokes = retouchStrokes + stroke
                                retouchRedoStrokes = emptyList()
                                viewModel.previewRetouchStrokes(
                                    retouchStrokes
                                )
                            },
                            zoom = RetouchZoom(
                                scale = zoomScale,
                                offsetX = zoomOffset.x,
                                offsetY = zoomOffset.y
                            ),
                            onZoomChange = { zoom ->
                                zoomScale = zoom.scale
                                zoomOffset = Offset(
                                    zoom.offsetX, zoom.offsetY
                                )
                            },
                            displayedOffset = retouchDisplayedOffset,
                            displayedSize = retouchDisplayedSize,
                            geometry = state.geometry,
                            originalWidth = preview.width,
                            originalHeight = preview.height,
                            finalWidth = finalBitmap.width
                        )
                    }
                    if (selectedTool == EditorTool.FACE && panelVisible &&
                        FaceSubTool.valueOf(faceSubToolName) ==
                        FaceSubTool.CORRECTOR &&
                        state.faceStatus == FaceToolStatus.READY &&
                        preview != null &&
                        (state.isPro || state.faceTrialRemaining > 0 ||
                            state.recipe.face.isApplied)
                    ) {
                        val finalBitmap = edited ?: preview
                        val fitScale = if (photoAreaSize.width > 0 &&
                            photoAreaSize.height > 0 &&
                            finalBitmap.width > 0 &&
                            finalBitmap.height > 0
                        ) {
                            minOf(
                                photoAreaSize.width /
                                    finalBitmap.width.toFloat(),
                                photoAreaSize.height /
                                    finalBitmap.height.toFloat()
                            )
                        } else {
                            0f
                        }
                        val faceDisplayedSize = IntSize(
                            (finalBitmap.width * fitScale).roundToInt(),
                            (finalBitmap.height * fitScale).roundToInt()
                        )
                        val faceDisplayedOffset = IntOffset(
                            (photoAreaSize.width - faceDisplayedSize.width) / 2,
                            (photoAreaSize.height -
                                faceDisplayedSize.height) / 2
                        )
                        FaceCorrectorOverlay(
                            brushSize = faceBrushSize,
                            corrections = state.recipe.face.corrections,
                            onPreviewCorrections = { corrections ->
                                viewModel.updateFace(
                                    state.recipe.face.copy(
                                        corrections = corrections
                                    ),
                                    commit = false
                                )
                            },
                            onGestureFinished = { corrections ->
                                faceRedoCorrections = emptyList()
                                viewModel.updateFace(
                                    state.recipe.face.copy(
                                        corrections = corrections
                                    ),
                                    commit = true
                                )
                            },
                            onHoldBefore = { holding ->
                                faceHoldBefore = holding
                            },
                            zoom = RetouchZoom(
                                scale = zoomScale,
                                offsetX = zoomOffset.x,
                                offsetY = zoomOffset.y
                            ),
                            onZoomChange = { zoom ->
                                zoomScale = zoom.scale
                                zoomOffset = Offset(
                                    zoom.offsetX, zoom.offsetY
                                )
                            },
                            displayedOffset = faceDisplayedOffset,
                            displayedSize = faceDisplayedSize,
                            geometry = state.geometry,
                            originalWidth = preview.width,
                            originalHeight = preview.height,
                            finalWidth = finalBitmap.width
                        )
                    }
                    if (selectedTool == EditorTool.REMOVE_BG &&
                        panelVisible && !retouchOpen &&
                        RemoveTab.valueOf(removeTabName) ==
                        RemoveTab.OBJECT &&
                        preview != null &&
                        (state.isPro ||
                            state.objectTrialRemaining > 0 ||
                            state.recipe.objectErase.isApplied)
                    ) {
                        val finalBitmap = edited ?: preview
                        val fitScale = if (photoAreaSize.width > 0 &&
                            photoAreaSize.height > 0 &&
                            finalBitmap.width > 0 &&
                            finalBitmap.height > 0
                        ) {
                            minOf(
                                photoAreaSize.width /
                                    finalBitmap.width.toFloat(),
                                photoAreaSize.height /
                                    finalBitmap.height.toFloat()
                            )
                        } else {
                            0f
                        }
                        val objectDisplayedSize = IntSize(
                            (finalBitmap.width * fitScale).roundToInt(),
                            (finalBitmap.height * fitScale).roundToInt()
                        )
                        val objectDisplayedOffset = IntOffset(
                            (photoAreaSize.width -
                                objectDisplayedSize.width) / 2,
                            (photoAreaSize.height -
                                objectDisplayedSize.height) / 2
                        )
                        ObjectEraseOverlay(
                            paintMode = objectPaintMode,
                            brushSize = objectBrushSize,
                            strokes = objectStrokes,
                            onStrokesChange = { strokes ->
                                objectStrokes = strokes
                                objectRedoStrokes = emptyList()
                            },
                            onHoldBefore = { holding ->
                                objectHoldBefore = holding
                            },
                            zoom = RetouchZoom(
                                scale = zoomScale,
                                offsetX = zoomOffset.x,
                                offsetY = zoomOffset.y
                            ),
                            onZoomChange = { zoom ->
                                zoomScale = zoom.scale
                                zoomOffset = Offset(
                                    zoom.offsetX, zoom.offsetY
                                )
                            },
                            displayedOffset = objectDisplayedOffset,
                            displayedSize = objectDisplayedSize,
                            geometry = state.geometry,
                            originalWidth = preview.width,
                            originalHeight = preview.height,
                            finalWidth = finalBitmap.width
                        )
                    }
                    if (state.isExporting) {
                        CircularProgressIndicator()
                    }
                }
                val exportedUri = state.exportedUri
                if (exportedUri != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = LumeSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.editor_exported_to_gallery),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                ShareHelper.shareImage(context, exportedUri)
                                viewModel.clearExportedUri()
                            }
                        ) {
                            Text(stringResource(R.string.common_share))
                        }
                    }
                }
            }

            // Movimento do redesenho (11/12): a ALTURA do painel
            // anima em 480ms no easing único e a foto, que ocupa o
            // resto do espaço, encolhe/cresce junto quadro a quadro
            // — nunca o pulo seco de trocar o tamanho de uma vez.
            // O conteúdo sobe 14dp com fade (cascadeIn) e a troca
            // de grupo/ferramenta anima a altura sem fechar o
            // painel (animateContentSize).
            AnimatedVisibility(
                visible = chromeVisible,
                enter = expandVertically(
                    animationSpec = tween(
                        SOLARIZE_MOTION_MS,
                        easing = SolarizeEasing
                    ),
                    expandFrom = Alignment.Top
                ) + fadeIn(tween(340, easing = SolarizeEasing)),
                exit = shrinkVertically(
                    animationSpec = tween(
                        SOLARIZE_MOTION_MS,
                        easing = SolarizeEasing
                    ),
                    shrinkTowards = Alignment.Top
                ) + fadeOut(tween(340, easing = SolarizeEasing))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(
                            max = when {
                                selectedTool == EditorTool.TEXT && textEditing ->
                                    260.dp
                                selectedTool == EditorTool.TEXT -> 360.dp
                                selectedTool == EditorTool.FILTER -> 420.dp
                                else -> 320.dp
                            }
                        )
                        .animateContentSize(
                            tween(SOLARIZE_MOTION_MS, easing = SolarizeEasing)
                        )
                        .cascadeIn(
                            delayMs = 0,
                            riseDp = 14f,
                            fadeMs = 340,
                            moveMs = 420,
                            key = selectedTool to editGroup
                        )
                        // Na aba Texto quem rola é o conteúdo das
                        // seções (camadas e abas ficam fixas); nas
                        // outras ferramentas o painel inteiro rola.
                        .then(
                            if (selectedTool == EditorTool.TEXT) {
                                Modifier
                            } else {
                                Modifier.verticalScroll(rememberScrollState())
                            }
                        )
                        .padding(vertical = LumeSpacing.sm)
                ) {
                    when (selectedTool) {
                        EditorTool.ADJUST -> AdjustPanel(
                            recipe = state.recipe,
                            isPro = state.isPro,
                            selectedSub = adjustSub,
                            onSubSelect = { adjustSub = it },
                            hslChannel = hslChannel,
                            onHslChannelSelect = { hslChannel = it },
                            hslAttr = hslAttr,
                            onHslAttrSelect = { hslAttr = it },
                            onDraft = { viewModel.updateRecipeDraft(it) },
                            onCommit = { viewModel.commitRecipe() },
                            onRequestPaywall = { viewModel.requestPaywall() }
                        )
                        EditorTool.TEXT -> TextPanel(
                            layers = textLayers,
                            selectedIndex = selectedTextIndex.coerceIn(
                                0, (textLayers.size - 1).coerceAtLeast(0)
                            ),
                            onLayersChange = { textLayers = it },
                            onSelectLayer = { selectedTextIndex = it },
                            paletteColors = state.paletteColors,
                            onColorHoldCopy = { argb ->
                                // Segurar a bolinha: copia o hex e deixa
                                // a cor como cor da camada selecionada.
                                updateSelectedText { it.copy(colorArgb = argb) }
                                val clipboard = context.getSystemService(
                                    Context.CLIPBOARD_SERVICE
                                ) as ClipboardManager
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText(
                                        context.getString(
                                            R.string.editor_clipboard_color_label
                                        ),
                                        hexString(argb)
                                    )
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(
                                            R.string.editor_color_copied,
                                            hexString(argb)
                                        )
                                    )
                                }
                            },
                            recentColorHexes = state.recentColorHexes,
                            onColorCommit = { viewModel.rememberColor(it) },
                            editing = textEditing,
                            onEditingChange = { textEditing = it }
                        )
                        EditorTool.CROP -> CropPanel(
                            geometry = state.geometry,
                            photoWidth = photoWidth,
                            photoHeight = photoHeight,
                            cropTab = cropTab,
                            onCropTabChange = { cropTab = it },
                            onGeometryChange = { viewModel.updateGeometry(it) },
                            onRatioSelect = { viewModel.setCropRatio(it) },
                            onRotate = { viewModel.rotateGeometry(it) },
                            onFlip = { viewModel.flipGeometry(it) }
                        )
                        EditorTool.FILTER -> FilterPanel(
                            presets = state.presets,
                            preview = state.preview,
                            appliedPresetName = state.appliedPresetName,
                            presetIntensity = state.presetIntensity,
                            onApplyPreset = { viewModel.applyPreset(it) },
                            onClearPreset = { viewModel.clearPreset() },
                            onIntensityChange = { viewModel.updatePresetIntensity(it) },
                            onIntensityFinished = { viewModel.commitPresetIntensity() },
                            onSavePresetClick = { showSaveDialog = true },
                            onSharePresetClick = { qrPreset = it },
                            onShuffleClick = {
                                val pool = state.presets.filter {
                                    it.name != state.appliedPresetName
                                }
                                val pick = pool.randomOrNull()
                                    ?: state.presets.randomOrNull()
                                if (pick != null) {
                                    shuffleTargetName = pick.name
                                    shuffleNonce++
                                    viewModel.applyPreset(pick)
                                }
                            },
                            userLuts = state.userLuts,
                            selectedLutId = state.recipe.lutId,
                            lutIntensity = state.recipe.lutIntensity,
                            onApplyLut = { viewModel.applyLut(it) },
                            onLutIntensityChange = { viewModel.updateLutIntensity(it) },
                            onLutIntensityFinished = { viewModel.commitLutIntensity() },
                            onImportLutClick = { importLutLauncher.launch("*/*") },
                            onDeleteLut = { id ->
                                viewModel.deleteUserLut(id)
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            R.string.editor_lut_deleted
                                        ),
                                        actionLabel = context.getString(R.string.common_undo)
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.undoDeleteUserLut()
                                    }
                                }
                            },
                            isPro = state.isPro,
                            selectedArtisticId = state.recipe.artisticEffect,
                            artisticIntensity = state.recipe.artisticIntensity,
                            onApplyArtistic = { viewModel.applyArtistic(it) },
                            onArtisticIntensityChange = { viewModel.updateArtisticIntensity(it) },
                            onArtisticIntensityFinished = { viewModel.commitArtisticIntensity() },
                            onRequestPaywall = { viewModel.requestPaywall() },
                            initialTab = pendingFilterTab ?: FilterTab.All,
                            recentPresets = state.recentPresetIds.mapNotNull { id ->
                                state.presets.find { it.id == id }
                            },
                            favoritePresetIds = state.favoritePresetIds,
                            onToggleFavorite = { viewModel.toggleFavoritePreset(it) },
                            onPeekPreset = { preset, peek ->
                                if (peek) {
                                    viewModel.peekPreset(preset)
                                } else {
                                    viewModel.setCompareOverride(null)
                                }
                            },
                            onPeekLut = { lutId, peek ->
                                if (peek) {
                                    viewModel.peekLut(lutId)
                                } else {
                                    viewModel.setCompareOverride(null)
                                }
                            },
                            scrollToPresetName = shuffleTargetName,
                            shuffleNonce = shuffleNonce
                        )
                        EditorTool.FACE -> FaceRetouchPanel(
                            settings = state.recipe.face,
                            status = state.faceStatus,
                            isPro = state.isPro,
                            trialRemaining = state.faceTrialRemaining,
                            subTool = FaceSubTool.valueOf(faceSubToolName),
                            onSubToolChange = { tool ->
                                faceSubToolName = tool.name
                                if (tool == FaceSubTool.CORRECTOR) {
                                    splitMode = false
                                    showOriginal = false
                                }
                            },
                            autoActive = state.faceAutoActive,
                            analyzing = state.faceAnalyzing,
                            onAuto = { viewModel.applyFaceAuto() },
                            onUndoAuto = { viewModel.undoFaceAuto() },
                            onSettingsDraft = { settings ->
                                viewModel.updateFace(settings, commit = false)
                            },
                            onSettingsFinished = {
                                viewModel.commitFace()
                            },
                            brushSize = faceBrushSize,
                            onBrushSizeChange = { faceBrushSize = it },
                            correctionCount =
                                state.recipe.face.corrections.size,
                            redoCount = faceRedoCorrections.size,
                            onUndoCorrection = {
                                val corrections =
                                    state.recipe.face.corrections
                                val last = corrections.lastOrNull()
                                if (last != null) {
                                    faceRedoCorrections =
                                        faceRedoCorrections + last
                                    viewModel.updateFace(
                                        state.recipe.face.copy(
                                            corrections =
                                                corrections.dropLast(1)
                                        ),
                                        commit = true
                                    )
                                }
                            },
                            onRedoCorrection = {
                                val next =
                                    faceRedoCorrections.lastOrNull()
                                if (next != null) {
                                    faceRedoCorrections =
                                        faceRedoCorrections.dropLast(1)
                                    viewModel.updateFace(
                                        state.recipe.face.copy(
                                            corrections =
                                                state.recipe.face
                                                    .corrections + next
                                        ),
                                        commit = true
                                    )
                                }
                            },
                            onRetry = { viewModel.retryFaceDetection() },
                            onRequestPaywall = {
                                viewModel.requestPaywall()
                            }
                        )
                        EditorTool.REMOVE_BG -> if (retouchOpen) {
                            BackgroundRetouchPanel(
                                mode = RetouchMode.valueOf(
                                    retouchModeName
                                ),
                                onModeChange = { mode ->
                                    retouchModeName = mode.name
                                },
                                brushSize = retouchBrushSize,
                                onBrushSizeChange = {
                                    retouchBrushSize = it
                                },
                                cursorOffset = retouchCursorOffset,
                                onCursorOffsetChange = {
                                    retouchCursorOffset = it
                                },
                                tolerance = retouchTolerance,
                                onToleranceChange = {
                                    retouchTolerance = it
                                },
                                strokeCount = retouchStrokes.size,
                                redoCount = retouchRedoStrokes.size,
                                onUndoStroke = {
                                    val last =
                                        retouchStrokes.lastOrNull()
                                    if (last != null) {
                                        retouchStrokes =
                                            retouchStrokes.dropLast(1)
                                        retouchRedoStrokes =
                                            retouchRedoStrokes + last
                                        viewModel.previewRetouchStrokes(
                                            retouchStrokes
                                        )
                                    }
                                },
                                onRedoStroke = {
                                    val next =
                                        retouchRedoStrokes.lastOrNull()
                                    if (next != null) {
                                        retouchRedoStrokes =
                                            retouchRedoStrokes.dropLast(1)
                                        retouchStrokes =
                                            retouchStrokes + next
                                        viewModel.previewRetouchStrokes(
                                            retouchStrokes
                                        )
                                    }
                                },
                                zoomScale = zoomScale,
                                onZoomBy = { factor ->
                                    val zoom = RetouchZoom(
                                        scale = zoomScale,
                                        offsetX = zoomOffset.x,
                                        offsetY = zoomOffset.y
                                    ).zoomBy(
                                        factor,
                                        photoAreaSize.width.toFloat(),
                                        photoAreaSize.height.toFloat()
                                    )
                                    zoomScale = zoom.scale
                                    zoomOffset = Offset(
                                        zoom.offsetX, zoom.offsetY
                                    )
                                },
                                onZoomReset = {
                                    zoomScale = 1f
                                    zoomOffset = Offset.Zero
                                }
                            )
                        } else {
                            Column {
                                RemoveTabs(
                                    tab = RemoveTab.valueOf(
                                        removeTabName
                                    ),
                                    onTabChange = { tab ->
                                        removeTabName = tab.name
                                        splitMode = false
                                        showOriginal = false
                                    }
                                )
                                if (RemoveTab.valueOf(removeTabName) ==
                                    RemoveTab.OBJECT
                                ) {
                                    ObjectErasePanel(
                                        status = state.objectStatus,
                                        downloadProgress =
                                            state.objectDownloadProgress,
                                        isPro = state.isPro,
                                        trialRemaining =
                                            state.objectTrialRemaining,
                                        hasErasures = state.recipe
                                            .objectErase.isApplied,
                                        paintMode = objectPaintMode,
                                        onPaintModeChange = {
                                            objectPaintMode = it
                                        },
                                        brushSize = objectBrushSize,
                                        onBrushSizeChange = {
                                            objectBrushSize = it
                                        },
                                        strokeCount = objectStrokes.size,
                                        redoCount =
                                            objectRedoStrokes.size,
                                        onUndoStroke = {
                                            val last = objectStrokes
                                                .lastOrNull()
                                            if (last != null) {
                                                objectStrokes =
                                                    objectStrokes
                                                        .dropLast(1)
                                                objectRedoStrokes =
                                                    objectRedoStrokes +
                                                        last
                                            }
                                        },
                                        onRedoStroke = {
                                            val next = objectRedoStrokes
                                                .lastOrNull()
                                            if (next != null) {
                                                objectRedoStrokes =
                                                    objectRedoStrokes
                                                        .dropLast(1)
                                                objectStrokes =
                                                    objectStrokes + next
                                            }
                                        },
                                        canErase = objectStrokes.any {
                                            it.paint &&
                                                it.points.isNotEmpty()
                                        } && state.objectStatus ==
                                            ObjectToolStatus.READY,
                                        onErase = {
                                            // Não limpa a pintura
                                            // aqui: se o modelo
                                            // falhar ou a área for
                                            // grande demais, o
                                            // pintado fica p/ ajustar.
                                            // Limpa quando a apagada
                                            // entra na receita
                                            // (efeito abaixo).
                                            viewModel.eraseObject(
                                                objectStrokes
                                            )
                                        },
                                        onRetry = {
                                            viewModel.retryObjectErase()
                                        },
                                        onRequestPaywall = {
                                            viewModel.requestPaywall()
                                        }
                                    )
                                } else {
                            BackgroundPanel(
                                settings = state.recipe.background,
                                status = state.backgroundStatus,
                                isPro = state.isPro,
                                trialRemaining =
                                    state.backgroundTrialRemaining,
                                onSettingsChange = { settings, commit ->
                                    viewModel.updateBackground(
                                        settings, commit
                                    )
                                },
                                onFeatherFinished = {
                                    viewModel.commitBackground()
                                },
                                onRetry = {
                                    viewModel.retryBackgroundRemoval()
                                },
                                onRequestPaywall = {
                                    viewModel.requestPaywall()
                                },
                                onOpenRetouch = {
                                    viewModel.beginRetouchSession()
                                    retouchStrokes =
                                        state.recipe.background.retouch
                                    retouchRedoStrokes = emptyList()
                                    splitMode = false
                                    showOriginal = false
                                    retouchOpen = true
                                }
                            )
                                }
                            }
                        }
                        EditorTool.HISTORY -> HistoryPanel(
                            recipe = state.recipe,
                            geometry = state.geometry,
                            photoWidth = photoWidth,
                            photoHeight = photoHeight,
                            appliedPresetName = state.appliedPresetName,
                            presetIntensity = state.presetIntensity,
                            onClearField = { cleared ->
                                val before = state.recipe
                                viewModel.updateRecipeDraft(cleared)
                                viewModel.commitRecipe()
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            R.string.editor_step_removed
                                        ),
                                        actionLabel = context.getString(R.string.common_undo)
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.updateRecipeDraft(before)
                                        viewModel.commitRecipe()
                                    }
                                }
                            },
                            onClearPreset = {
                                val beforeRecipe = state.recipe
                                val beforeName = state.appliedPresetName
                                val beforeIntensity = state.presetIntensity
                                val preset =
                                    state.presets.find { it.name == beforeName }
                                viewModel.clearPreset()
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            R.string.editor_preset_removed
                                        ),
                                        actionLabel = context.getString(R.string.common_undo)
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        if (preset != null) {
                                            viewModel.applyPreset(preset)
                                            if (beforeIntensity != 1f) {
                                                viewModel.updatePresetIntensity(
                                                    beforeIntensity
                                                )
                                                viewModel.commitPresetIntensity()
                                            }
                                        } else {
                                            viewModel.updateRecipeDraft(beforeRecipe)
                                            viewModel.commitRecipe()
                                        }
                                    }
                                }
                            },
                            onClearGeometry = {
                                val before = state.geometry
                                viewModel.resetGeometry()
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            R.string.editor_crop_removed
                                        ),
                                        actionLabel = context.getString(R.string.common_undo)
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.updateGeometry(before)
                                    }
                                }
                            },
                            onCopyEdit = { viewModel.copyCurrentEdit() },
                            onReset = {
                                val beforeRecipe = state.recipe
                                val beforeGeometry = state.geometry
                                val beforeTexts = state.textOverlays
                                val beforeName = state.appliedPresetName
                                val beforeIntensity = state.presetIntensity
                                val preset =
                                    state.presets.find { it.name == beforeName }
                                viewModel.resetAdjustments()
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            R.string.editor_all_cleared
                                        ),
                                        actionLabel = context.getString(R.string.common_undo)
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.updateRecipeDraft(beforeRecipe)
                                        viewModel.commitRecipe()
                                        viewModel.updateGeometry(beforeGeometry)
                                        viewModel.restoreTextOverlays(beforeTexts)
                                        if (preset != null) {
                                            viewModel.applyPreset(preset)
                                            if (beforeIntensity != 1f) {
                                                viewModel.updatePresetIntensity(
                                                    beforeIntensity
                                                )
                                                viewModel.commitPresetIntensity()
                                            }
                                        }
                                    }
                                }
                            },
                            lutDisplayName = lutDisplayName
                        )
                    }
                }
            }
            // Sub-aba do Editar (redesenho passo 1): colada acima do
            // trilho principal, só quando o Editar está aberto. As
            // configurações do grupo (painel acima) só existem com
            // editGroup != null.
            AnimatedVisibility(
                visible = editSubTabVisible && !fullscreen,
                enter = expandVertically(
                    animationSpec = tween(
                        SOLARIZE_MOTION_MS,
                        easing = SolarizeEasing
                    ),
                    expandFrom = Alignment.Top
                ) + fadeIn(tween(340, easing = SolarizeEasing)),
                exit = shrinkVertically(
                    animationSpec = tween(
                        SOLARIZE_MOTION_MS,
                        easing = SolarizeEasing
                    ),
                    shrinkTowards = Alignment.Top
                ) + fadeOut(tween(340, easing = SolarizeEasing))
            ) {
                EditSubTab(
                    selectedGroup = editGroup,
                    autoApplied = state.autoApplied,
                    onAutoTap = { viewModel.toggleAuto() },
                    onGroupSelect = { group ->
                        if (editGroup == group) {
                            // Tocar de novo no item fecha as
                            // configurações, a sub-aba fica.
                            editGroup = null
                            panelVisible = false
                        } else {
                            editGroup = group
                            panelVisible = true
                            // O gesto na foto começa na 1ª
                            // ferramenta do grupo aberto.
                            adjustSub = ADJUST_TOOL_ORDER.first {
                                adjustGroupOf(it) == group
                            }
                        }
                    }
                )
            }
            // Barra Pronto da edição de texto: fica no lugar do
            // trilho, colada acima do teclado (o imePadding da
            // coluna raiz empurra tudo para cima dele).
            if (textEditing && selectedTool == EditorTool.TEXT && !fullscreen) {
                val editingIndex = selectedTextIndex.coerceIn(
                    0, (textLayers.size - 1).coerceAtLeast(0)
                )
                val editingLayer = textLayers.getOrNull(editingIndex)
                val editingName = editingLayer?.text
                    ?.lineSequence()?.firstOrNull()?.take(32)
                    ?.ifBlank { null }
                    ?: stringResource(
                        R.string.text_layer_fallback,
                        editingIndex + 1
                    )
                HorizontalDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(
                            horizontal = LumeSpacing.md,
                            vertical = LumeSpacing.xs
                        )
                        .testTag("text_editing_bar")
                ) {
                    Text(
                        text = stringResource(
                            R.string.text_editing_layer,
                            editingName
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { textEditing = false },
                        modifier = Modifier.testTag("text_done_editing")
                    ) {
                        Text(
                            text = stringResource(R.string.text_done),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            // O trilho sobrevive ao painel fechado (0.15.13): depois
            // do ✔️ o usuário continua editando tocando numa
            // ferramenta. Antes o trilho sumia junto com o painel e
            // o editor ficava sem saída (só o voltar, que saía).
            if (!fullscreen && !textEditing && !retouchOpen) {
                HorizontalDivider()
                EditorToolRail(
                    selected = if (panelVisible || editSubTabVisible) {
                        selectedTool
                    } else {
                        null
                    },
                    onSelect = { tool ->
                        if (selectedTool == EditorTool.REMOVE_BG &&
                            panelVisible
                        ) {
                            // Sair pelo trilho (ou tocar de novo p/
                            // fechar) também é aplicar: desconta a
                            // prova se foi a 1ª aplicação.
                            if (tool == EditorTool.REMOVE_BG) {
                                viewModel.confirmPanelSession()
                            } else {
                                viewModel.settleBackgroundTrial()
                                viewModel.settleObjectTrial()
                            }
                        }
                        if (tool == EditorTool.REMOVE_BG &&
                            selectedTool != EditorTool.REMOVE_BG
                        ) {
                            // Base capturada ANTES do auto-aplicar.
                            viewModel.beginPanelSession(tool)
                        }
                        if (selectedTool == EditorTool.FACE &&
                            panelVisible
                        ) {
                            // Sair pelo trilho também é aplicar:
                            // desconta a prova do Retoque se foi a
                            // 1ª aplicação (X não desconta).
                            if (tool == EditorTool.FACE) {
                                viewModel.confirmPanelSession()
                            } else {
                                viewModel.settleFaceTrial()
                            }
                        }
                        if (tool == EditorTool.FACE &&
                            selectedTool != EditorTool.FACE
                        ) {
                            viewModel.beginPanelSession(tool)
                        }
                        if (tool == EditorTool.ADJUST) {
                            if (editSubTabVisible) {
                                // Tocar de novo em Editar volta pra
                                // só o trilho principal.
                                editSubTabVisible = false
                                editGroup = null
                                panelVisible = false
                            } else {
                                // Editar abre SÓ a sub-aba: nenhum
                                // painel, nenhuma configuração.
                                selectedTool = tool
                                editSubTabVisible = true
                                editGroup = null
                                panelVisible = false
                            }
                        } else {
                            editSubTabVisible = false
                            editGroup = null
                            // Tocar na ferramenta ativa fecha o painel.
                            if (tool == selectedTool && panelVisible) {
                                panelVisible = false
                            } else {
                                selectedTool = tool
                                panelVisible = true
                            }
                        }
                    },
                    onDragSelect = { tool ->
                        if (selectedTool == EditorTool.REMOVE_BG &&
                            tool != EditorTool.REMOVE_BG
                        ) {
                            viewModel.settleBackgroundTrial()
                            viewModel.settleObjectTrial()
                        }
                        if (tool == EditorTool.REMOVE_BG &&
                            selectedTool != EditorTool.REMOVE_BG
                        ) {
                            viewModel.beginPanelSession(tool)
                        }
                        if (selectedTool == EditorTool.FACE &&
                            tool != EditorTool.FACE
                        ) {
                            viewModel.settleFaceTrial()
                        }
                        if (tool == EditorTool.FACE &&
                            selectedTool != EditorTool.FACE
                        ) {
                            viewModel.beginPanelSession(tool)
                        }
                        // Arrastar no trilho só troca (nunca fecha):
                        // no Editar, abre a sub-aba sem painel.
                        selectedTool = tool
                        if (tool == EditorTool.ADJUST) {
                            editSubTabVisible = true
                            editGroup = null
                            panelVisible = false
                        } else {
                            editSubTabVisible = false
                            editGroup = null
                            panelVisible = true
                        }
                    }
                )
            }
        }
    }

    if (showSaveDialog) {
        SavePresetDialog(
            onDismiss = { showSaveDialog = false },
            onConfirm = { name, collection ->
                showSaveDialog = false
                viewModel.savePreset(name, collection)
            }
        )
    }

    if (showExportSheet) {
        ExportSheet(
            pngExport = state.recipe.background.applied &&
                state.recipe.background.kind == BackgroundKind.TRANSPARENT,
            onDismiss = { showExportSheet = false },
            onSave = {
                showExportSheet = false
                viewModel.exportPhoto(textLayers.filter { !it.isEmpty && it.visible })
            }
        )
    }

    val qr = qrPreset
    if (qr != null) {
        PresetQrDialog(
            preset = qr,
            onDismiss = { qrPreset = null },
            onCopyCode = { json ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                    as ClipboardManager
                clipboard.setPrimaryClip(
                    ClipData.newPlainText(
                        context.getString(R.string.editor_clipboard_preset_label), json
                    )
                )
                qrPreset = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.editor_preset_code_copied)
                    )
                }
            }
        )
    }
}

/**
 * Top bar única do editor (0.15.9): 56dp, surface translúcida a 82%
 * — SEM blur (o Compose padrão não tem backdrop blur: o RenderEffect
 * do graphicsLayer desfoca o próprio composable, não o que está
 * atrás, e a API é 31+). Acima da foto, some na foto cheia. Com o
 * painel de uma ferramenta MODAL aberto (Cortar/Texto): X à esquerda,
 * título no meio, ✓ à direita. Com o painel de uma ferramenta AO VIVO
 * (Ajustar/Filtro/Remover/Histórico) ou com o painel fechado: Voltar,
 * título centralizado (só com o painel aberto), desfazer/refazer e
 * Exportar — sempre visíveis. Os gestos são os mesmos dos botões
 * flutuantes que ela substitui: o X pede segurar 0,5s quando a
 * ferramenta mudou algo; segurar desfazer/refazer repete o passo,
 * e segurar 1s abre o Histórico.
 */
@Composable
/**
 * Top bar única do editor (0.15.9): 56dp, translúcida, com X ·
 * título · ✓ quando o painel de uma ferramenta modal (Cortar/Texto)
 * está aberto e Voltar/título/desfazer/refazer/Exportar nos demais
 * casos — `panelLive` marca as ferramentas ao vivo (Ajustar/Filtro/
 * Remover/Histórico), que aplicam na hora e não têm ✕/✓. `internal`
 * para o teste de UI ([LumePanelsUiTest]) renderizá-la isolada — o
 * EditorScreen inteiro exige foto + ViewModel + GL, que o teste não
 * tem.
 */
internal fun EditorTopBar(
    title: String,
    panelOpen: Boolean,
    panelLive: Boolean = false,
    onDiscard: () -> Unit,
    discardRequireHold: Boolean,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
    canUndo: Boolean,
    onUndoTap: () -> Unit,
    canRedo: Boolean,
    onRedoTap: () -> Unit,
    onExport: () -> Unit,
    exportEnabled: Boolean,
    splitActive: Boolean = false,
    onSplitTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
            .padding(horizontal = 4.dp)
            .testTag("editor_topbar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (panelOpen && !panelLive) {
            IconButton(
                onClick = {},
                modifier = Modifier
                    .size(48.dp)
                    .holdToConfirm(
                        requireHold = discardRequireHold,
                        onConfirm = onDiscard
                    )
                    .testTag("editor_topbar_close")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(
                        R.string.editor_topbar_discard_desc
                    )
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onConfirm,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("editor_topbar_confirm")
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = stringResource(
                        R.string.editor_topbar_confirm_desc
                    ),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("editor_topbar_back")
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back)
                )
            }
            if (panelOpen) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
            // 0.15.9 fix3: o toque era um pointerInput próprio
            // (holdRepeatAction) por cima do clickable do IconButton
            // e morria no meio do gesto — provado pelo teste de
            // reprodução (run 46258298230: 0 toques). O toque volta
            // a ser o onClick padrão, o mesmo de todos os outros
            // botões do app. O segurar-para-repetir e o segurar-1s
            // para abrir o Histórico saem por enquanto; o Histórico
            // continua no trilho de ferramentas.
            IconButton(
                onClick = onUndoTap,
                enabled = canUndo,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("editor_topbar_undo")
            ) {
                Icon(
                    imageVector = Icons.Filled.Undo,
                    contentDescription = stringResource(R.string.common_undo),
                    tint = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = if (canUndo) 1f else 0.4f
                    )
                )
            }
            IconButton(
                onClick = onRedoTap,
                enabled = canRedo,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("editor_topbar_redo")
            ) {
                Icon(
                    imageVector = Icons.Filled.Redo,
                    contentDescription = stringResource(R.string.common_redo),
                    tint = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = if (canRedo) 1f else 0.4f
                    )
                )
            }
            // Comparar (split) antes/depois (R-1): religa o modo
            // dividido morto desde a 0.15.8. Ativo = laranja da
            // marca (tertiary); inativo = onSurface, como os outros
            // ícones. Fica no ramo "else" (não-confirmar): some no
            // modo confirmar de Cortar/Texto, onde o split desliga
            // sozinho.
            IconButton(
                onClick = onSplitTap,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("editor_topbar_split")
            ) {
                Icon(
                    imageVector = Icons.Filled.Compare,
                    contentDescription = stringResource(
                        R.string.editor_topbar_split_desc
                    ),
                    tint = if (splitActive) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurface
                )
            }
            if (!panelOpen) {
                Spacer(modifier = Modifier.weight(1f))
            }
            Button(
                onClick = onExport,
                enabled = exportEnabled,
                contentPadding = PaddingValues(
                    horizontal = LumeSpacing.md,
                    vertical = 0.dp
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("editor_topbar_export")
            ) {
                Text(stringResource(R.string.editor_export))
            }
        }
    }
}

/**
 * Botão redondo translúcido sobre a foto (v3): 40.dp visuais, área
 * de toque mínima do Material 3 por dentro. O ✓ de confirmar é
 * maior (48dp) e azul (primary).
 */
@Composable
private fun FloatingPhotoButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    backgroundColor: Color = Color.Black.copy(alpha = 0.65f),
    contentColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    Surface(
        color = backgroundColor,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.size(size)
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                tint = contentColor.copy(alpha = if (enabled) 1f else 0.4f)
            )
        }
    }
}

@Composable
private fun SavePresetDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, collection: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var collection by remember { mutableStateOf("Meus presets") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.editor_save_preset_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.editor_preset_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = collection,
                    onValueChange = { collection = it },
                    label = {
                        Text(stringResource(R.string.editor_preset_collection_label))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, collection) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportSheet(
    pngExport: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LumeSpacing.md, vertical = LumeSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            Text(
                text = stringResource(R.string.editor_export),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(
                    if (pngExport) {
                        R.string.editor_export_format_info_png
                    } else {
                        R.string.editor_export_format_info
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.editor_export_original_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
                Button(onClick = onSave) {
                    Text(stringResource(R.string.editor_save_to_gallery))
                }
            }
        }
    }
}

@Composable
private fun PresetQrDialog(
    preset: Preset,
    onDismiss: () -> Unit,
    onCopyCode: (String) -> Unit
) {
    val json = remember(preset) { RecipeJson.encodePreset(preset) }
    val qrBitmap = remember(json) { PresetQr.createBitmap(json) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(preset.name) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
                modifier = Modifier.fillMaxWidth()
            ) {
                val bitmap = qrBitmap
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(
                            R.string.editor_preset_qr_desc
                        ),
                        modifier = Modifier.size(200.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.editor_qr_generate_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(R.string.editor_qr_explanation),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onCopyCode(json) }) {
                Text(stringResource(R.string.editor_copy_code))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        }
    )
}
