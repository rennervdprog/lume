package app.lume.ui.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Movimento do redesenho (preview aprovado em 11/12): um easing
 * só para tudo — cubic-bezier(.22, 1, .36, 1) — e 480ms como
 * duração base (altura do painel/sub-aba, barrinha do item
 * selecionado). Nada pula seco: a altura do contêiner anima e a
 * foto, que ocupa o resto do espaço, encolhe/cresce junto quadro
 * a quadro.
 */
internal val SolarizeEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Duração base do redesenho: altura de painel/sub-aba e barrinha. */
internal const val SOLARIZE_MOTION_MS = 480

/**
 * Entrada em cascata de um item (sub-aba, linha de ajuste): sobe
 * [riseDp] com fade, depois de [delayMs]. Só graphicsLayer — o
 * layout (e a semântica) nunca muda, então toque e testes não
 * dependem da animação. Roda uma vez por composição; trocar
 * [key] (ex.: grupo do Editar) refaz a cascata. Na saída não há
 * cascata: quem fecha é a altura do contêiner.
 */
@Composable
internal fun Modifier.cascadeIn(
    delayMs: Int,
    riseDp: Float = 12f,
    fadeMs: Int = 340,
    moveMs: Int = 420,
    key: Any? = Unit
): Modifier {
    val alpha = remember { Animatable(0f) }
    val rise = remember { Animatable(riseDp) }
    LaunchedEffect(key) {
        alpha.snapTo(0f)
        rise.snapTo(riseDp)
        delay(delayMs.toLong())
        launch {
            alpha.animateTo(1f, tween(fadeMs, easing = SolarizeEasing))
        }
        rise.animateTo(0f, tween(moveMs, easing = SolarizeEasing))
    }
    val density = LocalDensity.current
    return graphicsLayer {
        this.alpha = alpha.value
        translationY = with(density) { rise.value.dp.toPx() }
    }
}
