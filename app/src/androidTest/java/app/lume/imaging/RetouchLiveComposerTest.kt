package app.lume.imaging

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.lume.core.BackgroundKind
import app.lume.core.BackgroundRemoval
import app.lume.core.BackgroundRetouchMath
import app.lume.core.RetouchMode
import app.lume.core.RetouchPoint
import app.lume.core.RetouchStroke
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pincel ao vivo do Retocar recorte (13/12): compor só a região
 * suja do traço tem que dar pixel a pixel o mesmo resultado que
 * a composição completa oficial — senão o que se vê arrastando
 * mudaria ao soltar/confirmar. Simula o arrasto: traço ganhando
 * pontos, cada passo publicado pela região suja e conferido
 * contra o render completo daquele estado intermediário.
 */
@RunWith(AndroidJUnit4::class)
class RetouchLiveComposerTest {

    private fun sourceBitmap(width: Int, height: Int): Bitmap {
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val r = (x * 255 / width).coerceIn(0, 255)
            val g = (y * 255 / height).coerceIn(0, 255)
            val b = ((x + y) * 255 / (width + height))
                .coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(
            pixels, width, height, Bitmap.Config.ARGB_8888
        )
    }

    private fun pixelsOf(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(
            pixels, 0, bitmap.width, 0, 0,
            bitmap.width, bitmap.height
        )
        return pixels
    }

    @Test
    fun regiaoSuja_identicaAComposicaoCompletaDuranteArrasto() {
        val width = 320
        val height = 240
        val maskWidth = 160
        val maskHeight = 120
        val source = sourceBitmap(width, height)
        // Máscara com degrau suave, como a confiança do ML Kit.
        val baseAlpha = FloatArray(maskWidth * maskHeight) { index ->
            val x = index % maskWidth
            ((x - 30) / 40f).coerceIn(0f, 1f)
        }
        for (kind in listOf(
            BackgroundKind.TRANSPARENT,
            BackgroundKind.WHITE,
            BackgroundKind.COLOR,
            BackgroundKind.BLUR
        )) {
            val settings = BackgroundRemoval(
                applied = true,
                kind = kind,
                feather = 60f
            )
            val composer = RetouchLiveComposer(source, settings)
            val liveAlpha = baseAlpha.copyOf()
            composer.composeFull(
                AlphaMask(maskWidth, maskHeight, liveAlpha)
            )
            // Arrasto de apagar ganhando pontos, um passo por vez.
            val points = listOf(
                RetouchPoint(0.3f, 0.3f),
                RetouchPoint(0.45f, 0.4f),
                RetouchPoint(0.6f, 0.55f),
                RetouchPoint(0.75f, 0.7f)
            )
            var applied = emptyList<RetouchStroke>()
            for (count in 1..points.size) {
                val stroke = RetouchStroke(
                    mode = RetouchMode.ERASE,
                    radiusFraction = 0.06f,
                    points = points.subList(0, count)
                )
                val next = listOf(stroke)
                val extension = BackgroundRetouchMath.extensionOf(
                    applied, next
                )!!
                BackgroundRetouchMath.stampStrokeFrom(
                    liveAlpha, maskWidth, maskHeight,
                    extension.stroke,
                    target = 0f,
                    fromPoint = extension.fromPoint
                )
                val radiusPx = BackgroundRetouchMath.brushRadiusPx(
                    stroke, maskWidth, maskHeight
                )
                var left = maskWidth
                var top = maskHeight
                var right = 0
                var bottom = 0
                for (point in extension.dirtyPoints) {
                    val cx = point.x * (maskWidth - 1)
                    val cy = point.y * (maskHeight - 1)
                    left = minOf(left, (cx - radiusPx).toInt())
                    top = minOf(top, (cy - radiusPx).toInt())
                    right = maxOf(right, (cx + radiusPx).toInt() + 1)
                    bottom = maxOf(
                        bottom, (cy + radiusPx).toInt() + 1
                    )
                }
                val mask = AlphaMask(
                    maskWidth, maskHeight, liveAlpha
                )
                val live = composer.composeDirty(
                    mask, PixelRect(left, top, right, bottom)
                )
                val expected = BackgroundComposer.compose(
                    source, mask, settings, checkerboard = true
                )
                val livePixels = pixelsOf(live)
                val expectedPixels = pixelsOf(expected)
                for (index in expectedPixels.indices) {
                    assertEquals(
                        "kind=$kind passo=$count pixel=$index",
                        expectedPixels[index], livePixels[index]
                    )
                }
                applied = next
            }
        }
    }
}
