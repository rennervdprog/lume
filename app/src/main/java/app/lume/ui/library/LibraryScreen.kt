@file:OptIn(ExperimentalFoundationApi::class)

package app.lume.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.lume.R
import app.lume.core.Preset
import app.lume.core.RecipeColorMatrix
import app.lume.core.Geometry
import app.lume.data.Draft
import app.lume.data.DraftPhotoStore
import app.lume.data.DraftThumbnails
import android.provider.MediaStore
import app.lume.data.photos.DevicePhoto
import app.lume.data.photos.DevicePhotos
import app.lume.data.photos.PhotoFilter
import app.lume.data.photos.SamplePhotos
import app.lume.data.photos.groupByDay
import app.lume.ui.editor.EditorTool
import app.lume.ui.editor.PendingEditorTarget
import app.lume.imaging.BitmapLoader
import app.lume.ui.editor.SolarizeIcons
import app.lume.ui.components.PresetSwatch
import app.lume.ui.components.SectionTitle
import app.lume.ui.components.SupportingText
import app.lume.ui.theme.LumeSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** O preset que a demonstração da aba Presets mostra (antes/depois). */
private const val BANNER_PRESET_ID = "builtin-pele-dourada"

/**
 * Barra do topo das abas Fotos e Presets: a marca "Solarize." à
 * esquerda e a pílula do Pro à direita. Translúcida (surface 82%,
 * sem blur): o conteúdo rola por baixo. O divisor no rodapé só
 * aparece quando o conteúdo rolou. A conta vive na navegação
 * inferior (aba Conta), não mais aqui.
 */
@Composable
private fun HomeTopBar(
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = false,
    /** Aba Fotos (0.15.9): a busca virou ícone na barra. Sem ele
     * (aba Presets), a barra segue igual à anterior. */
    onSearchClick: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                .padding(start = 16.dp, end = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("home_wordmark")
            ) {
                Text(
                    text = "Solarize",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.02).em
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = ".",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.02).em
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (onSearchClick != null) {
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_search")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.library_search)
                    )
                }
            }
            Surface(
                onClick = onOpenPaywall,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .height(36.dp)
                    .semantics { contentDescription = "Solarize Pro" }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = LumeSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = SolarizeIcons.ProSparkle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Pro",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onTertiary
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider()
        }
    }
}

/**
 * Aba Fotos: busca, "Continuar editando" (ou o cartão "Suas
 * edições" quando não há rascunho), os atalhos de "Começar" e a
 * grade de fotos do aparelho agrupada por data — a tela inicial
 * do app. A grade só existe com a permissão de fotos; sem ela, a
 * aba mostra a explicação, o estado negado ou o aviso de acesso
 * parcial, e o botão + abre sempre o seletor do sistema (que não
 * precisa de permissão).
 */

/** Linhas de "Começar" (0.15.9, layout elegante): ícone, nome e
 * seta — nada cortado na borda. Só o que o Solarize já faz; o LUT
 * saiu daqui (continua no Filtro, aba LUTs) e a Câmera é a 4ª linha. */
private val startActions = listOf(
    StartAction(
        R.string.library_start_apply_preset,
        SolarizeIcons.Filter,
        PendingEditorTarget.Target(EditorTool.FILTER)
    ),
    StartAction(
        R.string.editor_tool_crop,
        SolarizeIcons.Crop,
        PendingEditorTarget.Target(EditorTool.CROP)
    ),
    StartAction(
        R.string.editor_tool_adjust,
        SolarizeIcons.Adjust,
        PendingEditorTarget.Target(EditorTool.ADJUST)
    ),
    StartAction(
        R.string.library_start_camera,
        Icons.Filled.PhotoCamera,
        null,
        isCamera = true
    )
)

private data class StartAction(
    val labelRes: Int,
    val icon: ImageVector,
    val target: PendingEditorTarget.Target?,
    /** Atalho da câmera: não abre o seletor, abre a câmera do app. */
    val isCamera: Boolean = false
)

