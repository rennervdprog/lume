package app.lume.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogTest {

    @Test
    fun categoriasCobremOs36Presets() {
        val categories = PresetCatalog.categories(BuiltInPresets.all)
        assertEquals(
            listOf(
                "Essenciais",
                "Preto e Branco",
                "Pele e Retrato",
                "Praia e Verão",
                "Cidade e Rua",
                "Comida e Produto",
                "Filme e Vintage"
            ),
            categories
        )
        // Nenhum preset fora de Todas nem da sua categoria.
        assertEquals(36, PresetCatalog.inCategory(BuiltInPresets.all, null).size)
        val covered = categories.flatMap {
            PresetCatalog.inCategory(BuiltInPresets.all, it)
        }
        assertEquals(36, covered.size)
        assertEquals(
            BuiltInPresets.all.map { it.id }.toSet(),
            covered.map { it.id }.toSet()
        )
    }

    @Test
    fun categoriaDoUsuarioEntraComoChip() {
        val mine = Preset(
            id = "user-1",
            name = "Meu preset",
            collection = "Meus presets",
            recipe = Recipe(contrast = 10f)
        )
        val all = BuiltInPresets.all + mine
        assertTrue("Meus presets" in PresetCatalog.categories(all))
        assertEquals(listOf(mine), PresetCatalog.inCategory(all, "Meus presets"))
    }

    @Test
    fun favoritoAlternaEPersisteNaLista() {
        var ids = emptyList<String>()
        ids = PresetCatalog.toggleFavorite(ids, "builtin-filme-400")
        ids = PresetCatalog.toggleFavorite(ids, "builtin-luz-da-manha")
        assertEquals(
            listOf("builtin-filme-400", "builtin-luz-da-manha"), ids
        )
        // Favoritos na ordem do catálogo, não na ordem do toque.
        assertEquals(
            listOf("Luz da Manhã", "Filme 400"),
            PresetCatalog.favorites(BuiltInPresets.all, ids.toSet())
                .map { it.name }
        )
        ids = PresetCatalog.toggleFavorite(ids, "builtin-filme-400")
        assertEquals(listOf("builtin-luz-da-manha"), ids)
        assertTrue(
            PresetCatalog.favorites(BuiltInPresets.all, emptySet()).isEmpty()
        )
    }

    @Test
    fun intensidadeInterpolaDaBaseAoPreset() {
        val base = Recipe(exposure = 0.5f, contrast = 20f)
        val preset = BuiltInPresets.byId("builtin-tarde-dourada")!!.recipe
        // 0% = receita de antes, intacta nos campos do preset.
        val zero = base.interpolatedTo(preset, 0f)
        assertEquals(base.exposure, zero.exposure, 0.0001f)
        assertEquals(base.contrast, zero.contrast, 0.0001f)
        // 100% = preset cheio.
        val full = base.interpolatedTo(preset, 1f)
        assertEquals(preset.exposure, full.exposure, 0.0001f)
        assertEquals(preset.contrast, full.contrast, 0.0001f)
        assertEquals(preset.temperature, full.temperature, 0.0001f)
        // 50% = meio do caminho.
        val half = base.interpolatedTo(preset, 0.5f)
        assertEquals(
            (base.contrast + preset.contrast) / 2f, half.contrast, 0.0001f
        )
    }
}
