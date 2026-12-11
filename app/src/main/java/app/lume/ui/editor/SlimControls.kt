package app.lume.ui.editor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.lume.ui.theme.SolarizeColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Resistência progressiva fora do intervalo: dentro do intervalo
 * devolve o valor; fora, o excesso encolhe para 35% (o polegar, a
 * moldura ou o que for acompanha cada vez menos o dedo passado o
 * limite). Reuso dos outros painéis do editor (ex.: CropPanel).
 */
internal fun rubberBand(value: Float, min: Float, max: Float): Float {
    return when {
        value < min -> min + (value - min) * 0.35f
        value > max -> max + (value - max) * 0.35f
        else -> value
    }
}

/**
 * Toque para confirmar, com opção de segurar: com
 * [requireHold] = false, um toque simples confirma; com true, é
 * preciso segurar [durationMs] — soltar antes cancela. Usado pelo
 * botão X do EditorScreen, pelo "Limpar tudo" do HistoryPanel e
 * pelo girar do CropPanel.
 */
internal fun Modifier.holdToConfirm(
    durationMs: Long = 500L,
    requireHold: Boolean,
    onConfirm: () -> Unit
): Modifier {
    return pointerInput(requireHold, durationMs, onConfirm) {
        detectTapGestures(
            onTap = {
                if (!requireHold) onConfirm()
            },
            onPress = {
                if (requireHold) {
                    val released = withTimeoutOrNull(durationMs) {
                        awaitRelease()
                    }
                    // null = timeout (segurou o tempo todo): confirma.
                    // Soltou antes = awaitRelease retornou: cancela.
                    if (released == null) onConfirm()
                }
            }
        )
    }
}

/**
 * Paradas do degradê da linha do slider: cores igualmente
 * espaçadas (3 cores = 0 / 50% / 100%).
 */
private fun gradientStops(
    colors: List<Color>
): Array<Pair<Float, Color>> =
    colors.mapIndexed { index, color ->
        (index.toFloat() / (colors.size - 1).coerceAtLeast(1)) to color
    }.toTypedArray()

/**
 * Slider de anel + valor flutuante (preview aprovado em 11/12,
 * variante escolhida pelo Renner): linha de 3dp com inset
 * lateral de 2dp, preenchimento cinza do zero (bipolar) ou da
 * esquerda (unipolar) até o anel — ou o degradê inteiro sempre
 * visível nos ajustes de cor ([gradient], sem preenchimento por
 * cima). O anel tem 21dp e cresce para 27dp com a borda laranja
 * enquanto arrasta; a bolha branca com o valor flutua acima dele
 * só durante o arraste. Bipolar leva marca do zero e ímã: a até
 * 1,5% da largura do zero o valor encaixa em 0, com vibração
 * curta ao entrar no zero vindo de outro valor. Duplo toque
 * volta ao [defaultValue] (ou chama [onDoubleTap], quando o
 * chamador já tem o próprio reset) sem iniciar arraste.
 *
 * Um gesto só cobre toque e arrasto, com portão de touch slop
 * horizontal: rolar o painel com o dedo sobre o slider não muda
 * o valor e o toque simples não tem tap-to-set. Afinar: descer o
 * dedo na vertical durante o arrasto reduz a sensibilidade
 * horizontal até 1:10; passado o limite, o valor enviado fica
 * clampado, o anel fica no limite e um círculo tracejado
 * acompanha a posição crua do dedo.
 *
 * O Slider do Material 3 não permite esse visual sem reescrever
 * o trilho inteiro — por isso o controle é próprio. A semântica
 * de slider (valor, intervalo, ajustar) é declarada à mão.
 */
