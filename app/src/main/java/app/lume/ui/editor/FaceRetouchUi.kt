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
import app.lume.core.FaceCorrection
import app.lume.core.FaceRetouch
import app.lume.core.FaceToolStatus
import app.lume.core.Geometry
import app.lume.core.RetouchGeometry
import app.lume.core.RetouchZoom
import app.lume.ui.theme.LumeSpacing
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Retoque de rosto (preview aprovado 13/12): Auto em destaque,
 * Pele / Dentes / Olhos / Corretor uma por vez, slider de anel
 * com valor e efeito ao vivo, selo Pro com os usos de prova.
 * Sem texto explicativo: só rótulos e estados (detectando,
 * baixando o modelo, nenhum rosto, falhou) com tentar de novo.
 * Trancado (sem Pro e sem prova, e sem retoque já aplicado) o
 * toque abre o paywall, no padrão do Remover fundo.
 */

enum class FaceSubTool {
    SKIN, TEETH, EYES, CORRECTOR
}

@Composable
internal fun FaceRetouchPanel(
    settings: FaceRetouch,
    status: FaceToolStatus,
    isPro: Boolean,
    trialRemaining: Int,
    subTool: FaceSubTool,
    onSubToolChange: (FaceSubTool) -> Unit,
    autoActive: Boolean,
    analyzing: Boolean,
    onAuto: () -> Unit,
    onUndoAuto: () -> Unit,
    onSettingsDraft: (FaceRetouch) -> Unit,
    onSettingsFinished: () -> Unit,
    brushSize: Float,
    onBrushSizeChange: (Float) -> Unit,
    correctionCount: Int,
    redoCount: Int,
    onUndoCorrection: () -> Unit,
    onRedoCorrection: () -> Unit,
    onRetry: () -> Unit,
    onRequestPaywall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val locked = !isPro && trialRemaining <= 0 && !settings.isApplied
    val ready = status == FaceToolStatus.READY
    val tools = listOf(
        FaceSubTool.SKIN to stringResource(R.string.editor_face_skin),
        FaceSubTool.TEETH to stringResource(R.string.editor_face_teeth),
        FaceSubTool.EYES to stringResource(R.string.editor_face_eyes),
        FaceSubTool.CORRECTOR to
            stringResource(R.string.editor_face_corrector)
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LumeSpacing.md)
            .testTag("face_panel"),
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
                modifier = Modifier.testTag("face_trial_seal")
            )
            Spacer(modifier = Modifier.weight(1f))
            if (autoActive) {
                TextButton(
                    onClick = onUndoAuto,
                    modifier = Modifier.testTag("face_auto_undo")
                ) {
                    Text(stringResource(R.string.common_undo))
                }
            }
        }
        // Auto em destaque: um toque analisa e aplica a dose.
        Button(
            onClick = {
                if (locked) onRequestPaywall() else onAuto()
            },
            enabled = !analyzing && (ready || locked),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("face_auto")
        ) {
            if (analyzing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.size(LumeSpacing.xs))
                Text(stringResource(R.string.editor_face_analyzing))
            } else {
                Icon(
                    imageVector = SolarizeIcons.ProSparkle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(LumeSpacing.xs))
                Text(
                    text = stringResource(R.string.editor_face_auto),
                    fontWeight = FontWeight.Bold
                )
            }
        }
        when (status) {
            FaceToolStatus.WORKING -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
                modifier = Modifier.testTag("face_working")
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(R.string.editor_face_working),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FaceToolStatus.DOWNLOADING_MODEL,
            FaceToolStatus.NO_FACE,
            FaceToolStatus.FAILED -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("face_status_message")
            ) {
                Text(
                    text = stringResource(
                        when (status) {
                            FaceToolStatus.DOWNLOADING_MODEL ->
                                R.string.editor_face_downloading
                            FaceToolStatus.NO_FACE ->
                                R.string.editor_face_no_face
                            else -> R.string.editor_face_failed
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (status != FaceToolStatus.NO_FACE) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("face_retry")
                    ) {
                        Text(
                            stringResource(
                                R.string.editor_background_retry
                            )
                        )
                    }
                }
            }
            else -> Unit
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
        ) {
            tools.forEach { (tool, label) ->
                val selected = tool == subTool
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
                                onSubToolChange(tool)
                            }
                        }
                        .semantics { this.selected = selected }
                        .testTag("face_tool_${tool.name}")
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
        when (subTool) {
            FaceSubTool.SKIN -> SlimSliderRow(
                caption = stringResource(R.string.editor_smooth_skin),
                value = settings.skin,
                valueRange = 0f..100f,
                onValueChange = { value ->
                    onSettingsDraft(settings.copy(skin = value))
                },
                onValueChangeFinished = onSettingsFinished,
                formatValue = { "${it.roundToInt()}" },
                enabled = ready && !locked,
                onDoubleTap = {
                    onSettingsDraft(settings.copy(skin = 0f))
                    onSettingsFinished()
                },
                modifier = Modifier.testTag("face_slider_skin")
            )
            FaceSubTool.TEETH -> SlimSliderRow(
                caption = stringResource(
                    R.string.editor_face_teeth_slider
                ),
                value = settings.teeth,
                valueRange = 0f..100f,
                onValueChange = { value ->
                    onSettingsDraft(settings.copy(teeth = value))
                },
                onValueChangeFinished = onSettingsFinished,
                formatValue = { "${it.roundToInt()}" },
                enabled = ready && !locked,
                onDoubleTap = {
                    onSettingsDraft(settings.copy(teeth = 0f))
                    onSettingsFinished()
                },
                modifier = Modifier.testTag("face_slider_teeth")
            )
            FaceSubTool.EYES -> SlimSliderRow(
                caption = stringResource(R.string.editor_face_eyes),
                value = settings.eyes,
                valueRange = 0f..100f,
                onValueChange = { value ->
                    onSettingsDraft(settings.copy(eyes = value))
                },
                onValueChangeFinished = onSettingsFinished,
                formatValue = { "${it.roundToInt()}" },
                enabled = ready && !locked,
                onDoubleTap = {
                    onSettingsDraft(settings.copy(eyes = 0f))
                    onSettingsFinished()
                },
                modifier = Modifier.testTag("face_slider_eyes")
            )
            FaceSubTool.CORRECTOR -> {
                SlimSliderRow(
                    caption = stringResource(
                        R.string.editor_retouch_brush_size
                    ),
                    value = brushSize,
                    valueRange = 1f..100f,
                    onValueChange = onBrushSizeChange,
                    onValueChangeFinished = {},
                    formatValue = { "${it.roundToInt()}" },
                    enabled = ready && !locked,
                    defaultValue = 30f,
                    onDoubleTap = { onBrushSizeChange(30f) },
                    modifier = Modifier.testTag("face_brush_size")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onUndoCorrection,
                        enabled = correctionCount > 0,
                        modifier = Modifier.testTag("face_correction_undo")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Undo,
                            contentDescription = stringResource(
                                R.string.editor_face_undo_correction
                            )
                        )
                    }
                    Text(
                        text = "$correctionCount",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("face_correction_count")
                    )
                    IconButton(
                        onClick = onRedoCorrection,
                        enabled = redoCount > 0,
                        modifier = Modifier.testTag("face_correction_redo")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Redo,
                            contentDescription = stringResource(
                                R.string.editor_face_redo_correction
                            )
                        )
                    }
                    Text(
                        text = "$redoCount",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Camada de gesto do Corretor sobre a área da foto: tocar/
 * arrastar corrige espinha/mancha (cada toque vira uma
 * correção de raio justo; arrastar espaça as correções pelo
 * raio). O círculo fica deslocado acima do dedo, como na
 * borracha do recorte, para ver a mancha sendo corrigida.
 *
 * Regras herdadas do retoque do recorte: 2º dedo cancela as
 * correções deste gesto e vira só zoom/pan; o pincel só volta
 * em toque novo. Segurar parado mostra o antes (a correção
 * deste toque volta ao soltar).
 */
@Composable
internal fun FaceCorrectorOverlay(
    brushSize: Float,
    corrections: List<FaceCorrection>,
    onPreviewCorrections: (List<FaceCorrection>) -> Unit,
    onGestureFinished: (List<FaceCorrection>) -> Unit,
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
    val latestBrushSize by rememberUpdatedState(brushSize)
    val latestCorrections by rememberUpdatedState(corrections)
    val latestZoom by rememberUpdatedState(zoom)
    val latestOnPreview by rememberUpdatedState(onPreviewCorrections)
    val latestOnFinished by rememberUpdatedState(onGestureFinished)
    val latestOnHold by rememberUpdatedState(onHoldBefore)
    val latestOnZoom by rememberUpdatedState(onZoomChange)
    val latestGeometry by rememberUpdatedState(geometry)

    val radiusFraction = FaceRetouch.brushRadiusFraction(brushSize)
    val brushDiameterPx = if (finalWidth > 0 && displayedSize.width > 0) {
        2f * radiusFraction * maxOf(originalWidth, originalHeight) *
            (displayedSize.width.toFloat() / finalWidth) * zoom.scale
    } else {
        0f
    }
    val cursorOffsetPx = with(density) { 38.dp.toPx() }
    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("face_corrector_overlay")
            .pointerInput(displayedOffset, displayedSize) {
                if (displayedSize == IntSize.Zero) return@pointerInput
                val areaWidth = size.width.toFloat()
                val areaHeight = size.height.toFloat()
                val centerX = areaWidth / 2f
                val centerY = areaHeight / 2f
                val offsetPx = with(density) { 38.dp.toPx() }

                fun toOriginal(touch: Offset): FaceCorrection {
                    val z = latestZoom
                    val unzoomed = Offset(
                        centerX + (touch.x - z.offsetX - centerX) / z.scale,
                        centerY + (touch.y - z.offsetY - centerY) / z.scale
                    )
                    val u = (unzoomed.x - displayedOffset.x) /
                        displayedSize.width
                    val v = (unzoomed.y - displayedOffset.y) /
                        displayedSize.height
                    val point = RetouchGeometry.displayedToOriginal(
                        u, v, latestGeometry,
                        originalWidth, originalHeight
                    )
                    return FaceCorrection(
                        x = point.x,
                        y = point.y,
                        radiusFraction = FaceRetouch
                            .brushRadiusFraction(latestBrushSize)
                    ).clamped()
                }

                while (true) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false
                        )
                        val startCorrections = latestCorrections
                        var current = startCorrections +
                            toOriginal(down.position - Offset(0f, offsetPx))
                        cursorTouch = down.position
                        latestOnPreview(current)
                        var lastCenter = down.position - Offset(0f, offsetPx)
                        var gestureLocked = false
                        var holdingBefore = false
                        var moved = false
                        var prevCentroid: Offset? = null
                        var prevDistance = 0f
                        var finished = false
                        val downTime = down.uptimeMillis
                        while (!finished) {
                            // Segurar parado: mostra o antes.
                            val event = if (!moved && !gestureLocked &&
                                !holdingBefore
                            ) {
                                withTimeoutOrNull(550L) {
                                    awaitPointerEvent()
                                }
                            } else {
                                awaitPointerEvent()
                            }
                            if (event == null) {
                                holdingBefore = true
                                latestOnPreview(startCorrections)
                                latestOnHold(true)
                                continue
                            }
                            val pressed = event.changes.filter {
                                it.pressed
                            }
                            if (pressed.isEmpty()) {
                                if (holdingBefore) {
                                    latestOnHold(false)
                                    latestOnPreview(current)
                                }
                                if (!gestureLocked) {
                                    latestOnFinished(current)
                                }
                                cursorTouch = null
                                finished = true
                                continue
                            }
                            if (pressed.size >= 2) {
                                if (!gestureLocked) {
                                    // 2º dedo: cancela as correções
                                    // deste gesto por completo.
                                    gestureLocked = true
                                    if (holdingBefore) {
                                        latestOnHold(false)
                                        holdingBefore = false
                                    }
                                    cursorTouch = null
                                    latestOnPreview(startCorrections)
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
                                pressed.forEach { it.consume() }
                                continue
                            }
                            val change = pressed.first()
                            cursorTouch = change.position
                            if (holdingBefore) {
                                change.consume()
                                continue
                            }
                            val center = change.position -
                                Offset(0f, offsetPx)
                            val minStep = with(density) { 6.dp.toPx() }
                            if ((center - down.position +
                                    Offset(0f, offsetPx)).getDistance() >
                                minStep
                            ) {
                                moved = true
                            }
                            // Arrastar: nova correção a cada ~1 raio.
                            val spacing = brushDiameterPx / 2f *
                                0.9f / latestZoom.scale
                            if ((center - lastCenter).getDistance() >=
                                spacing.coerceAtLeast(minStep)
                            ) {
                                lastCenter = center
                                current = current + toOriginal(center)
                                latestOnPreview(current)
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        val touch = cursorTouch
        if (touch != null) {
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
                drawCircle(
                    color = Color(0xFFE5484D),
                    radius = 4.dp.toPx(),
                    center = touch
                )
            }
        }
    }
}
