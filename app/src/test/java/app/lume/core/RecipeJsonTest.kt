package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeJsonTest {

    @Test
    fun geometry_roundTrip_keepsEveryField() {
        val geometry = Geometry(
            rotationDegrees = 90,
            flipHorizontal = true,
            straightenDegrees = -2.5f,
            crop = CropRect(0.1f, 0.2f, 0.8f, 0.9f)
        )
        assertEquals(geometry, RecipeJson.decodeGeometry(RecipeJson.encodeGeometry(geometry)))
    }

    @Test
    fun geometry_identity_roundTrip() {
        assertEquals(
            Geometry.IDENTITY,
            RecipeJson.decodeGeometry(RecipeJson.encodeGeometry(Geometry.IDENTITY))
        )
    }

    @Test
    fun geometry_invalidJson_returnsNull() {
        assertNull(RecipeJson.decodeGeometry("{não é json"))
        assertNull(RecipeJson.decodeGeometry(null))
        assertNull(RecipeJson.decodeGeometry(""))
    }

    @Test
    fun geometry_outOfRange_clampedOnDecode() {
        val raw = """{"rotationDegrees":450,"flipHorizontal":false,"flipVertical":false,"straightenDegrees":42.0,"crop":null}"""
        val decoded = RecipeJson.decodeGeometry(raw)
        assertEquals(90, decoded?.rotationDegrees)
        assertEquals(10f, decoded?.straightenDegrees)
    }

    @Test
    fun textOverlay_roundTrip_allFonts() {
        for (font in TextFont.entries) {
            val overlay = TextOverlay(
                text = "Verão",
                font = font,
                sizeFraction = 0.12f,
                colorArgb = -65536,
                centerX = 0.3f,
                centerY = 0.7f
            )
            assertEquals(
                overlay,
                RecipeJson.decodeTextOverlay(RecipeJson.encodeTextOverlay(overlay))
            )
        }
    }

    @Test
    fun textOverlay_invalidJson_returnsNull() {
        assertNull(RecipeJson.decodeTextOverlay("{não é json"))
        assertNull(RecipeJson.decodeTextOverlay(null))
        assertNull(RecipeJson.decodeTextOverlay(""))
    }

    @Test
    fun textOverlay_outOfRange_clampedOnDecode() {
        val raw = """{"text":"Oi","font":"MANROPE","sizeFraction":5.0,"colorArgb":-1,"centerX":2.0,"centerY":-1.0}"""
        val decoded = RecipeJson.decodeTextOverlay(raw)
        assertEquals(TextOverlay.MAX_SIZE_FRACTION, decoded?.sizeFraction)
        assertEquals(1f, decoded?.centerX)
        assertEquals(0f, decoded?.centerY)
    }

    @Test
    fun textOverlays_roundTrip_twoLayersWithStyle() {
        val layers = listOf(
            TextOverlay(
                text = "Verão",
                font = TextFont.ANTON,
                bold = true,
                curveArcDegrees = 30f
            ),
            TextOverlay(
                text = "Araruama",
                font = TextFont.BEBAS_NEUE,
                outlineWidthFraction = 0.06f,
                colorArgb = 0
            )
        )
        assertEquals(
            layers,
            RecipeJson.decodeTextOverlays(RecipeJson.encodeTextOverlays(layers))
        )
    }

    @Test
    fun textOverlays_legacySingleObject_opensAsOneLayer() {
        // Formato antigo (0.15.7): um único objeto, sem os campos novos.
        val raw = """{"text":"Verão","font":"PLAYFAIR_DISPLAY","sizeFraction":0.08,"colorArgb":-1,"centerX":0.5,"centerY":0.35}"""
        assertEquals(
            listOf(TextOverlay(text = "Verão", font = TextFont.PLAYFAIR_DISPLAY)),
            RecipeJson.decodeTextOverlays(raw)
        )
    }

    @Test
    fun textOverlays_invalidJson_returnsEmptyList() {
        assertEquals(emptyList<TextOverlay>(), RecipeJson.decodeTextOverlays("{não é json"))
        assertEquals(emptyList<TextOverlay>(), RecipeJson.decodeTextOverlays(null))
        assertEquals(emptyList<TextOverlay>(), RecipeJson.decodeTextOverlays(""))
    }
}
