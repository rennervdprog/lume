package app.lume.core

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Retoque do recorte (borracha, receita v7): os traços que o
 * usuário pintou sobre a máscara do Remover fundo. Vivem dentro
 * de [BackgroundRemoval] — ou seja, na receita — então rascunho,
 * desfazer/refazer, Histórico e exportação herdam sem código
 * novo, igual à escolha do fundo.
 *
 * Coordenadas: normalizadas 0..1 da FOTO ORIGINAL (antes de
 * corte/giro/endireitar), o mesmo espaço onde a máscara do ML Kit
 * nasce. É isso que faz o traço acompanhar a geometria junto com
 * a máscara: a tela converte o toque (foto exibida, já cortada/
 * girada) para este espaço com [RetouchGeometry], e a composição
 * aplica os traços na máscara crua ANTES da geometria e do
 * Suavizar borda — mesma ordem no preview e na exportação.
 *
 * O raio é fração do lado maior da foto: o mesmo traço tem o
 * mesmo tamanho relativo na máscara de trabalho (1024px) e na
 * exportação em resolução total.
 */
enum class RetouchMode {
    /** Borracha: apaga da máscara (alfa → 0). */
    ERASE,

    /** Traz de volta o que o recorte ou a borracha apagou (alfa → 1). */
    RESTORE,

    /**
     * Tocar apaga a região conectada de cor parecida com a do
     * ponto tocado (só dentro do recorte atual). O traço guarda
     * um único ponto (a semente) + a tolerância, e a região é
     * recalculada ao reaplicar — determinístico, porque a cor vem
     * da foto original, não da receita de cor.
     */
    SIMILAR_COLOR
}

@Serializable
data class RetouchPoint(
    val x: Float = 0f,
    val y: Float = 0f
) {
    fun clamped(): RetouchPoint = RetouchPoint(
        x = x.coerceIn(0f, 1f),
        y = y.coerceIn(0f, 1f)
    )
}

@Serializable
data class RetouchStroke(
    val mode: RetouchMode = RetouchMode.ERASE,
    /** Raio do pincel, fração do lado maior da foto. */
    val radiusFraction: Float = DEFAULT_RADIUS_FRACTION,
    /** Tolerância do Cor parecida, 0..100. */
    val tolerance: Float = DEFAULT_TOLERANCE,
    val points: List<RetouchPoint> = emptyList()
) {
    fun clamped(): RetouchStroke = copy(
        radiusFraction = radiusFraction.coerceIn(
            MIN_RADIUS_FRACTION, MAX_RADIUS_FRACTION
        ),
        tolerance = tolerance.coerceIn(0f, 100f),
        points = points.take(MAX_POINTS_PER_STROKE).map { it.clamped() }
    )

    companion object {
        const val DEFAULT_RADIUS_FRACTION: Float = 0.035f
        const val MIN_RADIUS_FRACTION: Float = 0.004f
        const val MAX_RADIUS_FRACTION: Float = 0.25f
        const val DEFAULT_TOLERANCE: Float = 25f
        const val MAX_POINTS_PER_STROKE: Int = 2000
        const val MAX_STROKES: Int = 300
    }
}

/**
 * Aplicação dos traços sobre a máscara (puro, testável em JVM).
 * Roda na resolução da máscara de trabalho no preview e na
 * mesma máscara na exportação — o arquivo sai igual à tela.
 */
object BackgroundRetouchMath {

