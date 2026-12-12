package app.lume.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Tema escuro do redesenho (preview aprovado em 11/12): um único
 * destaque laranja vivo (#FF6A1A) sobre fundos neutros quase
 * pretos em escada — sem azul de interface, sem âmbar/amarelo.
 * O item selecionado do trilho é ícone + rótulo + barrinha
 * laranja, sem pílula atrás.
 *
 * A UI usa SEMPRE os papéis do [MaterialTheme.colorScheme] e da
 * [MaterialTheme.typography] — nunca hex solto em tela. Os poucos
 * tons do preview sem papel M3 equivalente vivem em
 * [SolarizeColors], aqui no tema.
 */

// Destaque único. Vive só aqui; telas usam colorScheme.primary
// (tertiary acompanha o mesmo laranja: FAB, selo Pro e chips
// selecionados já liam o papel tertiary como "laranja da marca").
private val AccentOrange = Color(0xFFFF6A1A)
private val OnAccentOrange = Color(0xFF1A0D04)

// Escada de fundos do preview: geral < editor/trilho < sub-aba <
// cartão < superfície elevada. A área da foto é preto puro.
private val BackgroundDark = Color(0xFF0B0B0D)
private val SurfaceDark = Color(0xFF101013)
private val SubTabDark = Color(0xFF131316)
private val CardDark = Color(0xFF141417)
private val ElevatedDark = Color(0xFF1B1B1F)
private val PhotoDark = Color(0xFF000000)

private val OnSurface = Color(0xFFF4F4F6)
private val OnSurfaceVariant = Color(0xFF9A9AA3)
private val Outline = Color(0xFF26262C)

/**
 * Tons do preview sem papel M3 direto. Só o tema define hex; as
 * telas leem daqui (nunca hex solto).
 */
object SolarizeColors {
    /** Laranja claro: texto pequeno sobre escuro (nome do preset
     * selecionado, selos) — o #FF6A1A puro fica para ícone,
     * barrinha, borda e títulos curtos. */
    val accentInk = Color(0xFFFFB287)

    /** Ícone/rótulo inativo do trilho e da sub-aba. */
    val railInactive = Color(0xFF8B8B94)

    /** Rótulo de ajuste/histórico no painel. */
    val adjustLabel = Color(0xFFD8D8DE)

    /** Texto terciário/apagado. */
    val textTertiary = Color(0xFF62626B)

    /** Trilho do slider (anel + valor flutuante, 11/12): fundo
     * da linha de 3dp, sem preenchimento colorido por cima. */
    val sliderTrack = Color(0xFF33333B)

    /** Preenchimento do slider: do zero (bipolar) ou da esquerda
     * (unipolar) até o anel. Nos ajustes com degradê não há
     * preenchimento — o degradê fica inteiro visível. */
    val sliderFill = Color(0xFF8B8B95)

    /** Borda do anel do slider em repouso (arrastando, laranja). */
    val sliderRing = Color(0xFFF2F2F5)

    /** Miolo sólido do anel do slider. */
    val sliderRingCore = Color(0xFF131316)

    /** Marca do zero do slider bipolar em repouso (no zero
     * durante o arraste, laranja e mais alta). */
    val sliderZeroMark = Color(0xFF5A5A64)

    /** Valor do cabeçalho do slider quando difere do default. */
    val sliderValueChanged = Color(0xFFFF8A4D)

    /** Texto da bolha de valor flutuante (bolha branca). */
    val sliderBubbleText = Color(0xFF111114)

    // Degradês dos ajustes de cor (dado do ajuste, não marca):
    // a linha inteira, sempre visível, sem preenchimento.
    val temperatureGradient = listOf(
        Color(0xFF3F7DFF), Color(0xFFCFD4DD), Color(0xFFFF7A1A)
    )
    val tintGradient = listOf(
        Color(0xFF2FBF71), Color(0xFFCFD4DD), Color(0xFFE04FD0)
    )
    val saturationGradient = listOf(
        Color(0xFF55555F), Color(0xFFFF6A1A)
    )
}

private val LumeColorScheme = darkColorScheme(
    primary = AccentOrange,
    onPrimary = OnAccentOrange,
    // Cartão de destaque (plano selecionado, aviso): superfície
    // elevada com texto no laranja claro, sem fundo laranja.
    primaryContainer = ElevatedDark,
    onPrimaryContainer = SolarizeColors.accentInk,
    secondary = OnSurfaceVariant,
    onSecondary = SurfaceDark,
    // Chip selecionado (padrão M3 lê secondaryContainer): fundo e
    // borda no laranja, texto escuro sobre ele — nunca branco.
    secondaryContainer = AccentOrange,
    onSecondaryContainer = OnAccentOrange,
    tertiary = AccentOrange,
    onTertiary = OnAccentOrange,
    tertiaryContainer = ElevatedDark,
    onTertiaryContainer = SolarizeColors.accentInk,
    background = BackgroundDark,
    onBackground = OnSurface,
    surface = SurfaceDark,
    onSurface = OnSurface,
    surfaceVariant = ElevatedDark,
    onSurfaceVariant = OnSurfaceVariant,
    surfaceDim = BackgroundDark,
    surfaceBright = ElevatedDark,
    // Sem véu de elevação colorido: a escada de fundos já separa
    // as superfícies (o tint padrão tingiria de laranja).
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = PhotoDark,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SubTabDark,
    surfaceContainerHigh = CardDark,
    surfaceContainerHighest = ElevatedDark,
    outline = Outline,
    outlineVariant = Outline,
    inverseSurface = OnSurface,
    inverseOnSurface = SurfaceDark,
    inversePrimary = AccentOrange,
    scrim = PhotoDark,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LumeShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

/**
 * Escala de espaçamento fixa (DESIGN_GUIDE): 4/8/12/16/24/32.
 * Nunca valores aleatórios.
 */
object LumeSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

@Composable
fun LumeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LumeColorScheme,
        typography = Typography(),
        shapes = LumeShapes,
        content = content
    )
}
