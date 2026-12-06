package app.lume.data

import app.lume.core.Geometry
import app.lume.core.Recipe
import app.lume.core.RecipeJson
import app.lume.core.TextOverlay
import app.lume.data.local.DraftDao
import app.lume.data.local.DraftEntity
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Rascunho = URI da foto + receita + geometria + textos. Desde a
 * 0.15.14 a foto original vive numa cópia dentro do app
 * ([DraftPhotoStore]): a URI da galeria morre quando a permissão do
 * seletor expira, e o rascunho não pode depender dela. A mistura
 * guarda modo e opacidade na receita, mas a segunda foto vive só na
 * sessão (nunca no rascunho). Os textos são uma lista (0.15.10):
 * vazia = sem texto na foto.
 */
data class Draft(
    val id: String,
    val photoUri: String,
    val recipe: Recipe,
    val geometry: Geometry = Geometry.IDENTITY,
    val textOverlays: List<TextOverlay> = emptyList(),
    val updatedAtMillis: Long
)

interface DraftRepository {
    val drafts: Flow<List<Draft>>
    /**
     * Salva (ou atualiza) o rascunho da foto. [geometry] e
     * [textOverlays] null = mantém o que já estava guardado (é o
     * caso de colar uma edição copiada: só a receita muda). Para
     * zerar os textos, passe a lista vazia explicitamente.
     */
    suspend fun saveDraft(
        photoUri: String,
        recipe: Recipe,
        geometry: Geometry? = null,
        textOverlays: List<TextOverlay>? = null
    ): Draft
    suspend fun getDraft(id: String): Draft?
    suspend fun deleteDraft(id: String)
    suspend fun deleteAllDrafts()
}

class LocalDraftRepository(
    private val draftDao: DraftDao
) : DraftRepository {

    override val drafts: Flow<List<Draft>> = draftDao.observeAll()
        .map { entities -> entities.mapNotNull { it.toDraft() } }

    override suspend fun saveDraft(
        photoUri: String,
        recipe: Recipe,
        geometry: Geometry?,
        textOverlays: List<TextOverlay>?
    ): Draft {
        val existing = draftDao.getByPhotoUri(photoUri)
        val now = System.currentTimeMillis()
        val entity = DraftEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            photoUri = photoUri,
            recipeJson = RecipeJson.encodeRecipe(recipe.clamped()),
            geometryJson = geometry?.let { RecipeJson.encodeGeometry(it.clamped()) }
                ?: existing?.geometryJson,
            textOverlayJson = textOverlays?.let {
                RecipeJson.encodeTextOverlays(it.map { overlay -> overlay.clamped() })
            }
                ?: existing?.textOverlayJson,
            updatedAtMillis = now
        )
        draftDao.upsert(entity)
        return Draft(
            id = entity.id,
            photoUri = photoUri,
            recipe = recipe.clamped(),
            geometry = geometry?.clamped()
                ?: RecipeJson.decodeGeometry(existing?.geometryJson)
                ?: Geometry.IDENTITY,
            textOverlays = textOverlays?.map { it.clamped() }
                ?: RecipeJson.decodeTextOverlays(existing?.textOverlayJson),
            updatedAtMillis = now
        )
    }

    override suspend fun getDraft(id: String): Draft? =
        draftDao.getById(id)?.toDraft()

    override suspend fun deleteDraft(id: String) {
        draftDao.delete(id)
    }

    override suspend fun deleteAllDrafts() {
        draftDao.deleteAll()
    }

    private fun DraftEntity.toDraft(): Draft? {
        val recipe = RecipeJson.decodeRecipe(recipeJson) ?: return null
        return Draft(
            id = id,
            photoUri = photoUri,
            recipe = recipe,
            geometry = RecipeJson.decodeGeometry(geometryJson) ?: Geometry.IDENTITY,
            textOverlays = RecipeJson.decodeTextOverlays(textOverlayJson),
            updatedAtMillis = updatedAtMillis
        )
    }
}