    /**
     * Devolve uma cópia de [alpha] com [strokes] aplicados em
     * ordem. [sourcePixels] são os pixels ARGB da foto ORIGINAL
     * já reduzidos ao tamanho da máscara (só o Cor parecida usa;
     * sem eles, traços de cor são ignorados em vez de chutar).
     */
    fun applyStrokes(
        alpha: FloatArray,
        width: Int,
        height: Int,
        strokes: List<RetouchStroke>,
        sourcePixels: IntArray?
    ): FloatArray {
        val total = width * height
        if (total <= 0 || alpha.size < total || strokes.isEmpty()) {
            return alpha.copyOf()
        }
        val result = alpha.copyOf(total)
        for (stroke in strokes) {
            when (stroke.mode) {
                RetouchMode.ERASE -> stampStroke(
                    result, width, height, stroke, target = 0f
                )
                RetouchMode.RESTORE -> stampStroke(
                    result, width, height, stroke, target = 1f
                )
                RetouchMode.SIMILAR_COLOR -> {
                    if (sourcePixels != null &&
                        sourcePixels.size >= total
                    ) {
                        eraseSimilarColor(
                            result, width, height, stroke, sourcePixels
                        )
                    }
                }
            }
        }
        return result
    }

    /**
     * Pincel em traço contínuo: carimbos interpolados entre os
     * pontos (passo de 1/3 do raio, sem buraco mesmo em arrasto
     * rápido), com a borda do carimbo suavizada nos últimos 25%
     * do raio para não deixar degrau duro na máscara.
     */
    private fun stampStroke(
        alpha: FloatArray,
        width: Int,
        height: Int,
        stroke: RetouchStroke,
        target: Float
    ) {
        stampStrokeFrom(alpha, width, height, stroke, target, 0)
    }

    /**
     * Carimba só os pontos de [stroke] a partir de [fromPoint]
     * sobre [alpha] (mutado no lugar), continuando do ponto
     * anterior. É a MESMA sequência de carimbos do traço inteiro:
     * aplicar os pontos em lotes durante o arrasto produz alfa
     * idêntico a [applyStrokes] com o traço final — é isso que
     * permite o pincel ao vivo sem mudar o resultado confirmado.
     * [fromPoint] 0 carimba também o primeiro ponto.
     */
    fun stampStrokeFrom(
        alpha: FloatArray,
        width: Int,
        height: Int,
        stroke: RetouchStroke,
        target: Float,
        fromPoint: Int
    ) {
        val points = stroke.points
        if (points.isEmpty() || fromPoint >= points.size) return
        val radius = brushRadiusPx(stroke, width, height)
        val step = (radius / 3f).coerceAtLeast(1f)
        var previous: RetouchPoint
        var startIndex: Int
        if (fromPoint <= 0) {
            previous = points.first()
            stamp(alpha, width, height, previous, radius, target)
            startIndex = 1
        } else {
            previous = points[fromPoint - 1]
            startIndex = fromPoint
        }
        for (index in startIndex until points.size) {
            val point = points[index]
            val dx = (point.x - previous.x) * (width - 1)
            val dy = (point.y - previous.y) * (height - 1)
            val distance = sqrt(dx * dx + dy * dy)
            val steps = (distance / step).roundToInt().coerceAtLeast(1)
            for (s in 1..steps) {
                val f = s.toFloat() / steps
                stamp(
                    alpha, width, height,
                    RetouchPoint(
                        x = previous.x + (point.x - previous.x) * f,
                        y = previous.y + (point.y - previous.y) * f
                    ),
                    radius, target
                )
            }
            previous = point
        }
    }

    /** Raio do pincel em pixels de uma máscara [width]×[height]. */
    fun brushRadiusPx(
        stroke: RetouchStroke,
        width: Int,
        height: Int
    ): Float = (
        stroke.radiusFraction.coerceIn(
            RetouchStroke.MIN_RADIUS_FRACTION,
            RetouchStroke.MAX_RADIUS_FRACTION
        ) * maxOf(width, height)
        ).coerceAtLeast(1f)