@Composable
fun PhotosTab(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    permissionState: PhotoPermissionState,
    requestPhotoPermission: () -> Unit,
    onOpenEditor: (Uri) -> Unit,
    onPickPhoto: () -> Unit,
    onPickWithTarget: (PendingEditorTarget.Target?) -> Unit,
    onOpenPaywall: () -> Unit,
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    // Um cartão com o Excluir aberto por vez (deslize); nulo = nenhum.
    var openSwipeId by remember { mutableStateOf<String?>(null) }
    val draftsListState = rememberLazyListState()
    var query by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    // Filtro por tipo (0.15.15): Todas, Fotos, Prints ou Documentos.
    var filter by remember { mutableStateOf(PhotoFilter.TODAS) }
    var photos by remember { mutableStateOf<List<DevicePhoto>>(emptyList()) }

    val status = permissionState.status
    val gridVisible = status == PhotoPermissionStatus.GRANTED ||
        status == PhotoPermissionStatus.PARTIAL
    val showEducation = status == PhotoPermissionStatus.NOT_ASKED &&
        !permissionState.educationDismissed

    LaunchedEffect(status) {
        if (gridVisible) {
            photos = DevicePhotos.query(context)
        }
    }

    // Volta ao app (Configurações, janela de permissão): a seleção
    // parcial pode ter crescido sem o status mudar — reconsulta.
    // O efeito de ciclo de vida não é coroutine: a consulta (suspensa)
    // roda no escopo da tela.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val current = permissionState.status
        if (current == PhotoPermissionStatus.GRANTED ||
            current == PhotoPermissionStatus.PARTIAL
        ) {
            scope.launch {
                photos = DevicePhotos.query(context)
            }
        }
    }

    val draftUris = remember(state.drafts) {
        state.drafts.map { it.photoUri }.toSet()
    }
    val visiblePhotos = remember(photos, query, filter) {
        photos.filter { photo ->
            (filter.type == null || photo.type == filter.type) &&
                (query.isBlank() || photo.displayName.contains(query, ignoreCase = true))
        }
    }
    // Grade agrupada por dia, sem busca: com busca, a lista é plana
    // (o grupo de um resultado só não ajuda ninguém). Os rótulos do
    // cabeçalho do dia são resolvidos fora do remember (a lambda do
    // remember não aceita chamadas @Composable) e passados junto com
    // o locale do aparelho para o groupByDay.
    val todayLabel = stringResource(R.string.library_today)
    val yesterdayLabel = stringResource(R.string.library_yesterday)
    val deviceLocale = Locale.getDefault()
    val groups = remember(visiblePhotos, query, todayLabel, yesterdayLabel, deviceLocale) {
        if (query.isBlank()) {
            groupByDay(visiblePhotos, deviceLocale, todayLabel, yesterdayLabel) { it.dateAddedSeconds }
        } else {
            emptyList()
        }
    }

    // A grade rola por baixo da barra translúcida: o estado de
    // rolagem acende o divisor da barra.
    val gridState = rememberLazyGridState()
    val topBarScrolled = gridState.firstVisibleItemIndex > 0 ||
        gridState.firstVisibleItemScrollOffset > 0

    // Pré-carregamento (0.15.15): quando a rolagem mostra uma foto,
    // as 12 seguintes já entram no cache — a miniatura não é
    // decodificada na hora em que a célula aparece na tela.
    val photoIndexById = remember(visiblePhotos) {
        visiblePhotos.mapIndexed { index, photo -> photo.id to index }.toMap()
    }
    LaunchedEffect(gridState, visiblePhotos) {
        snapshotFlow {
            gridState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                (info.key as? Long)?.let { photoIndexById[it] }
            }.maxOrNull()
        }.collect { lastVisible ->
            if (lastVisible == null) return@collect
            val next = visiblePhotos.drop(lastVisible + 1).take(12)
            if (next.isNotEmpty()) {
                scope.launch {
                    next.forEach { DevicePhotos.thumbnail(context, it) }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            showEducation -> {
                PhotoPermissionEducation(
                    onAllow = requestPhotoPermission,
                    onNotNow = { permissionState.dismissEducation() },
                    modifier = Modifier.padding(top = 56.dp)
                )
            }
            status == PhotoPermissionStatus.DENIED -> {
                PhotoPermissionDenied(
                    canReask = permissionState.canReask,
                    onAction = {
                        if (permissionState.canReask) {
                            requestPhotoPermission()
                        } else {
                            permissionState.openAppSettings()
                        }
                    },
                    modifier = Modifier.padding(top = 56.dp)
                )
            }
            status == PhotoPermissionStatus.NOT_ASKED -> {
                // Explicação dispensada com "Agora não": o sistema
                // ainda mostraria a janela (nunca pedida), então o
                // botão pede de novo em vez de ir às Configurações.
                PhotoPermissionDenied(
                    canReask = true,
                    onAction = requestPhotoPermission,
                    modifier = Modifier.padding(top = 56.dp)
                )
            }
            else -> {
                // Grade padrão (0.15.16): 3 colunas de quadrados —
                // o mosaico da 0.15.15 ficou feio no aparelho dele,
                // volta o formato que ele já conhecia. Filtros, card
                // novo e conserto da travada ficam.
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(
                        start = 8.dp,
                        end = 8.dp,
                        top = 58.dp,
                        bottom = 2.dp
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("photos_grid")
                ) {
                    if (searchExpanded) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PhotoSearchField(
                                query = query,
                                onQueryChange = { query = it },
                                modifier = Modifier.padding(
                                    start = LumeSpacing.md,
                                    end = LumeSpacing.md,
                                    top = LumeSpacing.xs,
                                    bottom = LumeSpacing.xs
                                )
                            )
                        }
                    }
                    if (status == PhotoPermissionStatus.PARTIAL) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PartialAccessNotice(
                                count = photos.size,
                                onAddMore = requestPhotoPermission,
                                modifier = Modifier.padding(
                                    start = LumeSpacing.md,
                                    end = LumeSpacing.md,
                                    bottom = LumeSpacing.xs
                                )
                            )
                        }
                    }
                    // Filtro por tipo (0.15.15): Todas, Fotos, Prints
                    // ou Documentos — a grade filtra e os contadores
                    // por dia atualizam; seção vazia some.
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier.padding(
                                start = LumeSpacing.md,
                                end = LumeSpacing.md,
                                top = LumeSpacing.xs,
                                bottom = LumeSpacing.xs
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PhotoFilter.entries.forEach { entry ->
                                FilterChip(
                                    selected = filter == entry,
                                    onClick = { filter = entry },
                                    label = { Text(stringResource(entry.labelRes)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme
                                            .colorScheme.tertiary,
                                        selectedLabelColor = MaterialTheme
                                            .colorScheme.onTertiary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = filter == entry,
                                        borderColor = MaterialTheme.colorScheme
                                            .outlineVariant,
                                        selectedBorderColor = Color.Transparent
                                    ),
                                    modifier = Modifier.testTag(
                                        "photo_filter_${entry.name.lowercase()}"
                                    )
                                )
                            }
                        }
                    }
                    if (state.drafts.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier.padding(top = 24.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = LumeSpacing.md),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SectionTitle(
                                        stringResource(R.string.library_continue_editing),
                                        large = true
                                    )
                                    TextButton(
                                        onClick = {
                                            openSwipeId = null
                                            if (selectionMode) {
                                                selectionMode = false
                                                selectedIds = emptySet()
                                            } else {
                                                selectionMode = true
                                            }
                                        }
                                    ) {
                                        Text(
                                            if (selectionMode) {
                                                stringResource(R.string.common_cancel)
                                            } else {
                                                stringResource(R.string.common_select)
                                            }
                                        )
                                    }
                                }
                                LazyRow(
                                    state = draftsListState,
                                    flingBehavior = rememberSnapFlingBehavior(
                                        draftsListState
                                    ),
                                    contentPadding = PaddingValues(
                                        horizontal = LumeSpacing.md
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(
                                        LumeSpacing.sm
                                    )
                                ) {
                                    items(
                                        items = state.drafts,
                                        key = { it.id }
                                    ) { draft ->
                                        DraftCard(
                                            draft = draft,
                                            selected = draft.id in selectedIds,
                                            selectionMode = selectionMode,
                                            swipeOpen = draft.id == openSwipeId,
                                            onSwipeOpenChange = { open ->
                                                openSwipeId = if (open) {
                                                    draft.id
                                                } else if (openSwipeId == draft.id) {
                                                    null
                                                } else {
                                                    openSwipeId
                                                }
                                            },
                                            onDelete = {
                                                viewModel.deleteDraft(draft.id)
                                                DraftThumbnails.delete(
                                                    context,
                                                    draft.photoUri
                                                )
                                                DraftPhotoStore.delete(
                                                    context,
                                                    draft.photoUri
                                                )
                                                openSwipeId = null
                                            },
                                            onOpen = {
                                                // Cartão com o Excluir aberto:
                                                // o toque fecha, não abre o editor.
                                                if (draft.id == openSwipeId) {
                                                    openSwipeId = null
                                                } else if (selectionMode) {
                                                    selectedIds =
                                                        if (draft.id in selectedIds) {
                                                            selectedIds - draft.id
                                                        } else {
                                                            selectedIds + draft.id
                                                        }
                                                } else {
                                                    onOpenEditor(Uri.parse(draft.photoUri))
                                                }
                                            },
                                        )
                                    }
                                }
                                if (selectionMode && selectedIds.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.padding(
                                            start = LumeSpacing.md,
                                            end = LumeSpacing.md,
                                            top = LumeSpacing.sm
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(
                                            LumeSpacing.sm
                                        )
                                    ) {
                                        TextButton(
                                            onClick = {
                                                selectionMode = false
                                                selectedIds = emptySet()
                                            }
                                        ) {
                                            Text(stringResource(R.string.common_cancel))
                                        }
                                        Button(
                                            onClick = {
                                                // Excluir (0.15.9): a lixeira saiu
                                                // do cartão — apagar agora é daqui,
                                                // do modo Selecionar, com a mesma
                                                // dupla (banco + miniatura em arquivo).
                                                selectedIds.forEach { id ->
                                                    state.drafts.firstOrNull {
                                                        it.id == id
                                                    }?.let { draft ->
                                                        viewModel.deleteDraft(draft.id)
                                                        DraftThumbnails.delete(
                                                            context,
                                                            draft.photoUri
                                                        )
                                                        DraftPhotoStore.delete(
                                                            context,
                                                            draft.photoUri
                                                        )
                                                    }
                                                }
                                                selectionMode = false
                                                selectedIds = emptySet()
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme
                                                    .colorScheme.error,
                                                contentColor = MaterialTheme
                                                    .colorScheme.onError
                                            )
                                        ) {
                                            Text(
                                                stringResource(
                                                    R.string.library_delete_selected,
                                                    selectedIds.size
                                                )
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                viewModel.applyCopiedEdit(selectedIds)
                                                selectionMode = false
                                                selectedIds = emptySet()
                                            },
                                            enabled = state.hasCopiedEdit
                                        ) {
                                            Text(
                                                stringResource(
                                                    R.string.library_apply_copied_edit,
                                                    selectedIds.size
                                                )
                                            )
                                        }
                                    }
                                    if (!state.hasCopiedEdit) {
                                        SupportingText(
                                            text = stringResource(
                                                R.string.library_copy_edit_first_hint
                                            ),
                                            modifier = Modifier.padding(
                                                horizontal = LumeSpacing.md
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.drafts.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier.padding(top = 24.dp)
                            ) {
                                SectionTitle(
                                    stringResource(R.string.library_your_edits),
                                    large = true,
                                    modifier = Modifier.padding(
                                        horizontal = LumeSpacing.md
                                    )
                                )
                                Card(
                                    modifier = Modifier.padding(
                                        start = LumeSpacing.md,
                                        end = LumeSpacing.md,
                                        top = LumeSpacing.xs
                                    ),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme
                                            .surfaceContainer
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    ),
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(LumeSpacing.md),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.library_no_edits_title
                                            ),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.library_no_edits_body
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(top = LumeSpacing.xs)
                                        )
                                        Button(
                                            onClick = onPickPhoto,
                                            modifier = Modifier.padding(top = LumeSpacing.sm)
                                        ) {
                                            Text(stringResource(R.string.library_edit_photo))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier.padding(top = 24.dp)
                        ) {
                            SectionTitle(
                                stringResource(R.string.library_get_started),
                                modifier = Modifier.padding(
                                    horizontal = LumeSpacing.md
                                )
                            )
                            Column(
                                modifier = Modifier
                                    .padding(
                                        start = LumeSpacing.md,
                                        end = LumeSpacing.md,
                                        top = LumeSpacing.xs
                                    )
                                    .testTag("start_row")
                            ) {
                                startActions.forEach { action ->
                                    StartRow(
                                        action = action,
                                        onPickWithTarget = onPickWithTarget,
                                        onCameraClick = onOpenCamera
                                    )
                                }
                            }
                        }
                    }
                    // Fotos de exemplo (Fase 1): as 12 amostras
                    // embutidas — tocar abre a foto no Editor.
                    // A URI é do próprio pacote (recurso): o
                    // ContentResolver abre sem permissão, e o
                    // Editor decodifica como qualquer foto.
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier.padding(top = 24.dp)
                        ) {
                            SectionTitle(
                                stringResource(R.string.library_sample_photos),
                                modifier = Modifier.padding(
                                    horizontal = LumeSpacing.md
                                )
                            )
                            LazyRow(
                                contentPadding = PaddingValues(
                                    horizontal = LumeSpacing.md
                                ),
                                horizontalArrangement = Arrangement.spacedBy(
                                    LumeSpacing.sm
                                ),
                                modifier = Modifier
                                    .padding(top = LumeSpacing.xs)
                                    .testTag("sample_row")
                            ) {
                                items(
                                    items = SamplePhotos.all,
                                    key = { it }
                                ) { resId ->
                                    SampleTile(
                                        resId = resId,
                                        onClick = {
                                            onOpenEditor(
                                                Uri.parse(
                                                    "android.resource://" +
                                                        "${context.packageName}/$resId"
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (query.isBlank()) {
                        if (groups.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = stringResource(
                                        R.string.library_no_photos_on_device
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        horizontal = LumeSpacing.md,
                                        vertical = LumeSpacing.lg
                                    )
                                )
                            }
                        }
                        for (group in groups) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                DateHeader(
                                    label = group.label,
                                    count = group.items.size
                                )
                            }
                            items(
                                items = group.items,
                                key = { it.id }
                            ) { photo ->
                                DevicePhotoCell(
                                    photo = photo,
                                    edited = photo.uri.toString() in draftUris,
                                    onClick = { onOpenEditor(photo.uri) }
                                )
                            }
                        }
                    } else {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            SectionTitle(
                                stringResource(R.string.library_your_photos),
                                modifier = Modifier.padding(
                                    start = LumeSpacing.md,
                                    top = LumeSpacing.md
                                )
                            )
                        }
                        if (visiblePhotos.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = stringResource(
                                        R.string.library_no_photo_with_name
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        horizontal = LumeSpacing.md,
                                        vertical = LumeSpacing.lg
                                    )
                                )
                            }
                        }
                        items(
                            items = visiblePhotos,
                            key = { it.id }
                        ) { photo ->
                            DevicePhotoCell(
                                photo = photo,
                                edited = photo.uri.toString() in draftUris,
                                onClick = { onOpenEditor(photo.uri) }
                            )
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = stringResource(R.string.library_footer_tagline),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 42.dp, bottom = 88.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        HomeTopBar(
            onOpenPaywall = onOpenPaywall,
            showDivider = topBarScrolled,
            onSearchClick = {
                if (searchExpanded) {
                    query = ""
                    searchExpanded = false
                } else {
                    searchExpanded = true
                }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
        // O botão + está em todos os estados da aba: ele abre o
        // seletor do sistema, que não precisa de permissão nenhuma
        // — a promessa de que negar nunca quebra o app.
        ExtendedFloatingActionButton(
            onClick = onPickPhoto,
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.library_new_edit),
                    modifier = Modifier.size(24.dp)
                )
            },
            text = { Text(stringResource(R.string.library_new_edit)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(LumeSpacing.md)
                .height(56.dp)
                .testTag("fab_new_edit")
        )
    }
}

/**
 * Uma linha de "Começar" (0.15.9): ícone, nome e seta. O toque abre
 * o seletor de fotos e o Editor já na ferramenta da linha — ou no
 * padrão, quando a linha não tem ferramenta (alvo nulo). A linha
 * Câmera abre a câmera do app, não o seletor.
 */
@Composable
private fun StartRow(
    action: StartAction,
    onPickWithTarget: (PendingEditorTarget.Target?) -> Unit,
    onCameraClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (action.isCamera) Modifier.testTag("start_camera") else Modifier
            )
            .clickable {
                if (action.isCamera) {
                    onCameraClick()
                } else {
                    onPickWithTarget(action.target)
                }
            }
            .padding(vertical = LumeSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = stringResource(action.labelRes),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Uma foto de exemplo (Fase 1): miniatura real embutida, no mesmo
 * tamanho do atalho de "Começar". O toque abre a foto no Editor,
 * como se fosse uma foto do aparelho.
 */
@Composable
private fun SampleTile(
    @DrawableRes resId: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(96.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = stringResource(R.string.library_sample_photo_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** Cabeçalho de um dia da grade: data + quantidade de fotos. */
@Composable
private fun DateHeader(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = LumeSpacing.md,
                end = LumeSpacing.md,
                top = LumeSpacing.md,
                bottom = LumeSpacing.xs
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = pluralStringResource(R.plurals.library_photo_count, count, count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PhotoSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.library_search_photos_hint)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("photo_search")
    )
}

@Composable
private fun DevicePhotoCell(
    photo: DevicePhoto,
    edited: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(photo.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photo.id) {
        bitmap = DevicePhotos.thumbnail(context, photo)
    }

    Box(
        modifier = modifier
            // Quadrado (padrão): o mosaico da 0.15.15 usava a
            // proporção real da foto e ficou feio no aparelho dele.
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick)
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (edited) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(18.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(
                            R.string.library_photo_edited_desc
                        ),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}

/**
 * Cartão de rascunho (0.15.11): 264 de largura, foto de 176 de
 * altura — a foto manda no cartão. Selos Texto e Corte sobre a
 * foto, só quando a edição tem aquilo (dados que já existem no
 * rascunho, sem mudança de banco). Deslize para a esquerda revela
 * o Excluir vermelho atrás do cartão; soltar com mais da metade
 * deixa aberto, toque no cartão fecha. O deslize é do cartão, não
 * da fileira: o arraste passa primeiro pela fileira (nested scroll)
 * — com um rascunho só a fileira não rola e o deslize abre na
 * hora; com vários, a fileira rola e o deslize vale no fim dela.
 * No modo Selecionar o deslize desliga.
 */
@Composable
fun DraftCard(
    draft: Draft,
    selected: Boolean,
    selectionMode: Boolean,
    swipeOpen: Boolean,
    onSwipeOpenChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    // Selos resolvidos aqui (composição): o remember abaixo não pode
    // chamar stringResource.
    val textBadge = stringResource(R.string.editor_tool_text)
    val cropBadge = stringResource(R.string.library_draft_badge_crop)
    val deleteWidthPx = with(density) { 96.dp.toPx() }
    val decaySpec = rememberSplineBasedDecay<Float>()
    val swipeState = remember(density, decaySpec) {
        AnchoredDraggableState<Int>(
            initialValue = 0,
            anchors = DraggableAnchors {
                0 at 0f
                1 at -deleteWidthPx
            },
            positionalThreshold = { distance -> distance * 0.5f },
            velocityThreshold = { with(density) { 125.dp.toPx() } },
            snapAnimationSpec = spring(),
            decayAnimationSpec = decaySpec
        )
    }
    // O estado do deslize manda para o pai; o pai manda de volta
    // (um aberto por vez, fechar ao entrar no Selecionar).
    LaunchedEffect(swipeState.currentValue) {
        onSwipeOpenChange(swipeState.currentValue == 1)
    }
    LaunchedEffect(swipeOpen) {
        if (!swipeOpen && swipeState.currentValue == 1) {
            // Fechar por fora (outro cartão abriu, entrou no
            // Selecionar): na 1.7.0 não existe animateTo/snapTo no
            // AnchoredDraggableState — o caminho público é
            // anchoredDrag(targetValue), que leva o cartão ao
            // selo 0 (sem animação; a atenção está no outro cartão).
            swipeState.anchoredDrag(targetValue = 0) { _, _ -> }
        }
    }
    val badges = remember(draft) {
        buildList {
            if (draft.textOverlays.any { !it.isEmpty }) add(textBadge)
            if (draft.geometry != Geometry.IDENTITY) add(cropBadge)
        }
    }
    Box(
        modifier = modifier
            .width(264.dp)
            .testTag("draft_card_${draft.id}")
    ) {
        // Atrás do cartão: o Excluir vermelho (só aparece com o
        // deslize; com o cartão fechado ele fica todo coberto).
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    MaterialTheme.colorScheme.error,
                    RoundedCornerShape(12.dp)
                )
                .clickable(enabled = swipeOpen) { onDelete() },
            contentAlignment = Alignment.CenterEnd
        ) {
            Text(
                text = stringResource(R.string.common_delete),
                color = MaterialTheme.colorScheme.onError,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .testTag("draft_delete_${draft.id}")
                    .padding(end = LumeSpacing.md)
            )
        }
        Card(
            onClick = onOpen,
            border = if (selected) {
                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            },
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeState.requireOffset().roundToInt(), 0) }
                .anchoredDraggable(
                    state = swipeState,
                    orientation = Orientation.Horizontal,
                    enabled = !selectionMode
                )
        ) {
            // Cartão aprovado na prévia (0.15.15): título e data
            // DENTRO da foto, sobre o degradê — sem a faixa de texto
            // embaixo. O cartão inteiro é foto.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                DraftThumbnail(
                    photoUri = draft.photoUri,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.65f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(LumeSpacing.xs)
                ) {
                    if (badges.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            badges.forEach { label ->
                                Surface(
                                    color = Color.Black.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(
                                            horizontal = 8.dp,
                                            vertical = 4.dp
                                        )
                                    )
                                }
                            }
                        }
                    }
                    val title = rememberDraftTitle(draft.photoUri)
                    if (title != null) {
                        Text(
                            text = title,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Uma linha só (0.15.9): "Editada · agora mesmo".
                    Text(
                        text = stringResource(
                            R.string.library_draft_edited,
                            formatDraftDate(context, draft.updatedAtMillis)
                        ),
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(LumeSpacing.xs)
                            .size(24.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = stringResource(
                                    R.string.library_draft_selected
                                ),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A foto de amostra dos cartões de preset: o primeiro rascunho,
 * decodificado uma vez. A miniatura em arquivo vence (não depende
 * da permissão temporária do seletor); sem ela, tenta a URI.
 * Nulo sem rascunho ou se a foto sumiu.
 */
@Composable
private fun rememberSampleBitmap(photoUri: String?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(photoUri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photoUri) {
        if (photoUri == null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            try {
                DraftThumbnails.load(context, photoUri)
                    ?: BitmapLoader.decodePreview(context, Uri.parse(photoUri))
            } catch (e: Exception) {
                null
            }
        }
        bitmap = loaded
    }

    return bitmap?.asImageBitmap()
}

/**
 * Uma foto genérica do app, decodificada uma vez. Fica em
 * drawable-nodpi para o sistema não reescalar por densidade.
 */
@Composable
private fun rememberDrawableSample(@DrawableRes resId: Int): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(resId) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(resId) {
        val loaded = withContext(Dispatchers.IO) {
            try {
                BitmapFactory.decodeResource(context.resources, resId)
            } catch (e: Exception) {
                null
            }
        }
        bitmap = loaded
    }

    return bitmap?.asImageBitmap()
}

/**
 * A amostra de um cartão: a foto do rascunho vence; sem rascunho,
 * o retrato para a coleção de retrato e a paisagem para as outras.
 */
private fun sampleForCollection(
    collection: String,
    draft: ImageBitmap?,
    portrait: ImageBitmap?,
    landscape: ImageBitmap?
): ImageBitmap? {
    return draft ?: if (collection == "Pele e Retrato") portrait else landscape
}

/**
 * O título do cartão de rascunho (0.15.15): o nome do arquivo da
 * foto, sem a extensão, lido da MediaStore. A cópia local (0.15.14)
 * se chama pelo hash — sem título, só a data. URI fora da galeria
 * (recurso, falsa) também volta sem título, nunca estoura.
 */
@Composable
private fun rememberDraftTitle(photoUri: String): String? {
    val context = LocalContext.current
    var title by remember(photoUri) { mutableStateOf<String?>(null) }
    LaunchedEffect(photoUri) {
        title = withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(photoUri)
                if (uri.scheme == "file") return@withContext null
                context.contentResolver.query(
                    uri,
                    arrayOf(MediaStore.Images.Media.DISPLAY_NAME),
                    null, null, null
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val column =
                        cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                    if (column < 0) return@use null
                    cursor.getString(column)
                        ?.substringBeforeLast(".")
                        ?.takeIf { it.isNotBlank() }
                }
            } catch (e: Exception) {
                null
            }
        }
    }
    return title
}

@Composable
private fun DraftThumbnail(photoUri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(photoUri) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(photoUri) { mutableStateOf(false) }

    LaunchedEffect(photoUri) {
        val loaded = withContext(Dispatchers.IO) {
            try {
                // A miniatura em arquivo vence: a permissão do
                // seletor expira e a URI deixa de abrir.
                DraftThumbnails.load(context, photoUri)
                    ?: BitmapLoader.decodePreview(context, Uri.parse(photoUri))
            } catch (e: Exception) {
                null
            }
        }
        if (loaded == null) {
            failed = true
        } else {
            bitmap = loaded
        }
    }

    val loadedBitmap = bitmap
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (loadedBitmap != null) {
            Image(
                bitmap = loadedBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.library_draft_thumbnail_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Filled.PhotoLibrary,
                contentDescription = if (failed) {
                    stringResource(R.string.library_photo_unavailable)
                } else {
                    null
                },
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatDraftDate(context: Context, millis: Long): String {
    // Nunca java.time (minSdk 24). SimpleDateFormat + catch (Throwable).
    return try {
        val diff = System.currentTimeMillis() - millis
        val minute = 60_000L
        val hour = 60 * minute
        val day = 24 * hour
        when {
            diff < minute -> context.getString(R.string.library_time_now)
            diff < hour -> {
                val value = diff / minute
                context.resources.getQuantityString(
                    R.plurals.library_time_minutes_ago, value.toInt(), value
                )
            }
            diff < day -> {
                val value = diff / hour
                context.resources.getQuantityString(
                    R.plurals.library_time_hours_ago, value.toInt(), value
                )
            }
            diff < 7 * day -> {
                val value = diff / day
                context.resources.getQuantityString(
                    R.plurals.library_time_days_ago, value.toInt(), value
                )
            }
            else -> SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(millis))
        }
    } catch (t: Throwable) {
        context.getString(R.string.library_draft_fallback)
    }
}

/**
 * Aba Presets: a demonstração do preset (antes/depois com wipe),
 * as coleções, a grade de presets com filtros e a importação.
 * Tocar num preset abre o seletor de fotos e aplica o preset à
 * foto escolhida — o mesmo gesto do botão da demonstração.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetsTab(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    onPickWithPreset: (Preset) -> Unit,
    onPickPhoto: () -> Unit,
    onImportPresets: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCollection by remember { mutableStateOf<String?>(null) }

    val collections = remember(state.presets) {
        state.presets.map { it.collection }.distinct()
    }
    val visiblePresets = remember(state.presets, selectedCollection) {
        if (selectedCollection == null) {
            state.presets
        } else {
            state.presets.filter { it.collection == selectedCollection }
        }
    }
    val collectionCards = remember(state.presets, collections) {
        collections.map { collection ->
            collection to state.presets.first { it.collection == collection }
        }
    }

    // A foto de amostra de tudo na aba: o primeiro rascunho,
    // decodificado uma vez. Sem rascunho, as fotos genéricas do
    // app (retrato para Pele e Retrato, paisagem para o resto) —
    // a aba nunca fica com cartões vazios.
    val draftSample = rememberSampleBitmap(state.drafts.firstOrNull()?.photoUri)
    val fallbackPortrait = rememberDrawableSample(SamplePhotos.portrait)
    val fallbackLandscape = rememberDrawableSample(SamplePhotos.landscape)
    val sample = draftSample ?: fallbackPortrait

    // O preset que a demonstração mostra: Pele Dourada, com quedas
    // honestas se a lista mudar (nunca trava a aba).
    val bannerPreset = remember(state.presets) {
        state.presets.find { it.id == BANNER_PRESET_ID }
            ?: state.presets.firstOrNull { it.collection == "Pele e Retrato" }
            ?: state.presets.firstOrNull()
    }
    val bannerFilter = remember(bannerPreset) {
        bannerPreset?.recipe?.let { recipe ->
            ColorFilter.colorMatrix(ColorMatrix(RecipeColorMatrix.values(recipe)))
        }
    }

    // A lista rola por baixo da barra translúcida: o estado de
    // rolagem acende o divisor da barra.
    val presetsListState = rememberLazyListState()
    val presetsScrolled = presetsListState.firstVisibleItemIndex > 0 ||
        presetsListState.firstVisibleItemScrollOffset > 0

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = presetsListState,
            contentPadding = PaddingValues(top = 56.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("presets_list")
        ) {
            item {
                HomeWipeBanner(
                    preset = bannerPreset,
                    sample = sample,
                    filter = bannerFilter,
                    onUsePreset = {
                        bannerPreset?.let { preset -> onPickWithPreset(preset) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                )
            }
            item {
                Column(
                    modifier = Modifier.padding(top = LumeSpacing.lg)
                ) {
                    SectionTitle(
                        stringResource(R.string.library_preset_collections),
                        modifier = Modifier.padding(start = LumeSpacing.md)
                    )
                    LazyRow(
                        modifier = Modifier
                            .testTag("collections_row")
                            .padding(top = LumeSpacing.sm),
                        contentPadding = PaddingValues(
                            horizontal = LumeSpacing.md
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(collectionCards) { (collection, firstPreset) ->
                            val count = state.presets.count {
                                it.collection == collection
                            }
                            CollectionCard(
                                collection = collection,
                                count = count,
                                firstPreset = firstPreset,
                                sample = sampleForCollection(
                                    collection,
                                    draftSample,
                                    fallbackPortrait,
                                    fallbackLandscape
                                ),
                                onClick = { selectedCollection = collection }
                            )
                        }
                        item {
                            CreatePresetCard(
                                onClick = onPickPhoto
                            )
                        }
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier.padding(
                        top = LumeSpacing.lg,
                        bottom = LumeSpacing.xl
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = LumeSpacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle(
                            stringResource(R.string.library_presets),
                            modifier = Modifier.testTag("presets_title")
                        )
                        TextButton(onClick = onImportPresets) {
                            Text(stringResource(R.string.library_import_presets))
                        }
                    }
                    LazyRow(
                        modifier = Modifier.padding(top = LumeSpacing.xs),
                        contentPadding = PaddingValues(
                            horizontal = LumeSpacing.md
                        ),
                        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.xs)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCollection == null,
                                onClick = { selectedCollection = null },
                                label = { Text(stringResource(R.string.library_presets_all)) }
                            )
                        }
                        items(collections) { collection ->
                            FilterChip(
                                selected = selectedCollection == collection,
                                onClick = { selectedCollection = collection },
                                label = { Text(collection) }
                            )
                        }
                    }
                    FlowRow(
                        maxItemsInEachRow = 2,
                        horizontalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(LumeSpacing.sm),
                        modifier = Modifier.padding(
                            start = LumeSpacing.md,
                            end = LumeSpacing.md,
                            top = LumeSpacing.sm
                        )
                    ) {
                        visiblePresets.forEach { preset ->
                            PresetGridCard(
                                preset = preset,
                                sample = sampleForCollection(
                                    preset.collection,
                                    draftSample,
                                    fallbackPortrait,
                                    fallbackLandscape
                                ),
                                onClick = { onPickWithPreset(preset) },
                                onDelete = if (preset.isBuiltIn) {
                                    null
                                } else {
                                    { viewModel.deletePreset(preset.id) }
                                }
                            )
                        }
                    }
                }
            }
        }
        HomeTopBar(
            onOpenPaywall = onOpenPaywall,
            showDivider = presetsScrolled,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

/**
 * A demonstração de um preset, não anúncio. A foto do primeiro
 * rascunho com o preset varrendo em diagonal (depois à esquerda
 * da linha, original à direita); segurar mostra o original — o
 * mesmo gesto de comparar do Editor. Sem rascunho, gradiente da
 * marca. O botão aplica o preset à foto escolhida.
 */
@Composable
private fun HomeWipeBanner(
    preset: Preset?,
    sample: ImageBitmap?,
    filter: ColorFilter?,
    onUsePreset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var held by remember { mutableStateOf(false) }
    val wipeTransition = rememberInfiniteTransition(label = "wipe")
    val wipeFraction by wipeTransition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.94f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wipeFraction"
    )
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val widthPx = remember(density, maxWidth) {
            with(density) { maxWidth.toPx() }
        }
        val slantPx = remember(density) {
            with(density) { 24.dp.toPx() }
        }
        if (sample != null) {
            // Original por baixo, foto com preset por cima recortada
            // pela linha do wipe. Segurar esconde a camada do preset.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                held = true
                                tryAwaitRelease()
                                held = false
                            }
                        )
                    }
            ) {
                Image(
                    bitmap = sample,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Image(
                    bitmap = sample,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = filter,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(WipeShape(wipeFraction, slantPx))
                        .graphicsLayer { alpha = if (held) 0f else 1f }
                )
                // Linha do wipe, inclinada igual ao recorte.
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset((widthPx * wipeFraction).toInt(), 0) }
                        .width(3.dp)
                        .height(260.dp)
                        .graphicsLayer {
                            rotationZ = -7f
                            alpha = if (held) 0f else 1f
                        }
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        } else {
            // Sem rascunho: gradiente da marca, sem foto inventada.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Collections,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                    modifier = Modifier.size(72.dp)
                )
            }
        }
        // Sombra para a legenda continuar legível sobre a foto.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.25f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.55f)
                        )
                    )
                )
        )
        if (preset != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 16.dp, end = 24.dp),
                verticalArrangement = Arrangement.spacedBy(LumeSpacing.xxs)
            ) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.library_collection_name, preset.collection
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onUsePreset,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.library_use_preset),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