@Composable
internal fun SlimSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    defaultValue: Float = 0f,
    gradient: List<Color>? = null,
    formatValue: ((Float) -> String)? = null,
    onDoubleTap: (() -> Unit)? = null,
    fillColor: Color = MaterialTheme.colorScheme.primary
) {
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    var ghostX by remember { mutableStateOf<Float?>(null) }
    val span = valueRange.endInclusive - valueRange.start
    val bipolar = valueRange.start < 0f && valueRange.endInclusive > 0f
    // Ímã no zero: 1,5% da largura total do ajuste (num slider
    // -100..100, |v| <= 3), sem histerese.
    fun snapToZero(raw: Float): Float =
        if (bipolar && abs(raw) <= span * 0.015f) 0f else raw
    BoxWithConstraints(modifier = modifier.height(36.dp)) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val insetPx = with(density) { 2.dp.toPx() }
        val trackWidthPx = (widthPx - insetPx * 2f).coerceAtLeast(1f)
        fun fractionOf(v: Float): Float =
            if (span > 0f) {
                ((v - valueRange.start) / span).coerceIn(0f, 1f)
            } else {
                0f
            }
        fun valueFromX(x: Float): Float {
            val fraction = ((x - insetPx) / trackWidthPx).coerceIn(0f, 1f)
            return valueRange.start + fraction * span
        }
        fun valueFromFraction(fraction: Float): Float =
            valueRange.start + fraction * span
        val ringCenterX = insetPx + fractionOf(value) * trackWidthPx
        val zeroCenterX = insetPx + fractionOf(0f) * trackWidthPx
        val ringSize by animateDpAsState(
            targetValue = if (isDragging) 27.dp else 21.dp,
            animationSpec = tween(160, easing = SolarizeEasing),
            label = "sliderRingSize"
        )
        val ringBorder by animateColorAsState(
            targetValue = if (isDragging) {
                MaterialTheme.colorScheme.primary
            } else {
                SolarizeColors.sliderRing
            },
            animationSpec = tween(160, easing = SolarizeEasing),
            label = "sliderRingBorder"
        )
        val zeroActive = isDragging && value == 0f
        val zeroMarkHeight by animateDpAsState(
            targetValue = if (zeroActive) 15.dp else 11.dp,
            animationSpec = tween(150, easing = SolarizeEasing),
            label = "sliderZeroMarkHeight"
        )
        val zeroMarkColor by animateColorAsState(
            targetValue = if (zeroActive) {
                MaterialTheme.colorScheme.primary
            } else {
                SolarizeColors.sliderZeroMark
            },
            animationSpec = tween(150, easing = SolarizeEasing),
            label = "sliderZeroMarkColor"
        )
        val bubbleT by animateFloatAsState(
            targetValue = if (isDragging) 1f else 0f,
            animationSpec = tween(160, easing = SolarizeEasing),
            label = "sliderBubble"
        )
        var bubbleSizePx by remember { mutableStateOf(IntSize.Zero) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (enabled) 1f else 0.32f)
                .testTag("slim_slider")
                .semantics {
                    progressBarRangeInfo =
                        ProgressBarRangeInfo(value, valueRange)
                    setProgress { target ->
                        if (!enabled) return@setProgress false
                        val clamped = target.coerceIn(
                            valueRange.start,
                            valueRange.endInclusive
                        )
                        latestOnValueChange(snapToZero(clamped))
                        latestOnFinished()
                        true
                    }
                }
                .pointerInput(valueRange, widthPx, enabled, defaultValue) {
                    if (!enabled) return@pointerInput
                    // Só toque de verdade conta para o duplo toque:
                    // o primeiro toque nunca é duplo (sem isto, um
                    // down com uptime < 340ms — relógio do teste de
                    // UI começa perto de zero — caía no reset e
                    // comia o arrasto), e arrasto não arma o duplo
                    // toque do gesto seguinte.
                    var lastTapDownTime: Long? = null
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downTime = down.uptimeMillis
                        val isDoubleTap = lastTapDownTime?.let {
                            downTime - it in 0L until 340L
                        } == true
                        if (isDoubleTap) {
                            lastTapDownTime = null
                            val custom = latestOnDoubleTap
                            if (custom != null) {
                                custom()
                            } else {
                                latestOnValueChange(defaultValue)
                                latestOnFinished()
                            }
                            // Espera soltar sem mexer no valor.
                            var up = false
                            while (!up) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                change.consume()
                                if (!change.pressed) up = true
                            }
                        } else {
                            var effectiveX = down.position.x
                            val startY = down.position.y
                            // Portão de touch slop horizontal: o slider
                            // só vira arrasto quando o gesto é de fato
                            // horizontal. Gesto vertical (rolar o painel)
                            // ou toque sem arrastar retorna null — o valor
                            // não muda e o gesto fica para o pai rolar.
                            val slopChange =
                                awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                    change.consume()
                                    effectiveX = change.position.x
                                }
                            if (slopChange == null) {
                                // Toque sem arrastar: arma o duplo
                                // toque (reset) do próximo toque.
                                lastTapDownTime = downTime
                                return@awaitEachGesture
                            }
                            isDragging = true
                            ghostX = null
                            var lastEmitted = latestValue
                            fun emit(raw: Float) {
                                val snapped = snapToZero(raw)
                                if (snapped == 0f && lastEmitted != 0f) {
                                    haptic.performHapticFeedback(
                                        HapticFeedbackType.TextHandleMove
                                    )
                                }
                                lastEmitted = snapped
                                latestOnValueChange(snapped)
                            }
                            emit(valueFromX(effectiveX))
                            var finished = false
                            while (!finished) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) {
                                    finished = true
                                } else if (change.position != change.previousPosition) {
                                    val dx = change.position.x - change.previousPosition.x
                                    val dyDown = (change.position.y - startY)
                                        .coerceAtLeast(0f)
                                    val sensitivity =
                                        1f / (1f + (dyDown / 80f).coerceIn(0f, 9f))
                                    effectiveX += dx * sensitivity
                                    val rawFraction =
                                        (effectiveX - insetPx) / trackWidthPx
                                    emit(
                                        valueFromFraction(
                                            rawFraction.coerceIn(0f, 1f)
                                        )
                                    )
                                    ghostX = if (rawFraction < 0f || rawFraction > 1f) {
                                        change.position.x
                                    } else {
                                        null
                                    }
                                }
                                change.consume()
                            }
                            isDragging = false
                            ghostX = null
                            latestOnFinished()
                        }
                    }
                }
        ) {
            // Linha de 3dp com inset de 2dp: degradê inteiro nos
            // ajustes de cor, fundo cinza nos demais.
            val trackBrush = if (gradient != null) {
                Brush.horizontalGradient(*gradientStops(gradient))
            } else {
                Brush.horizontalGradient(
                    listOf(
                        SolarizeColors.sliderTrack,
                        SolarizeColors.sliderTrack
                    )
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(trackBrush)
            )
            // Preenchimento até o anel (nunca sobre o degradê).
            if (gradient == null) {
                val fillStartX = if (bipolar) {
                    minOf(zeroCenterX, ringCenterX)
                } else {
                    insetPx
                }
                val fillEndX = if (bipolar) {
                    maxOf(zeroCenterX, ringCenterX)
                } else {
                    ringCenterX
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(fillStartX.roundToInt(), 0) }
                        .width(with(density) { (fillEndX - fillStartX).toDp() })
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(SolarizeColors.sliderFill)
                )
            }
            // Marca do zero (só bipolar): acende no zero do arraste.
            if (bipolar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset {
                            IntOffset(
                                (zeroCenterX -
                                    with(density) { 1.dp.toPx() })
                                    .roundToInt(),
                                0
                            )
                        }
                        .width(2.dp)
                        .height(zeroMarkHeight)
                        .clip(RoundedCornerShape(2.dp))
                        .background(zeroMarkColor)
                )
            }
            // Anel: borda clara e miolo escuro; arrastando, cresce
            // e a borda fica laranja.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset {
                        IntOffset(
                            (ringCenterX -
                                with(density) { ringSize.toPx() } / 2f)
                                .roundToInt(),
                            0
                        )
                    }
                    .size(ringSize)
                    .shadow(4.dp, CircleShape)
                    .background(SolarizeColors.sliderRingCore, CircleShape)
                    .border(2.5.dp, ringBorder, CircleShape)
            )
            val ghost = ghostX
            if (ghost != null) {
                Canvas(
                    modifier = Modifier.fillMaxSize()
                ) {
                    drawCircle(
                        color = fillColor,
                        radius = 14.dp.toPx(),
                        center = Offset(
                            ghost.coerceIn(0f, size.width),
                            size.height / 2f
                        ),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(6f, 4f), 0f
                            )
                        )
                    )
                }
            }
            // Valor flutuante: bolha branca centrada no anel, base
            // 12dp acima do centro da linha, só durante o arraste
            // (fade + scale + subida de 6dp em 160ms). Nas pontas a
            // bolha encosta na borda do slider em vez de sair da
            // tela; a setinha segue centrada nela.
            if (bubbleT > 0f) {
                val bubbleText = formatValue?.invoke(value)
                    ?: value.roundToInt().toString()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .zIndex(1f)
                        .onSizeChanged { bubbleSizePx = it }
                        .offset {
                            val half = bubbleSizePx.width / 2f
                            val centerX = ringCenterX.coerceIn(
                                half,
                                (widthPx - half).coerceAtLeast(half)
                            )
                            val trackCenterY = with(density) { 18.dp.toPx() }
                            val baseGapPx = with(density) { 12.dp.toPx() }
                            IntOffset(
                                (centerX - half).roundToInt(),
                                (trackCenterY - baseGapPx -
                                    bubbleSizePx.height +
                                    with(density) { 3.dp.toPx() })
                                    .roundToInt()
                            )
                        }
                        .graphicsLayer {
                            alpha = bubbleT
                            val scale = 0.85f + 0.15f * bubbleT
                            scaleX = scale
                            scaleY = scale
                            translationY = with(density) {
                                ((1f - bubbleT) * 6f).dp.toPx()
                            }
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .shadow(6.dp, RoundedCornerShape(12.dp))
                            .background(Color.White, RoundedCornerShape(12.dp))
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = bubbleText,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SolarizeColors.sliderBubbleText,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .offset(y = (-5).dp)
                            .size(10.dp)
                            .graphicsLayer { rotationZ = 45f }
                            .background(Color.White)
                    )
                }
            }
        }
    }
}

