package app.lume.ui.editor

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lume.R
import app.lume.core.AutoAdjust
import app.lume.core.BackgroundRemoval
import app.lume.core.BackgroundToolStatus
import app.lume.core.FaceGeometry
import app.lume.core.FaceRetouch
import app.lume.core.FaceToolStatus
import app.lume.core.ObjectErase
import app.lume.core.ObjectEraseMath
import app.lume.core.ObjectErasure
import app.lume.core.ObjectPaintStroke
import app.lume.core.ObjectToolStatus
import app.lume.core.ProPolicy
import app.lume.core.CopiedEditStore
import app.lume.core.CropRatio
import app.lume.core.CubeParseResult
import app.lume.core.CubeParser
import app.lume.core.EditHistory
import app.lume.core.Geometry
import app.lume.core.Preset
import app.lume.core.PresetCatalog
import app.lume.data.PresetLimitReached
import app.lume.core.Recipe
import app.lume.core.BackgroundRetouchMath
import app.lume.core.LatestOnlyQueue
import app.lume.core.RetouchGeometry
import app.lume.core.RetouchMode
import app.lume.core.RetouchPoint
import app.lume.core.RetouchStroke
import app.lume.core.argbToHex
import app.lume.core.TextOverlay
import app.lume.data.DraftPhotoStore
import app.lume.data.DraftRepository
import app.lume.data.DraftThumbnails
import app.lume.data.PresetRepository
import app.lume.data.UserLut
import app.lume.data.UserLutStore
import app.lume.data.local.PreferenceKeys
import app.lume.data.local.appDataStore
import app.lume.data.pro.EntitlementRepository
import app.lume.imaging.AlphaMask
import app.lume.imaging.BackgroundComposer
import app.lume.imaging.FaceDetectionEngine
import app.lume.imaging.FaceDetectionOutcome
import app.lume.imaging.FaceRetouchRenderer
import app.lume.imaging.MiganModel
import app.lume.imaging.ObjectEraseEngine
import app.lume.imaging.BitmapLoader
import app.lume.imaging.GeometryTransform
import app.lume.imaging.GlEngine
import app.lume.imaging.Histogram
import app.lume.imaging.LutGrid
import app.lume.imaging.LutGrids
import app.lume.imaging.PhotoExporter
import app.lume.imaging.PixelRect
import app.lume.imaging.RetouchLiveComposer
import app.lume.imaging.SubjectSegmentationEngine
import app.lume.imaging.SubjectSegmentationOutcome
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.floor

data class EditorUiState(
    val photoUri: Uri? = null,
    val preview: ImageBitmap? = null,
    val editedPreview: ImageBitmap? = null,
    val recipe: Recipe = Recipe.IDENTITY,
    val geometry: Geometry = Geometry.IDENTITY,
    /** Textos sobre a foto (0.15.7, lista na 0.15.10): guardados no rascunho, restaurados ao reabrir. */
    val textOverlays: List<TextOverlay> = emptyList(),
    /**
     * Versão da lista de texto vinda do ViewModel (0.15.13): só muda
     * quando o ViewModel é a FONTE de uma lista nova — abrir rascunho,
     * redefinir tudo ou desfazer a limpeza. A ida (tela → ViewModel)
     * nunca muda: a restauração da tela dispara só por essa versão,
     * nunca por qualquer mudança de textOverlays — sem isso, a
     * restauração desfazia o estilo tocado (texto "tremendo").
     */
    val textDraftVersion: Int = 0,
    val presets: List<Preset> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isLoadingPhoto: Boolean = false,
    /**
     * Abrir a foto falhou (0.15.14): a tela volta para a Biblioteca
     * em vez de deixar o editor aberto e vazio. A mensagem de erro
     * vai junto no [message].
     */
    val photoOpenFailed: Boolean = false,
    val isExporting: Boolean = false,
    val exportedUri: Uri? = null,
    val message: String? = null,
    val paywallRequested: Boolean = false,
    val appliedPresetName: String? = null,
    val presetIntensity: Float = 1f,
    val histogram: List<Float> = emptyList(),
    /** Histograma RGB (3 listas: R, G, B), calculado junto com [histogram]. */
    val histogramRgb: List<List<Float>> = emptyList(),
    val isPro: Boolean = false,
    /** LUTs .cube importados pelo usuário (aba Meus LUTs). */
    val userLuts: List<UserLut> = emptyList(),
    /** Cores da foto (Fase 1): extraídas da foto atual, no aparelho. */
    val paletteColors: List<Int> = emptyList(),
    /** Ids dos últimos presets usados (máx. 4, o mais recente primeiro). */
    val recentPresetIds: List<String> = emptyList(),
    /** Ids dos presets favoritados (coração na miniatura). */
    val favoritePresetIds: List<String> = emptyList(),
    val recentColorHexes: List<String> = emptyList(),
    /** A dica do gesto segurar-pra-ver-original já foi exibida uma vez. */
    val originalHintShown: Boolean = false,
    /** Automático aplicado e ainda valendo (selo sobre a foto). */
    val autoApplied: Boolean = false,
    /** Estado do Remover fundo (segmentação assíncrona). */
    val backgroundStatus: BackgroundToolStatus = BackgroundToolStatus.IDLE,
    /** Usos de prova restantes do Remover fundo (Pro = ilimitado). */
    val backgroundTrialRemaining: Int = ProPolicy.FREE_AI_TRIAL_USES,
    /** Estado do Retoque de rosto (detecção assíncrona). */
    val faceStatus: FaceToolStatus = FaceToolStatus.IDLE,
    /** Usos de prova restantes do Retoque (contador próprio). */
    val faceTrialRemaining: Int = ProPolicy.FREE_AI_TRIAL_USES,
    /** Auto do Retoque aplicado e ainda valendo (Desfazer visível). */
    val faceAutoActive: Boolean = false,
    /** Auto analisando o rosto (estado breve no painel). */
    val faceAnalyzing: Boolean = false,
    /** Estado do Apagar objeto (download/inferência assíncronos). */
    val objectStatus: ObjectToolStatus = ObjectToolStatus.IDLE,
    /** Progresso do download do modelo MI-GAN (0..1). */
    val objectDownloadProgress: Float = 0f,
    /** Usos de prova restantes do Apagar objeto (próprio). */
    val objectTrialRemaining: Int = ProPolicy.FREE_AI_TRIAL_USES
)

