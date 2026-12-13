package app.lume.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.lume.R
import app.lume.core.Geometry
import app.lume.core.RetouchGeometry
import app.lume.core.RetouchMode
import app.lume.core.RetouchPoint
import app.lume.core.RetouchStroke
import app.lume.core.RetouchZoom
import app.lume.ui.theme.LumeSpacing
import kotlin.math.roundToInt

/**
 * Retoque do recorte (preview aprovado 12/12): borracha sobre a
 * máscara do Remover fundo, com os dois gestos que o Renner
 * corrigiu no preview como regra dura:
 *
 * 1. Pinça × pincel: 1 dedo pinta; o 2º dedo cancela o traço em
 *    andamento (desfeito por completo, fora do contador), some
 *    com o círculo e o gesto vira só zoom/pan. Soltar um dedo e
 *    arrastar com o outro NÃO pinta — o pincel só volta em toque
 *    novo, com todos os dedos fora da tela.
 * 2. Zoom focal: a pinça ancora no ponto entre os dedos
 *    ([RetouchZoom.pinch]), sem forçar para o centro.
 *
 * O círculo do pincel fica deslocado acima do dedo (pontinho
 * vermelho marca o toque), como no app de referência do vídeo.
 */

/** Tamanho do pincel do slider (1..100) → raio na foto original. */
internal fun retouchRadiusFraction(brushSize: Float): Float =
    0.005f + brushSize.coerceIn(1f, 100f) / 100f * 0.095f

/**
 * Painel do retoque: 3 modos, slider contextual (tamanho ou
 * tolerância), deslocar cursor, desfazer/refazer com contador e
 * zoom por botões. Sem texto explicativo, como o preview.
 */
@Composable
internal fun BackgroundRetouchPanel(
    mode: RetouchMode,
    onModeChange: (RetouchMode) -> Unit,
    brushSize: Float,
    onBrushSizeChange: (Float) -> Unit,
    cursorOffset: Float,
    onCursorOffsetChange: (Float) -> Unit,
    tolerance: Float,
    onToleranceChange: (Float) -> Unit,
    strokeCount: Int,
    redoCount: Int,
    onUndoStroke: () -> Unit,
    onRedoStroke: () -> Unit,
    zoomScale: Float,
    onZoomBy: (Float) -> Unit,
    onZoomReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modes = listOf(
        RetouchMode.ERASE to stringResource(
            R.string.editor_retouch_erase
        ),
        RetouchMode.RESTORE to stringResource(
            R.string.editor_retouch_restore
        ),
        RetouchMode.SIMILAR_COLOR to stringResource(
            R.string.editor_retouch_similar
        )
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md)
            .testTag("retouch_panel"),
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            modes.forEach { (candidate, label) ->
                val selected = candidate == mode
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme
                                    .surfaceContainerHighest
                            }
                        )
                        .clickable { onModeChange(candidate) }
                        .semantics { this.selected = selected }
                        .testTag("retouch_mode_${candidate.name}")
                        .padding(vertical = LumeSpacing.sm)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Normal
                        },
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
        if (mode == RetouchMode.SIMILAR_COLOR) {
            SlimSliderRow(
                caption = stringResource(
                    R.string.editor_retouch_tolerance
                ),
                value = tolerance,
                valueRange = 0f..100f,
                onValueChange = onToleranceChange,
                onValueChangeFinished = {},
                formatValue = { "${it.roundToInt()}" },
                defaultValue = RetouchStroke.DEFAULT_TOLERANCE,
                onDoubleTap = {
                    onToleranceChange(RetouchStroke.DEFAULT_TOLERANCE)
                },
                modifier = Modifier.testTag("retouch_tolerance")
            )
        } else {
            SlimSliderRow(
                caption = stringResource(
                    R.string.editor_retouch_brush_size
                ),
                value = brushSize,
                valueRange = 1f..100f,
                onValueChange = onBrushSizeChange,
                onValueChangeFinished = {},
                formatValue = { "${it.roundToInt()}" },
                defaultValue = 30f,
                onDoubleTap = { onBrushSizeChange(30f) },
                modifier = Modifier.testTag("retouch_brush_size")
            )
        }
        SlimSliderRow(
            caption = stringResource(
                R.string.editor_retouch_cursor_offset
            ),
            value = cursorOffset,
            valueRange = 0f..100f,
            onValueChange = onCursorOffsetChange,
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}" },
            defaultValue = 40f,
            onDoubleTap = { onCursorOffsetChange(40f) },
            modifier = Modifier.testTag("retouch_cursor_offset")
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onUndoStroke,
                enabled = strokeCount > 0,
                modifier = Modifier.testTag("retouch_undo")
            ) {
                Icon(
                    imageVector = Icons.Filled.Undo,
                    contentDescription = stringResource(
                        R.string.editor_retouch_undo
                    )
                )
            }
            Text(
                text = "$strokeCount",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("retouch_stroke_count")
            )
            IconButton(
                onClick = onRedoStroke,
                enabled = redoCount > 0,
                modifier = Modifier.testTag("retouch_redo")
            ) {
                Icon(
                    imageVector = Icons.Filled.Redo,
                    contentDescription = stringResource(
                        R.string.editor_retouch_redo
                    )
                )
            }
            Text(
                text = "$redoCount",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = { onZoomBy(1f / 1.4f) },
                enabled = zoomScale > 1f,
                modifier = Modifier.testTag("retouch_zoom_out")
            ) {
                // Sinal de menos desenhado (sem ícone novo no app).
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 2.dp)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                )
            }
            Text(
                text = "${(zoomScale * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("retouch_zoom_label")
            )
            IconButton(
                onClick = { onZoomBy(1.4f) },
                enabled = zoomScale < RetouchZoom.MAX_SCALE,
                modifier = Modifier.testTag("retouch_zoom_in")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(
                        R.string.editor_retouch_zoom_in
                    )
                )
            }
            TextButton(
                onClick = onZoomReset,
                enabled = zoomScale > 1f,
                modifier = Modifier.testTag("retouch_zoom_fit")
            ) {
                Text(stringResource(R.string.editor_retouch_zoom_fit))
            }
        }
    }
}

