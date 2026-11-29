package app.lume.data

import app.lume.core.CropRect
import app.lume.core.Geometry
import app.lume.core.Recipe
import app.lume.core.RecipeJson
import app.lume.core.TextFont
import app.lume.core.TextOverlay
import app.lume.data.local.DraftDao
import app.lume.data.local.DraftEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftRepositoryTest {

    /** DraftDao em memória: o repositório não precisa do Room para ser testado. */
    private class FakeDraftDao : DraftDao {
        private val store = MutableStateFlow<List<DraftEntity>>(emptyList())

        override fun observeAll(): Flow<List<DraftEntity>> = store

        override suspend fun getById(id: String): DraftEntity? =
            store.value.firstOrNull { it.id == id }

        override suspend fun getByPhotoUri(photoUri: String): DraftEntity? =
            store.value.firstOrNull { it.photoUri == photoUri }

        override suspend fun upsert(entity: DraftEntity) {
            store.update { list ->
                (list.filter { it.id != entity.id } + entity)
                    .sortedByDescending { it.updatedAtMillis }
            }
        }

        override suspend fun delete(id: String) {
            store.update { list -> list.filter { it.id != id } }
        }

        override suspend fun deleteAll() {
            store.update { emptyList() }
        }

        fun putRaw(entity: DraftEntity) {
            store.update { list -> list + entity }
        }
    }

    private val geometry = Geometry(
        rotationDegrees = 90,
        flipHorizontal = true,
        straightenDegrees = -2.5f,
        crop = CropRect(0.1f, 0.2f, 0.8f, 0.9f)
    )
    private val overlay = TextOverlay(
        text = "Verão",
        font = TextFont.PLAYFAIR_DISPLAY,
        sizeFraction = 0.12f,
        colorArgb = -65536,
        centerX = 0.3f,
        centerY = 0.7f
    )
    private val recipe = Recipe.IDENTITY.copy(
        exposure = 0.5f,
        blendMode = "multiply",
        blendOpacity = 0.5f
    )

    @Test
    fun saveAndRead_roundTrip_keepsRecipeGeometryAndText() = runBlocking {
        val dao = FakeDraftDao()
        val repository = LocalDraftRepository(dao)
        val saved = repository.saveDraft("content://foto/1", recipe, geometry, listOf(overlay))

        val read = repository.getDraft(saved.id)
        assertEquals(recipe, read?.recipe)
        assertEquals(geometry, read?.geometry)
        assertEquals(listOf(overlay), read?.textOverlays)
    }

    @Test
    fun saveAgain_samePhoto_keepsIdAndUpdatesValues() = runBlocking {
        val dao = FakeDraftDao()
        val repository = LocalDraftRepository(dao)
        val first = repository.saveDraft("content://foto/1", recipe, geometry, listOf(overlay))
        val second = repository.saveDraft(
            "content://foto/1",
            Recipe.IDENTITY,
            Geometry.IDENTITY,
            listOf(TextOverlay())
        )

        assertEquals(first.id, second.id)
        assertEquals(Recipe.IDENTITY, repository.getDraft(first.id)?.recipe)
        assertEquals(Geometry.IDENTITY, repository.getDraft(first.id)?.geometry)
        assertTrue(repository.getDraft(first.id)?.textOverlays?.all { it.isEmpty } ?: false)
    }

    @Test
    fun pasteCopiedEdit_onlyRecipeChanges_geometryAndTextKept() = runBlocking {
        // Colar uma edição copiada (LibraryViewModel): só a receita muda.
        val dao = FakeDraftDao()
        val repository = LocalDraftRepository(dao)
        val saved = repository.saveDraft("content://foto/1", recipe, geometry, listOf(overlay))

        repository.saveDraft("content://foto/1", Recipe.IDENTITY)

        val read = repository.getDraft(saved.id)
        assertEquals(Recipe.IDENTITY, read?.recipe)
        assertEquals(geometry, read?.geometry)
        assertEquals(listOf(overlay), read?.textOverlays)
    }

    @Test
    fun oldDraft_nullColumns_opensWithDefaults() = runBlocking {
        // Rascunho de antes da 0.15.7: sem as colunas novas.
        val dao = FakeDraftDao()
        dao.putRaw(
            DraftEntity(
                id = "antigo",
                photoUri = "content://foto/velha",
                recipeJson = RecipeJson.encodeRecipe(recipe),
                geometryJson = null,
                textOverlayJson = null,
                updatedAtMillis = 1L
            )
        )
        val repository = LocalDraftRepository(dao)

        val read = repository.getDraft("antigo")
        assertEquals(recipe, read?.recipe)
        assertEquals(Geometry.IDENTITY, read?.geometry)
        assertEquals(emptyList<TextOverlay>(), read?.textOverlays)
    }

    @Test
    fun corruptGeometryAndText_defaultsInsteadOfCrash() = runBlocking {
        val dao = FakeDraftDao()
        dao.putRaw(
            DraftEntity(
                id = "corrompido",
                photoUri = "content://foto/2",
                recipeJson = RecipeJson.encodeRecipe(recipe),
                geometryJson = "{quebrado",
                textOverlayJson = "{quebrado",
                updatedAtMillis = 1L
            )
        )
        val repository = LocalDraftRepository(dao)

        val read = repository.getDraft("corrompido")
        assertEquals(recipe, read?.recipe)
        assertEquals(Geometry.IDENTITY, read?.geometry)
        assertEquals(emptyList<TextOverlay>(), read?.textOverlays)
    }

    @Test
    fun corruptRecipe_draftIsDropped() = runBlocking {
        val dao = FakeDraftDao()
        dao.putRaw(
            DraftEntity(
                id = "sem-receita",
                photoUri = "content://foto/3",
                recipeJson = "{quebrado",
                geometryJson = RecipeJson.encodeGeometry(geometry),
                textOverlayJson = RecipeJson.encodeTextOverlay(overlay),
                updatedAtMillis = 1L
            )
        )
        val repository = LocalDraftRepository(dao)

        assertNull(repository.getDraft("sem-receita"))
        assertTrue(repository.drafts.first().none { it.id == "sem-receita" })
    }

    @Test
    fun legacySingleTextObject_opensAsOneLayer() = runBlocking {
        val dao = FakeDraftDao()
        dao.putRaw(
            DraftEntity(
                id = "legado",
                photoUri = "content://foto/legada",
                recipeJson = RecipeJson.encodeRecipe(recipe),
                geometryJson = null,
                textOverlayJson = """{"text":"Verão","font":"PLAYFAIR_DISPLAY","sizeFraction":0.12,"colorArgb":-65536,"centerX":0.3,"centerY":0.7}""",
                updatedAtMillis = 1L
            )
        )
        val repository = LocalDraftRepository(dao)
        assertEquals(listOf(overlay), repository.getDraft("legado")?.textOverlays)
    }
}
