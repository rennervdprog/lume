package app.lume.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Serialização JSON da receita/preset. Ponto único de encode/decode:
 * Room, exportação/importação de presets e (futuro) sync passam aqui.
 *
 * Regras: nunca estourar em JSON corrompido — decode inválido retorna
 * null e o chamador usa a receita identidade. Sem `!!` neste caminho.
 */
object RecipeJson {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun encodeRecipe(recipe: Recipe): String = json.encodeToString(recipe)

    fun decodeRecipe(raw: String?): Recipe? {
        if (raw.isNullOrBlank()) return null
        return try {
            json.decodeFromString<Recipe>(raw).clamped()
        } catch (e: Exception) {
            null
        }
    }

    fun encodeGeometry(geometry: Geometry): String = json.encodeToString(geometry)

    fun decodeGeometry(raw: String?): Geometry? {
        if (raw.isNullOrBlank()) return null
        return try {
            json.decodeFromString<Geometry>(raw).clamped()
        } catch (e: Exception) {
            null
        }
    }

    fun encodeTextOverlay(overlay: TextOverlay): String =
        encodeTextOverlays(listOf(overlay))

    fun decodeTextOverlay(raw: String?): TextOverlay? =
        decodeTextOverlays(raw).firstOrNull()

    /**
     * Lista de textos (0.15.10): o rascunho guarda as camadas
     * inteiras. O decode aceita o formato antigo (um único
     * objeto) e o novo (lista) — rascunho de versão anterior
     * abre com o texto dele numa lista de 1.
     */
    fun encodeTextOverlays(overlays: List<TextOverlay>): String =
        json.encodeToString(overlays)

    fun decodeTextOverlays(raw: String?): List<TextOverlay> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString<List<TextOverlay>>(raw)
                .map { it.clamped() }
        } catch (e: Exception) {
            try {
                val single = json.decodeFromString<TextOverlay>(raw).clamped()
                listOf(single)
            } catch (e2: Exception) {
                emptyList()
            }
        }
    }

    fun encodePreset(preset: Preset): String = json.encodeToString(preset)

    fun decodePreset(raw: String?): Preset? {
        if (raw.isNullOrBlank()) return null
        return try {
            val decoded = json.decodeFromString<Preset>(raw)
            decoded.copy(recipe = decoded.recipe.clamped())
        } catch (e: Exception) {
            null
        }
    }

    fun encodePresetList(presets: List<Preset>): String =
        json.encodeToString(presets)

    fun decodePresetList(raw: String?): List<Preset>? {
        if (raw.isNullOrBlank()) return null
        return try {
            json.decodeFromString<List<Preset>>(raw)
                .map { it.copy(recipe = it.recipe.clamped()) }
        } catch (e: Exception) {
            null
        }
    }
}