    /**
     * Extensão incremental entre a lista de traços já aplicada na
     * máscara ao vivo e a lista nova da prévia: ou o último traço
     * ganhou pontos (arrasto em andamento), ou um traço novo de
     * apagar/restaurar entrou no fim. Qualquer outra mudança
     * (desfazer, cancelar no 2º dedo, cor parecida, traço
     * alterado) devolve null e o chamador reaplica tudo.
     */
    fun extensionOf(
        applied: List<RetouchStroke>,
        next: List<RetouchStroke>
    ): RetouchExtension? {
        if (next.size == applied.size && next.isNotEmpty()) {
            if (next.dropLast(1) != applied.dropLast(1)) return null
            val before = applied.last()
            val after = next.last()
            if (after.mode == RetouchMode.SIMILAR_COLOR) return null
            if (before.mode != after.mode ||
                before.radiusFraction != after.radiusFraction ||
                before.tolerance != after.tolerance
            ) {
                return null
            }
            if (after.points.size <= before.points.size) return null
            if (after.points.subList(0, before.points.size) !=
                before.points
            ) {
                return null
            }
            return RetouchExtension(
                stroke = after,
                fromPoint = before.points.size
            )
        }
        if (next.size == applied.size + 1) {
            if (next.dropLast(1) != applied) return null
            val added = next.last()
            if (added.mode == RetouchMode.SIMILAR_COLOR) return null
            if (added.points.isEmpty()) return null
            return RetouchExtension(stroke = added, fromPoint = 0)
        }
        return null
    }

    private fun stamp(
        alpha: FloatArray,
        width: Int,
        height: Int,
        point: RetouchPoint,
        radius: Float,
        target: Float
    ) {
        val cx = point.x.coerceIn(0f, 1f) * (width - 1)
        val cy = point.y.coerceIn(0f, 1f) * (height - 1)
        val left = (cx - radius).roundToInt().coerceIn(0, width - 1)
        val right = (cx + radius).roundToInt().coerceIn(0, width - 1)
        val top = (cy - radius).roundToInt().coerceIn(0, height - 1)
        val bottom = (cy + radius).roundToInt().coerceIn(0, height - 1)
        for (y in top..bottom) {
            val dy = y - cy
            val row = y * width
            for (x in left..right) {
                val dx = x - cx
                val t = sqrt(dx * dx + dy * dy) / radius
                if (t >= 1f) continue
                val strength = if (t <= 0.75f) {
                    1f
                } else {
                    // Smoothstep de 1 → 0 no anel externo do pincel.
                    val u = (1f - t) / 0.25f
                    u * u * (3f - 2f * u)
                }
                val index = row + x
                alpha[index] += (target - alpha[index]) * strength
            }
        }
    }

    /**
     * Cor parecida: flood fill (4 direções) a partir da semente,
     * só por pixels que ainda estão DENTRO do recorte (alfa > 0.5)
     * e com cor a até [RetouchStroke.tolerance] da cor da semente
     * (distância RGB ponderada, 0..255). Tocar fora do recorte não
     * apaga nada — é o comportamento do preview aprovado.
     * Devolve quantos pixels foram apagados.
     */
    fun eraseSimilarColor(
        alpha: FloatArray,
        width: Int,
        height: Int,
        stroke: RetouchStroke,
        sourcePixels: IntArray
    ): Int {
        val total = width * height
        val seed = stroke.points.firstOrNull() ?: return 0
        val seedX = (seed.x.coerceIn(0f, 1f) * (width - 1))
            .roundToInt().coerceIn(0, width - 1)
        val seedY = (seed.y.coerceIn(0f, 1f) * (height - 1))
            .roundToInt().coerceIn(0, height - 1)
        val seedIndex = seedY * width + seedX
        if (alpha[seedIndex] <= 0.5f) return 0
        val seedColor = sourcePixels[seedIndex]
        val maxDistance = stroke.tolerance.coerceIn(0f, 100f) /
            100f * 255f
        val visited = BooleanArray(total)
        val stack = IntArray(total)
        var top = 0
        var erased = 0
        stack[top++] = seedIndex
        visited[seedIndex] = true
        while (top > 0) {
            val index = stack[--top]
            if (alpha[index] <= 0.5f) continue
            if (colorDistance(sourcePixels[index], seedColor) >
                maxDistance
            ) {
                continue
            }
            alpha[index] = 0f
            erased++
            val x = index % width
            val y = index / width
            if (x > 0 && !visited[index - 1]) {
                visited[index - 1] = true
                stack[top++] = index - 1
            }
            if (x < width - 1 && !visited[index + 1]) {
                visited[index + 1] = true
                stack[top++] = index + 1
            }
            if (y > 0 && !visited[index - width]) {
                visited[index - width] = true
                stack[top++] = index - width
            }
            if (y < height - 1 && !visited[index + width]) {
                visited[index + width] = true
                stack[top++] = index + width
            }
        }
        return erased
    }

