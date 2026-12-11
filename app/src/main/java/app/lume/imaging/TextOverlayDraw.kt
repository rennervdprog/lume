package app.lume.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import app.lume.core.TextAlign
import app.lume.core.TextFont
import app.lume.core.TextOverlay
import app.lume.core.centeredBaselineOffset
import app.lume.core.curveArcGeometry
import app.lume.core.fitScale

/**
 * Texto na foto, na exportação (Fase 1, completo na 0.15.10):
 * desenha os [TextOverlay]s sobre o bitmap final com Canvas + o
 * Typeface da fonte escolhida. As frações são da foto final
 * (geometria já aplicada) — as mesmas da tela — então o que o
 * usuário vê é o que sai no arquivo. Sem texto, não faz nada.
 *
 * Uma camada, por cima da outra, na ordem da lista. Cada camada:
 * fundo em pílula (se ligado), contorno (se ligado) e
 * preenchimento — com negrito, espaçamento, alinhamento,
 * rotação, sombra e curva (texto sobre arco). A sombra é a da
 * Fase 1 quando a intensidade é 0,6.
 */
object TextOverlayDraw {

    fun draw(context: Context, bitmap: Bitmap, overlay: TextOverlay) {
        drawAll(context, bitmap, listOf(overlay))
    }

    fun drawAll(context: Context, bitmap: Bitmap, overlays: List<TextOverlay>) {
        val layers = overlays.filter { !it.isEmpty && it.visible && it.opacity > 0f }
        if (layers.isEmpty()) return
        val canvas = Canvas(bitmap)
        for (overlay in layers) {
            val typeface = resolveTypeface(context, overlay.font) ?: Typeface.DEFAULT
            drawOverlayOnCanvas(
                canvas, overlay, bitmap.width, bitmap.height, typeface
            )
        }
    }

    /**
     * Desenha UMA camada num Canvas Android de [photoWidthPx] ×
     * [photoHeightPx]. A tela usa a mesma função para as camadas
     * curvadas (via drawIntoCanvas) — o que a tela mostra é o que
     * a exportação desenha.
     */
    fun drawOverlayOnCanvas(
        canvas: Canvas,
        overlay: TextOverlay,
        photoWidthPx: Int,
        photoHeightPx: Int,
        typeface: Typeface
    ) {
        if (overlay.isEmpty || !overlay.visible || overlay.opacity <= 0f) return
        val baseSizePx = overlay.sizeFraction * photoWidthPx
        if (baseSizePx <= 0f) return
        val lines = overlay.displayText.split('\n').take(TextOverlay.MAX_LINES)
        if (lines.isEmpty()) return

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            isFakeBoldText = overlay.bold
            textSkewX = if (overlay.italic) -0.25f else 0f
            letterSpacing = overlay.letterSpacingEm
            textSize = baseSizePx
            textAlign = when (overlay.align) {
                TextAlign.LEFT -> Paint.Align.LEFT
                TextAlign.CENTER -> Paint.Align.CENTER
                TextAlign.RIGHT -> Paint.Align.RIGHT
            }
        }
        // Encolhe até a linha mais larga caber (mesma regra da tela).
        var widths = lines.map { fillPaint.measureText(it) }
        var maxWidth = widths.maxOrNull() ?: 0f
        val scale = fitScale(maxWidth, TextOverlay.MAX_WIDTH_FRACTION * photoWidthPx)
        if (scale < 1f) {
            fillPaint.textSize = baseSizePx * scale
            widths = lines.map { fillPaint.measureText(it) }
            maxWidth = widths.maxOrNull() ?: 0f
        }
        val fontSize = fillPaint.textSize
        val lineHeight = fontSize * 1.2f
        val blockHeight = lineHeight * lines.size
        val cx = overlay.centerX * photoWidthPx
        val cy = overlay.centerY * photoHeightPx
        val baselineOffset = centeredBaselineOffset(
            fillPaint.fontMetrics.ascent,
            fillPaint.fontMetrics.descent
        )