class EditorViewModel(
    private val appContext: Context,
    private val presetRepository: PresetRepository,
    private val draftRepository: DraftRepository,
    private val entitlementRepository: EntitlementRepository
) : ViewModel() {

    private val history = EditHistory()
    private var previewBitmap: Bitmap? = null
    private var renderJob: Job? = null

    /**
     * Geração do render: cada [refreshRender] incrementa. Render
     * de geração velha nunca publica — durante o arrasto de um
     * slider vários renders coexistem em Dispatchers.Default e,
     * sem isto, um resultado antigo podia terminar depois do novo
     * e pousar na tela (o slider parecia não mudar nada).
     */
    private var renderGeneration: Int = 0
    private var presetBaseRecipe: Recipe? = null
    private var appliedPreset: Preset? = null

    /** Receita de antes do Automático, para o Desfazer do selo. */
    private var autoBaseline: Recipe? = null

    /**
     * Geometria atual. Vive na sessão e no rascunho (0.15.7): o
     * rascunho guarda o corte + giro + endireitar e restaura ao
     * reabrir. A exportação aplica a geometria da sessão.
     */
    private var currentGeometry: Geometry = Geometry.IDENTITY

    /**
     * Texto sobre a foto (0.15.7): a tela é dona das vars (giro de
     * tela via rememberSaveable), mas cada mudança vem parar aqui
     * para entrar no rascunho. Sem histórico próprio — como a
     * geometria. A exportação recebe as camadas da tela.
     */
    private var currentTextOverlays: List<TextOverlay> = emptyList()

    /** Persistência adiada do rascunho (arrasto de corte/tecla de texto). */
    private var deferredPersistJob: Job? = null

    /**
     * No modo de prévia do Cortar, o render aplica giro/espelho mas
     * NÃO o corte — a moldura sobre a foto cheia é que mostra o corte.
     * Fora desse modo, o render aplica a geometria completa.
     */
    private var cropPreviewMode: Boolean = false

    /** Receita + geometria de quando a ferramenta atual foi aberta (X/✓). */
    private var panelBaseline: Pair<Recipe, Geometry>? = null

    /** Ferramenta dona da [panelBaseline] (não recapturar na mesma). */
    private var panelBaselineTool: EditorTool? = null

    /**
     * Máscara do Remover fundo da foto atual (sessão; recalculada
     * ao reabrir — nunca vai ao rascunho). [transformedMaskCache]
     * guarda a máscara já com a geometria aplicada, para o slider
     * de borda não retransformar a cada movimento.
     */
    private var subjectMask: AlphaMask? = null
    private var subjectMaskUri: String? = null
    private var transformedMaskCache: Triple<Geometry, List<RetouchStroke>, AlphaMask>? = null
    private var maskJob: Job? = null
    private var backgroundPanelOpen: Boolean = false

    /**
     * Rostos detectados da foto atual (sessão; recalculados ao
     * reabrir — nunca vão ao rascunho, igual à máscara de fundo).
     */
    private var faceGeometries: List<FaceGeometry>? = null
    private var faceGeometriesUri: String? = null
    private var faceJob: Job? = null
    private var facePanelOpen: Boolean = false

    /**
     * Resultado do Apagar objeto da foto atual (sessão; a
     * receita guarda só as máscaras e o resultado é
     * recalculado ao reabrir — nunca vai ao rascunho).
     * [erasedBaseCache] = (URI, apagadas, bitmap apagado).
     */
    private var erasedBaseCache:
        Triple<String, ObjectErase, Bitmap>? = null
    private var objectJob: Job? = null
    private var objectPanelOpen: Boolean = false

    /** Retoque de antes do Auto, para o Desfazer do Auto. */
    private var faceAutoBaseline: FaceRetouch? = null

    /**
     * Slider/corretor do Retoque ao vivo: fila coalescente que
     * nunca cancela o render em voo (lição do pincel ao vivo) —
     * o intermediário publica e só o pedido mais recente fica
     * pendente. [faceBaseCache] guarda a foto já com a cor
     * aplicada (antes do retoque/geometria/fundo) para o
     * arrasto não re-rodar o motor de cor a cada movimento.
     */
    private val facePreviewQueue = LatestOnlyQueue<FacePreviewRequest>()
    private var facePreviewJob: Job? = null
    private var faceBaseCache: Pair<Recipe, Bitmap>? = null

    private data class FacePreviewRequest(
        val recipe: Recipe,
        val generation: Int = 0
    )

    /**
     * Escolha do fundo ao entrar no retoque do recorte: o X volta
     * para ela (cancela só os traços desta entrada) e o ✓ confirma
     * os traços sobre ela. A prova do Pro NÃO desconta aqui — só
     * na confirmação final do Remover fundo.
     */
    private var retouchBaseline: BackgroundRemoval? = null

    /**
     * Pincel ao vivo do Retocar recorte (conserto 13/12): sessão
     * com foto/fundo/saída compostos em cache e fila coalescente
     * que nunca cancela o render em voo — o desenho antigo
     * cancelava o render anterior a cada prévia do arrasto e,
     * como o render completo leva bem mais que o intervalo entre
     * prévias, nenhum intermediário publicava: o efeito só
     * aparecia ao soltar o dedo. Ver [LatestOnlyQueue] e
     * [RetouchLiveComposer].
     */
    private var retouchLiveSession: RetouchLiveSession? = null
    private val retouchPreviewQueue =
        LatestOnlyQueue<RetouchPreviewRequest>()
    private var retouchPreviewJob: Job? = null

    /** Pedido de prévia do retoque: traços + receita do momento. */
    private data class RetouchPreviewRequest(
        val strokes: List<RetouchStroke>,
        val recipe: Recipe,
        /** Geração do render na submissão: só publica se ela seguir atual. */
        val generation: Int = 0
    )

    /**
     * Cache do pincel ao vivo. A chave é tudo que NÃO muda
     * durante o arrasto (foto, máscara, receita sem os traços,
     * geometria): mudou qualquer um, a sessão reconstrói com uma
     * composição completa. [retouchedAlpha] é a máscara crua com
     * os traços já carimbados, mutada só com o pedaço novo de
     * cada movimento.
     */
    private class RetouchLiveSession(
        val bitmap: Bitmap,
        val mask: AlphaMask,
        val recipeSansRetouch: Recipe,
        val geometry: Geometry,
        val composer: RetouchLiveComposer,
        var appliedStrokes: List<RetouchStroke>,
        var retouchedAlpha: FloatArray,
        var similarPixels: IntArray? = null
    )

    /**
     * Receita de prévia (hold-peek de preset/LUT e comparar com escopo
     * de Níveis/Balanço/RGB): substitui a receita SÓ no render — o
     * estado (sliders, histórico) continua mostrando a receita real.
     * Vive só enquanto o dedo segura; qualquer draft/commit limpa.
     */
    private var compareOverride: Recipe? = null

    /** Último LUT apagado + sua grade, para o "Desfazer" do snackbar. */
    private var lastDeletedLut: Pair<UserLut, LutGrid>? = null

    /**
     * Últimos 3 bitmaps renderizados. A tela pode estar mostrando o
     * atual ou o anterior (uma recomposição em voo pode ler o estado
     * antigo) — reciclar só o de três renders atrás é seguro. Reciclar
     * o anterior imediatamente correria o risco de desenhar um bitmap
     * reciclado.
     */
    private val renderedRing = ArrayDeque<Bitmap>()

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            entitlementRepository.isPro.collect { isPro ->
                _uiState.update { it.copy(isPro = isPro) }
            }
        }
        viewModelScope.launch {
            presetRepository.presets.collect { presets ->
                _uiState.update { it.copy(presets = presets) }
            }
        }
        viewModelScope.launch {
            appContext.appDataStore.data
                .map { prefs -> prefs[PreferenceKeys.ORIGINAL_HINT_SHOWN] ?: false }
                .collect { shown ->
                    _uiState.update { it.copy(originalHintShown = shown) }
                }
        }
        viewModelScope.launch {
            appContext.appDataStore.data
                .map { prefs ->
                    prefs[PreferenceKeys.RECENT_PRESET_IDS].orEmpty()
                        .split(",").filter { it.isNotBlank() }.take(4)
                }
                .collect { ids ->
                    _uiState.update { it.copy(recentPresetIds = ids) }
                }
        }
        viewModelScope.launch {
            appContext.appDataStore.data
                .map { prefs ->
                    prefs[PreferenceKeys.FAVORITE_PRESET_IDS].orEmpty()
                        .split(",").filter { it.isNotBlank() }
                }
                .collect { ids ->
                    _uiState.update { it.copy(favoritePresetIds = ids) }
                }
        }
        viewModelScope.launch {
            appContext.appDataStore.data
                .map { prefs ->
                    prefs[PreferenceKeys.RECENT_COLOR_HEXES].orEmpty()
                        .split(",").filter { it.isNotBlank() }.take(8)
                }
                .collect { hexes ->
                    _uiState.update { it.copy(recentColorHexes = hexes) }
                }
        }
        viewModelScope.launch {
            appContext.appDataStore.data
                .map { prefs -> prefs[PreferenceKeys.BACKGROUND_TRIAL_USED] ?: 0 }
                .collect { used ->
                    _uiState.update {
                        it.copy(
                            backgroundTrialRemaining =
                                (ProPolicy.FREE_AI_TRIAL_USES - used)
                                    .coerceAtLeast(0)
                        )
                    }
                }
        }
        viewModelScope.launch {
            appContext.appDataStore.data
                .map { prefs -> prefs[PreferenceKeys.FACE_TRIAL_USED] ?: 0 }
                .collect { used ->
                    _uiState.update {
                        it.copy(
                            faceTrialRemaining =
                                (ProPolicy.FREE_AI_TRIAL_USES - used)
                                    .coerceAtLeast(0)
                        )
                    }
                }
        }
        viewModelScope.launch {
            appContext.appDataStore.data
                .map { prefs -> prefs[PreferenceKeys.OBJECT_TRIAL_USED] ?: 0 }
                .collect { used ->
                    _uiState.update {
                        it.copy(
                            objectTrialRemaining =
                                (ProPolicy.FREE_AI_TRIAL_USES - used)
                                    .coerceAtLeast(0)
                        )
                    }
                }
        }
        refreshUserLuts()
    }

    // ---- Prévia por segurar (peek) e comparar com escopo ----

    /**
     * Liga/desliga a receita de prévia e re-renderiza. null = volta à
     * receita real. Usado pelo hold-peek de preset/LUT e pelo comparar
     * com escopo (Níveis/Balanço/RGB).
     */
    fun setCompareOverride(recipe: Recipe?) {
        compareOverride = recipe
        refreshRender()
    }

    /** Hold-peek de preset: mostra base+preset na foto grande enquanto segura. */
    fun peekPreset(preset: Preset?) {
        compareOverride = preset?.let { history.current.interpolatedTo(it.recipe, 1f) }
        refreshRender()
    }

    /** Hold-peek de LUT: mostra a receita atual com este LUT a 100%. */
    fun peekLut(lutId: String?) {
        compareOverride = lutId?.let { history.current.copy(lutId = it, lutIntensity = 1f) }
        refreshRender()
    }

    private fun clearCompareOverride() {
        compareOverride = null
    }

    /** A ferramenta atual mudou algo desde que foi aberta (para o X segurar 0,5s). */
    fun hasPanelChanges(): Boolean {
        val baseline = panelBaseline ?: return false
        return baseline.first != history.current || baseline.second != currentGeometry
    }

    /** A dica do gesto segurar-pra-ver-original foi exibida: nunca mais. */
    fun markOriginalHintShown() {
        if (_uiState.value.originalHintShown) return
        _uiState.update { it.copy(originalHintShown = true) }
        viewModelScope.launch {
            appContext.appDataStore.edit { prefs ->
                prefs[PreferenceKeys.ORIGINAL_HINT_SHOWN] = true
            }
        }
    }

    // ---- LUTs ----

    /** Aplica um LUT (ou tira, com null). Toque discreto: entra no histórico. */
    fun applyLut(lutId: String?) {
        clearAppliedPresetTracking()
        val current = history.current
        val intensity = if (lutId != null && lutId == current.lutId &&
            current.lutIntensity > 0f
        ) {
            current.lutIntensity
        } else {
            1f
        }
        val updated = current.copy(
            lutId = lutId,
            lutIntensity = if (lutId == null) 0f else intensity
        )
        history.commit(updated)
        persistDraft()
        _uiState.update {
            it.copy(
                recipe = updated,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        refreshRender()
    }

    /** Arrasto do slider de intensidade do LUT: preview sem histórico. */
    fun updateLutIntensity(intensity: Float) {
        clearAppliedPresetTracking()
        val blended = history.current.copy(lutIntensity = intensity.coerceIn(0f, 1f))
        history.preview(blended)
        _uiState.update { it.copy(recipe = blended) }
        refreshRender()
    }

    /** Fim do gesto de intensidade do LUT: confirma no histórico. */
    fun commitLutIntensity() {
        history.commit(history.current)
        persistDraft()
        _uiState.update {
            it.copy(canUndo = history.canUndo, canRedo = history.canRedo)
        }
        refreshRender()
    }

    /**
     * Importa um arquivo .cube: lê, converte para a grade 64³, salva
     * em arquivos do app e aplica na hora. O motivo de qualquer
     * recusa (formato, tamanho, leitura) vira mensagem na tela.
     */
    fun importLut(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = try {
                appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (e: Exception) {
                null
            }
            if (bytes == null || bytes.isEmpty() || bytes.size > MAX_CUBE_BYTES) {
                _uiState.update {
                    it.copy(message = appContext.getString(R.string.editor_error_read_file))
                }
                return@launch
            }
            when (val parsed = CubeParser.parse(String(bytes, Charsets.UTF_8))) {
                is CubeParseResult.Fail -> {
                    _uiState.update { it.copy(message = parsed.reason) }
                }
                is CubeParseResult.Ok -> {
                    val grid = LutGrid.fromCube(parsed.cube)
                    val id = sha256Hex(bytes)
                    val fileName = displayNameFor(uri) ?: "arquivo.cube"
                    val name = parsed.cube.title
                        ?: fileName.substringBeforeLast(".").ifBlank { "LUT importado" }
                    val saved = UserLutStore.save(
                        appContext, id, name, fileName, parsed.cube.size, grid
                    )
                    if (saved == null) {
                        _uiState.update {
                            it.copy(message = appContext.getString(R.string.editor_error_save_lut))
                        }
                    } else {
                        refreshUserLuts()
                        withContext(Dispatchers.Main) { applyLut(saved.id) }
                        _uiState.update {
                            it.copy(
                                message = appContext.getString(
                                    R.string.editor_lut_imported, saved.name
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    /** Apaga um LUT importado. Se ele estava aplicado, tira da foto. */
    fun deleteUserLut(lutId: String) {
        if (history.current.lutId == lutId) {
            applyLut(null)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val lut = _uiState.value.userLuts.firstOrNull { it.id == lutId }
            val grid = lut?.let { UserLutStore.loadGrid(appContext, lutId) }
            lastDeletedLut = if (lut != null && grid != null) lut to grid else null
            UserLutStore.delete(appContext, lutId)
            LutGrids.evict(lutId)
            refreshUserLuts()
        }
        // Sem message aqui: a tela mostra o snackbar com "Desfazer".
    }

    /** Desfaz o último apagar de LUT (re-salva o arquivo + a grade). */
    fun undoDeleteUserLut() {
        val (lut, grid) = lastDeletedLut ?: return
        lastDeletedLut = null
        viewModelScope.launch(Dispatchers.IO) {
            UserLutStore.save(appContext, lut.id, lut.name, lut.fileName, lut.cubeSize, grid)
            LutGrids.evict(lut.id)
            refreshUserLuts()
            _uiState.update {
                it.copy(message = appContext.getString(R.string.editor_lut_restored))
            }
        }
    }

    private fun refreshUserLuts() {
        viewModelScope.launch(Dispatchers.IO) {
            val luts = UserLutStore.list(appContext)
            _uiState.update { it.copy(userLuts = luts) }
        }
    }

    private fun displayNameFor(uri: Uri): String? {
        return try {
            val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
            appContext.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index < 0) null else cursor.getString(index)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    companion object {
        /** Um .cube 64³ tem ~800 KB; 8 MB é folga sem abrir a porta. */
        private const val MAX_CUBE_BYTES: Int = 8 * 1024 * 1024
    }

    // ---- Efeitos artísticos ----

    /** Aplica um efeito artístico (ou tira, com null). Toque discreto: entra no histórico. */
    fun applyArtistic(effectId: String?) {
        clearAppliedPresetTracking()
        val current = history.current
        val intensity = if (effectId != null && effectId == current.artisticEffect &&
            current.artisticIntensity > 0f
        ) {
            current.artisticIntensity
        } else {
            1f
        }
        val updated = current.copy(
            artisticEffect = effectId,
            artisticIntensity = if (effectId == null) 1f else intensity
        )
        history.commit(updated)
        persistDraft()
        _uiState.update {
            it.copy(
                recipe = updated,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        refreshRender()
    }

    /** Arrasto do slider de intensidade do efeito: preview sem histórico. */
    fun updateArtisticIntensity(intensity: Float) {
        clearAppliedPresetTracking()
        val blended = history.current.copy(artisticIntensity = intensity.coerceIn(0f, 1f))
        history.preview(blended)
        _uiState.update { it.copy(recipe = blended) }
        refreshRender()
    }

    /** Fim do gesto de intensidade do efeito: confirma no histórico. */
    fun commitArtisticIntensity() {
        history.commit(history.current)
        persistDraft()
        _uiState.update {
            it.copy(canUndo = history.canUndo, canRedo = history.canRedo)
        }
        refreshRender()
    }

    fun openPhoto(uri: Uri) {
        val currentUri = _uiState.value.photoUri
        if (currentUri == uri && _uiState.value.preview != null) return
        try {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            // Nem todo provedor concede permissão persistível; a edição da
            // sessão atual continua funcionando com a permissão temporária.
        }
        renderJob?.cancel()
        // Uma persistência adiada da foto anterior não pode disparar
        // depois da troca — ela salvaria o estado novo com valores velhos.
        deferredPersistJob?.cancel()
        deferredPersistJob = null
        recyclePreview()
        history.reset()
        appliedPreset = null
        presetBaseRecipe = null
        currentGeometry = Geometry.IDENTITY
        currentTextOverlays = emptyList()
        cropPreviewMode = false
        panelBaseline = null
        panelBaselineTool = null
        maskJob?.cancel()
        maskJob = null
        subjectMask = null
        subjectMaskUri = null
        transformedMaskCache = null
        backgroundPanelOpen = false
        faceJob?.cancel()
        faceJob = null
        faceGeometries = null
        faceGeometriesUri = null
        objectJob?.cancel()
        objectJob = null
        erasedBaseCache?.let { (_, _, cached) ->
            if (cached !== previewBitmap && !cached.isRecycled) {
                cached.recycle()
            }
        }
        erasedBaseCache = null
        facePanelOpen = false
        faceAutoBaseline = null
        faceBaseCache = null
        facePreviewQueue.reset()
        clearCompareOverride()
        _uiState.update {
            it.copy(
                photoUri = uri,
                preview = null,
                editedPreview = null,
                recipe = Recipe.IDENTITY,
                geometry = Geometry.IDENTITY,
                textOverlays = emptyList(),
                canUndo = false,
                canRedo = false,
                isLoadingPhoto = true,
                exportedUri = null,
                appliedPresetName = null,
                presetIntensity = 1f,
                paletteColors = emptyList(),
                backgroundStatus = BackgroundToolStatus.IDLE,
                faceStatus = FaceToolStatus.IDLE,
                faceAutoActive = false,
                faceAnalyzing = false
            )
        }
        viewModelScope.launch {
            // A cópia local é o que faz o rascunho sobreviver à
            // permissão do seletor (0.15.14): sem ela, a URI da galeria
            // deixa de abrir horas depois e o rascunho morre — o cartão
            // mostrava a foto (miniatura salva) mas o editor não abria.
            val effectiveUri = withContext(Dispatchers.IO) {
                DraftPhotoStore.ensureCopy(appContext, uri)
            }
            val allDrafts = draftRepository.drafts.first()
            val draft = allDrafts
                .firstOrNull { it.photoUri == uri.toString() }
                ?: allDrafts.firstOrNull { it.photoUri == effectiveUri.toString() }
            // O rascunho era da URI da galeria e agora há cópia local:
            // re-aponta o rascunho para a cópia (a linha velha some,
            // para não duplicar o cartão).
            if (draft != null && draft.photoUri == uri.toString() &&
                effectiveUri.toString() != uri.toString()
            ) {
                draftRepository.deleteDraft(draft.id)
                draftRepository.saveDraft(
                    effectiveUri.toString(), draft.recipe, draft.geometry, draft.textOverlays
                )
                DraftThumbnails.delete(appContext, uri.toString())
            }
            val draftRecipe = draft?.recipe
            val draftGeometry = draft?.geometry ?: Geometry.IDENTITY
            val draftTextOverlays = draft?.textOverlays ?: emptyList()
            val bitmap = withContext(Dispatchers.Default) {
                BitmapLoader.decodePreview(appContext, effectiveUri)
            }
            if (bitmap == null) {
                _uiState.update {
                    it.copy(
                        isLoadingPhoto = false,
                        message = appContext.getString(R.string.editor_error_open_photo),
                        photoOpenFailed = true
                    )
                }
                return@launch
            }
            previewBitmap = bitmap
            autoBaseline = null
            val startRecipe = (draftRecipe ?: Recipe.IDENTITY).clamped()
            history.reset(startRecipe)
            currentGeometry = draftGeometry.clamped()
            currentTextOverlays = draftTextOverlays.map { it.clamped() }
            _uiState.update {
                it.copy(
                    photoUri = effectiveUri,
                    preview = bitmap.asImageBitmap(),
                    recipe = startRecipe,
                    geometry = currentGeometry,
                    textOverlays = currentTextOverlays,
                    textDraftVersion = it.textDraftVersion + 1,
                    isLoadingPhoto = false,
                    autoApplied = false
                )
            }
            // Cores da foto (Fase 1): extração fora da thread de UI.
            // Se outra foto abrir no meio, o resultado velho é
            // descartado — nunca pode pintar a faixa com a foto errada.
            viewModelScope.launch(Dispatchers.Default) {
                val colors = try {
                    if (bitmap.isRecycled || previewBitmap !== bitmap) {
                        emptyList()
                    } else {
                        PhotoPalette.extract(bitmap)
                    }
                } catch (e: Exception) {
                    emptyList()
                }
                if (previewBitmap === bitmap) {
                    _uiState.update { it.copy(paletteColors = colors) }
                }
            }
            // Rascunho com fundo removido: a máscara não mora no
            // rascunho, recalcula agora (estado no painel se falhar).
            if (startRecipe.background.applied) {
                ensureSubjectMask()
            }
            // Rascunho com retoque: rosto/máscaras recalculam
            // agora (estado no painel se não achar rosto).
            if (startRecipe.face.isApplied) {
                ensureFaces()
            }
            refreshRender()
        }
    }

    /**
     * Automático de um toque (11/12): analisa a foto original
     * (amostra reduzida, fora da thread principal) e ajusta
     * Luz/Cor num passo do histórico. Tocar de novo — ou no
     * Desfazer do selo — restaura exatamente os campos que ele
     * mexeu. Mexer manualmente em Luz/Cor aposenta o selo (ver
     * [updateRecipeDraft]): o ajuste vira do usuário.
     */
    fun toggleAuto() {
        val baseline = autoBaseline
        if (_uiState.value.autoApplied && baseline != null) {
            val restored = AutoAdjust.restore(history.current, baseline)
            autoBaseline = null
            history.commit(restored)
            clearAppliedPresetTracking()
            clearCompareOverride()
            persistDraft()
            _uiState.update {
                it.copy(
                    recipe = restored,
                    autoApplied = false,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo
                )
            }
            refreshRender()
            return
        }
        val bitmap = previewBitmap ?: return
        viewModelScope.launch {
            val stats = withContext(Dispatchers.Default) {
                if (bitmap.isRecycled || previewBitmap !== bitmap) {
                    null
                } else {
                    val sample = samplePixels(bitmap)
                    if (sample == null) null else AutoAdjust.statsFromPixels(sample)
                }
            } ?: return@launch
            if (previewBitmap !== bitmap) return@launch
            val before = history.current
            val adjusted = AutoAdjust.apply(before, stats)
            autoBaseline = before
            history.commit(adjusted)
            clearAppliedPresetTracking()
            clearCompareOverride()
            persistDraft()
            _uiState.update {
                it.copy(
                    recipe = adjusted,
                    autoApplied = true,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo
                )
            }
            refreshRender()
        }
    }

    /** Pixels de uma amostra de no máximo 160px do lado maior. */
    private fun samplePixels(bitmap: Bitmap): IntArray? {
        return try {
            val maxSide = maxOf(bitmap.width, bitmap.height)
            val scaled = if (maxSide <= 160) {
                bitmap
            } else {
                val scale = 160f / maxSide
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }
            val pixels = IntArray(scaled.width * scaled.height)
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            if (scaled !== bitmap) scaled.recycle()
            pixels
        } catch (e: Exception) {
            null
        }
    }

    /** Aposenta o selo do Automático sem mexer na receita. */
    private fun clearAutoTracking() {
        autoBaseline = null
        if (_uiState.value.autoApplied) {
            _uiState.update { it.copy(autoApplied = false) }
        }
    }

    /** Arrasto de slider: atualiza o preview sem entrar no histórico. */
    fun updateRecipeDraft(recipe: Recipe) {
        // Mexeu em Luz/Cor na mão: o selo do Automático sai e o
        // ajuste passa a ser do usuário (sem restaurar nada).
        if (_uiState.value.autoApplied &&
            AutoAdjust.lightColorChanged(history.current, recipe)
        ) {
            clearAutoTracking()
        }
        history.preview(recipe)
        clearAppliedPresetTracking()
        clearCompareOverride()
        _uiState.update { it.copy(recipe = history.current) }
        refreshRender()
    }

    /** Fim do gesto: confirma a edição no histórico e salva o rascunho. */
    fun commitRecipe() {
        history.commit(history.current)
        clearCompareOverride()
        persistDraft()
        _uiState.update {
            it.copy(canUndo = history.canUndo, canRedo = history.canRedo)
        }
        refreshRender()
    }

    fun undo() {
        val recipe = history.undo() ?: return
        if (recipe.background.applied) ensureSubjectMask()
        if (recipe.face.isApplied) ensureFaces()
        faceAutoBaseline = null
        _uiState.update { it.copy(faceAutoActive = false) }
        clearAutoTracking()
        clearAppliedPresetTracking()
        clearCompareOverride()
        persistDraft()
        _uiState.update {
            it.copy(
                recipe = recipe,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        refreshRender()
    }

    fun redo() {
        val recipe = history.redo() ?: return
        if (recipe.background.applied) ensureSubjectMask()
        if (recipe.face.isApplied) ensureFaces()
        faceAutoBaseline = null
        _uiState.update { it.copy(faceAutoActive = false) }
        clearAutoTracking()
        clearAppliedPresetTracking()
        clearCompareOverride()
        persistDraft()
        _uiState.update {
            it.copy(
                recipe = recipe,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        refreshRender()
    }

    fun resetAdjustments() {
        history.commit(Recipe.IDENTITY)
        faceAutoBaseline = null
        _uiState.update { it.copy(faceAutoActive = false) }
        clearAutoTracking()
        clearAppliedPresetTracking()
        clearCompareOverride()
        currentGeometry = Geometry.IDENTITY
        currentTextOverlays = emptyList()
        persistDraftNow()
        _uiState.update {
            it.copy(
                recipe = Recipe.IDENTITY,
                geometry = Geometry.IDENTITY,
                textOverlays = emptyList(),
                textDraftVersion = it.textDraftVersion + 1,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                appliedPresetName = null,
                presetIntensity = 1f,
            )
        }
        refreshRender()
    }

    // ---- Geometria (sessão; sem histórico próprio) ----

    /** Atualiza a geometria e re-renderiza. Vale para arrasto e botão. */
    fun updateGeometry(geometry: Geometry) {
        currentGeometry = geometry.clamped()
        clearCompareOverride()
        _uiState.update { it.copy(geometry = currentGeometry) }
        refreshRender()
        scheduleDraftPersist()
    }

    /**
     * Texto sobre a foto (0.15.7): a tela chama a cada mudança (tecla,
     * arrasto, pinça) e o rascunho acompanha. Sem efeito quando nada
     * mudou — o efeito da tela dispara também na primeira composição.
     */
    fun updateTextOverlays(overlays: List<TextOverlay>) {
        val clamped = overlays.map { it.clamped() }
        if (clamped == currentTextOverlays) return
        currentTextOverlays = clamped
        _uiState.update { it.copy(textOverlays = clamped) }
        scheduleDraftPersist()
    }

    /**
     * Restaura a lista de texto vinda do ViewModel (0.15.13): só para
     * o "Desfazer" da limpeza total — a tela adota a lista porque a
     * versão muda. A ida (updateTextOverlays) nunca muda a versão.
     */
    fun restoreTextOverlays(overlays: List<TextOverlay>) {
        val clamped = overlays.map { it.clamped() }
        if (clamped == currentTextOverlays) return
        currentTextOverlays = clamped
        _uiState.update {
            it.copy(
                textOverlays = clamped,
                textDraftVersion = it.textDraftVersion + 1
            )
        }
        scheduleDraftPersist()
    }

    // ---- Remover fundo (ML Kit no aparelho) ----

    /**
     * Painel do Remover fundo abriu: segmenta (se ainda não tem
     * máscara) e, quando ela ficar pronta, aplica o fundo escolhido
     * — abrir a ferramenta já mostra o recorte, como no preview. O
     * uso de prova só desconta ao confirmar (✓ ou sair da
     * ferramenta), nunca aqui; o X descarta sem descontar.
     */
    fun onBackgroundPanelOpened() {
        backgroundPanelOpen = true
        if (canUseBackgroundRemoval()) {
            ensureSubjectMask()
            maybeAutoApplyBackground()
        }
    }

    fun onBackgroundPanelClosed() {
        backgroundPanelOpen = false
    }

    /** Tentar de novo depois de baixar o modelo / falhar. */
    fun retryBackgroundRemoval() {
        if (!canUseBackgroundRemoval()) return
        _uiState.update { it.copy(backgroundStatus = BackgroundToolStatus.IDLE) }
        ensureSubjectMask()
    }

    private fun canUseBackgroundRemoval(): Boolean =
        _uiState.value.isPro ||
            _uiState.value.backgroundTrialRemaining > 0 ||
            history.current.background.applied

    private fun maybeAutoApplyBackground() {
        if (!backgroundPanelOpen) return
        if (subjectMask == null) return
        if (history.current.background.applied) return
        if (!canUseBackgroundRemoval()) return
        updateBackground(
            history.current.background.copy(applied = true),
            commit = true
        )
    }

    /**
     * Muda a escolha do fundo. [commit] = toque discreto (tipo/cor)
     * entra no histórico e no rascunho; arrasto do slider de borda
     * vai como draft e confirma no fim do gesto, igual aos outros
     * sliders. Não mexe no selo do Automático nem no preset.
     */
    fun updateBackground(settings: BackgroundRemoval, commit: Boolean) {
        val recipe = history.current.copy(background = settings.clamped())
        if (commit) {
            history.commit(recipe)
            persistDraft()
            _uiState.update {
                it.copy(
                    recipe = history.current,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo
                )
            }
        } else {
            history.preview(recipe)
            _uiState.update { it.copy(recipe = history.current) }
        }
        if (settings.applied) ensureSubjectMask()
        refreshRender()
    }

    /** Fim do arrasto do slider de borda. */
    fun commitBackground() {
        history.commit(history.current)
        persistDraft()
        _uiState.update {
            it.copy(canUndo = history.canUndo, canRedo = history.canRedo)
        }
        refreshRender()
    }


    // ---- Retoque de rosto (ML Kit no aparelho) ----

    /**
     * Painel do Retoque abriu: detecta os rostos (se ainda não
     * tem). Nada é aplicado no escuro: sem rosto, o painel
     * avisa e os controles não mexem na foto. O uso de prova
     * só desconta ao confirmar (✓ ou sair da ferramenta),
     * nunca aqui; o X descarta sem descontar.
     */
    fun onFacePanelOpened() {
        facePanelOpen = true
        if (canUseFaceRetouch()) ensureFaces()
    }

    fun onFacePanelClosed() {
        facePanelOpen = false
    }

    /** Tentar de novo depois de baixar o modelo / falhar. */
    fun retryFaceDetection() {
        if (!canUseFaceRetouch()) return
        _uiState.update { it.copy(faceStatus = FaceToolStatus.IDLE) }
        ensureFaces()
    }

    private fun canUseFaceRetouch(): Boolean =
        _uiState.value.isPro ||
            _uiState.value.faceTrialRemaining > 0 ||
            history.current.face.isApplied

    /**
     * Muda o retoque. Arrasto de slider/corretor vai como draft
     * pela fila ao vivo (sem histórico); [commit] = fim do gesto
     * ou toque discreto, entra no histórico e no rascunho.
     * Mexer na mão aposenta o estado Auto (os valores viram do
     * usuário), sem restaurar nada.
     */
    fun updateFace(settings: FaceRetouch, commit: Boolean) {
        if (_uiState.value.faceAutoActive) {
            faceAutoBaseline = null
            _uiState.update { it.copy(faceAutoActive = false) }
        }
        val recipe = history.current.copy(face = settings.clamped())
        if (commit) {
            history.commit(recipe)
            persistDraft()
            _uiState.update {
                it.copy(
                    recipe = history.current,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo
                )
            }
            if (settings.isApplied) ensureFaces()
            refreshRender()
        } else {
            history.preview(recipe)
            _uiState.update { it.copy(recipe = history.current) }
            if (settings.isApplied && faceGeometries == null) {
                ensureFaces()
                refreshRender()
            } else {
                submitFacePreview(recipe)
            }
        }
    }

    /** Fim do gesto do slider/corretor: confirma no histórico. */
    fun commitFace() {
        history.commit(history.current)
        persistDraft()
        _uiState.update {
            it.copy(canUndo = history.canUndo, canRedo = history.canRedo)
        }
        refreshRender()
    }

    /**
     * Auto de um toque: analisa o rosto (dose medida da foto +
     * correções conservadoras) e aplica num passo do histórico.
     * Tocar de novo recalcula a partir da base de antes do
     * Auto — nunca empilha dose nem correção. O Desfazer do
     * Auto ([undoFaceAuto]) volta à base, correções incluídas.
     * Dentro do mesmo uso Pro: sem desconto separado.
     */
    fun applyFaceAuto() {
        if (!canUseFaceRetouch()) return
        val bitmap = previewBitmap ?: return
        if (_uiState.value.faceAnalyzing) return
        val geometries = faceGeometries
        if (geometries.isNullOrEmpty()) {
            ensureFaces()
            return
        }
        // Base: se o Auto já vale, recalcula dela (não empilha).
        val base = faceAutoBaseline ?: history.current.face
        _uiState.update { it.copy(faceAnalyzing = true) }
        viewModelScope.launch {
            val analysis = withContext(Dispatchers.Default) {
                if (bitmap.isRecycled || previewBitmap !== bitmap) {
                    null
                } else {
                    try {
                        FaceRetouchRenderer.analyzeAuto(bitmap, geometries)
                    } catch (e: Exception) {
                        null
                    }
                }
            }
            _uiState.update { it.copy(faceAnalyzing = false) }
            if (analysis == null || previewBitmap !== bitmap) {
                return@launch
            }
            val (dose, autoCorrections) = analysis
            // Correções manuais da base ficam; as automáticas
            // antigas saem e entram as novas (sem duplicar perto
            // de uma manual).
            val manual = base.corrections.filter { !it.auto }
            val fresh = autoCorrections.filter { candidate ->
                manual.none { existing ->
                    val dx = existing.x - candidate.x
                    val dy = existing.y - candidate.y
                    dx * dx + dy * dy < 0.0016f
                }
            }
            val settings = FaceRetouch(
                skin = dose.skin,
                teeth = dose.teeth,
                eyes = dose.eyes,
                corrections = manual + fresh
            ).clamped()
            faceAutoBaseline = base
            val recipe = history.current.copy(face = settings)
            history.commit(recipe)
            persistDraft()
            _uiState.update {
                it.copy(
                    recipe = history.current,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo,
                    faceAutoActive = true
                )
            }
            refreshRender()
        }
    }

    /** Desfazer do Auto: volta ao retoque de antes dele. */
    fun undoFaceAuto() {
        val base = faceAutoBaseline ?: return
        faceAutoBaseline = null
        val recipe = history.current.copy(face = base)
        history.commit(recipe)
        persistDraft()
        _uiState.update {
            it.copy(
                recipe = history.current,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                faceAutoActive = false
            )
        }
        refreshRender()
    }

    /**
     * Desconta um uso de prova do Retoque se esta sessão da
     * ferramenta aplicou o retoque pela primeira vez (base sem
     * retoque → atual com retoque), fora do Pro. Chamado no ✓
     * e ao sair da ferramenta pelo trilho. Idempotente: depois
     * de descontar, a base passa a ser o estado atual. Já
     * aplicado continua ajustável/exportável sem prova.
     */
    fun settleFaceTrial() {
        val baseline = panelBaseline ?: return
        if (baseline.first.face.isApplied) return
        if (!history.current.face.isApplied) return
        if (_uiState.value.isPro) return
        if (_uiState.value.faceTrialRemaining <= 0) return
        panelBaseline = history.current to currentGeometry
        _uiState.update {
            it.copy(
                faceTrialRemaining =
                    (it.faceTrialRemaining - 1).coerceAtLeast(0)
            )
        }
        viewModelScope.launch {
            try {
                appContext.appDataStore.edit { prefs ->
                    val used = prefs[PreferenceKeys.FACE_TRIAL_USED] ?: 0
                    prefs[PreferenceKeys.FACE_TRIAL_USED] =
                        (used + 1).coerceAtMost(ProPolicy.FREE_AI_TRIAL_USES)
                }
            } catch (e: Exception) {
                // Contador é conveniência de cobrança de prova:
                // falhar aqui não pode quebrar a edição.
            }
        }
    }

    /**
     * Garante os rostos da foto atual: detecta fora da thread
     * de UI sobre o bitmap de preview. Resultado de foto
     * trocada no meio é descartado pelo URI capturado.
     */
    private fun ensureFaces() {
        val uri = _uiState.value.photoUri ?: return
        if (faceGeometries != null &&
            faceGeometriesUri == uri.toString()
        ) {
            if (_uiState.value.faceStatus != FaceToolStatus.READY) {
                _uiState.update {
                    it.copy(faceStatus = FaceToolStatus.READY)
                }
            }
            return
        }
        if (faceJob?.isActive == true) return
        val bitmap = previewBitmap ?: return
        if (bitmap.isRecycled) return
        val status = _uiState.value.faceStatus
        if (status == FaceToolStatus.NO_FACE ||
            status == FaceToolStatus.FAILED ||
            status == FaceToolStatus.DOWNLOADING_MODEL
        ) {
            return
        }
        _uiState.update { it.copy(faceStatus = FaceToolStatus.WORKING) }
        faceJob = viewModelScope.launch(Dispatchers.Default) {
            val outcome = FaceDetectionEngine.detect(appContext, bitmap)
            if (_uiState.value.photoUri?.toString() != uri.toString()) {
                return@launch
            }
            when (outcome) {
                is FaceDetectionOutcome.Ready -> {
                    faceGeometries = outcome.faces
                    faceGeometriesUri = uri.toString()
                    _uiState.update {
                        it.copy(faceStatus = FaceToolStatus.READY)
                    }
                    refreshRender()
                }
                FaceDetectionOutcome.NoFace -> {
                    _uiState.update {
                        it.copy(faceStatus = FaceToolStatus.NO_FACE)
                    }
                }
                FaceDetectionOutcome.ModelDownloading -> {
                    _uiState.update {
                        it.copy(
                            faceStatus =
                                FaceToolStatus.DOWNLOADING_MODEL
                        )
                    }
                }
                FaceDetectionOutcome.Failed -> {
                    _uiState.update {
                        it.copy(faceStatus = FaceToolStatus.FAILED)
                    }
                }
            }
        }
    }

    /**
     * Entrega a prévia do retoque à fila coalescente (mesma
     * lição do pincel ao vivo: render em voo nunca é cancelado
     * pelo movimento seguinte — o intermediário publica).
     */
    private fun submitFacePreview(recipe: Recipe) {
        val request = FacePreviewRequest(recipe, renderGeneration)
        val owner = facePreviewQueue.submit(request) ?: return
        facePreviewJob = viewModelScope.launch(Dispatchers.Default) {
            var current: FacePreviewRequest? = request
            while (current != null) {
                val active = current
                val published = try {
                    renderFaceLive(active.recipe)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (published != null &&
                    active.generation == renderGeneration
                ) {
                    val (bitmap, histogram, histogramRgb) = published
                    synchronized(renderedRing) {
                        if (active.generation == renderGeneration) {
                            if (bitmap !== previewBitmap &&
                                bitmap !== erasedBaseCache?.third
                            ) {
                                renderedRing.addLast(bitmap)
                                while (renderedRing.size > 3) {
                                    renderedRing.removeFirst().recycle()
                                }
                            }
                            _uiState.update {
                                it.copy(
                                    editedPreview = bitmap.asImageBitmap(),
                                    histogram = histogram,
                                    histogramRgb = histogramRgb
                                )
                            }
                        } else if (bitmap !== previewBitmap &&
                            bitmap !== erasedBaseCache?.third
                        ) {
                            bitmap.recycle()
                        }
                    }
                }
                current = facePreviewQueue.next(owner)
            }
        }
    }

    /**
     * Um passo do retoque ao vivo: foto com cor em cache (só
     * reconstrói se a receita sem retoque/fundo mudou), retoque
     * aplicado, geometria e fundo na mesma ordem do render
     * completo e da exportação.
     */
    private suspend fun renderFaceLive(
        recipe: Recipe
    ): Triple<Bitmap, List<Float>, List<List<Float>>>? {
        val bitmap = previewBitmap ?: return null
        if (bitmap.isRecycled) return null
        val geometries = faceGeometries ?: return null
        val effectiveGeometry = if (cropPreviewMode) {
            currentGeometry.withoutCrop()
        } else {
            currentGeometry
        }
        // Apagar objeto entra antes da cor (ordem única):
        // a fonte do retoque ao vivo já vem apagada.
        val source = erasedBaseOrNull(recipe) ?: bitmap
        val colorKey = recipe.copy(
            background = BackgroundRemoval.IDENTITY,
            face = FaceRetouch.IDENTITY
        )
        val cached = faceBaseCache
        val base = if (cached != null && cached.first == colorKey &&
            !cached.second.isRecycled
        ) {
            cached.second
        } else {
            val built = if (colorKey.copy(
                    objectErase = ObjectErase.IDENTITY
                ).isIdentity()
            ) {
                source
            } else {
                PhotoExporter.renderWithEngine(
                    source, recipe, lutGridFor(recipe)
                )
            }
            if (cached != null && cached.second !== bitmap &&
                cached.second !== source &&
                cached.second !== built
            ) {
                cached.second.recycle()
            }
            faceBaseCache = colorKey to built
            built
        }
        val faced = FaceRetouchRenderer.apply(
            base, recipe.face, geometries
        )
        val geometryApplied =
            GeometryTransform.apply(faced, effectiveGeometry)
        if (geometryApplied !== faced && faced !== source) {
            faced.recycle()
        }
        val histogram = Histogram.compute(geometryApplied)
        val histogramRgb = Histogram.computeRgb(geometryApplied)
        val mask = if (recipe.background.applied) {
            transformedMask(effectiveGeometry, recipe.background.retouch)
        } else {
            null
        }
        val final = if (mask != null) {
            val composed = BackgroundComposer.compose(
                geometryApplied, mask, recipe.background,
                checkerboard = true
            )
            if (composed !== geometryApplied &&
                geometryApplied !== bitmap &&
                geometryApplied !== source
            ) {
                geometryApplied.recycle()
            }
            composed
        } else {
            geometryApplied
        }
        return Triple(final, histogram, histogramRgb)
    }

    // ---- Apagar objeto (MI-GAN no aparelho) ----

    /**
     * Aba Objeto abriu: garante o modelo (baixa ~28 MB na
     * primeira vez, com progresso; depois é só conferir o
     * hash). O uso de prova só desconta ao confirmar com
     * apagada feita, nunca aqui nem no download.
     */
    fun onObjectPanelOpened() {
        objectPanelOpen = true
        if (canUseObjectErase()) ensureObjectModel()
    }

    fun onObjectPanelClosed() {
        objectPanelOpen = false
    }

    /** Tentar de novo depois de falhar o download/apagada. */
    fun retryObjectErase() {
        if (!canUseObjectErase()) return
        _uiState.update { it.copy(objectStatus = ObjectToolStatus.IDLE) }
        ensureObjectModel()
    }

    private fun canUseObjectErase(): Boolean =
        _uiState.value.isPro ||
            _uiState.value.objectTrialRemaining > 0 ||
            history.current.objectErase.isApplied

    private fun ensureObjectModel() {
        if (_uiState.value.objectStatus == ObjectToolStatus.READY ||
            _uiState.value.objectStatus ==
            ObjectToolStatus.DOWNLOADING_MODEL ||
            _uiState.value.objectStatus == ObjectToolStatus.PROCESSING
        ) {
            return
        }
        if (objectJob?.isActive == true) return
        _uiState.update {
            it.copy(
                objectStatus = ObjectToolStatus.DOWNLOADING_MODEL,
                objectDownloadProgress = 0f
            )
        }
        objectJob = viewModelScope.launch(Dispatchers.IO) {
            val result = MiganModel.ensure(appContext) { progress ->
                _uiState.update {
                    it.copy(objectDownloadProgress = progress)
                }
            }
            _uiState.update {
                it.copy(
                    objectStatus = when (result) {
                        is MiganModel.EnsureResult.Ready ->
                            ObjectToolStatus.READY
                        MiganModel.EnsureResult.Failed ->
                            ObjectToolStatus.FAILED
                    },
                    objectDownloadProgress = 1f
                )
            }
        }
    }

    /**
     * Botão Apagar: roda o MI-GAN sobre a foto com as
     * apagadas anteriores + esta, e só então a apagada entra
     * na receita (um passo do histórico). Área grande demais
     * ou falha do modelo = mensagem e nada aplicado (a
     * pintura fica na tela para ajustar). Devolve false só
     * quando nem começou (sem pintura/sem prova).
     */
    fun eraseObject(strokes: List<ObjectPaintStroke>): Boolean {
        if (!canUseObjectErase()) return false
        val bitmap = previewBitmap ?: return false
        val uri = _uiState.value.photoUri ?: return false
        if (strokes.none { it.paint && it.points.isNotEmpty() }) {
            return false
        }
        if (_uiState.value.objectStatus ==
            ObjectToolStatus.PROCESSING ||
            _uiState.value.objectStatus ==
            ObjectToolStatus.DOWNLOADING_MODEL
        ) {
            return false
        }
        val settings = history.current.objectErase.copy(
            erasures = history.current.objectErase.erasures +
                ObjectErasure(strokes)
        ).clamped()
        _uiState.update {
            it.copy(objectStatus = ObjectToolStatus.PROCESSING)
        }
        objectJob = viewModelScope.launch(Dispatchers.Default) {
            // Cobertura antes do modelo: pintar metade da foto
            // é aviso curto, não resultado lixo.
            val mask = ObjectEraseMath.rasterize(
                strokes, bitmap.width, bitmap.height
            )
            if (ObjectEraseMath.coverage(mask) >
                ObjectErase.MAX_COVERAGE
            ) {
                _uiState.update {
                    it.copy(
                        objectStatus = ObjectToolStatus.READY,
                        message = appContext.getString(
                            R.string.editor_object_too_big
                        )
                    )
                }
                return@launch
            }
            val outcome = ObjectEraseEngine.applyAll(
                appContext, bitmap, settings
            ) { progress ->
                _uiState.update {
                    it.copy(objectDownloadProgress = progress)
                }
            }
            if (_uiState.value.photoUri?.toString() !=
                uri.toString() || previewBitmap !== bitmap
            ) {
                if (outcome is ObjectEraseEngine.Outcome.Ready &&
                    outcome.bitmap !== bitmap
                ) {
                    outcome.bitmap.recycle()
                }
                return@launch
            }
            when (outcome) {
                is ObjectEraseEngine.Outcome.Ready -> {
                    erasedBaseCache = Triple(
                        uri.toString(), settings, outcome.bitmap
                    )
                    val recipe = history.current.copy(
                        objectErase = settings
                    )
                    history.commit(recipe)
                    persistDraft()
                    _uiState.update {
                        it.copy(
                            recipe = history.current,
                            canUndo = history.canUndo,
                            canRedo = history.canRedo,
                            objectStatus = ObjectToolStatus.READY
                        )
                    }
                    refreshRender()
                }
                ObjectEraseEngine.Outcome.TooBig -> {
                    _uiState.update {
                        it.copy(
                            objectStatus = ObjectToolStatus.READY,
                            message = appContext.getString(
                                R.string.editor_object_too_big
                            )
                        )
                    }
                }
                ObjectEraseEngine.Outcome.Failed -> {
                    _uiState.update {
                        it.copy(
                            objectStatus = ObjectToolStatus.FAILED,
                            message = appContext.getString(
                                R.string.editor_object_failed
                            )
                        )
                    }
                }
            }
        }
        return true
    }

    /**
     * Bitmap com as apagadas aplicadas (cache da sessão), ou
     * null se ainda não calculou — aí dispara o cálculo e o
     * render mostra a foto como está até ficar pronto
     * (reabrir rascunho com apagada). Falha vira estado do
     * painel, sem fingir que apagou.
     */
    private fun erasedBaseOrNull(recipe: Recipe): Bitmap? {
        if (!recipe.objectErase.isApplied) return null
        val uri = _uiState.value.photoUri?.toString() ?: return null
        val cached = erasedBaseCache
        if (cached != null && cached.first == uri &&
            cached.second == recipe.objectErase &&
            !cached.third.isRecycled
        ) {
            return cached.third
        }
        ensureErasedBase(recipe.objectErase)
        return null
    }

    private fun ensureErasedBase(settings: ObjectErase) {
        if (objectJob?.isActive == true) return
        val bitmap = previewBitmap ?: return
        val uri = _uiState.value.photoUri ?: return
        _uiState.update {
            it.copy(objectStatus = ObjectToolStatus.PROCESSING)
        }
        objectJob = viewModelScope.launch(Dispatchers.Default) {
            val outcome = ObjectEraseEngine.applyAll(
                appContext, bitmap, settings
            ) { progress ->
                _uiState.update {
                    it.copy(objectDownloadProgress = progress)
                }
            }
            if (_uiState.value.photoUri?.toString() !=
                uri.toString() || previewBitmap !== bitmap
            ) {
                if (outcome is ObjectEraseEngine.Outcome.Ready &&
                    outcome.bitmap !== bitmap
                ) {
                    outcome.bitmap.recycle()
                }
                return@launch
            }
            when (outcome) {
                is ObjectEraseEngine.Outcome.Ready -> {
                    erasedBaseCache = Triple(
                        uri.toString(), settings, outcome.bitmap
                    )
                    _uiState.update {
                        it.copy(
                            objectStatus = ObjectToolStatus.READY
                        )
                    }
                    refreshRender()
                }
                else -> {
                    _uiState.update {
                        it.copy(
                            objectStatus = ObjectToolStatus.FAILED
                        )
                    }
                }
            }
        }
    }

    /**
     * Desconta um uso de prova do Apagar objeto se esta
     * sessão aplicou a primeira apagada (base sem apagada →
     * atual com), fora do Pro. Chamado no ✓ e ao sair da
     * ferramenta. Idempotente, como os outros contadores.
     */
    fun settleObjectTrial() {
        val baseline = panelBaseline ?: return
        if (baseline.first.objectErase.isApplied) return
        if (!history.current.objectErase.isApplied) return
        if (_uiState.value.isPro) return
        if (_uiState.value.objectTrialRemaining <= 0) return
        panelBaseline = history.current to currentGeometry
        _uiState.update {
            it.copy(
                objectTrialRemaining =
                    (it.objectTrialRemaining - 1).coerceAtLeast(0)
            )
        }
        viewModelScope.launch {
            try {
                appContext.appDataStore.edit { prefs ->
                    val used = prefs[PreferenceKeys.OBJECT_TRIAL_USED] ?: 0
                    prefs[PreferenceKeys.OBJECT_TRIAL_USED] =
                        (used + 1).coerceAtMost(ProPolicy.FREE_AI_TRIAL_USES)
                }
            } catch (e: Exception) {
                // Contador é conveniência de prova: falhar aqui
                // não pode quebrar a edição.
            }
        }
    }

    // ---- Retoque do recorte (borracha) ----

    /**
     * Entrou no retoque: guarda a escolha atual para o X e aquece
     * a sessão do pincel ao vivo (a composição completa de cache
     * roda agora, fora do gesto, para o primeiro toque já pintar
     * só a região suja).
     */
    fun beginRetouchSession() {
        retouchBaseline = history.current.background
        if (subjectMask != null && compareOverride == null &&
            history.current.background.applied
        ) {
            submitRetouchPreview(
                RetouchPreviewRequest(
                    strokes = history.current.background.retouch,
                    recipe = history.current
                )
            )
        }
    }

    /**
     * Traços em andamento viram prévia da receita (sem histórico
     * nem rascunho): a tela manda a lista inteira a cada ponto
     * novo do arrasto. O render é o caminho ao vivo
     * ([submitRetouchPreview]): fila coalescente sem cancelar o
     * render em voo + composição só da região suja — o efeito
     * acompanha o dedo, e o que se vê pintando é pixel a pixel o
     * que o ✓ confirma. Sem máscara ainda (segmentando), cai no
     * render completo, que dispara a segmentação.
     */
    fun previewRetouchStrokes(strokes: List<RetouchStroke>) {
        val base = retouchBaseline ?: history.current.background
        val recipe = history.current.copy(
            background = base.copy(applied = true, retouch = strokes)
        )
        history.preview(recipe)
        _uiState.update { it.copy(recipe = history.current) }
        if (subjectMask == null || compareOverride != null) {
            refreshRender()
            return
        }
        // Traços canônicos: os da receita já limitada (clamped) —
        // é essa lista que o ✓, o rascunho e a exportação usam.
        submitRetouchPreview(
            RetouchPreviewRequest(
                strokes = history.current.background.retouch,
                recipe = history.current
            )
        )
    }

    /**
     * Entrega a prévia à fila coalescente. Se o laço já roda, só
     * o pedido mais recente fica pendente; o render em voo
     * termina e publica o intermediário antes de pegar o
     * pendente — nunca é cancelado pela prévia seguinte (era
     * esse cancelamento que escondia o efeito até soltar o
     * dedo). Render completo ([refreshRender]) limpa o pendente
     * e invalida a publicação pela geração, sem matar o laço.
     */
    private fun submitRetouchPreview(rawRequest: RetouchPreviewRequest) {
        val request = rawRequest.copy(generation = renderGeneration)
        val owner = retouchPreviewQueue.submit(request) ?: return
        retouchPreviewJob = viewModelScope.launch(Dispatchers.Default) {
            var current: RetouchPreviewRequest? = request
            while (current != null) {
                val generation = current.generation
                val published = try {
                    renderRetouchLive(current)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Foto trocada no meio (bitmap reciclado): o
                    // próximo pedido reconstrói a sessão. Nunca
                    // estoura para o usuário.
                    null
                }
                if (published != null &&
                    generation == renderGeneration
                ) {
                    _uiState.update {
                        it.copy(editedPreview = published.asImageBitmap())
                    }
                }
                current = retouchPreviewQueue.next(owner)
            }
        }
    }

    /**
     * Um passo do pincel ao vivo, na thread do laço: reconstrói
     * a sessão se a chave mudou (composição completa), carimba
     * só o pedaço novo do traço e recompõe só a região suja, ou
     * reaplica tudo quando a mudança não é extensão (desfazer,
     * 2º dedo cancelando, cor parecida). Devolve o bitmap para
     * publicar — intermediário ou final, sempre o estado do
     * pedido processado.
     */
    private suspend fun renderRetouchLive(
        request: RetouchPreviewRequest
    ): Bitmap? {
        val bitmap = previewBitmap ?: return null
        if (bitmap.isRecycled) return null
        val mask = subjectMask ?: return null
        val recipe = request.recipe
        val effectiveGeometry = if (cropPreviewMode) {
            currentGeometry.withoutCrop()
        } else {
            currentGeometry
        }
        val recipeSansRetouch = recipe.copy(
            background = recipe.background.copy(retouch = emptyList())
        )
        val cached = retouchLiveSession
        if (cached == null || cached.bitmap !== bitmap ||
            cached.mask !== mask ||
            cached.recipeSansRetouch != recipeSansRetouch ||
            cached.geometry != effectiveGeometry
        ) {
            val built = buildRetouchLiveSession(
                bitmap, mask, recipe, recipeSansRetouch,
                effectiveGeometry
            )
            retouchLiveSession = built
            val transformed = transformMaskAlpha(
                built.retouchedAlpha, mask, effectiveGeometry
            )
            built.appliedStrokes = request.strokes
            return built.composer.composeFull(transformed)
        }
        val session = cached
        if (request.strokes == session.appliedStrokes) {
            return session.composer.currentBitmap()
        }
        val extension = BackgroundRetouchMath.extensionOf(
            session.appliedStrokes, request.strokes
        )
        if (extension == null) {
            // Desfazer/refazer de cor parecida/cancelar no 2º
            // dedo: reaplica os traços na máscara crua e recompõe
            // tudo a partir do cache (sem motor de cor, sem
            // histograma, sem reescalar a foto).
            session.retouchedAlpha = applyStrokesToMask(
                session, mask, bitmap, request.strokes
            )
            val transformed = transformMaskAlpha(
                session.retouchedAlpha, mask, effectiveGeometry
            )
            session.appliedStrokes = request.strokes
            return session.composer.composeFull(transformed)
        }
        // Arrasto em andamento: carimba só os pontos novos sobre
        // o alfa mantido (mesma sequência de carimbos do traço
        // inteiro) e recompõe só a região suja.
        BackgroundRetouchMath.stampStrokeFrom(
            session.retouchedAlpha, mask.width, mask.height,
            extension.stroke,
            target = if (extension.stroke.mode ==
                RetouchMode.RESTORE
            ) {
                1f
            } else {
                0f
            },
            fromPoint = extension.fromPoint
        )
        val transformed = transformMaskAlpha(
            session.retouchedAlpha, mask, effectiveGeometry
        )
        val changedRect = changedMaskRect(
            extension.dirtyPoints, extension.stroke,
            bitmap, mask, transformed, effectiveGeometry
        )
        session.appliedStrokes = request.strokes
        return session.composer.composeDirty(transformed, changedRect)
    }

    /**
     * Monta a sessão ao vivo: foto com cor+geometria (uma vez),
     * compositor com fundo/saída em cache e máscara com os
     * traços do pedido já aplicados.
     */
    private suspend fun buildRetouchLiveSession(
        bitmap: Bitmap,
        mask: AlphaMask,
        recipe: Recipe,
        recipeSansRetouch: Recipe,
        effectiveGeometry: Geometry
    ): RetouchLiveSession {
        val source = erasedBaseOrNull(recipe) ?: bitmap
        val colorIdentity = recipe.copy(
            background = BackgroundRemoval.IDENTITY,
            face = FaceRetouch.IDENTITY,
            objectErase = ObjectErase.IDENTITY
        ).isIdentity()
        val colored = if (colorIdentity) {
            source
        } else {
            PhotoExporter.renderWithEngine(
                source, recipe, lutGridFor(recipe),
            )
        }
        // O retoque de rosto já aplicado continua valendo
        // durante a borracha do recorte.
        val geometries = faceGeometries
        val base = if (recipe.face.isApplied &&
            !geometries.isNullOrEmpty()
        ) {
            val faced = FaceRetouchRenderer.apply(
                colored, recipe.face, geometries
            )
            if (colored !== bitmap && colored !== source) {
                colored.recycle()
            }
            faced
        } else {
            colored
        }
        val geometryApplied =
            GeometryTransform.apply(base, effectiveGeometry)
        if (geometryApplied !== base && base !== bitmap &&
            base !== source
        ) {
            base.recycle()
        }
        // geometryApplied vira a fonte da sessão e NÃO é
        // reciclado ao descartá-la (pode ser o próprio preview):
        // só perde a referência junto com a sessão.
        val session = RetouchLiveSession(
            bitmap = bitmap,
            mask = mask,
            recipeSansRetouch = recipeSansRetouch,
            geometry = effectiveGeometry,
            composer = RetouchLiveComposer(
                geometryApplied, recipe.background
            ),
            appliedStrokes = emptyList(),
            retouchedAlpha = mask.alpha.copyOf()
        )
        session.retouchedAlpha = applyStrokesToMask(
            session, mask, bitmap,
            recipe.background.retouch
        )
        return session
    }

    /**
     * Máscara crua com [strokes] aplicados em ordem. Os pixels
     * da foto original reduzidos à máscara (só o cor parecida
     * lê) são calculados uma vez por sessão — antes eram
     * reescalados a cada prévia do arrasto.
     */
    private fun applyStrokesToMask(
        session: RetouchLiveSession,
        mask: AlphaMask,
        bitmap: Bitmap,
        strokes: List<RetouchStroke>
    ): FloatArray {
        if (strokes.isEmpty()) return mask.alpha.copyOf()
        val needsSimilar = strokes.any {
            it.mode == RetouchMode.SIMILAR_COLOR
        }
        val similarPixels = if (needsSimilar) {
            session.similarPixels ?: run {
                val scaled = if (bitmap.width == mask.width &&
                    bitmap.height == mask.height
                ) {
                    bitmap
                } else {
                    Bitmap.createScaledBitmap(
                        bitmap, mask.width, mask.height, true
                    )
                }
                val pixels = IntArray(mask.width * mask.height)
                scaled.getPixels(
                    pixels, 0, mask.width, 0, 0,
                    mask.width, mask.height
                )
                if (scaled !== bitmap) scaled.recycle()
                session.similarPixels = pixels
                pixels
            }
        } else {
            null
        }
        return BackgroundRetouchMath.applyStrokes(
            mask.alpha, mask.width, mask.height,
            strokes, similarPixels
        )
    }

    /**
     * Máscara retocada com a geometria aplicada — mesma ordem do
     * render completo e da exportação (traços na máscara crua,
     * depois geometria, feather só na composição).
     */
    private fun transformMaskAlpha(
        alpha: FloatArray,
        mask: AlphaMask,
        geometry: Geometry
    ): AlphaMask {
        if (geometry.isIdentity()) {
            return AlphaMask(mask.width, mask.height, alpha)
        }
        val maskBitmap = BackgroundComposer.maskBitmap(
            AlphaMask(mask.width, mask.height, alpha)
        )
        val transformed = GeometryTransform.apply(maskBitmap, geometry)
        val result = BackgroundComposer.alphaMaskFrom(transformed)
        if (transformed !== maskBitmap) transformed.recycle()
        maskBitmap.recycle()
        return result
    }

    /**
     * Retângulo da máscara transformada onde o pedaço novo do
     * traço pode ter mudado o alfa: caixa dos pontos sujos
     * expandida pelo raio do pincel. Sem geometria, direto no
     * espaço da máscara; com geometria, os cantos da caixa são
     * mapeados para a foto exibida (a transformação é afim, a
     * caixa mapeada contém o disco mapeado) com margem extra
     * para a reamostragem bilinear da máscara.
     */
    private fun changedMaskRect(
        dirtyPoints: List<RetouchPoint>,
        stroke: RetouchStroke,
        bitmap: Bitmap,
        mask: AlphaMask,
        transformed: AlphaMask,
        geometry: Geometry
    ): PixelRect {
        if (dirtyPoints.isEmpty()) return PixelRect.EMPTY
        val radiusFraction = stroke.radiusFraction.coerceIn(
            RetouchStroke.MIN_RADIUS_FRACTION,
            RetouchStroke.MAX_RADIUS_FRACTION
        )
        // Raio em fração normalizada de cada eixo da foto
        // original (o raio é fração do lado maior).
        val longest = maxOf(bitmap.width, bitmap.height).toFloat()
        val radiusU = radiusFraction * longest / bitmap.width
        val radiusV = radiusFraction * longest / bitmap.height
        var minU = Float.MAX_VALUE
        var maxU = -Float.MAX_VALUE
        var minV = Float.MAX_VALUE
        var maxV = -Float.MAX_VALUE
        for (point in dirtyPoints) {
            minU = minOf(minU, point.x - radiusU)
            maxU = maxOf(maxU, point.x + radiusU)
            minV = minOf(minV, point.y - radiusV)
            maxV = maxOf(maxV, point.y + radiusV)
        }
        if (geometry.isIdentity()) {
            return PixelRect(
                left = floor(minU * (mask.width - 1)).toInt(),
                top = floor(minV * (mask.height - 1)).toInt(),
                right = ceil(maxU * (mask.width - 1)).toInt(),
                bottom = ceil(maxV * (mask.height - 1)).toInt()
            ).expanded(2, mask.width, mask.height)
        }
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        val corners = listOf(
            minU to minV, maxU to minV, minU to maxV, maxU to maxV,
            (minU + maxU) / 2f to minV, (minU + maxU) / 2f to maxV,
            minU to (minV + maxV) / 2f, maxU to (minV + maxV) / 2f
        )
        for ((u, v) in corners) {
            val displayed = RetouchGeometry.originalToDisplayed(
                RetouchPoint(u, v), geometry,
                bitmap.width, bitmap.height
            )
            minX = minOf(minX, displayed.x)
            maxX = maxOf(maxX, displayed.x)
            minY = minOf(minY, displayed.y)
            maxY = maxOf(maxY, displayed.y)
        }
        return PixelRect(
            left = floor(minX * (transformed.width - 1)).toInt(),
            top = floor(minY * (transformed.height - 1)).toInt(),
            right = ceil(maxX * (transformed.width - 1)).toInt(),
            bottom = ceil(maxY * (transformed.height - 1)).toInt()
        ).expanded(3, transformed.width, transformed.height)
    }

    /**
     * ✓ do retoque: os traços entram na receita (um passo do
     * desfazer/Histórico por entrada no retoque) e no rascunho.
     * Volta ao painel de fundos; a prova do Pro segue descontando
     * só na confirmação final do Remover fundo.
     */
    fun confirmRetouchSession(strokes: List<RetouchStroke>) {
        previewRetouchStrokes(strokes)
        history.commit(history.current)
        retouchBaseline = null
        retouchLiveSession = null
        persistDraft()
        _uiState.update {
            it.copy(
                recipe = history.current,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        refreshRender()
    }

    /** X do retoque: cancela só os traços desta entrada. */
    fun cancelRetouchSession() {
        if (retouchBaseline == null) return
        retouchBaseline = null
        retouchLiveSession = null
        history.cancelPreview()
        _uiState.update { it.copy(recipe = history.current) }
        refreshRender()
    }

    /**
     * Desconta um uso de prova se esta sessão da ferramenta aplicou
     * o fundo pela primeira vez (base sem fundo → atual com fundo),
     * fora do Pro. Chamado no ✓ e ao sair da ferramenta pelo
     * trilho — os dois caminhos de "aplicar". Idempotente: depois
     * de descontar, a base passa a ser o estado atual.
     */
    fun settleBackgroundTrial() {
        val baseline = panelBaseline ?: return
        if (baseline.first.background.applied) return
        if (!history.current.background.applied) return
        if (_uiState.value.isPro) return
        if (_uiState.value.backgroundTrialRemaining <= 0) return
        panelBaseline = history.current to currentGeometry
        _uiState.update {
            it.copy(
                backgroundTrialRemaining =
                    (it.backgroundTrialRemaining - 1).coerceAtLeast(0)
            )
        }
        viewModelScope.launch {
            try {
                appContext.appDataStore.edit { prefs ->
                    val used = prefs[PreferenceKeys.BACKGROUND_TRIAL_USED] ?: 0
                    prefs[PreferenceKeys.BACKGROUND_TRIAL_USED] =
                        (used + 1).coerceAtMost(ProPolicy.FREE_AI_TRIAL_USES)
                }
            } catch (e: Exception) {
                // Contador é conveniência de cobrança de prova: falhar
                // aqui não pode quebrar a edição.
            }
        }
    }

    /**
     * Garante a máscara da foto atual: segmenta fora da thread de
     * UI sobre o bitmap de preview. Resultado de foto trocada no
     * meio é descartado pelo URI capturado.
     */
    private fun ensureSubjectMask() {
        val uri = _uiState.value.photoUri ?: return
        if (subjectMask != null && subjectMaskUri == uri.toString()) return
        if (maskJob?.isActive == true) return
        val bitmap = previewBitmap ?: return
        if (bitmap.isRecycled) return
        val status = _uiState.value.backgroundStatus
        if (status == BackgroundToolStatus.NO_SUBJECT ||
            status == BackgroundToolStatus.FAILED ||
            status == BackgroundToolStatus.DOWNLOADING_MODEL
        ) {
            return
        }
        _uiState.update { it.copy(backgroundStatus = BackgroundToolStatus.WORKING) }
        maskJob = viewModelScope.launch(Dispatchers.Default) {
            val outcome = SubjectSegmentationEngine.segment(appContext, bitmap)
            if (_uiState.value.photoUri?.toString() != uri.toString()) {
                return@launch
            }
            when (outcome) {
                is SubjectSegmentationOutcome.Ready -> {
                    subjectMask = outcome.mask
                    subjectMaskUri = uri.toString()
                    transformedMaskCache = null
                    _uiState.update {
                        it.copy(backgroundStatus = BackgroundToolStatus.READY)
                    }
                    maybeAutoApplyBackground()
                    refreshRender()
                }
                SubjectSegmentationOutcome.NoSubject -> {
                    _uiState.update {
                        it.copy(backgroundStatus = BackgroundToolStatus.NO_SUBJECT)
                    }
                }
                SubjectSegmentationOutcome.ModelDownloading -> {
                    _uiState.update {
                        it.copy(
                            backgroundStatus =
                                BackgroundToolStatus.DOWNLOADING_MODEL
                        )
                    }
                }
                SubjectSegmentationOutcome.Failed -> {
                    _uiState.update {
                        it.copy(backgroundStatus = BackgroundToolStatus.FAILED)
                    }
                }
            }
        }
    }

    /**
     * Máscara com retoque + geometria aplicados (cache por
     * geometria e traços): os traços entram na máscara crua, no
     * espaço da foto original, e a geometria transforma o
     * resultado junto — o traço acompanha corte/giro igual à
     * máscara, e a exportação faz o mesmo caminho.
     */
    private fun transformedMask(
        geometry: Geometry,
        strokes: List<RetouchStroke>
    ): AlphaMask? {
        val rawMask = subjectMask ?: return null
        val bitmap = previewBitmap
        val mask = if (strokes.isEmpty() || bitmap == null ||
            bitmap.isRecycled
        ) {
            rawMask
        } else {
            BackgroundComposer.retouchedMask(
                rawMask,
                history.current.background.copy(retouch = strokes),
                bitmap
            )
        }
        if (geometry.isIdentity()) return mask
        transformedMaskCache?.let { (cachedGeometry, cachedStrokes, cachedMask) ->
            if (cachedGeometry == geometry && cachedStrokes == strokes) {
                return cachedMask
            }
        }
        val maskBitmap = BackgroundComposer.maskBitmap(mask)
        val transformed = GeometryTransform.apply(maskBitmap, geometry)
        val result = BackgroundComposer.alphaMaskFrom(transformed)
        if (transformed !== maskBitmap) transformed.recycle()
        maskBitmap.recycle()
        transformedMaskCache = Triple(geometry, strokes, result)
        return result
    }

    /**
     * Agenda a persistência do rascunho para 400ms depois da última
     * mudança. Arrasto de corte e digitação disparam dezenas de vezes
     * por segundo — persistir em cada uma enfileiraria escritas
     * concorrentes no mesmo arquivo de miniatura. Ações discretas
     * (✓, desfazer, receita) persistem na hora via [persistDraftNow].
     */
    private fun scheduleDraftPersist() {
        deferredPersistJob?.cancel()
        deferredPersistJob = viewModelScope.launch {
            delay(400)
            deferredPersistJob = null
            persistDraft()
        }
    }

    /** Persiste o rascunho agora; cancela qualquer persistência adiada pendente. */
    private fun persistDraftNow() {
        deferredPersistJob?.cancel()
        deferredPersistJob = null
        persistDraft()
    }

    /** Proporção pronta: corte centralizado de maior área sobre a foto girada. */
    fun setCropRatio(ratio: CropRatio) {
        val bitmap = previewBitmap ?: return
        val (width, height) = currentGeometry.rotatedSize(bitmap.width, bitmap.height)
        val crop = if (ratio == CropRatio.FREE) {
            null
        } else {
            ratio.centeredRect(width, height)
        }
        updateGeometry(currentGeometry.copy(crop = crop))
    }

    /** Gira em passos de 90° (positivo = horário). */
    fun rotateGeometry(degrees: Int) {
        updateGeometry(
            currentGeometry.copy(rotationDegrees = currentGeometry.rotationDegrees + degrees)
        )
    }

    /** Espelha na horizontal (espelho) ou na vertical (inverte). */
    fun flipGeometry(horizontal: Boolean) {
        updateGeometry(
            if (horizontal) {
                currentGeometry.copy(flipHorizontal = !currentGeometry.flipHorizontal)
            } else {
                currentGeometry.copy(flipVertical = !currentGeometry.flipVertical)
            }
        )
    }

    /** Endireitar, em graus (-10..10). */
    fun updateStraighten(degrees: Float) {
        updateGeometry(currentGeometry.copy(straightenDegrees = degrees))
    }

    /** Zera só a geometria (a receita de cor fica). */
    fun resetGeometry() {
        updateGeometry(Geometry.IDENTITY)
    }

    /**
     * Liga/desliga o modo de prévia do Cortar (render sem o corte, com
     * a moldura mostrando o corte sobre a foto cheia).
     */
    fun setCropPreviewMode(enabled: Boolean) {
        if (cropPreviewMode == enabled) return
        cropPreviewMode = enabled
        refreshRender()
    }

    // ---- Sessão de ferramenta (X/✓) ----

    /**
     * Guarda a receita + geometria de quando a ferramenta foi
     * aberta. Com [tool], não recaptura se a base já é desta
     * ferramenta — o Remover fundo captura no toque do trilho,
     * antes de auto-aplicar, e o efeito da tela não pode sobrescrever
     * a base com o fundo já aplicado (o X e o desconto da prova
     * dependem da base sem fundo).
     */
    fun beginPanelSession(tool: EditorTool? = null) {
        if (tool != null && tool == panelBaselineTool && panelBaseline != null) {
            return
        }
        panelBaseline = history.current to currentGeometry
        panelBaselineTool = tool
    }

    /**
     * ✕ — volta à receita + geometria da abertura da ferramenta. A
     * volta da receita entra no desfazer (é reversível); a geometria
     * não tem histórico próprio. O texto não entra na sessão: o ✕
     * nunca apagou o texto digitado, e continua sem apagar.
     */
    fun discardPanelSession() {
        val baseline = panelBaseline ?: return
        val (baselineRecipe, baselineGeometry) = baseline
        val recipeChanged = baselineRecipe != history.current
        val geometryChanged = baselineGeometry != currentGeometry
        if (recipeChanged) {
            history.commit(baselineRecipe)
            clearAppliedPresetTracking()
            clearCompareOverride()
            // X cancela a sessão do Retoque junto: o Auto dela
            // não vale mais (sem descontar prova).
            faceAutoBaseline = null
            _uiState.update {
                it.copy(faceAutoActive = false, faceAnalyzing = false)
            }
        }
        if (recipeChanged || geometryChanged) persistDraftNow()
        currentGeometry = baselineGeometry
        _uiState.update {
            it.copy(
                recipe = history.current,
                geometry = baselineGeometry,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        refreshRender()
    }

    /** ✓ — confirma: desconta a prova (se aplicou) e a base vira o atual. */
    fun confirmPanelSession() {
        settleFaceTrial()
        settleBackgroundTrial()
        settleObjectTrial()
        panelBaseline = history.current to currentGeometry
        persistDraftNow()
    }

    fun applyPreset(preset: Preset) {
        clearAutoTracking()
        presetBaseRecipe = history.current
        appliedPreset = preset
        val blended = history.current.interpolatedTo(preset.recipe, 1f)
        history.commit(blended)
        clearCompareOverride()
        persistDraft()
        recordRecentPreset(preset)
        _uiState.update {
            it.copy(
                recipe = blended,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                appliedPresetName = preset.name,
                presetIntensity = 1f
            )
        }
        refreshRender()
    }

    /** Guarda a cor nos últimos usados do seletor (máx. 8) e persiste. */
    fun rememberColor(argb: Int) {
        val hex = argbToHex(argb)
        val hexes = (listOf(hex) + _uiState.value.recentColorHexes)
            .distinct().take(8)
        _uiState.update { it.copy(recentColorHexes = hexes) }
        viewModelScope.launch {
            appContext.appDataStore.edit { prefs ->
                prefs[PreferenceKeys.RECENT_COLOR_HEXES] = hexes.joinToString(",")
            }
        }
    }

    /** Guarda o preset nos últimos usados (máx. 4) e persiste. */
    private fun recordRecentPreset(preset: Preset) {
        val ids = (listOf(preset.id) + _uiState.value.recentPresetIds)
            .distinct().take(4)
        _uiState.update { it.copy(recentPresetIds = ids) }
        viewModelScope.launch {
            appContext.appDataStore.edit { prefs ->
                prefs[PreferenceKeys.RECENT_PRESET_IDS] = ids.joinToString(",")
            }
        }
    }

    /** Coração da miniatura: favorita/desfavorita sem aplicar. */
    fun toggleFavoritePreset(presetId: String) {
        val ids = PresetCatalog.toggleFavorite(
            _uiState.value.favoritePresetIds, presetId
        )
        _uiState.update { it.copy(favoritePresetIds = ids) }
        viewModelScope.launch {
            appContext.appDataStore.edit { prefs ->
                prefs[PreferenceKeys.FAVORITE_PRESET_IDS] = ids.joinToString(",")
            }
        }
    }

    /** Volta à receita de antes do preset (célula "Original" da grade). */
    fun clearPreset() {
        val base = presetBaseRecipe ?: return
        appliedPreset = null
        presetBaseRecipe = null
        history.commit(base)
        persistDraft()
        _uiState.update {
            it.copy(
                recipe = base,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                appliedPresetName = null,
                presetIntensity = 1f
            )
        }
        refreshRender()
    }

    /** Copia a edição atual para colar em rascunhos na Biblioteca. */
    fun copyCurrentEdit() {
        if (_uiState.value.photoUri == null) return
        CopiedEditStore.save(history.current, _uiState.value.appliedPresetName)
        _uiState.update {
            it.copy(message = appContext.getString(R.string.editor_copy_done))
        }
    }

    /** Intensidade do preset (0..1): interpola da base ao preset. */
    fun updatePresetIntensity(intensity: Float) {
        val preset = appliedPreset ?: return
        val base = presetBaseRecipe ?: Recipe.IDENTITY
        val blended = base.interpolatedTo(preset.recipe, intensity)
        history.preview(blended)
        _uiState.update { it.copy(recipe = blended, presetIntensity = intensity) }
        refreshRender()
    }

    fun commitPresetIntensity() {
        history.commit(history.current)
        persistDraft()
        _uiState.update {
            it.copy(canUndo = history.canUndo, canRedo = history.canRedo)
        }
        refreshRender()
    }

    fun savePreset(name: String, collection: String) {
        viewModelScope.launch {
            val result = presetRepository.saveUserPreset(
                name = name,
                collection = collection,
                recipe = history.current
            )
            result.fold(
                onSuccess = { preset ->
                    _uiState.update {
                        it.copy(
                            message = appContext.getString(
                                R.string.editor_preset_saved, preset.name
                            )
                        )
                    }
                },
                onFailure = { error ->
                    if (error is PresetLimitReached) {
                        _uiState.update {
                            it.copy(
                                // Texto idêntico ao original (o singular "Limite de 1 presets"
                                // é erro de gramática do original, preservado de propósito).
                                message = appContext.getString(
                                    R.string.editor_preset_limit,
                                    error.limit
                                ),
                                paywallRequested = true
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                message = error.message
                                    ?: appContext.getString(R.string.editor_error_save_preset)
                            )
                        }
                    }
                }
            )
        }
    }

    fun exportPhoto(textOverlays: List<TextOverlay> = emptyList()) {
        val uri = _uiState.value.photoUri ?: return
        if (_uiState.value.isExporting) return
        _uiState.update { it.copy(isExporting = true, exportedUri = null) }
        val recipe = history.current
        val geometry = currentGeometry
        viewModelScope.launch {
            val lutGrid = lutGridFor(recipe)
            val result = PhotoExporter.exportJpeg(
                appContext, uri, recipe, geometry, lutGrid,
                textOverlays = textOverlays
            )
            result.fold(
                onSuccess = { savedUri ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            exportedUri = savedUri,
                            message = appContext.getString(R.string.editor_export_done)
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            message = error.message
                                ?: appContext.getString(R.string.editor_error_export)
                        )
                    }
                }
            )
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun consumePhotoOpenFailed() {
        _uiState.update { it.copy(photoOpenFailed = false) }
    }

    fun consumePaywallRequest() {
        _uiState.update { it.copy(paywallRequested = false) }
    }

    /** Recurso Pro tocado no plano grátis: abre o paywall. */
    fun requestPaywall() {
        _uiState.update { it.copy(paywallRequested = true) }
    }

    fun clearExportedUri() {
        _uiState.update { it.copy(exportedUri = null) }
    }

    private fun clearAppliedPresetTracking() {
        // Ajuste manual após preset: a intensidade perde o sentido, porque
        // a receita já não é mais "base + preset". O nome some do painel.
        if (appliedPreset != null) {
            appliedPreset = null
            presetBaseRecipe = null
            _uiState.update { it.copy(appliedPresetName = null, presetIntensity = 1f) }
        }
    }

    private fun persistDraft() {
        val uri = _uiState.value.photoUri ?: return
        val recipe = history.current
        val geometry = currentGeometry
        val textOverlays = currentTextOverlays
        val bitmap = previewBitmap
        viewModelScope.launch {
            try {
                draftRepository.saveDraft(uri.toString(), recipe, geometry, textOverlays)
            } catch (e: Exception) {
                // Rascunho é conveniência: falhar aqui nunca pode quebrar
                // a edição. A exportação não depende do rascunho.
            }
            // A miniatura em arquivo é o que faz o cartão do rascunho
            // mostrar a foto sempre: a permissão do seletor expira e
            // a URI deixa de abrir horas depois.
            if (bitmap != null) {
                withContext(Dispatchers.IO) {
                    DraftThumbnails.save(appContext, uri.toString(), bitmap)
                }
            }
        }
    }

    /**
     * Renderiza o preview editado com o motor e recalcula o histograma
     * sobre o bitmap renderizado. O render anterior é cancelado:
     * durante o arrasto de slider, só o último vale. Receita identidade
     * + geometria identidade não renderiza — mostra o original direto,
     * pixel a pixel. No modo de prévia do Cortar, o corte fica fora do
     * render (a moldura mostra o corte sobre a foto cheia).
     */
    private fun refreshRender() {
        val bitmap = previewBitmap ?: return
        // Prévia por segurar (peek) ou comparar com escopo: renderiza a
        // receita de prévia, mas o estado continua com a receita real.
        val recipe = compareOverride ?: history.current
        val effectiveGeometry = if (cropPreviewMode) {
            currentGeometry.withoutCrop()
        } else {
            currentGeometry
        }
        if (recipe.background.applied && subjectMask == null) {
            ensureSubjectMask()
        }
        if (recipe.face.isApplied && faceGeometries == null) {
            ensureFaces()
        }
        // Cor identidade = receita sem ajustes de cor; fundo
        // removido, retoque e apagada sozinhos não passam
        // pelo motor GL.
        val colorIdentity = recipe.copy(
            background = BackgroundRemoval.IDENTITY,
            face = FaceRetouch.IDENTITY,
            objectErase = ObjectErase.IDENTITY
        ).isIdentity()
        renderJob?.cancel()
        // Render completo assume a tela: o pendente do pincel ao
        // vivo é descartado e a geração nova invalida a
        // publicação do render ao vivo em voo (ele termina sem
        // pousar por cima deste). O laço em si não é cancelado.
        retouchPreviewQueue.clearPending()
        facePreviewQueue.clearPending()
        val generation = ++renderGeneration
        if (colorIdentity && effectiveGeometry.isIdentity() &&
            !recipe.background.applied && !recipe.face.isApplied &&
            !recipe.objectErase.isApplied
        ) {
            _uiState.update { it.copy(editedPreview = bitmap.asImageBitmap()) }
            renderJob = viewModelScope.launch(Dispatchers.Default) {
                val values = Histogram.compute(bitmap)
                val rgbValues = Histogram.computeRgb(bitmap)
                if (generation == renderGeneration) {
                    _uiState.update {
                        it.copy(histogram = values, histogramRgb = rgbValues)
                    }
                }
            }
            return
        }
        renderJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                if (bitmap.isRecycled) return@launch
                // Apagar objeto primeiro, sobre a foto
                // original (cache da sessão; sem cache ainda,
                // mostra como está e o cálculo dispara).
                val source = erasedBaseOrNull(recipe) ?: bitmap
                // Receita identidade: a geometria roda sobre o original.
                // Se não, o motor de cor renderiza primeiro.
                val base = if (colorIdentity) {
                    source
                } else {
                    PhotoExporter.renderWithEngine(
                        source, recipe, lutGridFor(recipe)
                    )
                }
                // Retoque de rosto no espaço da foto original,
                // depois da cor e antes da geometria — mesma
                // ordem da exportação. Sem rostos ainda
                // (detectando/sem rosto), mostra sem retoque e o
                // painel explica o estado.
                val geometries = faceGeometries
                val faced = if (recipe.face.isApplied &&
                    !geometries.isNullOrEmpty()
                ) {
                    FaceRetouchRenderer.apply(
                        base, recipe.face, geometries
                    )
                } else {
                    base
                }
                if (faced !== base && base !== bitmap &&
                    base !== source
                ) {
                    base.recycle()
                }
                val geometryApplied =
                    GeometryTransform.apply(faced, effectiveGeometry)
                if (geometryApplied !== faced && faced !== bitmap &&
                    faced !== source
                ) {
                    // Intermediário: o final já o substitui.
                    faced.recycle()
                }
                // Histograma é da foto, não do xadrez do transparente.
                val values = Histogram.compute(geometryApplied)
                val rgbValues = Histogram.computeRgb(geometryApplied)
                // Remover fundo: mesma composição da exportação, com
                // xadrez no lugar do alfa. Sem máscara ainda
                // (segmentando/falhou), mostra a foto como está e o
                // painel explica o estado.
                val mask = if (recipe.background.applied) {
                    transformedMask(effectiveGeometry, recipe.background.retouch)
                } else {
                    null
                }
                val final = if (mask != null) {
                    val composed = BackgroundComposer.compose(
                        geometryApplied, mask, recipe.background,
                        checkerboard = true,
                        shouldCancel = { generation != renderGeneration }
                    )
                    if (composed !== geometryApplied &&
                        geometryApplied !== bitmap &&
                        geometryApplied !== source
                    ) {
                        geometryApplied.recycle()
                    }
                    composed
                } else {
                    geometryApplied
                }
                // Só a geração mais nova publica. Render velho que
                // terminou depois do novo é descartado aqui, em vez
                // de sobrescrever a tela com o valor antigo do
                // slider.
                synchronized(renderedRing) {
                    if (generation != renderGeneration) {
                        if (final !== bitmap && final !== source) {
                            final.recycle()
                        }
                        return@launch
                    }
                    if (final !== bitmap && final !== source) {
                        renderedRing.addLast(final)
                        while (renderedRing.size > 3) {
                            renderedRing.removeFirst().recycle()
                        }
                    }
                    _uiState.update {
                        it.copy(
                            editedPreview = final.asImageBitmap(),
                            histogram = values,
                            histogramRgb = rgbValues
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Foto trocada (bitmap reciclado) no meio do render: ignora
                // — o próximo refresh renderiza a foto atual. Nunca pode
                // estourar para o usuário.
            }
        }
    }

    /**
     * A grade do LUT da receita, pronta para a GPU — ou null (sem
     * LUT, intensidade 0, ou LUT importado que foi apagado). Resolve
     * fora da thread GL, com cache ([LutGrids]).
     */
    private fun lutGridFor(recipe: Recipe): Bitmap? {
        if (recipe.lutId == null || recipe.lutIntensity <= 0f) return null
        return LutGrids.bitmapFor(appContext, recipe.lutId)
    }

    private fun recyclePreview() {
        // Sessão do pincel ao vivo é da foto anterior: derruba a
        // fila (o laço velho vira estranho e não publica) e
        // invalida qualquer publicação em voo pela geração. Os
        // bitmaps da sessão não são reciclados — podem estar na
        // tela até a foto nova publicar.
        retouchPreviewJob?.cancel()
        retouchPreviewJob = null
        retouchPreviewQueue.reset()
        retouchLiveSession = null
        facePreviewJob?.cancel()
        facePreviewJob = null
        facePreviewQueue.reset()
        faceBaseCache?.let { (_, cached) ->
            if (cached !== previewBitmap && !cached.isRecycled) {
                cached.recycle()
            }
        }
        faceBaseCache = null
        faceJob?.cancel()
        faceJob = null
        faceGeometries = null
        faceGeometriesUri = null
        renderGeneration++
        maskJob?.cancel()
        maskJob = null
        subjectMask = null
        subjectMaskUri = null
        transformedMaskCache = null
        previewBitmap?.recycle()
        previewBitmap = null
        while (renderedRing.isNotEmpty()) {
            renderedRing.removeFirst().recycle()
        }
    }

    override fun onCleared() {
        renderJob?.cancel()
        retouchPreviewJob?.cancel()
        facePreviewJob?.cancel()
        recyclePreview()
        GlEngine.release()
        super.onCleared()
    }
}