    /** Distância de cor ponderada (luminância pesa mais), 0..255. */
    fun colorDistance(a: Int, b: Int): Float {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return sqrt(0.299f * dr * dr + 0.587f * dg * dg + 0.114f * db * db)
    }
}

/**
 * Conversão entre a foto EXIBIDA (geometria aplicada: espelho +
 * giro + endireitar + corte inscrito + corte, a ordem de
 * [app.lume.imaging.GeometryTransform]) e a foto ORIGINAL, onde
 * os traços e a máscara vivem. Puro e testável: ida e volta têm
 * que fechar no mesmo ponto.
 */
object RetouchGeometry {

    /** Ponto normalizado da foto exibida → foto original. */
    fun displayedToOriginal(
        u: Float,
        v: Float,
        geometry: Geometry,
        originalWidth: Int,
        originalHeight: Int
    ): RetouchPoint {
        if (originalWidth <= 0 || originalHeight <= 0) {
            return RetouchPoint(u, v)
        }
        val g = geometry.clamped()
        // Desfaz o corte do usuário (frações da foto girada).
        var x = u
        var y = v
        g.crop?.takeUnless { it.isFull() }?.let { crop ->
            x = crop.left + u * crop.width
            y = crop.top + v * crop.height
        }
        // Desfaz o corte inscrito do endireitar.
        val (rotatedWidth, rotatedHeight) = rotatedBounds(
            originalWidth, originalHeight, g
        )
        if (g.straightenDegrees != 0f) {
            val inscribed = inscribedRectForRotation(
                rotatedWidth, rotatedHeight, g.straightenDegrees
            )
            x = inscribed.left + x * inscribed.width
            y = inscribed.top + y * inscribed.height
        }
        // Pixel na foto girada, relativo ao centro.
        var px = x * rotatedWidth - rotatedWidth / 2f
        var py = y * rotatedHeight - rotatedHeight / 2f
        // Desfaz o giro (transposta da rotação horária em y p/ baixo).
        val theta = Math.toRadians(
            (g.rotationDegrees + g.straightenDegrees).toDouble()
        )
        val c = cos(theta).toFloat()
        val s = sin(theta).toFloat()
        val unrotatedX = px * c + py * s
        val unrotatedY = -px * s + py * c
        px = unrotatedX
        py = unrotatedY
        // Desfaz os espelhos (aplicados antes do giro).
        if (g.flipHorizontal) px = -px
        if (g.flipVertical) py = -py
        return RetouchPoint(
            x = (px + originalWidth / 2f) / originalWidth,
            y = (py + originalHeight / 2f) / originalHeight
        )
    }

