package app.lume

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.lume.core.Preset
import app.lume.core.Recipe
import app.lume.core.TextOverlay
import app.lume.core.TextStylePreset
import app.lume.data.LocalDraftRepository
import app.lume.data.PresetRepository
import app.lume.data.local.DraftDao
import app.lume.data.local.DraftEntity
import app.lume.data.pro.EntitlementRepository
import app.lume.data.pro.RestoreOutcome
import app.lume.ui.editor.EditorViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** DraftDao em memória (mesmo padrão do DraftRepositoryTest). */
internal class FakeDraftDao : DraftDao {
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
}

internal class FakePresetRepository : PresetRepository {
    override val presets: Flow<List<Preset>> = flowOf(emptyList())
    override val userPresetCount: Flow<Int> = flowOf(0)

    override suspend fun saveUserPreset(
        name: String,
        collection: String,
        recipe: Recipe
    ): Result<Preset> = Result.failure(IllegalStateException("teste"))

    override suspend fun deleteUserPreset(id: String) {}

    override suspend fun getById(id: String): Preset? = null
}

internal class FakeEntitlementRepository : EntitlementRepository {
    override val isPro: StateFlow<Boolean> = MutableStateFlow(false)

    override suspend fun setDebugPro(enabled: Boolean) {}

    override suspend fun refresh() {}

    override suspend fun restorePurchases(): RestoreOutcome =
        RestoreOutcome.NothingToRestore("teste")
}

/** ViewModel de teste: repositórios falsos, DataStore real do aparelho de teste. */
internal fun createTestEditorViewModel(context: Context): EditorViewModel =
    EditorViewModel(
        context,
        FakePresetRepository(),
        LocalDraftRepository(FakeDraftDao()),
        FakeEntitlementRepository()
    )

/**
 * Contrato da versão do texto (0.15.13): a ida (tela → ViewModel)
 * nunca muda textDraftVersion — só o load do rascunho, o reset e o
 * desfazer da limpeza mudam. É isso que impede a restauração de
 * desfazer o estilo tocado (texto "tremendo").
 */
@RunWith(AndroidJUnit4::class)
class EditorTextVersionTest {

    @Test
    fun versaoDoTextoSoMudaNoLoadOuReset() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val viewModel = createTestEditorViewModel(context)
        assertEquals(0, viewModel.uiState.value.textDraftVersion)

        // A ida não muda a versão — nem na 1ª nem na 2ª escrita.
        val styled = TextStylePreset.CONTORNO.apply(TextOverlay(text = "Oi"))
        viewModel.updateTextOverlays(listOf(styled))
        assertEquals(0, viewModel.uiState.value.textDraftVersion)
        assertEquals(listOf(styled), viewModel.uiState.value.textOverlays)
        viewModel.updateTextOverlays(listOf(styled.copy(text = "Olá")))
        assertEquals(0, viewModel.uiState.value.textDraftVersion)

        // O reset limpa o texto E muda a versão (a tela tem que limpar).
        viewModel.resetAdjustments()
        assertEquals(1, viewModel.uiState.value.textDraftVersion)
        assertTrue(viewModel.uiState.value.textOverlays.isEmpty())

        // O desfazer da limpeza restaura o texto E muda a versão.
        viewModel.restoreTextOverlays(listOf(styled))
        assertEquals(2, viewModel.uiState.value.textDraftVersion)
        assertEquals(listOf(styled), viewModel.uiState.value.textOverlays)
    }
}
