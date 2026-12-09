package app.lume.ui.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lume.R
import app.lume.core.Preset
import app.lume.data.PresetLimitReached
import app.lume.core.CopiedEditStore
import app.lume.core.RecipeJson
import app.lume.data.Draft
import app.lume.data.DraftRepository
import app.lume.data.PresetRepository
import app.lume.data.pro.EntitlementRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LibraryUiState(
    val presets: List<Preset> = emptyList(),
    val drafts: List<Draft> = emptyList(),
    val isPro: Boolean = false,
    val hasCopiedEdit: Boolean = false,
    val message: String? = null,
    val paywallRequested: Boolean = false
)

class LibraryViewModel(
    private val presetRepository: PresetRepository,
    private val draftRepository: DraftRepository,
    private val entitlementRepository: EntitlementRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                presetRepository.presets,
                draftRepository.drafts,
                entitlementRepository.isPro
            ) { presets, drafts, isPro ->
                Triple(presets, drafts, isPro)
            }.collect { (presets, drafts, isPro) ->
                _uiState.update {
                    it.copy(presets = presets, drafts = drafts, isPro = isPro)
                }
            }
        }
        viewModelScope.launch {
            CopiedEditStore.copied.collect { copied ->
                _uiState.update { it.copy(hasCopiedEdit = copied != null) }
            }
        }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch {
            presetRepository.deleteUserPreset(id)
            // TODO(i18n): "Preset apagado." é texto visível (snackbar), mas o
            // ViewModel não recebe Context (o construtor só tem repositórios
            // e a criação vive no AppContainer) — extrair exige levar o
            // Context até aqui ou trocar a mensagem por um id de recurso.
            _uiState.update { it.copy(message = "Preset apagado.") }
        }
    }

    fun deleteDraft(id: String) {
        viewModelScope.launch {
            draftRepository.deleteDraft(id)
        }
    }

    /** Aplica a edição copiada no Editor aos rascunhos selecionados. */
    fun applyCopiedEdit(draftIds: Set<String>) {
        val copied = CopiedEditStore.copied.value ?: return
        viewModelScope.launch {
            var applied = 0
            val targets = _uiState.value.drafts.filter { it.id in draftIds }
            for (draft in targets) {
                draftRepository.saveDraft(draft.photoUri, copied.recipe)
                applied++
            }
            // TODO(i18n): "Edição aplicada em $applied rascunho(s)." é texto
            // visível (snackbar), mas o ViewModel não recebe Context (o
            // construtor só tem repositórios e a criação vive no
            // AppContainer) — extrair exige levar o Context até aqui ou
            // trocar a mensagem por um id de recurso.
            _uiState.update {
                it.copy(message = "Edição aplicada em $applied rascunho(s).")
            }
        }
    }

    /**
     * Importa presets de um arquivo JSON (formato próprio, ver RecipeJson).
     * Aceita um preset único ou uma lista. JSON inválido = mensagem, nunca
     * crash. Respeita o limite do plano grátis.
     */
    fun importPresets(context: Context, fileUri: Uri) {
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(fileUri)?.use { stream ->
                        stream.bufferedReader().readText()
                    }
                } catch (e: Exception) {
                    null
                }
            }
            if (raw.isNullOrBlank()) {
                _uiState.update {
                    it.copy(message = context.getString(R.string.library_import_read_error))
                }
                return@launch
            }
            val imported = RecipeJson.decodePresetList(raw)
                ?: RecipeJson.decodePreset(raw)?.let { listOf(it) }
            if (imported.isNullOrEmpty()) {
                _uiState.update {
                    it.copy(
                        message = context.getString(
                            R.string.library_import_no_valid_presets
                        )
                    )
                }
                return@launch
            }
            var saved = 0
            var hitLimit = false
            for (preset in imported) {
                val result = presetRepository.saveUserPreset(
                    name = preset.name,
                    collection = preset.collection,
                    recipe = preset.recipe
                )
                if (result.isSuccess) {
                    saved++
                } else if (result.exceptionOrNull() is PresetLimitReached) {
                    hitLimit = true
                    break
                }
            }
            _uiState.update {
                it.copy(
                    message = if (hitLimit) {
                        context.getString(R.string.library_imported_limit, saved)
                    } else {
                        context.getString(R.string.library_imported, saved)
                    },
                    paywallRequested = hitLimit
                )
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun consumePaywallRequest() {
        _uiState.update { it.copy(paywallRequested = false) }
    }
}
