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
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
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
import app.lume.core.ObjectPaintStroke
import app.lume.core.ObjectToolStatus
import app.lume.core.RetouchGeometry
import app.lume.core.RetouchPoint
import app.lume.core.RetouchZoom
import app.lume.ui.theme.LumeSpacing
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Apagar objeto (preview aprovado 15/12): aba Objeto dentro
 * do Remover, ao lado da aba Fundo. Pintar marca em vermelho
 * translúcido ao vivo, Apagar reconstrói o fundo (MI-GAN no
 * aparelho). Regras herdadas da borracha do recorte: 2º dedo
 * cancela o traço e vira pinça focal; pincel só volta com
 * todos os dedos fora; segurar parado mostra o antes.
 * Sem texto explicativo: rótulos e estados.
 */

enum class RemoveTab {
    BACKGROUND, OBJECT
}

/** Abas Fundo | Objeto no topo do painel Remover. */
@Composable
internal fun RemoveTabs(
    tab: RemoveTab,
    onTabChange: (RemoveTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        RemoveTab.BACKGROUND to stringResource(
            R.string.editor_remove_tab_background
        ),
        RemoveTab.OBJECT to stringResource(
            R.string.editor_remove_tab_object
        )
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md)
            .testTag("remove_tabs"),
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
    ) {
        tabs.forEach { (candidate, label) ->
            val selected = candidate == tab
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
                    .clickable { onTabChange(candidate) }
                    .semantics { this.selected = selected }
                    .testTag("remove_tab_${candidate.name}")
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
}

@Composable
internal fun ObjectErasePanel(
    status: ObjectToolStatus,
    downloadProgress: Float,
    isPro: Boolean,
    trialRemaining: Int,
    hasErasures: Boolean,
    paintMode: Boolean,
    onPaintModeChange: (Boolean) -> Unit,
    brushSize: Float,
    onBrushSizeChange: (Float) -> Unit,
    strokeCount: Int,
    redoCount: Int,
    onUndoStroke: () -> Unit,
    onRedoStroke: () -> Unit,
    canErase: Boolean,
    onErase: () -> Unit,
    onRetry: () -> Unit,
    onRequestPaywall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val locked = !isPro && trialRemaining <= 0 && !hasErasures
    val busy = status == ObjectToolStatus.DOWNLOADING_MODEL ||
        status == ObjectToolStatus.PROCESSING
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md)
            .testTag("object_panel"),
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
                    stringResource(R.string.editor_object_trial_one)
                } else {
                    stringResource(
                        R.string.editor_object_trial, trialRemaining
                    )
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("object_trial_seal")
            )
        }
        when (status) {
            ObjectToolStatus.DOWNLOADING_MODEL -> Column(
                verticalArrangement =
                    Arrangement.spacedBy(LumeSpacing.xs),
                modifier = Modifier.testTag("object_downloading")
            ) {
                Text(
                    text = stringResource(
                        R.string.editor_object_downloading,
                        (downloadProgress * 100f).roundToInt()
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { downloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            ObjectToolStatus.PROCESSING -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement =
                    Arrangement.spacedBy(LumeSpacing.xs),
                modifier = Modifier.testTag("object_processing")
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(
                        R.string.editor_object_processing
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ObjectToolStatus.FAILED -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("object_status_message")
            ) {
                Text(
                    text = stringResource(
                        R.string.editor_object_failed
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("object_retry")
                ) {
                    Text(
                        stringResource(
                            R.string.editor_background_retry
                        )
                    )
                }
            }
            else -> Unit
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            listOf(
                true to stringResource(R.string.editor_object_brush),
                false to stringResource(R.string.editor_object_eraser)
            ).forEach { (paint, label) ->
                val selected = paint == paintMode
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
                        .clickable {
                            if (locked) {
                                onRequestPaywall()
                            } else {
                                onPaintModeChange(paint)
                            }
                        }
                        .semantics { this.selected = selected }
                        .testTag(
                            if (paint) {
                                "object_mode_brush"
                            } else {
                                "object_mode_eraser"
                            }
                        )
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
        SlimSliderRow(
            caption = stringResource(
                R.string.editor_object_brush_size
            ),
            value = brushSize,
            valueRange = 1f..100f,
            onValueChange = onBrushSizeChange,
            onValueChangeFinished = {},
            formatValue = { "${it.roundToInt()}" },
            enabled = !locked && !busy,
            defaultValue = 35f,
            onDoubleTap = { onBrushSizeChange(35f) },
            modifier = Modifier.testTag("object_brush_size")
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onUndoStroke,
                enabled = strokeCount > 0 && !busy,
                modifier = Modifier.testTag("object_undo")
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
                modifier = Modifier.testTag("object_stroke_count")
            )
            IconButton(
                onClick = onRedoStroke,
                enabled = redoCount > 0 && !busy,
                modifier = Modifier.testTag("object_redo")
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
            Button(
                onClick = {
                    if (locked) onRequestPaywall() else onErase()
                },
                enabled = canErase && !busy,
                modifier = Modifier.testTag("object_erase_button")
            ) {
                Text(stringResource(R.string.editor_object_erase))
            }
        }
    }
}

/**
 * Camada de gesto + máscara vermelha sobre a foto. Os traços
 * vivem em coordenadas da foto original; a máscara desenhada
 * é a mesma que vai ao modelo. Cursor deslocado acima do
 * dedo com pontinho no toque, como na borracha.
 */
@Composable
internal fun ObjectEraseOverlay(
    paintMode: Boolean,
    brushSize: Float,
    strokes: List<ObjectPaintStroke>,
    onStrokesChange: (List<ObjectPaintStroke>) -> Unit,
    onHoldBefore: (Boolean) -> Unit,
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
    var holdingBefore by remember { mutableStateOf(false) }
    val latestPaint by rememberUpdatedState(paintMode)
    val latestBrushSize by rememberUpdatedState(brushSize)
    val latestStrokes by rememberUpdatedState(strokes)
    val latestZoom by rememberUpdatedState(zoom)
    val latestOnStrokes by rememberUpdatedState(onStrokesChange)
    val latestOnHold by rememberUpdatedState(onHoldBefore)
    val latestOnZoom by rememberUpdatedState(onZoomChange)
    val latestGeometry by rememberUpdatedState(geometry)

    val radiusFraction = ObjectPaintStroke.radiusFraction(brushSize)
    val brushDiameterPx = if (finalWidth > 0 && displayedSize.width > 0) {
        2f * radiusFraction * maxOf(originalWidth, originalHeight) *
            (displayedSize.width.toFloat() / finalWidth) * zoom.scale
    } else {
        0f
    }
    val cursorOffsetPx = with(density) { 38.dp.toPx() }
    val primary = MaterialTheme.colorScheme.primary

    // Ponto da foto original → tela (exibida + zoom).
    fun toScreen(
        point: RetouchPoint,
        areaWidth: Float,
        areaHeight: Float
    ): Offset {
        val displayed = RetouchGeometry.originalToDisplayed(
            point, geometry, originalWidth, originalHeight
        )
        val base = Offset(
            displayedOffset.x + displayed.x * displayedSize.width,
            displayedOffset.y + displayed.y * displayedSize.height
        )
        val centerX = areaWidth / 2f
        val centerY = areaHeight / 2f
        return Offset(
            centerX + (base.x - centerX) * zoom.scale + zoom.offsetX,
            centerY + (base.y - centerY) * zoom.scale + zoom.offsetY
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("object_overlay")
            .pointerInput(displayedOffset, displayedSize) {
                if (displayedSize == IntSize.Zero) {
                    return@pointerInput
                }
                val areaWidth = size.width.toFloat()
                val areaHeight = size.height.toFloat()
                val centerX = areaWidth / 2f
                val centerY = areaHeight / 2f
                val offsetPx = with(density) { 38.dp.toPx() }

                fun toOriginal(touch: Offset): RetouchPoint {
                    val z = latestZoom
                    val unzoomed = Offset(
                        centerX +
                            (touch.x - z.offsetX - centerX) / z.scale,
                        centerY +
                            (touch.y - z.offsetY - centerY) / z.scale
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
                        val down = awaitFirstDown(
                            requireUnconsumed = false
                        )
                        val startStrokes = latestStrokes
                        var active = ObjectPaintStroke(
                            paint = latestPaint,
                            radiusFraction = ObjectPaintStroke
                                .radiusFraction(latestBrushSize),
                            points = listOf(
                                toOriginal(
                                    down.position - Offset(0f, offsetPx)
                                )
                            )
                        )
                        cursorTouch = down.position
                        latestOnStrokes(startStrokes + active)
                        var lastCenter = down.position -
                            Offset(0f, offsetPx)
                        var gestureLocked = false
                        var holding = false
                        var moved = false
                        var prevCentroid: Offset? = null
                        var prevDistance = 0f
                        var finished = false
                        while (!finished) {
                            val event = if (!moved &&
                                !gestureLocked && !holding
                            ) {
                                withTimeoutOrNull(550L) {
                                    awaitPointerEvent()
                                }
                            } else {
                                awaitPointerEvent()
                            }
                            if (event == null) {
                                // Segurar parado: antes, sem a
                                // máscara nem o traço deste toque.
                                holding = true
                                holdingBefore = true
                                latestOnStrokes(startStrokes)
                                latestOnHold(true)
                                continue
                            }
                            val pressed = event.changes.filter {
                                it.pressed
                            }
                            if (pressed.isEmpty()) {
                                if (holding) {
                                    latestOnHold(false)
                                    holdingBefore = false
                                    latestOnStrokes(
                                        startStrokes + active
                                    )
                                }
                                cursorTouch = null
                                finished = true
                                continue
                            }
                            if (pressed.size >= 2) {
                                if (!gestureLocked) {
                                    gestureLocked = true
                                    if (holding) {
                                        latestOnHold(false)
                                        holdingBefore = false
                                        holding = false
                                    }
                                    cursorTouch = null
                                    latestOnStrokes(startStrokes)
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
                            if (gestureLocked || holding) {
                                pressed.forEach { it.consume() }
                                continue
                            }
                            val change = pressed.first()
                            cursorTouch = change.position
                            val center = change.position -
                                Offset(0f, offsetPx)
                            val minStep = with(density) {
                                4.dp.toPx()
                            }
                            if ((center - lastCenter)
                                    .getDistance() >= minStep
                            ) {
                                moved = true
                                lastCenter = center
                                active = active.copy(
                                    points = active.points +
                                        toOriginal(center)
                                )
                                latestOnStrokes(
                                    startStrokes + active
                                )
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        if (!holdingBefore) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val areaWidth = size.width
                val areaHeight = size.height
                // Camada própria: a borracha apaga o vermelho
                // com BlendMode.Clear sem furar a foto.
                with(drawContext.canvas) {
                    saveLayer(
                        Rect(Offset.Zero, Size(areaWidth, areaHeight)),
                        Paint()
                    )
                    for (stroke in strokes) {
                        val diameter = if (
                            finalWidth > 0 && displayedSize.width > 0
                        ) {
                            2f * stroke.radiusFraction *
                                maxOf(originalWidth, originalHeight) *
                                (displayedSize.width.toFloat() /
                                    finalWidth) * zoom.scale
                        } else {
                            0f
                        }
                        if (diameter <= 0f) continue
                        val color = if (stroke.paint) {
                            Color(0xFFE5484D).copy(alpha = 0.45f)
                        } else {
                            Color.Transparent
                        }
                        val blend = if (stroke.paint) {
                            BlendMode.SrcOver
                        } else {
                            BlendMode.Clear
                        }
                        var prev: Offset? = null
                        for (point in stroke.points) {
                            val screen = toScreen(
                                point, areaWidth, areaHeight
                            )
                            val from = prev ?: screen
                            drawLine(
                                color = color,
                                start = from,
                                end = screen,
                                strokeWidth = diameter,
                                cap = StrokeCap.Round,
                                blendMode = blend
                            )
                            prev = screen
                        }
                    }
                    restore()
                }
                val touch = cursorTouch
                if (touch != null) {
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
                    drawCircle(
                        color = Color(0xFFE5484D),
                        radius = 4.dp.toPx(),
                        center = touch
                    )
                }
            }
        }
    }
}
