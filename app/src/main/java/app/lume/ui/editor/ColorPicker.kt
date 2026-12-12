package app.lume.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.lume.R
import app.lume.core.argbToHex
import app.lume.ui.theme.LumeSpacing
import app.lume.core.argbToHsv
import app.lume.core.hexToArgbOrNull
import app.lume.core.hsvToArgb

/**
 * Seletor de cores do Texto (0.15.11): quadrado saturação/valor + barra de
 * matiz + campo hex + cores recentes. Mesma peça serve a cor do texto e,
 * na aba Efeito, a contorno, fundo e sombra.
 *
 * [onColorChange] dispara ao vivo durante o arraste; [onColorCommit] só
 * quando o gesto termina (ou o hex é confirmado) — é o commit que alimenta
 * os Recentes, para o arraste não encher a lista de intermediários.
 */
@Composable
fun ColorPickerSection(
    selectedArgb: Int,
    onColorChange: (Int) -> Unit,
    onColorCommit: (Int) -> Unit,
    recentHexes: List<String>,
    modifier: Modifier = Modifier,
    // Prefixo dos testTags: vários seletores coexistem na seção
    // Estilo (texto/contorno/sombra/fundo), então cada um leva o
    // seu ("<prefixo>_hex", "<prefixo>_recent_colors").
    testTagPrefix: String = "text_color"
) {
    val latestOnChange by rememberUpdatedState(onColorChange)
    val latestOnCommit by rememberUpdatedState(onColorCommit)
    val latestSelected by rememberUpdatedState(selectedArgb)

    // O matiz vive à parte: cinza (saturação 0) não tem matiz, e voltar do
    // cinza tem que retomar o matiz anterior, não o vermelho.
    var hue by remember { mutableFloatStateOf(argbToHsv(selectedArgb)[0]) }
    LaunchedEffect(selectedArgb) {
        val hsv = argbToHsv(selectedArgb)
        if (hsv[1] > 0.02f) hue = hsv[0]
    }
    val hsv = remember(selectedArgb) { argbToHsv(selectedArgb) }
    val saturation = hsv[1]
    val value = hsv[2]

    var hexText by remember(selectedArgb) {
        mutableStateOf(argbToHex(selectedArgb))
    }
    fun applyHex() {
        val argb = hexToArgbOrNull(hexText)
        if (argb != null) {
            latestOnChange(argb)
            latestOnCommit(argb)
        } else {
            hexText = argbToHex(latestSelected)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
    ) {
        // Quadrado saturação (→) × valor (↑).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(10.dp))
                .colorDrag(
                    onPosition = { position, size ->
                        val s = (position.x / size.width).coerceIn(0f, 1f)
                        val v = (1f - position.y / size.height).coerceIn(0f, 1f)
                        latestOnChange(hsvToArgb(hue, s, v))
                    },
                    onUp = { latestOnCommit(latestSelected) }
                )
                .testTag("color_sv_square")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(Color(hsvToArgb(hue, 1f, 1f)))
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.White, Color.Transparent)
                    )
                )
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black)
                    )
                )
                val center = Offset(
                    saturation * size.width,
                    (1f - value) * size.height
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.35f),
                    radius = 12.5.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 11.dp.toPx(),
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }
        // Barra de matiz (arco-íris).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .colorDrag(
                    onPosition = { position, size ->
                        val h = (position.x / size.width).coerceIn(0f, 1f) * 360f
                        hue = h
                        val current = argbToHsv(latestSelected)
                        latestOnChange(hsvToArgb(h, current[1], current[2]))
                    },
                    onUp = { latestOnCommit(latestSelected) }
                )
                .testTag("color_hue_slider")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rainbow = listOf(
                    Color.Red,
                    Color.Yellow,
                    Color.Green,
                    Color.Cyan,
                    Color.Blue,
                    Color.Magenta,
                    Color.Red
                )
                drawRect(Brush.horizontalGradient(rainbow))
                val center = Offset(hue / 360f * size.width, size.height / 2f)
                drawCircle(
                    color = Color.Black.copy(alpha = 0.35f),
                    radius = 13.5.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 12.dp.toPx(),
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }
        // Amostra + hex.
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(selectedArgb))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(10.dp)
                    )
            )
            OutlinedTextField(
                value = hexText,
                onValueChange = { typed ->
                    hexText = typed.uppercase()
                        .filter { it == '#' || it.isDigit() || it in 'A'..'F' }
                        .take(7)
                },
                singleLine = true,
                label = { Text("Hex") },
                placeholder = { Text("#FF6A1A") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { applyHex() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${testTagPrefix}_hex")
            )
        }
        // Recentes (só do seletor: pontinho da foto não entra aqui).
        val validRecents = recentHexes.mapNotNull { hexToArgbOrNull(it) }
        if (validRecents.isNotEmpty()) {
            Text(
                text = stringResource(R.string.common_recents),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs),
                modifier = Modifier.testTag("${testTagPrefix}_recent_colors")
            ) {
                items(validRecents.size) { index ->
                    val argb = validRecents[index]
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                            .clickable {
                                latestOnChange(argb)
                                latestOnCommit(argb)
                            }
                    )
                }
            }
        }
    }
}

/**
 * Toque-e-arraste num ponto: o toque já aplica na posição (sem esperar o
 * arraste) e o soltar chama [onUp]. Um único detector — nunca empilhado
 * sobre um clickable (lição do desfazer/refazer da 0.15.9).
 */
private fun Modifier.colorDrag(
    onPosition: (Offset, IntSize) -> Unit,
    onUp: () -> Unit
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onPosition(down.position, size)
        var done = false
        while (!done) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: break
            if (!change.pressed) {
                done = true
            } else {
                onPosition(change.position, size)
                change.consume()
            }
        }
        onUp()
    }
}