/**
 * Camada de gesto + cursor sobre a área da foto. [displayedOffset]/
 * [displayedSize] são o retângulo da foto exibida (Fit) dentro da
 * área, sem o zoom; [zoom] é a transformação atual da foto. O
 * toque vira ponto da foto original via zoom inverso +
 * [RetouchGeometry] — o traço nasce no espaço da máscara.
 */
@Composable
internal fun BackgroundRetouchOverlay(
    mode: RetouchMode,
    brushSize: Float,
    cursorOffset: Float,
    tolerance: Float,
    strokes: List<RetouchStroke>,
    onPreviewStrokes: (List<RetouchStroke>) -> Unit,
    onStrokeFinished: (RetouchStroke) -> Unit,
    zoom: RetouchZoom,
    onZoomChange: (RetouchZoom) -> Unit,
    displayedOffset: IntOffset,
    displayedSize: IntSize,
    geometry: Geometry,
    originalWidth: Int,
    originalHeight: Int,
    finalWidth: Int,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var cursorTouch by remember { mutableStateOf<Offset?>(null) }
    val latestMode by rememberUpdatedState(mode)
    val latestBrushSize by rememberUpdatedState(brushSize)
    val latestCursorOffset by rememberUpdatedState(cursorOffset)
    val latestTolerance by rememberUpdatedState(tolerance)
    val latestStrokes by rememberUpdatedState(strokes)
    val latestZoom by rememberUpdatedState(zoom)
    val latestOnPreview by rememberUpdatedState(onPreviewStrokes)
    val latestOnFinished by rememberUpdatedState(onStrokeFinished)
    val latestOnZoom by rememberUpdatedState(onZoomChange)
    val latestGeometry by rememberUpdatedState(geometry)

    val radiusFraction = retouchRadiusFraction(brushSize)
    // Diâmetro do círculo na tela: raio na foto original → px da
    // foto exibida (displayed/final) → zoom atual.
    val brushDiameterPx = if (finalWidth > 0 && displayedSize.width > 0) {
        2f * radiusFraction * maxOf(originalWidth, originalHeight) *
            (displayedSize.width.toFloat() / finalWidth) * zoom.scale
    } else {
        0f
    }
    val cursorOffsetPx = with(density) {
        (cursorOffset / 100f * 96f).dp.toPx()
    }
    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("retouch_overlay")
            .pointerInput(displayedOffset, displayedSize) {
                if (displayedSize == IntSize.Zero) return@pointerInput
                val areaWidth = size.width.toFloat()
                val areaHeight = size.height.toFloat()
                val centerX = areaWidth / 2f
                val centerY = areaHeight / 2f

                // Toque na área → ponto da foto original.
                fun toOriginal(touch: Offset): RetouchPoint {
                    val z = latestZoom
                    val unzoomed = Offset(
                        centerX + (touch.x - z.offsetX - centerX) / z.scale,
                        centerY + (touch.y - z.offsetY - centerY) / z.scale
                    )
                    val u = (unzoomed.x - displayedOffset.x) /
                        displayedSize.width
                    val v = (unzoomed.y - displayedOffset.y) /
                        displayedSize.height
                    return RetouchGeometry.displayedToOriginal(
                        u, v, latestGeometry,
                        originalWidth, originalHeight
                    )
                }

                while (true) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val offsetPx = with(density) {
                            (latestCursorOffset / 100f * 96f).dp.toPx()
                        }
                        val brushCenter = down.position -
                            Offset(0f, offsetPx)
                        cursorTouch = down.position
                        val currentMode = latestMode
                        var activeStroke: RetouchStroke? = RetouchStroke(
                            mode = currentMode,
                            radiusFraction = retouchRadiusFraction(
                                latestBrushSize
                            ),
                            tolerance = latestTolerance,
                            points = listOf(toOriginal(brushCenter))
                        )
                        // Cor parecida age no toque; borracha e
                        // restaurar pintam no arrasto — os dois
                        // mostram a prévia já no down.
                        latestOnPreview(
                            latestStrokes + listOfNotNull(activeStroke)
                        )
                        var lastPreviewAt = down.uptimeMillis
                        var lastPoint = brushCenter
                        // Regra do Renner: 2º dedo trava o pincel
                        // até TODOS os dedos saírem da tela.
                        var gestureLocked = false
                        var prevCentroid: Offset? = null
                        var prevDistance = 0f
                        var finished = false
                        while (!finished) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter {
                                it.pressed
                            }
                            if (pressed.isEmpty()) {
                                if (!gestureLocked) {
                                    activeStroke?.let { stroke ->
                                        latestOnFinished(stroke)
                                    }
                                }
                                cursorTouch = null
                                finished = true
                                continue
                            }
                            if (pressed.size >= 2) {
                                if (!gestureLocked) {
                                    // 2º dedo: cancela o traço em
                                    // andamento por completo e
                                    // volta a prévia ao estado
                                    // confirmado.
                                    gestureLocked = true
                                    activeStroke = null
                                    cursorTouch = null
                                    latestOnPreview(latestStrokes)
                                    prevCentroid = null
                                    prevDistance = 0f
                                }
                                val sorted = pressed.sortedBy {
                                    it.id.value
                                }
                                val centroid = (
                                    sorted[0].position +
                                        sorted[1].position
                                    ) * 0.5f
                                val distance = (
                                    sorted[0].position -
                                        sorted[1].position
                                    ).getDistance()
                                val prev = prevCentroid
                                if (prev != null && prevDistance > 0f &&
                                    distance > 0f
                                ) {
                                    latestOnZoom(
                                        latestZoom.pinch(
                                            prevCentroidX = prev.x,
                                            prevCentroidY = prev.y,
                                            centroidX = centroid.x,
                                            centroidY = centroid.y,
                                            scaleFactor =
                                                distance / prevDistance,
                                            centerX = centerX,
                                            centerY = centerY,
                                            areaWidth = areaWidth,
                                            areaHeight = areaHeight
                                        )
                                    )
                                }
                                prevCentroid = centroid
                                prevDistance = distance
                                pressed.forEach { it.consume() }
                                continue
                            }
                            if (gestureLocked) {
                                // Um dedo restante da pinça nunca
                                // pinta nem move a foto.
                                pressed.forEach { it.consume() }
                                continue
                            }
                            val change = pressed.first()
                            cursorTouch = change.position
                            if (currentMode ==
                                RetouchMode.SIMILAR_COLOR
                            ) {
                                // Cor parecida é toque, não arrasto.
                                change.consume()
                                continue
                            }
                            val center = change.position -
                                Offset(0f, offsetPx)
                            val minStep = with(density) { 4.dp.toPx() }
                            if ((center - lastPoint).getDistance() >=
                                minStep
                            ) {
                                lastPoint = center
                                val stroke = activeStroke
                                if (stroke != null) {
                                    val updated = stroke.copy(
                                        points = stroke.points +
                                            toOriginal(center)
                                    )
                                    activeStroke = updated
                                    // Prévia com throttle: o
                                    // render da máscara é o custo,
                                    // o cursor anda imediato.
                                    if (change.uptimeMillis -
                                        lastPreviewAt >= 40L
                                    ) {
                                        lastPreviewAt =
                                            change.uptimeMillis
                                        latestOnPreview(
                                            latestStrokes + updated
                                        )
                                    }
                                }
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        val touch = cursorTouch
        if (touch != null && mode != RetouchMode.SIMILAR_COLOR) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = touch - Offset(0f, cursorOffsetPx)
                drawCircle(
                    color = primary,
                    radius = brushDiameterPx / 2f,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = brushDiameterPx / 2f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
                // Pontinho onde o dedo realmente está.
                drawCircle(
                    color = Color(0xFFE5484D),
                    radius = 4.dp.toPx(),
                    center = touch
                )
            }
        }
    }
}

