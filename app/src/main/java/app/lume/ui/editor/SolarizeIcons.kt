package app.lume.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Vetores próprios do Solarize (0.15.3): trilho do editor (5),
 * Ajustar (23) e o brilho Pro (1), desenhados no mesmo traço do
 * dock — linha 2, cantos redondos, uma cor só.
 *
 * A cor embutida é preta de propósito: o [androidx.compose.material3.Icon]
 * aplica o tint por cima (laranja selecionado / cinza fora), igual ao
 * mecanismo que já existia no trilho. O sol dividido em cores fica
 * só nos 3 ícones do dock (vetores XML com cores fixas). Os ícones
 * do redesenho (fim do arquivo) recebem a cor pronta, sem tint.
 *
 * Gerado por ~/workspace/solarize-icon/gerar_solarize_icons.py a
 * partir dos SVGs do preview — não editar à mão, regerar.
 */
object SolarizeIcons {

    val Crop: ImageVector by lazy {
        ImageVector.Builder("Crop", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M4 9 V6 a2 2 0 0 1 2-2 H9").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M15 4 H18 a2 2 0 0 1 2 2 V9").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M20 15 V18 a2 2 0 0 1-2 2 H15").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M9 20 H6 a2 2 0 0 1-2-2 V15").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.2,12 a1.8,1.8 0 1,0 3.6,0 a1.8,1.8 0 1,0 -3.6,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Filter: ImageVector by lazy {
        ImageVector.Builder("Filter", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M7 3.5 H17 a3 3 0 0 1 3 3 V8").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M7 8 H14 a3 3 0 0 1 3 3 V18 a3 3 0 0 1-3 3 H7 a3 3 0 0 1-3-3 V11 a3 3 0 0 1 3-3 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M8.5,14.5 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .addPath(
                pathData = PathParser().parsePathString("M6.5 18.5 L9.5 15.8 L12 18 L14 16.2 L15.5 18.5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Adjust: ImageVector by lazy {
        ImageVector.Builder("Adjust", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M4 7 H20 M4 12 H20 M4 17 H20").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M6.8,7 a2.2,2.2 0 1,0 4.4,0 a2.2,2.2 0 1,0 -4.4,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M12.8,12 a2.2,2.2 0 1,0 4.4,0 a2.2,2.2 0 1,0 -4.4,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M4.8,17 a2.2,2.2 0 1,0 4.4,0 a2.2,2.2 0 1,0 -4.4,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M14,12 a1,1 0 1,0 2,0 a1,1 0 1,0 -2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Text: ImageVector by lazy {
        ImageVector.Builder("Text", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M5 6 H19 M12 6 V18 M8.5 21 H15.5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Blend: ImageVector by lazy {
        ImageVector.Builder("Blend", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M4,12 a5.5,5.5 0 1,0 11,0 a5.5,5.5 0 1,0 -11,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M9,12 a5.5,5.5 0 1,0 11,0 a5.5,5.5 0 1,0 -11,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.4,12 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val History: ImageVector by lazy {
        ImageVector.Builder("History", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M4.5,12.5 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M12 8.5 V12.5 L15 14").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M5.5 8.5 A7.5 7.5 0 0 1 9.5 5.7").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M9.8 3.2 L7.4 5.6 L10.2 6.6 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Exposure: ImageVector by lazy {
        ImageVector.Builder("Exposure", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M8,12 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.5,12 a1.5,1.5 0 1,0 3,0 a1.5,1.5 0 1,0 -3,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .addPath(
                pathData = PathParser().parsePathString("M12 3.5 V5.5 M12 18.5 V20.5 M3.5 12 H5.5 M18.5 12 H20.5 M6 6 L7.4 7.4 M18 6 L16.6 7.4 M6 18 L7.4 16.6 M18 18 L16.6 16.6").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Contrast: ImageVector by lazy {
        ImageVector.Builder("Contrast", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M3.5,12 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M12 3.5 A8.5 8.5 0 0 0 12 20.5 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Highlights: ImageVector by lazy {
        ImageVector.Builder("Highlights", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M8,14.5 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M12 4 V8 M9.5 6.5 L12 4 L14.5 6.5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M4.5 14.5 H6.5 M17.5 14.5 H19.5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Shadows: ImageVector by lazy {
        ImageVector.Builder("Shadows", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M8,9.5 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M12 16 V20 M9.5 17.5 L12 20 L14.5 17.5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M4.5 9.5 H6.5 M17.5 9.5 H19.5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Whites: ImageVector by lazy {
        ImageVector.Builder("Whites", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M6 4 H18 a2 2 0 0 1 2 2 V18 a2 2 0 0 1-2 2 H6 a2 2 0 0 1-2-2 V6 a2 2 0 0 1 2-2 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M12 4 H18 a2 2 0 0 1 2 2 V12 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Blacks: ImageVector by lazy {
        ImageVector.Builder("Blacks", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M6 4 H18 a2 2 0 0 1 2 2 V18 a2 2 0 0 1-2 2 H6 a2 2 0 0 1-2-2 V6 a2 2 0 0 1 2-2 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M12 20 H6 a2 2 0 0 1-2-2 V12 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Temperature: ImageVector by lazy {
        ImageVector.Builder("Temperature", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M12 4 a1.5 1.5 0 0 1 1.5 1.5 V14 a3.5 3.5 0 1 1-3 0 V5.5 A1.5 1.5 0 0 1 12 4 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.4,17 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .addPath(
                pathData = PathParser().parsePathString("M12 8 V11").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Tint: ImageVector by lazy {
        ImageVector.Builder("Tint", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M12 3.5 C12 3.5 6 10 6 14 a6 6 0 0 0 12 0 C18 10 12 3.5 12 3.5 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.2,14 a1.8,1.8 0 1,0 3.6,0 a1.8,1.8 0 1,0 -3.6,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Vibrance: ImageVector by lazy {
        ImageVector.Builder("Vibrance", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M12 4 C12 4 6.5 10 6.5 13.5 a5.5 5.5 0 0 0 11 0 C17.5 10 12 4 12 4 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M18.5 3.5 L19.2 5.8 L21.5 6.5 L19.2 7.2 L18.5 9.5 L17.8 7.2 L15.5 6.5 L17.8 5.8 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Saturation: ImageVector by lazy {
        ImageVector.Builder("Saturation", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M3.5,12 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M8,12 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Clarity: ImageVector by lazy {
        ImageVector.Builder("Clarity", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M3.5,12 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M7.5,12 a4.5,4.5 0 1,0 9,0 a4.5,4.5 0 1,0 -9,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.4,12 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Vignette: ImageVector by lazy {
        ImageVector.Builder("Vignette", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M6.5,4 H17.5 A3.5,3.5 0 0 1 21,7.5 V16.5 A3.5,3.5 0 0 1 17.5,20 H6.5 A3.5,3.5 0 0 1 3,16.5 V7.5 A3.5,3.5 0 0 1 6.5,4 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M9.5,8 H14.5 A2,2 0 0 1 16.5,10 V14 A2,2 0 0 1 14.5,16 H9.5 A2,2 0 0 1 7.5,14 V10 A2,2 0 0 1 9.5,8 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.5,12 a1.5,1.5 0 1,0 3,0 a1.5,1.5 0 1,0 -3,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Fade: ImageVector by lazy {
        ImageVector.Builder("Fade", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M5.5,6 H18.5 A2,2 0 0 1 20.5,8 V16 A2,2 0 0 1 18.5,18 H5.5 A2,2 0 0 1 3.5,16 V8 A2,2 0 0 1 5.5,6 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M6.5 10 H17.5 M8.5 12.5 H17.5 M10.5 15 H17.5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Hsl: ImageVector by lazy {
        ImageVector.Builder("Hsl", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M3.5,12 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.4,4.2 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .addPath(
                pathData = PathParser().parsePathString("M17.2,16 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .addPath(
                pathData = PathParser().parsePathString("M3.6,16 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Curve: ImageVector by lazy {
        ImageVector.Builder("Curve", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M4 12 H20 M12 4 V20").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M5 19 C9 19 9 12 12 12 C15 12 15 5 19 5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.4,12 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Levels: ImageVector by lazy {
        ImageVector.Builder("Levels", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M6 16 V10 M12 16 V6 M18 16 V12 M4 18.5 H20").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Balance: ImageVector by lazy {
        ImageVector.Builder("Balance", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M12 5 V19 M5 8 H19 M8 19 H16").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M5 8 L2.5 13 H7.5 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M19 8 L16.5 13 H21.5 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Rgb: ImageVector by lazy {
        ImageVector.Builder("Rgb", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M5,10 a4.5,4.5 0 1,0 9,0 a4.5,4.5 0 1,0 -9,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10,10 a4.5,4.5 0 1,0 9,0 a4.5,4.5 0 1,0 -9,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M7.5,15 a4.5,4.5 0 1,0 9,0 a4.5,4.5 0 1,0 -9,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Haze: ImageVector by lazy {
        ImageVector.Builder("Haze", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M7 18 a3.5 3.5 0 0 1 -0.5-7 A5 5 0 0 1 16 9.5 A3.5 3.5 0 0 1 17 18 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.5,5.5 a1.5,1.5 0 1,0 3,0 a1.5,1.5 0 1,0 -3,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Gamma: ImageVector by lazy {
        ImageVector.Builder("Gamma", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M5 19 Q12 19 12 12 Q12 5 19 5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M10.4,12 a1.6,1.6 0 1,0 3.2,0 a1.6,1.6 0 1,0 -3.2,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val HueShift: ImageVector by lazy {
        ImageVector.Builder("HueShift", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M20 12 a8 8 0 1 1 -2.3 -5.6").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M17.7 3.2 L18.6 6.8 L15.1 6 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .addPath(
                pathData = PathParser().parsePathString("M10,12 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }
    val Blur: ImageVector by lazy {
        ImageVector.Builder("Blur", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M7,12 a5,5 0 1,0 10,0 a5,5 0 1,0 -10,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M20.5,12 A8.5,8.5 0 0 1 19.3612,16.25 M18.0104,18.0104 A8.5,8.5 0 0 1 14.2,20.2104 M12,20.5 A8.5,8.5 0 0 1 7.75,19.3612 M5.98959,18.0104 A8.5,8.5 0 0 1 3.78963,14.2 M3.5,12 A8.5,8.5 0 0 1 4.63878,7.75 M5.98959,5.98959 A8.5,8.5 0 0 1 9.80004,3.78963 M12,3.5 A8.5,8.5 0 0 1 16.25,4.63878 M18.0104,5.98959 A8.5,8.5 0 0 1 20.2104,9.80004").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val Smooth: ImageVector by lazy {
        ImageVector.Builder("Smooth", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M3.5,12 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .addPath(
                pathData = PathParser().parsePathString("M8.2,10.5 a1.3,1.3 0 1,0 2.6,0 a1.3,1.3 0 1,0 -2.6,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .addPath(
                pathData = PathParser().parsePathString("M13.2,10.5 a1.3,1.3 0 1,0 2.6,0 a1.3,1.3 0 1,0 -2.6,0 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .addPath(
                pathData = PathParser().parsePathString("M9 14.5 Q12 17 15 14.5").toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
    val ProSparkle: ImageVector by lazy {
        ImageVector.Builder("ProSparkle", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = PathParser().parsePathString("M12,2 Q13.8,10.2 22,12 Q13.8,13.8 12,22 Q10.2,13.8 2,12 Q10.2,10.2 12,2 Z").toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
    }

    // ---------------------------------------------------------------
    // Ícones do redesenho (preview aprovado em 11/12): trilho
    // principal (6) + sub-aba do Editar (5), desenhados no mesmo
    // invólucro — viewBox 24, traço 1.7, pontas e junções
    // redondas, detalhe cheio na mesma cor.
    //
    // Diferente dos vetores acima (preto + tint do Icon), estes
    // recebem a cor pronta: o tint do Material achataria o
    // recorte dos botões do Editar (fill da cor do fundo do
    // trilho) e a opacidade da Mistura/Cor. Quem usa passa a cor
    // animada do item e a cor real da superfície em [background]
    // — nenhum hex mora aqui, as cores vêm do tema.
    // ---------------------------------------------------------------

    private fun redesenhoIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .apply(block)
            .build()

    private fun ImageVector.Builder.traco(d: String, color: Color) {
        addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            stroke = SolidColor(color),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }

    private fun ImageVector.Builder.cheio(
        d: String,
        color: Color,
        alpha: Float = 1f
    ) {
        addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            fill = SolidColor(color),
            fillAlpha = alpha
        )
    }

    /** Botão do Editar: círculo com fill do fundo e traço na cor. */
    private fun ImageVector.Builder.botao(
        d: String,
        color: Color,
        background: Color
    ) {
        addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            fill = SolidColor(background),
            stroke = SolidColor(color),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }

    /** Predefinições: duas fotos empilhadas com montanha e sol. */
    fun presets(color: Color, background: Color): ImageVector =
        redesenhoIcon("Presets") {
            traco("M8.5 4.5h9A2.5 2.5 0 0 1 20 7v9.5", color)
            traco(
                "M6.5 8H14A2.5 2.5 0 0 1 16.5 10.5V18" +
                    "A2.5 2.5 0 0 1 14 20.5H6.5A2.5 2.5 0 0 1 4 18" +
                    "V10.5A2.5 2.5 0 0 1 6.5 8Z",
                color
            )
            cheio("M7.05,12 a1.15,1.15 0 1,0 2.3,0 a1.15,1.15 0 1,0 -2.3,0 Z", color)
            traco("M5.5 18.2l3.4-3.2 2.6 2.3 2.2-1.9 1.8 1.6", color)
        }

    /** Cortar: os dois esquadros do corte com o ponto de origem. */
    fun crop(color: Color, background: Color): ImageVector =
        redesenhoIcon("CropTool") {
            traco("M6.5 3v13.5A2.5 2.5 0 0 0 9 19h12", color)
            traco("M17.5 21V7.5A2.5 2.5 0 0 0 15 5H3", color)
            cheio("M5.35,5 a1.15,1.15 0 1,0 2.3,0 a1.15,1.15 0 1,0 -2.3,0 Z", color)
        }

    /** Editar: três sliders verticais com botões vazados. */
    fun edit(color: Color, background: Color): ImageVector =
        redesenhoIcon("Edit") {
            traco("M7 4v16M12 4v16M17 4v16", color)
            botao("M4.7,14.5 a2.3,2.3 0 1,0 4.6,0 a2.3,2.3 0 1,0 -4.6,0 Z", color, background)
            botao("M9.7,8.5 a2.3,2.3 0 1,0 4.6,0 a2.3,2.3 0 1,0 -4.6,0 Z", color, background)
            botao("M14.7,16.5 a2.3,2.3 0 1,0 4.6,0 a2.3,2.3 0 1,0 -4.6,0 Z", color, background)
            cheio("M11.05,8.5 a0.95,0.95 0 1,0 1.9,0 a0.95,0.95 0 1,0 -1.9,0 Z", color)
        }

    /** Texto: o T com linha de base e ponto final. */
    fun text(color: Color, background: Color): ImageVector =
        redesenhoIcon("TextTool") {
            traco("M5 5.5h14", color)
            traco("M12 5.5v12", color)
            traco("M9 17.5h6", color)
            traco("M8.5 21h6.2", color)
            cheio("M16.7,21 a1.1,1.1 0 1,0 2.2,0 a1.1,1.1 0 1,0 -2.2,0 Z", color)
        }

    /** Mistura: dois círculos com a lente cheia no meio. */
    fun blend(color: Color, background: Color): ImageVector =
        redesenhoIcon("BlendTool") {
            traco("M3.1,12 a6.2,6.2 0 1,0 12.4,0 a6.2,6.2 0 1,0 -12.4,0 Z", color)
            traco("M8.5,12 a6.2,6.2 0 1,0 12.4,0 a6.2,6.2 0 1,0 -12.4,0 Z", color)
            cheio(
                "M12 6.6a6.2 6.2 0 0 1 0 10.8 6.2 6.2 0 0 1 0-10.8z",
                color,
                alpha = 0.85f
            )
        }

    /** Histórico: seta circular com relógio. */
    fun history(color: Color, background: Color): ImageVector =
        redesenhoIcon("HistoryTool") {
            traco("M4.8 8.6A8 8 0 1 1 4 13.5", color)
            traco("M4.2 4.2v4.6h4.6", color)
            traco("M12 8v4.4l3 1.9", color)
            cheio("M11,12 a1,1 0 1,0 2,0 a1,1 0 1,0 -2,0 Z", color)
        }

    /** Automático: varinha com estrela e faíscas. */
    fun auto(color: Color, background: Color): ImageVector =
        redesenhoIcon("Auto") {
            traco("M4.5 19.5L13 11", color)
            traco("M15.5 3.2l1.1 3 3 1.1-3 1.1-1.1 3-1.1-3-3-1.1 3-1.1z", color)
            cheio("M18.55,14.6 a1.05,1.05 0 1,0 2.1,0 a1.05,1.05 0 1,0 -2.1,0 Z", color)
            cheio("M8.75,5.2 a1.05,1.05 0 1,0 2.1,0 a1.05,1.05 0 1,0 -2.1,0 Z", color)
        }

    /** Luz: sol nascendo no horizonte. */
    fun light(color: Color, background: Color): ImageVector =
        redesenhoIcon("Light") {
            traco("M6.2 16.5a5.8 5.8 0 0 1 11.6 0", color)
            traco("M3 16.5h18", color)
            traco("M12 4.2v2.3M5.4 6.9l1.6 1.6M18.6 6.9L17 8.5", color)
            traco("M7.5 20.3h9", color)
            cheio("M10.95,13.6 a1.05,1.05 0 1,0 2.1,0 a1.05,1.05 0 1,0 -2.1,0 Z", color)
        }

    /** Cor: roda de cores com um setor cheio. */
    fun colorWheel(color: Color, background: Color): ImageVector =
        redesenhoIcon("ColorWheel") {
            traco("M3.6,12 a8.4,8.4 0 1,0 16.8,0 a8.4,8.4 0 1,0 -16.8,0 Z", color)
            traco("M9.1,12 a2.9,2.9 0 1,0 5.8,0 a2.9,2.9 0 1,0 -5.8,0 Z", color)
            traco("M12 3.6v5.5M19.3 16.2l-4.8-2.7M4.7 16.2l4.8-2.7", color)
            cheio(
                "M12 3.6A8.4 8.4 0 0 1 19.3 16.2L14.5 13.5" +
                    "A2.9 2.9 0 0 0 12 9.1z",
                color,
                alpha = 0.8f
            )
        }

    /** Efeitos: prisma dispersando a luz. */
    fun effects(color: Color, background: Color): ImageVector =
        redesenhoIcon("Effects") {
            traco("M11 4.2L18.5 19h-15z", color)
            traco("M2.5 10.5h5.2", color)
            traco("M15.8 11.5l5-1.6M16.6 14.8l4.6.4", color)
            cheio("M9.95,14.6 a1.05,1.05 0 1,0 2.1,0 a1.05,1.05 0 1,0 -2.1,0 Z", color)
        }

    /** Detalhe: lupa com aresta viva dentro. */
    fun detail(color: Color, background: Color): ImageVector =
        redesenhoIcon("Detail") {
            traco("M4,10.4 a6.4,6.4 0 1,0 12.8,0 a6.4,6.4 0 1,0 -12.8,0 Z", color)
            traco("M15.2 15.2L20.6 20.6", color)
            traco("M6.2 13.2l2.9-4.4 1.9 2.7 2.4-3.3", color)
            cheio("M12.35,6.4 a1.05,1.05 0 1,0 2.1,0 a1.05,1.05 0 1,0 -2.1,0 Z", color)
        }
}
