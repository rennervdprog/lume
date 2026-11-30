package app.lume.core

import kotlin.math.abs

/**
 * Conversão HSV <-> ARGB para o seletor de cores do Texto (0.15.11).
 * Puro Kotlin, sem android.graphics — testável na JVM.
 *
 * Convenções: matiz em graus [0, 360), saturação e valor em [0, 1].
 * O alfa é sempre opaco (0xFF); transparência de texto não entra no seletor.
 */

/** Matiz/saturação/valor -> ARGB opaco. Valores fora da faixa são limitados. */
fun hsvToArgb(hueDegrees: Float, saturation: Float, value: Float): Int {
    val h = ((hueDegrees % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)
    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r, g, b) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val ri = ((r + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
    val gi = ((g + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
    val bi = ((b + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
}

/**
 * ARGB -> [matiz, saturação, valor]. Cinza (saturação 0) devolve matiz 0 —
 * quem precisa manter o matiz ao passar pelo cinza guarda o matiz à parte
 * (o seletor faz isso).
 */
fun argbToHsv(argb: Int): FloatArray {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val hue = when {
        delta == 0f -> 0f
        max == r -> (((g - b) / delta) % 6f) * 60f
        max == g -> (((b - r) / delta) + 2f) * 60f
        else -> (((r - g) / delta) + 4f) * 60f
    }
    val saturation = if (max == 0f) 0f else delta / max
    return floatArrayOf(((hue % 360f) + 360f) % 360f, saturation, max)
}

/** ARGB -> "#RRGGBB" (sem alfa, sempre maiúsculo). */
fun argbToHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

/**
 * "#RRGGBB" ou "RRGGBB" -> ARGB opaco; qualquer outra coisa -> null.
 * Aceita minúsculas.
 */
fun hexToArgbOrNull(raw: String): Int? {
    val hex = raw.trim().removePrefix("#")
    if (hex.length != 6) return null
    if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return try {
        (0xFF shl 24) or hex.toInt(16)
    } catch (_: NumberFormatException) {
        null
    }
}