/**
 * Linha do slider de anel (preview aprovado em 11/12): cabeçalho
 * com o rótulo à esquerda (13sp, peso 600) e o valor mono à
 * direita — laranja-claro quando o valor difere do
 * [defaultValue] do ajuste — e a linha do slider embaixo, com a
 * bolha de valor flutuante durante o arraste (ver [SlimSlider]).
 * Sem botão circular de reset ou de comparar por linha: o reset
 * do grupo vive no "Redefinir" do topo do painel, o do ajuste no
 * duplo toque, e o comparar, no toque longo na foto. [caption]
 * é o nome do controle (ex.: HSL, Intensidade, Endireitar).
 * [onSelect] marca a ferramenta como a ativa do gesto na foto (o
 * Ajustar empilhado não tem mais tira de sub-ferramentas para
 * isso): dispara em qualquer toque ou arrasto no trilho.
 */
@Composable
internal fun SlimSliderRow(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    formatValue: (Float) -> String,
    caption: String? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    defaultValue: Float = 0f,
    gradient: List<Color>? = null,
    onDoubleTap: (() -> Unit)? = null,
    fillColor: Color = MaterialTheme.colorScheme.primary,
    onSelect: (() -> Unit)? = null
) {
    val latestOnSelect by rememberUpdatedState(onSelect)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (caption != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (enabled) 1f else 0.32f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = caption,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SolarizeColors.adjustLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatValue(value),
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp
                    ),
                    color = if (value != defaultValue) {
                        SolarizeColors.sliderValueChanged
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    textAlign = TextAlign.End
                )
            }
        }
        SlimSlider(
            value = value,
            onValueChange = {
                latestOnSelect?.invoke()
                onValueChange(it)
            },
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            defaultValue = defaultValue,
            gradient = gradient,
            formatValue = formatValue,
            onDoubleTap = onDoubleTap,
            fillColor = fillColor
        )
    }
}

