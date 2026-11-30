package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorHsvTest {

    @Test
    fun hsvToArgb_primaries() {
        assertEquals(0xFFFF0000.toInt(), hsvToArgb(0f, 1f, 1f))
        assertEquals(0xFF00FF00.toInt(), hsvToArgb(120f, 1f, 1f))
        assertEquals(0xFF0000FF.toInt(), hsvToArgb(240f, 1f, 1f))
        assertEquals(0xFFFFFFFF.toInt(), hsvToArgb(0f, 0f, 1f))
        assertEquals(0xFF000000.toInt(), hsvToArgb(0f, 0f, 0f))
        assertEquals(0xFF808080.toInt(), hsvToArgb(0f, 0f, 0.5f))
    }

    @Test
    fun hsv_roundTrip_teal() {
        val argb = 0xFF2DD4BF.toInt()
        val hsv = argbToHsv(argb)
        assertEquals(172.5f, hsv[0], 1f)
        assertEquals(0.79f, hsv[1], 0.02f)
        assertEquals(0.83f, hsv[2], 0.02f)
        assertEquals(argb, hsvToArgb(hsv[0], hsv[1], hsv[2]))
    }

    @Test
    fun hsvToArgb_clampsOutOfRange() {
        assertEquals(0xFFFF0000.toInt(), hsvToArgb(720f, 2f, 2f))
        assertEquals(0xFF000000.toInt(), hsvToArgb(0f, 0f, -1f))
    }

    @Test
    fun hex_roundTrip() {
        assertEquals("#2DD4BF", argbToHex(0xFF2DD4BF.toInt()))
        assertEquals(0xFF2DD4BF.toInt(), hexToArgbOrNull("#2DD4BF"))
        assertEquals(0xFF2DD4BF.toInt(), hexToArgbOrNull("2dd4bf"))
    }

    @Test
    fun hex_invalid_returnsNull() {
        assertNull(hexToArgbOrNull("#2DD4B"))
        assertNull(hexToArgbOrNull("#2DD4BFG"))
        assertNull(hexToArgbOrNull(""))
        assertNull(hexToArgbOrNull("#GGGGGG"))
    }
}
