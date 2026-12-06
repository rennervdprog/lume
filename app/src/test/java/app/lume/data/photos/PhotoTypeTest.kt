package app.lume.data.photos

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Testes da classificação por tipo e da proporção do mosaico
 * (Biblioteca 0.15.15). Funções puras, sem Context nem Uri.
 */
class PhotoTypeTest {

    @Test
    fun fotoComumEhFoto() {
        assertEquals(
            PhotoType.FOTO,
            classifyPhoto("IMG_20261206_133709.jpg", "Camera", "DCIM/Camera/")
        )
    }

    @Test
    fun pastaScreenshotsEhPrint() {
        assertEquals(
            PhotoType.PRINT,
            classifyPhoto("Screenshot_20261206_133709.png", "Screenshots", "Pictures/Screenshots/")
        )
    }

    @Test
    fun screenshotNoNomeEhPrintMesmoForaDaPasta() {
        assertEquals(
            PhotoType.PRINT,
            classifyPhoto("screenshot_2026-12-06.png", "Camera", "DCIM/Camera/")
        )
    }

    @Test
    fun pastaDeScannerEhDocumento() {
        assertEquals(
            PhotoType.DOCUMENTO,
            classifyPhoto("20261206_133709.jpg", "CamScanner", "Pictures/CamScanner/")
        )
    }

    @Test
    fun scanNoNomeEhDocumento() {
        assertEquals(
            PhotoType.DOCUMENTO,
            classifyPhoto("scan_rg_frente.jpg", "Camera", "DCIM/Camera/")
        )
    }

    @Test
    fun docNoNomeEhDocumento() {
        assertEquals(
            PhotoType.DOCUMENTO,
            classifyPhoto("doc_cpf.jpg", "Camera", "DCIM/Camera/")
        )
    }

    @Test
    fun printVenceDocumento() {
        // Um print de scanner continua sendo print: a regra do
        // print é checada primeiro.
        assertEquals(
            PhotoType.PRINT,
            classifyPhoto("Screenshot_scan.jpg", "Screenshots", "Pictures/Screenshots/")
        )
    }

    @Test
    fun classificacaoIgnoraMaiusculas() {
        assertEquals(
            PhotoType.PRINT,
            classifyPhoto("SCREENSHOT_01.PNG", "SCREENSHOTS", "PICTURES/SCREENSHOTS/")
        )
    }

    @Test
    fun proporcaoRetratoEPaisagemPassamDireto() {
        assertEquals(0.75f, aspectRatioFor(1080, 1440))
        assertEquals(1.78f, aspectRatioFor(1920, 1080), 0.01f)
    }

    @Test
    fun proporcaoExtremaEhAparada() {
        assertEquals(0.5f, aspectRatioFor(1080, 4320))
        assertEquals(2.0f, aspectRatioFor(4320, 1080))
    }

    @Test
    fun semDimensaoEhQuadrado() {
        assertEquals(1f, aspectRatioFor(0, 0))
        assertEquals(1f, aspectRatioFor(-10, 100))
    }
}