/**
 * Selo Pro (preview do selo, 19/11): círculo laranja de 18dp com
 * o brilho escuro (sobre laranja nunca branco), anel branco de
 * 2dp para ler sobre qualquer cor.
 * Vai no canto superior direito do item trancado. No trilho de
 * ícones o selo usa 14dp: com 18dp ele cobria o quadrante superior
 * direito do ícone de 24dp e o HSL lia como cortado (o ponto de
 * cima e o arco do anel sumiam atrás do selo) — o brilho dentro
 * escala junto (61% do tamanho).
 */
@Composable
internal fun ProSealBadge(
    size: Dp = 18.dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .border(2.dp, Color.White, CircleShape)
    ) {
        Icon(
            imageVector = SolarizeIcons.ProSparkle,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(size * 0.61f)
        )
    }
}

/**
 * Uma aba de texto: texto puro, sem pílula. A selecionada leva o
 * traço laranja de 2dp; a não selecionada reserva o mesmo espaço com
 * o traço ausente, para a fileira nunca pular. Usada nas
 * categorias de filtros e nas abas do Cortar.
 *
 * O traço é DESENHADO (drawBehind), nunca um filho com
 * fillMaxWidth: um filho assim, medido contra as restrições do
 * pai, alarga a aba até a largura da fileira e empurra as outras
 * abas para fora da tela — foi o que quebrou o teste do Cortar
 * nas runs #22 e #23, nas duas formas (Column e Box).
 */