    /** Ponto normalizado da foto original → foto exibida. */
    fun originalToDisplayed(
        point: RetouchPoint,
        geometry: Geometry,
        originalWidth: Int,
        originalHeight: Int
    ): RetouchPoint {
        if (originalWidth <= 0 || originalHeight <= 0) return point
        val g = geometry.clamped()
        var px = point.x * originalWidth - originalWidth / 2f
        var py = point.y * originalHeight - originalHeight / 2f
        if (g.flipHorizontal) px = -px
        if (g.flipVertical) py = -py
        val theta = Math.toRadians(
            (g.rotationDegrees + g.straightenDegrees).toDouble()
        )
        val c = cos(theta).toFloat()
        val s = sin(theta).toFloat()
        val rotatedX = px * c - py * s
        val rotatedY = px * s + py * c
        val (rotatedWidth, rotatedHeight) = rotatedBounds(
            originalWidth, originalHeight, g
        )
        var x = (rotatedX + rotatedWidth / 2f) / rotatedWidth
        var y = (rotatedY + rotatedHeight / 2f) / rotatedHeight
        if (g.straightenDegrees != 0f) {
            val inscribed = inscribedRectForRotation(
                rotatedWidth, rotatedHeight, g.straightenDegrees
            )
            x = (x - inscribed.left) / inscribed.width
            y = (y - inscribed.top) / inscribed.height
        }
        g.crop?.takeUnless { it.isFull() }?.let { crop ->
            x = (x - crop.left) / crop.width
            y = (y - crop.top) / crop.height
        }
        return RetouchPoint(x, y)
    }

    /**
     * Dimensões do bitmap depois de espelho+giro+endireitar (o
     * retângulo envolvente da foto girada), como o
     * Bitmap.createBitmap com matriz produz.
     */
    fun rotatedBounds(
        width: Int,
        height: Int,
        geometry: Geometry
    ): Pair<Int, Int> {
        val theta = Math.toRadians(
            (geometry.rotationDegrees + geometry.straightenDegrees)
                .toDouble()
        )
        val c = abs(cos(theta)).toFloat()
        val s = abs(sin(theta)).toFloat()
        val rotatedWidth = (width * c + height * s).roundToInt()
            .coerceAtLeast(1)
        val rotatedHeight = (width * s + height * c).roundToInt()
            .coerceAtLeast(1)
        return rotatedWidth to rotatedHeight
    }
}

/**
 * Zoom da foto no retoque: escala + deslocamento sobre uma área
 * com centro conhecido. A pinça ancora no ponto entre os dedos
 * (o bug que o Renner achou no preview: ampliar forçando para o
 * centro) — o ponto da foto sob os dedos permanece sob os dedos.
 *
 * Transformação da tela: tela = centro + (ponto − centro)·escala
 * + deslocamento, igual ao graphicsLayer do editor.
 */
data class RetouchZoom(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
) {
    /** Pinça: de [prevCentroid] para [centroid], escala × [scaleFactor]. */
    fun pinch(
        prevCentroidX: Float,
        prevCentroidY: Float,
        centroidX: Float,
        centroidY: Float,
        scaleFactor: Float,
        centerX: Float,
        centerY: Float,
        areaWidth: Float,
        areaHeight: Float
    ): RetouchZoom {
        val newScale = (scale * scaleFactor).coerceIn(1f, MAX_SCALE)
        if (newScale <= 1f) return RetouchZoom()
        val ratio = newScale / scale
        val newOffsetX = centroidX - centerX -
            ratio * (prevCentroidX - centerX - offsetX)
        val newOffsetY = centroidY - centerY -
            ratio * (prevCentroidY - centerY - offsetY)
        return clamped(newScale, newOffsetX, newOffsetY, areaWidth, areaHeight)
    }

    /** Arrastar com dois dedos (ou botões de zoom pelo centro). */
    fun pan(
        dx: Float,
        dy: Float,
        areaWidth: Float,
        areaHeight: Float
    ): RetouchZoom = clamped(
        scale, offsetX + dx, offsetY + dy, areaWidth, areaHeight
    )

    /** Botões +/−: ampliam pelo centro da área. */
    fun zoomBy(
        factor: Float,
        areaWidth: Float,
        areaHeight: Float
    ): RetouchZoom {
        val newScale = (scale * factor).coerceIn(1f, MAX_SCALE)
        if (newScale <= 1f) return RetouchZoom()
        val ratio = newScale / scale
        return clamped(
            newScale, offsetX * ratio, offsetY * ratio,
            areaWidth, areaHeight
        )
    }

    private fun clamped(
        newScale: Float,
        newOffsetX: Float,
        newOffsetY: Float,
        areaWidth: Float,
        areaHeight: Float
    ): RetouchZoom {
        // O clamp só impede a foto de fugir da tela — nunca
        // recentraliza (o outro lado do bug do preview).
        val maxX = (newScale - 1f) * areaWidth / 2f
        val maxY = (newScale - 1f) * areaHeight / 2f
        return RetouchZoom(
            scale = newScale,
            offsetX = newOffsetX.coerceIn(-maxX, maxX),
            offsetY = newOffsetY.coerceIn(-maxY, maxY)
        )
    }

    companion object {
        const val MAX_SCALE: Float = 4f
        val IDENTITY: RetouchZoom = RetouchZoom()
    }
}