/** Recorte diagonal do wipe: mostra a camada do preset à esquerda. */
private class WipeShape(
    private val fraction: Float,
    private val slantPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val x = size.width * fraction
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(x, 0f)
            lineTo(x - slantPx, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Cartão de coleção: 112x149, foto com o visual do primeiro preset. */
@Composable
private fun CollectionCard(
    collection: String,
    count: Int,
    firstPreset: Preset,
    sample: ImageBitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Miniatura rápida pela matriz (aproximação v1): o visual
    // completo do preset só aparece no Editor e na exportação.
    val filter = remember(firstPreset.recipe) {
        ColorFilter.colorMatrix(
            ColorMatrix(RecipeColorMatrix.values(firstPreset.recipe))
        )
    }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.size(width = 112.dp, height = 149.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (sample != null) {
                Image(
                    bitmap = sample,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = filter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                PresetSwatch(
                    preset = firstPreset,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.75f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(
                        start = 10.dp,
                        end = 10.dp,
                        bottom = 9.dp
                    )
            ) {
                Text(
                    text = collection,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.library_preset_count, count, count
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

/** Cartão "Criar preset": abre o seletor (o preset nasce de uma edição). */
@Composable
private fun CreatePresetCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val dashPx = remember(density) { with(density) { 1.dp.toPx() } }
    val radiusPx = remember(density) { with(density) { 14.dp.toPx() } }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .size(width = 112.dp, height = 149.dp)
            .drawBehind {
                drawRoundRect(
                    color = primary.copy(alpha = 0.5f),
                    style = Stroke(
                        width = dashPx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = stringResource(R.string.library_create_preset),
                style = MaterialTheme.typography.labelLarge,
                color = primary
            )
        }
    }
}

@Composable
private fun PresetGridCard(
    preset: Preset,
    sample: ImageBitmap?,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    // Miniatura rápida pela matriz (aproximação v1): o visual
    // completo do preset só aparece no Editor e na exportação.
    val filter = remember(preset.recipe) {
        ColorFilter.colorMatrix(
            ColorMatrix(RecipeColorMatrix.values(preset.recipe))
        )
    }
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier.fillMaxWidth(0.48f)
    ) {
        Column {
            if (sample != null) {
                Image(
                    bitmap = sample,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = filter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                )
            } else {
                PresetSwatch(
                    preset = preset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = LumeSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = LumeSpacing.xs)
                ) {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = preset.collection,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(
                                R.string.library_delete_preset
                            )
                        )
                    }
                }
            }
        }
    }
}