@Composable
internal fun TextTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            modifier = Modifier
                .drawBehind {
                    if (selected) {
                        val line = 2.dp.toPx()
                        drawRect(
                            color = primary,
                            topLeft = Offset(0f, size.height - line),
                            size = Size(size.width, line)
                        )
                    }
                }
                .padding(bottom = 6.dp)
        )
    }
}

/** Tirinha de histograma (valores 0..1, já normalizados), sem caixa. */
@Composable
internal fun HistogramStrip(
    values: List<Float>,
    modifier: Modifier = Modifier,
    rgbValues: List<List<Float>> = emptyList(),
    rgb: Boolean = false
) {
    val barColor = MaterialTheme.colorScheme.onSurfaceVariant
    // Cores de dados (não de marca): um conjunto por canal.
    val rgbColors = listOf(
        Color(0xFFF44336),
        Color(0xFF4CAF50),
        Color(0xFF2196F3)
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        if (rgb && rgbValues.size >= 3) {
            rgbValues.take(3).forEachIndexed { channelIndex, channel ->
                if (channel.isEmpty()) return@forEachIndexed
                val barWidth = size.width / channel.size
                val padding = 2.dp.toPx()
                channel.forEachIndexed { index, value ->
                    val barHeight = (size.height - padding * 2) * value.coerceIn(0f, 1f)
                    drawRect(
                        color = rgbColors[channelIndex].copy(alpha = 0.55f),
                        topLeft = Offset(
                            index * barWidth + 0.5f,
                            size.height - padding - barHeight
                        ),
                        size = Size((barWidth - 1f).coerceAtLeast(1f), barHeight)
                    )
                }
            }
            return@Canvas
        }
        if (values.isEmpty()) return@Canvas
        val barWidth = size.width / values.size
        val padding = 2.dp.toPx()
        values.forEachIndexed { index, value ->
            val barHeight = (size.height - padding * 2) * value.coerceIn(0f, 1f)
            drawRect(
                color = barColor.copy(alpha = 0.75f),
                topLeft = Offset(
                    index * barWidth + 0.5f,
                    size.height - padding - barHeight
                ),
                size = Size((barWidth - 1f).coerceAtLeast(1f), barHeight)
            )
        }
    }
}