/**
 * Pedaço novo de traço para aplicar na máscara ao vivo: carimbar
 * [stroke] a partir do ponto [fromPoint] (ver
 * [BackgroundRetouchMath.extensionOf]).
 */
data class RetouchExtension(
    val stroke: RetouchStroke,
    val fromPoint: Int
) {
    /**
     * Pontos que delimitam a região alterada (inclui o ponto
     * anterior ao pedaço novo, porque o segmento até ele também
     * pinta) — base do retângulo sujo da composição ao vivo.
     */
    val dirtyPoints: List<RetouchPoint>
        get() = stroke.points.subList(
            maxOf(0, fromPoint - 1), stroke.points.size
        )
}

/**
 * Fila coalescente "só o mais recente" do pincel ao vivo.
 *
 * O bug (vídeo 13/12): cada prévia do arrasto CANCELAVA o render
 * anterior; como um render completo leva bem mais que o intervalo
 * entre prévias, nenhum intermediário terminava e o efeito só
 * aparecia ao soltar o dedo. Aqui o render em voo NUNCA é
 * cancelado: ele termina e publica; enquanto roda, só a prévia
 * mais recente fica guardada como pendente (as do meio são
 * descartadas, o dedo já passou por elas) e roda em seguida.
 * Resultado: intermediários publicam na velocidade do render, e
 * o último estado sempre pousa.
 *
 * O dono (owner) identifica o laço que está rodando: depois de
 * [reset] (troca de foto), o laço velho não pode consumir o
 * pendente nem marcar a fila como livre por cima do laço novo.
 */
class LatestOnlyQueue<T> {

    private var running = false
    private var owner = 0
    private var nextOwner = 0
    private var pending: T? = null
    private var hasPending = false

    /**
     * Entrega um valor. Devolve o id do dono quando quem chamou
     * deve iniciar o laço de processamento (fila livre); null
     * quando o valor ficou como pendente do laço em andamento.
     */
    @Synchronized
    fun submit(value: T): Int? {
        if (running) {
            pending = value
            hasPending = true
            return null
        }
        running = true
        owner = ++nextOwner
        return owner
    }

    /**
     * O laço [owner] terminou um item: devolve o pendente mais
     * recente para processar em seguida, ou null marcando a fila
     * livre. Laço velho (dono diferente) não mexe no estado.
     */
    @Synchronized
    fun next(owner: Int): T? {
        if (owner != this.owner) return null
        if (hasPending) {
            val value = pending
            pending = null
            hasPending = false
            return value
        }
        running = false
        this.owner = 0
        return null
    }

    /** Descarta o pendente (render completo assumiu a tela). */
    @Synchronized
    fun clearPending() {
        pending = null
        hasPending = false
    }

    /** Zera a fila (troca de foto): o laço velho vira estranho. */
    @Synchronized
    fun reset() {
        running = false
        owner = 0
        pending = null
        hasPending = false
    }
}
