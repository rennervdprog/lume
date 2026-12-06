package app.lume

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.lume.data.DraftPhotoStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cópia local da foto do rascunho (0.15.14): o rascunho não pode
 * depender da URI da galeria, cuja permissão expira.
 */
@RunWith(AndroidJUnit4::class)
class DraftPhotoStoreTest {

    private val appContext: Context = ApplicationProvider.getApplicationContext()
    private val bytes = ByteArray(4096) { (it % 251).toByte() }

    @After
    fun cleanup() {
        DraftPhotoStore.deleteAll(appContext)
    }

    /** Foto real no MediaStore: a URI content:// é o mesmo formato que o seletor devolve. */
    private fun insertTestPhoto(name: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        }
        val uri = appContext.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ) ?: error("não inseriu no MediaStore")
        appContext.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: fail("não abriu para escrita")
        return uri
    }

    @Test
    fun copiaContentUriComOsMesmosBytes() {
        val source = insertTestPhoto("draft_photo_store_test.jpg")
        try {
            val copy = DraftPhotoStore.ensureCopy(appContext, source)
            assertTrue(DraftPhotoStore.isStoredCopy(appContext, copy))
            val file = DraftPhotoStore.fileFor(appContext, source)
            assertTrue(file.exists())
            assertEquals(bytes.size.toLong(), file.length())
            assertTrue(file.readBytes().contentEquals(bytes))
            // Segunda vez reusa a cópia sem reescrever.
            val again = DraftPhotoStore.ensureCopy(appContext, source)
            assertEquals(copy.toString(), again.toString())
        } finally {
            appContext.contentResolver.delete(source, null, null)
        }
    }

    @Test
    fun uriSemContentVoltaComoEsta() {
        val resource = Uri.parse("android.resource://app.lume/${R.drawable.sample_landscape}")
        assertEquals(resource, DraftPhotoStore.ensureCopy(appContext, resource))
        assertFalse(DraftPhotoStore.isStoredCopy(appContext, resource))
    }

    @Test
    fun falhaNaCopiaDevolveAOriginal() {
        // Foto apagada da galeria: abrir a URI falha, a cópia não
        // existe e a original volta (a sessão continua como antes).
        val source = Uri.parse("content://media/external/images/media/999999999")
        assertEquals(source, DraftPhotoStore.ensureCopy(appContext, source))
        assertFalse(DraftPhotoStore.fileFor(appContext, source).exists())
    }

    @Test
    fun deleteApagaACopia() {
        val source = insertTestPhoto("draft_photo_store_delete.jpg")
        try {
            val copy = DraftPhotoStore.ensureCopy(appContext, source)
            assertTrue(DraftPhotoStore.fileFor(appContext, source).exists())
            DraftPhotoStore.delete(appContext, copy.toString())
            assertFalse(DraftPhotoStore.fileFor(appContext, source).exists())
        } finally {
            appContext.contentResolver.delete(source, null, null)
        }
    }
}
