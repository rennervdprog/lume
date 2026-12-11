package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import app.lume.core.TextStylePreset.Companion.matches

class TextOverlayTest {

    @Test
    fun defaultOverlay_isEmpty() {
        assertTrue(TextOverlay().isEmpty)
        assertFalse(TextOverlay(text = "Olá").isEmpty)
        assertTrue(TextOverlay(text = "   ").isEmpty)
    }

    @Test
    fun defaults_matchPreview() {
        val overlay = TextOverlay(text = "Verão")
        assertEquals(TextFont.MANROPE, overlay.font)
        assertEquals(0.08f, overlay.sizeFraction, 0.0001f)
        assertEquals(-1, overlay.colorArgb)
        assertEquals(0.5f, overlay.centerX, 0.0001f)
        assertEquals(0.35f, overlay.centerY, 0.0001f)
    }

    @Test
    fun newLayerFields_defaultsAndClamp() {
        val overlay = TextOverlay(text = "Olá")
        assertFalse(overlay.italic)
        assertFalse(overlay.uppercase)
        assertTrue(overlay.visible)
        assertEquals(1f, overlay.opacity, 0.0001f)
        assertEquals(
            0f,
            TextOverlay(opacity = -1f).clamped().opacity,
            0.0001f
        )
        assertEquals(
            1f,
            TextOverlay(opacity = 2f).clamped().opacity,
            0.0001f
        )
    }

    @Test
    fun uppercase_displayOnlyAndResetStyleKeepsLayer() {
        val layer = TextOverlay(
            text = "Olá",
            italic = true,
            uppercase = true,
            visible = false,
            opacity = 0.4f,
            centerX = 0.3f,
            centerY = 0.7f,
            rotationDegrees = 12f,
            curveArcDegrees = 40f
        )
        assertEquals("OLÁ", layer.displayText)
        assertEquals("Olá", layer.text)
        val reset = layer.resetStyle()
        assertEquals("Olá", reset.text)
        assertEquals(0.3f, reset.centerX, 0.0001f)
        assertEquals(0.7f, reset.centerY, 0.0001f)
        assertEquals(12f, reset.rotationDegrees, 0.0001f)
        assertFalse(reset.visible)
        assertFalse(reset.italic)
        assertFalse(reset.uppercase)
        assertEquals(1f, reset.opacity, 0.0001f)
        assertEquals(0f, reset.curveArcDegrees, 0.0001f)
    }

    @Test
    fun fitScale_fits_returnsOne() {
        assertEquals(1f, fitScale(100f, 200f), 0.0001f)
        assertEquals(1f, fitScale(200f, 200f), 0.0001f)
    }

    @Test
    fun fitScale_tooWide_shrinks() {
        assertEquals(0.5f, fitScale(400f, 200f), 0.0001f)
    }

    @Test
    fun fitScale_invalid_returnsOne() {
        assertEquals(1f, fitScale(0f, 200f), 0.0001f)
        assertEquals(1f, fitScale(100f, 0f), 0.0001f)
        assertEquals(1f, fitScale(-5f, 200f), 0.0001f)
    }

    @Test
    fun centeredBaselineOffset_centers() {
        // ascent -10, descent 2: a baseline fica 4px abaixo do centro.
        assertEquals(4f, centeredBaselineOffset(-10f, 2f), 0.0001f)
    }

    @Test
    fun elevenFonts_distinctResources() {
        val fonts = TextFont.entries
        assertEquals(11, fonts.size)
        assertEquals(11, fonts.map { it.fontRes }.distinct().size)
        assertEquals(11, fonts.map { it.displayName }.distinct().size)
    }

    @Test
    fun clamped_newFields() {
        val overlay = TextOverlay(
            sizeFraction = 5f,
            centerX = 2f,
            centerY = -1f,
            letterSpacingEm = 1f,
            rotationDegrees = 90f,
            outlineWidthFraction = 1f,
            shadowIntensity = 2f,
            curveArcDegrees = -200f
        ).clamped()
        assertEquals(TextOverlay.MAX_SIZE_FRACTION, overlay.sizeFraction, 0.0001f)
        assertEquals(1f, overlay.centerX, 0.0001f)
        assertEquals(0f, overlay.centerY, 0.0001f)
        assertEquals(TextOverlay.MAX_LETTER_SPACING_EM, overlay.letterSpacingEm, 0.0001f)
        assertEquals(TextOverlay.MAX_ROTATION_DEGREES, overlay.rotationDegrees, 0.0001f)
        assertEquals(TextOverlay.MAX_OUTLINE_FRACTION, overlay.outlineWidthFraction, 0.0001f)
        assertEquals(1f, overlay.shadowIntensity, 0.0001f)
        assertEquals(TextOverlay.MIN_CURVE_DEGREES, overlay.curveArcDegrees, 0.0001f)
    }

    @Test
    fun styles_applyKeepsTextAndPosition() {
        val base = TextOverlay(text = "Oi", centerX = 0.3f, centerY = 0.7f)
        val titled = TextStylePreset.TITULO.apply(base)
        assertEquals(TextFont.ANTON, titled.font)
        assertEquals(0.14f, titled.sizeFraction, 0.0001f)
        assertEquals("Oi", titled.text)
        assertEquals(0.3f, titled.centerX, 0.0001f)
        assertEquals(0.7f, titled.centerY, 0.0001f)
        val outlined = TextStylePreset.CONTORNO.apply(base)
        assertEquals(0, outlined.colorArgb)
        assertEquals(0.06f, outlined.outlineWidthFraction, 0.0001f)
        // Estilo NUNCA impõe rotação: preserva a da camada (0.15.12 —
        // antes o Carimbo fixava -8° e os demais zeravam, e o texto
        // "pulava" a cada toque de estilo, parecendo outro texto).
        val rotated = TextOverlay(text = "Oi", rotationDegrees = 12f)
        val stamped = TextStylePreset.CARIMBO.apply(rotated)
        assertEquals(12f, stamped.rotationDegrees, 0.0001f)
        val titledRotated = TextStylePreset.TITULO.apply(rotated)
        assertEquals(12f, titledRotated.rotationDegrees, 0.0001f)
        assertTrue(titled.matches(TextStylePreset.TITULO))
        assertFalse(base.matches(TextStylePreset.TITULO))
    }

    @Test
    fun curveArcGeometry_archUp() {
        val arc = curveArcGeometry(200f, 30f)
        assertTrue(arc != null)
        arc!!
        assertTrue(arc.archUp)
        assertEquals(386.37f, arc.radiusPx, 0.05f)
        assertEquals(13.17f, arc.sagittaPx, 0.05f)
        assertEquals(255f, arc.startAngleDegrees, 0.0001f)
        assertEquals(30f, arc.sweepDegrees, 0.0001f)
    }

    @Test
    fun curveArcGeometry_archDownAndStraight() {
        val down = curveArcGeometry(200f, -30f)
        assertTrue(down != null)
        down!!
        assertFalse(down.archUp)
        assertEquals(105f, down.startAngleDegrees, 0.0001f)
        assertEquals(-30f, down.sweepDegrees, 0.0001f)
        assertTrue(curveArcGeometry(200f, 0f) == null)
        assertTrue(curveArcGeometry(0f, 30f) == null)
    }
}