        // Opacidade da camada inteira (fundo, contorno, sombra e
        // preenchimento juntos), igual ao graphicsLayer da tela.
        val layerAlpha = (overlay.opacity.coerceIn(0f, 1f) * 255f).toInt()
        if (layerAlpha < 255) {
            canvas.saveLayerAlpha(
                RectF(0f, 0f, photoWidthPx.toFloat(), photoHeightPx.toFloat()),
                layerAlpha
            )
        }
        canvas.save()
        if (overlay.rotationDegrees != 0f) {
            canvas.rotate(overlay.rotationDegrees, cx, cy)
        }
        // Fundo em pílula: retângulo arredondado ao redor do bloco
        // inteiro (antes do texto, sem sombra).
        if (overlay.backgroundEnabled) {
            val padX = fontSize * 0.35f
            val padY = fontSize * 0.25f
            val radius = blockHeight / 2f + padY
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = overlay.backgroundColorArgb
            }
            canvas.drawRoundRect(
                RectF(
                    cx - maxWidth / 2f - padX,
                    cy - blockHeight / 2f - padY,
                    cx + maxWidth / 2f + padX,
                    cy + blockHeight / 2f + padY
                ),
                radius,
                radius,
                bgPaint
            )
        }
        // Sombra só no preenchimento (o contorno não leva sombra,
        // senão a borda escurece por dentro e por fora).
        if (overlay.shadowIntensity > 0f) {
            val k = overlay.shadowIntensity / TextOverlay.DEFAULT_SHADOW_INTENSITY
            fillPaint.setShadowLayer(
                fontSize * 0.08f * k,
                0f,
                fontSize * 0.04f * k,
                overlay.shadowColorArgb
            )
        } else {
            fillPaint.clearShadowLayer()
        }
        fillPaint.color = overlay.colorArgb
        val strokePaint = if (overlay.outlineWidthFraction > 0f) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                isFakeBoldText = overlay.bold
                textSkewX = if (overlay.italic) -0.25f else 0f
                letterSpacing = overlay.letterSpacingEm
                textSize = fontSize
                textAlign = fillPaint.textAlign
                style = Paint.Style.STROKE
                strokeWidth = fontSize * overlay.outlineWidthFraction
                strokeJoin = Paint.Join.ROUND
                color = overlay.outlineColorArgb
            }
        } else {
            null
        }
        for ((index, line) in lines.withIndex()) {
            val lineCenterY = cy + (index - (lines.size - 1) / 2f) * lineHeight
            val lineWidth = widths[index]
            val path = curvePath(cx, lineCenterY, lineWidth, overlay.curveArcDegrees)
            if (path != null) {
                strokePaint?.let {
                    canvas.drawTextOnPath(line, path, 0f, baselineOffset, it)
                }
                canvas.drawTextOnPath(line, path, 0f, baselineOffset, fillPaint)
            } else {
                val x = when (overlay.align) {
                    TextAlign.LEFT -> cx - maxWidth / 2f
                    TextAlign.CENTER -> cx
                    TextAlign.RIGHT -> cx + maxWidth / 2f
                }
                val baseline = lineCenterY + baselineOffset
                strokePaint?.let {
                    canvas.drawText(line, x, baseline, it)
                }
                canvas.drawText(line, x, baseline, fillPaint)
            }
        }
        canvas.restore()
        if (layerAlpha < 255) {
            canvas.restore()
        }
    }

    /**
     * O caminho do arco para um texto de [lineWidthPx] centrado em
     * ([centerXPx], [centerYPx]). Null quando o arco é reto
     * (a linha sai reta). A matemática pura está em
     * [curveArcGeometry]; aqui só vira um Path Android.
     */
    fun curvePath(
        centerXPx: Float,
        centerYPx: Float,
        lineWidthPx: Float,
        sweepDegrees: Float
    ): Path? {
        val arc = curveArcGeometry(lineWidthPx, sweepDegrees) ?: return null
        val halfWidth = lineWidthPx / 2f
        val path = Path()
        if (arc.archUp) {
            // Círculo com o centro ABAIXO do texto: o topo do arco
            // passa pelo ponto médio, as pontas caem a sagitta.
            path.moveTo(centerXPx - halfWidth, centerYPx + arc.sagittaPx)
            path.arcTo(
                RectF(
                    centerXPx - arc.radiusPx,
                    centerYPx,
                    centerXPx + arc.radiusPx,
                    centerYPx + 2f * arc.radiusPx
                ),
                arc.startAngleDegrees,
                arc.sweepDegrees
            )
        } else {
            // Círculo com o centro ACIMA: o fundo do arco passa
            // pelo ponto médio, as pontas sobem a sagitta.
            path.moveTo(centerXPx - halfWidth, centerYPx - arc.sagittaPx)
            path.arcTo(
                RectF(
                    centerXPx - arc.radiusPx,
                    centerYPx - 2f * arc.radiusPx,
                    centerXPx + arc.radiusPx,
                    centerYPx
                ),
                arc.startAngleDegrees,
                arc.sweepDegrees
            )
        }
        return path
    }

    /**
     * O Typeface da fonte embutida em res/font. Null quando o
     * recurso não existe (nunca deveria acontecer — as 11 fontes
     * são embutidas no APK); o chamador cai para o DEFAULT.
     * Fonte variável (Playfair, Dancing, Roboto Condensed,
     * Manrope, Oswald, Montserrat, Caveat) rende a instância
     * padrão em API < 26; no resto, a instância padrão também —
     * sem variação de peso.
     */
    fun resolveTypeface(context: Context, font: TextFont): Typeface? {
        return try {
            ResourcesCompat.getFont(context, font.fontRes)
        } catch (e: Exception) {
            null
        }
    }
}
