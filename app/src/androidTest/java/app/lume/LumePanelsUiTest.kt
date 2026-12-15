package app.lume

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.lume.core.BuiltInPresets
import app.lume.core.FaceRetouch
import app.lume.core.FaceToolStatus
import app.lume.core.Geometry
import app.lume.core.ObjectToolStatus
import app.lume.core.Recipe
import app.lume.core.RetouchMode
import app.lume.core.TextFont
import app.lume.core.TextOverlay
import app.lume.ui.editor.AdjustPanel
import app.lume.ui.editor.BackgroundRetouchPanel
import app.lume.ui.editor.CropPanel
import app.lume.ui.editor.CropTab
import app.lume.ui.editor.EditorTool
import app.lume.ui.editor.EditorToolRail
import app.lume.ui.editor.FaceRetouchPanel
import app.lume.ui.editor.FaceSubTool
import app.lume.ui.editor.EditorTopBar
import app.lume.ui.editor.FilterPanel
import app.lume.ui.editor.HistoryPanel
import app.lume.ui.editor.ObjectErasePanel
import app.lume.ui.editor.RemoveTab
import app.lume.ui.editor.RemoveTabs
import app.lume.ui.editor.TextPanel
import app.lume.ui.theme.LumeTheme
import org.junit.Assert
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Testes de UI instrumentados dos painéis do Editor, com estado
 * controlado pelo teste (sem banco, sem foto): provam que cada
 * painel renderiza, que a sub-ferramenta troca o controle exibido e
 * que o slider fino responde ao arrasto de verdade.
 *
 * Roda no CI via `:app:connectedDebugAndroidTest` (job "UI tests"),
 * junto com [LumeAppUiTest].
 */
@RunWith(AndroidJUnit4::class)
class LumePanelsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun painelAjustar_mostraGrupoLuzEmpilhado() {
        // Redesenho passo 1 (11/12): o painel mostra SÓ o grupo
        // aberto na sub-aba (aqui Luz, pela sub-ferramenta
        // Exposição) — sem abas de grupo dentro do painel.
        var selectedSub by mutableStateOf("exposure")
        composeRule.setContent {
            LumeTheme {
                AdjustPanel(
                    recipe = Recipe(exposure = 0.5f, contrast = 10f),
                    isPro = false,
                    selectedSub = selectedSub,
                    onSubSelect = { selectedSub = it },
                    hslChannel = 0,
                    onHslChannelSelect = {},
                    hslAttr = "hue",
                    onHslAttrSelect = {},
                    onDraft = {},
                    onCommit = {},
                    onRequestPaywall = {}
                )
            }
        }
        // Sem abas de grupo dentro do painel: quem troca de grupo é
        // a sub-aba acima do trilho.
        composeRule.onNodeWithText("Cor").assertDoesNotExist()
        composeRule.onNodeWithText("Efeitos").assertDoesNotExist()
        composeRule.onNodeWithText("Detalhe").assertDoesNotExist()
        // Os 6 sliders de Luz estão na tela ao mesmo tempo.
        composeRule.onNodeWithText("Exposição").assertIsDisplayed()
        composeRule.onNodeWithText("+0.5").assertIsDisplayed()
        composeRule.onNodeWithText("Contraste").assertIsDisplayed()
        composeRule.onNodeWithText("+10").assertIsDisplayed()
        composeRule.onNodeWithText("Realces").assertIsDisplayed()
        composeRule.onNodeWithText("Sombras").assertIsDisplayed()
        composeRule.onNodeWithText("Brancos").assertIsDisplayed()
        composeRule.onNodeWithText("Pretos").assertIsDisplayed()
        // Sem fileira de sub-ferramentas: nenhuma tag sub_* existe.
        Assert.assertTrue(
            "a fileira de sub-ferramentas não deveria existir",
            composeRule.onAllNodesWithTag("sub_strip")
                .fetchSemanticsNodes().isEmpty()
        )
        uitestShot("10_ajustar_troca")
    }
    @Test
    fun painelAjustar_mostraCurva() {
        composeRule.setContent {
            LumeTheme {
                // A Curva vive no grupo Luz (redesenho passo 1), que
                // é alto: o harness rola como o painel real rola.
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .testTag("painel_scroll")
                ) {
                    AdjustPanel(
                        recipe = Recipe(),
                        isPro = false,
                        selectedSub = "curve",
                        onSubSelect = {},
                        hslChannel = 0,
                        onHslChannelSelect = {},
                        hslAttr = "hue",
                        onHslAttrSelect = {},
                        onDraft = {},
                        onCommit = {},
                        onRequestPaywall = {}
                    )
                }
            }
        }
        // 0.15.9: a curva é uma linha ("Curva de tons ›") com o nome
        // do preset à direita; os chips só aparecem ao abrir a linha.
        composeRule.onNodeWithText("Curva de tons").performScrollTo()
        composeRule.onNodeWithText("Curva de tons").assertIsDisplayed()
        composeRule.onNodeWithText("Linear").assertIsDisplayed()
        composeRule.onNodeWithText("Curva de tons").performClick()
        // "Contraste", "Fade" e "Suave" são os chips de preset da
        // própria curva. O chip "Contraste" é o nó clicável — o
        // rótulo do slider Contraste do grupo Luz também está na
        // tela (redesenho passo 1: o grupo inteiro fica composto).
        // Os chips abrem abaixo da dobra e vivem numa fileira de
        // rolagem horizontal: quem rola até eles é o contêiner
        // vertical do painel (rolar a partir do chip mexe no eixo
        // errado).
        composeRule.onNodeWithTag("painel_scroll")
            .performScrollToNode(hasText("Suave"))
        composeRule.onNode(
            hasClickAction() and hasText("Contraste")
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Fade").assertIsDisplayed()
        composeRule.onNodeWithText("Suave").assertIsDisplayed()
        uitestShot("11_ajustar_curva")
    }
    @Test
    fun sliderFino_arrastarMudaOValorEConfirma() {
        val recorded = mutableListOf<Float>()
        var finished = 0
        composeRule.setContent {
            LumeTheme {
                AdjustPanel(
                    recipe = Recipe(),
                    isPro = false,
                    selectedSub = "exposure",
                    onSubSelect = {},
                    hslChannel = 0,
                    onHslChannelSelect = {},
                    hslAttr = "hue",
                    onHslAttrSelect = {},
                    onDraft = { recorded.add(it.exposure) },
                    onCommit = { finished++ },
                    onRequestPaywall = {}
                )
            }
        }
        // Arrasto da esquerda para a direita sobre o slider fino.
        // 0.15.9: há um slider por ferramenta empilhada — o primeiro
        // é o da Exposição.
        composeRule.onAllNodesWithTag("slim_slider").onFirst()
            .performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        Assert.assertTrue("arrasto não gerou valores", recorded.isNotEmpty())
        Assert.assertTrue(
            "arrasto p/ direita não subiu o valor: $recorded",
            recorded.any { it > 1f }
        )
        Assert.assertEquals("arrasto não confirmou ao soltar", 1, finished)
        uitestShot("12_slider_arrasto")
    }

    @Test
    fun painelAjustar_hslMostraPontosAtributoESelo() {
        var hslAttr by mutableStateOf("hue")
        var paywallRequested = false
        composeRule.setContent {
            LumeTheme {
                // O HSL vive no grupo Cor (redesenho passo 1), que
                // é alto: o harness rola como o painel real rola.
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AdjustPanel(
                        recipe = Recipe(),
                        isPro = false,
                        selectedSub = "hsl",
                        onSubSelect = {},
                        hslChannel = 0,
                        onHslChannelSelect = {},
                        hslAttr = hslAttr,
                        onHslAttrSelect = { hslAttr = it },
                        onDraft = {},
                        onCommit = {},
                        onRequestPaywall = { paywallRequested = true }
                    )
                }
            }
        }
        // Sem cabeçalho de grupo dentro do painel: quem nomeia o
        // grupo é a sub-aba. A seção HSL fica no fim do grupo Cor.
        composeRule.onNodeWithText("Vermelho · Matiz").performScrollTo()
        // Legenda do slider = canal + atributo.
        composeRule.onNodeWithText("Vermelho · Matiz").assertIsDisplayed()
        // Grátis libera os 4 primeiros canais; os outros 4 têm cadeado.
        composeRule.onAllNodesWithContentDescription("Canal Pro")
            .assertCountEquals(4)
        // Tocar num canal travado pede o paywall.
        composeRule.onAllNodesWithContentDescription("Canal Pro")[0]
            .performClick()
        Assert.assertTrue(paywallRequested)
        // O chip de atributo troca o slider. O chip é o único nó
        // "Saturação" clicável (o rótulo do slider de Saturação do
        // grupo Cor não é).
        composeRule.onNode(
            hasClickAction() and hasText("Saturação")
        ).performClick()
        composeRule.onNodeWithText("Vermelho · Saturação").assertIsDisplayed()
        // A seção HSL tem selo ★ nos canais Pro, mas interagir com
        // ela não pede o paywall (os 4 canais grátis funcionam).
        paywallRequested = false
        composeRule.onNode(
            hasClickAction() and hasText("Matiz")
        ).performClick()
        Assert.assertFalse(paywallRequested)
        composeRule.onNodeWithText("Vermelho · Matiz").assertIsDisplayed()
        uitestShot("13_ajustar_hsl")
    }
    @Test
    fun painelAjustar_efeitoMostraSlidersEmpilhados() {
        var selectedSub by mutableStateOf("clarity")
        composeRule.setContent {
            LumeTheme {
                // Detalhe completo (11/12) tem 6 sliders: o harness
                // rola como o painel real rola.
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AdjustPanel(
                        recipe = Recipe(clarity = 10f, vignette = 20f),
                        isPro = false,
                        selectedSub = selectedSub,
                        onSubSelect = { selectedSub = it },
                        hslChannel = 0,
                        onHslChannelSelect = {},
                        hslAttr = "hue",
                        onHslAttrSelect = {},
                        onDraft = {},
                        onCommit = {},
                        onRequestPaywall = {}
                    )
                }
            }
        }
        // Redesenho passo 1: Claridade mora no grupo Detalhe; a
        // Vinheta mudou para Efeitos e NÃO aparece aqui.
        composeRule.onNodeWithText("Claridade").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("+10").assertIsDisplayed()
        composeRule.onNodeWithText("Vinheta").assertDoesNotExist()
        uitestShot("14_ajustar_efeitos")
    }

    @Test
    fun painelDetalhe_mostraSeisSliders() {
        var selectedSub by mutableStateOf("sharpness")
        composeRule.setContent {
            LumeTheme {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .testTag("painel_scroll")
                ) {
                    AdjustPanel(
                        recipe = Recipe(sharpness = 40f, grain = 25f),
                        isPro = false,
                        selectedSub = selectedSub,
                        onSubSelect = { selectedSub = it },
                        hslChannel = 0,
                        onHslChannelSelect = {},
                        hslAttr = "hue",
                        onHslAttrSelect = {},
                        onDraft = {},
                        onCommit = {},
                        onRequestPaywall = {}
                    )
                }
            }
        }
        // Detalhe completo (11/12): Nitidez, Redução de ruído e
        // Grão novos, depois Claridade, Desfoque e Pele. Desfoque
        // e Pele são Pro: sem Pro viram linha travada com o nome.
        composeRule.onNodeWithText("Nitidez").assertIsDisplayed()
        composeRule.onNodeWithText("40%").assertIsDisplayed()
        composeRule.onNodeWithText("Redução de ruído").assertIsDisplayed()
        composeRule.onNodeWithText("Grão").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("25%").assertIsDisplayed()
        composeRule.onNodeWithText("Claridade").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Desfoque").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pele").performScrollTo().assertIsDisplayed()
    }
    @Test
    fun painelFiltro_mostraMiniaturasEIntensidade() {
        var appliedName: String? by mutableStateOf(null)
        composeRule.setContent {
            LumeTheme {
                FilterPanel(
                    presets = BuiltInPresets.all,
                    preview = null,
                    appliedPresetName = appliedName,
                    presetIntensity = 1f,
                    onApplyPreset = { appliedName = it.name },
                    onClearPreset = { appliedName = null },
                    onIntensityChange = {},
                    onIntensityFinished = {},
                    onSavePresetClick = {},
                    onSharePresetClick = {},
                    onShuffleClick = {}
                )
            }
        }
        // Grade de miniaturas vivas (11/12): Original + presets,
        // chips de categoria fixos no topo.
        composeRule.onNodeWithTag("preset_grid").assertIsDisplayed()
        composeRule.onNodeWithText("Original").assertIsDisplayed()
        composeRule.onNodeWithText("Luz da Manhã").assertIsDisplayed()
        composeRule.onNodeWithText("Embaralhar").assertIsDisplayed()
        composeRule.onNodeWithText("Todas").assertIsDisplayed()
        composeRule.onNodeWithText("Favoritos").assertIsDisplayed()
        // Intensidade só aparece com preset aplicado (preview).
        composeRule.onNodeWithText("Intensidade").assertDoesNotExist()
        composeRule.onNodeWithText("Luz da Manhã").performClick()
        Assert.assertEquals("Luz da Manhã", appliedName)
        composeRule.onNodeWithText("Intensidade").assertIsDisplayed()
        // Original limpa o preset e a intensidade some.
        composeRule.onNodeWithTag("preset_cell_original").performClick()
        Assert.assertEquals(null, appliedName)
        composeRule.onNodeWithText("Intensidade").assertDoesNotExist()
        uitestShot("15_filtro")
    }

    @Test
    fun painelFiltro_mostraAbasLutEIntensidade() {
        var selectedLut: String? by mutableStateOf(null)
        composeRule.setContent {
            LumeTheme {
                FilterPanel(
                    presets = BuiltInPresets.all,
                    preview = null,
                    appliedPresetName = null,
                    presetIntensity = 1f,
                    onApplyPreset = {},
                    onClearPreset = {},
                    onIntensityChange = {},
                    onIntensityFinished = {},
                    onSavePresetClick = {},
                    onSharePresetClick = {},
                    onShuffleClick = {},
                    selectedLutId = selectedLut,
                    lutIntensity = 0.8f,
                    onApplyLut = { selectedLut = it }
                )
            }
        }
        // LUTs/Meus LUTs são chips no fim da fileira rolável.
        composeRule.onNodeWithTag("preset_chip_luts").performScrollTo()
        composeRule.onNodeWithText("LUTs").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_chip_my_luts").performScrollTo()
        composeRule.onNodeWithText("Meus LUTs").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_chip_luts").performScrollTo()
        composeRule.onNodeWithTag("preset_chip_luts").performClick()
        composeRule.onNodeWithText("Sem LUT").assertIsDisplayed()
        composeRule.onNodeWithText("Importar").assertIsDisplayed()
        // O primeiro LUT está visível na tira sem rolar.
        composeRule.onNodeWithText("Laranja & Verde-azulado").assertIsDisplayed()
        // Intensidade do LUT só com LUT aplicado.
        composeRule.onNodeWithText("Intensidade do LUT").assertDoesNotExist()
        composeRule.onNodeWithText("Laranja & Verde-azulado").performClick()
        composeRule.onNodeWithText("Intensidade do LUT").assertIsDisplayed()
        uitestShot("17_filtro_luts")
    }

    @Test
    fun painelHistorico_mostraPassosERemoveUm() {
        val cleared = mutableListOf<Recipe>()
        composeRule.setContent {
            LumeTheme {
                HistoryPanel(
                    recipe = Recipe(exposure = 0.5f, contrast = 10f),
                    geometry = Geometry.IDENTITY,
                    photoWidth = 1000,
                    photoHeight = 2000,
                    appliedPresetName = null,
                    presetIntensity = 1f,
                    onClearField = { cleared.add(it) },
                    onClearPreset = {},
                    onClearGeometry = {},
                    onCopyEdit = {},
                    onReset = {}
                )
            }
        }
        // 0.15.6: sem PanelHeader, então não há título "Histórico"
        // neste painel isolado; sem ✕ por linha — a linha inteira é
        // o botão (o toque limpa só aquele passo).
        composeRule.onNodeWithText("Exposição").assertIsDisplayed()
        composeRule.onNodeWithText("Contraste").assertIsDisplayed()
        composeRule.onNodeWithText("Copiar edição").assertIsDisplayed()
        composeRule.onNodeWithText("Limpar tudo").assertIsDisplayed()
        // Tocar na linha "Exposição" limpa só a exposição: o clique
        // vive na Row (os Textos filhos não têm ação de clique), por
        // isso o seletor mira o nó clicável que contém o rótulo. A
        // Row só existe na árvore não-mesclada (o erro do CI diz
        // que ela está lá) — sem useUnmergedTree o seletor não acha
        // nada.
        composeRule.onNode(
            hasClickAction() and hasAnyDescendant(hasText("Exposição")),
            useUnmergedTree = true
        ).performClick()
        Assert.assertEquals(1, cleared.size)
        Assert.assertEquals(0f, cleared.single().exposure, 0f)
        Assert.assertEquals(10f, cleared.single().contrast, 0f)
        uitestShot("16_historico")
    }

    @Test
    fun painelAjustar_niveisESeloAbrePaywall() {
        var selectedSub by mutableStateOf("levels")
        var isPro by mutableStateOf(true)
        var paywallRequests = 0
        composeRule.setContent {
            LumeTheme {
                // Níveis mora no grupo Luz (redesenho passo 1), que
                // é alto: o harness rola como o painel real rola.
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AdjustPanel(
                        recipe = Recipe(levelsBlack = 20f),
                        isPro = isPro,
                        selectedSub = selectedSub,
                        onSubSelect = { selectedSub = it },
                        hslChannel = 0,
                        onHslChannelSelect = {},
                        hslAttr = "hue",
                        onHslAttrSelect = {},
                        onDraft = {},
                        onCommit = {},
                        onRequestPaywall = { paywallRequests++ }
                    )
                }
            }
        }
        // Com Pro, a seção Níveis mostra os três sliders com legenda.
        composeRule.onNodeWithText("Ponto preto").performScrollTo()
        composeRule.onNodeWithText("Ponto preto").assertIsDisplayed()
        composeRule.onNodeWithText("Meio-tom").assertIsDisplayed()
        composeRule.onNodeWithText("Ponto branco").performScrollTo()
        composeRule.onNodeWithText("Ponto branco").assertIsDisplayed()
        // Sem Pro, "Níveis" vira linha travada: o toque abre o
        // paywall em vez da seção.
        isPro = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Níveis").performScrollTo()
        composeRule.onNodeWithText("Níveis").assertIsDisplayed()
        composeRule.onNodeWithText("Níveis").performClick()
        Assert.assertEquals(1, paywallRequests)
        // Desfoque é Pro no plano grátis: o toque abre o paywall
        // em vez de selecionar. Ele vive no grupo Detalhe — trocar
        // de grupo é trocar a sub-ferramenta (quem faz isso na tela
        // real é a sub-aba).
        selectedSub = "blur"
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Desfoque").performScrollTo()
        composeRule.onNodeWithText("Desfoque").performClick()
        Assert.assertEquals(2, paywallRequests)
        // RGB é grátis: a seção aparece no grupo Cor, sem paywall.
        selectedSub = "rgb"
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Vermelho").performScrollTo()
        composeRule.onNodeWithText("Vermelho").assertIsDisplayed()
        Assert.assertEquals(2, paywallRequests)
        uitestShot("18_ajustar_niveis")
    }
    @Test
    fun painelFiltro_mostraAbaEfeitos() {
        var selectedEffect: String? by mutableStateOf(null)
        composeRule.setContent {
            LumeTheme {
                FilterPanel(
                    presets = BuiltInPresets.all,
                    preview = null,
                    appliedPresetName = null,
                    presetIntensity = 1f,
                    onApplyPreset = {},
                    onClearPreset = {},
                    onIntensityChange = {},
                    onIntensityFinished = {},
                    onSavePresetClick = {},
                    onSharePresetClick = {},
                    onShuffleClick = {},
                    isPro = true,
                    selectedArtisticId = selectedEffect,
                    artisticIntensity = 0.8f,
                    onApplyArtistic = { selectedEffect = it }
                )
            }
        }
        composeRule.onNodeWithTag("preset_chip_effects").performScrollTo()
        composeRule.onNodeWithText("Efeitos").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_chip_effects").performClick()
        composeRule.onNodeWithText("Sem efeito").assertIsDisplayed()
        composeRule.onNodeWithText("Toon").assertIsDisplayed()
        // Intensidade do efeito só com efeito aplicado.
        composeRule.onNodeWithText("Intensidade do efeito").assertDoesNotExist()
        composeRule.onNodeWithText("Toon").performClick()
        composeRule.onNodeWithText("Intensidade do efeito").assertIsDisplayed()
        uitestShot("19_filtro_efeitos")
    }

    @Test
    fun painelFiltro_efeitoTravadoAbrePaywall() {
        var paywallRequested = false
        composeRule.setContent {
            LumeTheme {
                FilterPanel(
                    presets = BuiltInPresets.all,
                    preview = null,
                    appliedPresetName = null,
                    presetIntensity = 1f,
                    onApplyPreset = {},
                    onClearPreset = {},
                    onIntensityChange = {},
                    onIntensityFinished = {},
                    onSavePresetClick = {},
                    onSharePresetClick = {},
                    onShuffleClick = {},
                    isPro = false,
                    selectedArtisticId = null,
                    onApplyArtistic = {},
                    onRequestPaywall = { paywallRequested = true }
                )
            }
        }
        composeRule.onNodeWithTag("preset_chip_effects").performScrollTo()
        composeRule.onNodeWithTag("preset_chip_effects").performClick()
        composeRule.onNodeWithText("Toon").performClick()
        Assert.assertTrue(paywallRequested)
        // Nada foi aplicado: sem efeito, sem slider de intensidade;
        // o que prova o bloqueio é o paywall acima.
        composeRule.onNodeWithText("Intensidade do efeito").assertDoesNotExist()
    }

    @Test
    fun painelCortar_mostraAbasEGirar() {
        var cropTab by mutableStateOf(CropTab.CROP)
        composeRule.setContent {
            LumeTheme {
                CropPanel(
                    geometry = Geometry.IDENTITY,
                    photoWidth = 1000,
                    photoHeight = 2000,
                    cropTab = cropTab,
                    onCropTabChange = { cropTab = it },
                    onGeometryChange = {},
                    onRatioSelect = {},
                    onRotate = {},
                    onFlip = {},
                )
            }
        }
        // 0.15.6: sem PanelHeader, "Cortar" aparece só 1x: na aba.
        composeRule.onAllNodesWithText("Cortar").assertCountEquals(1)
        composeRule.onNodeWithText("Corrigir").assertIsDisplayed()
        composeRule.onNodeWithText("Girar").assertIsDisplayed()
        composeRule.onNodeWithText("1:1").assertIsDisplayed()
        composeRule.onNodeWithText("Girar").performClick()
        composeRule.onNodeWithText("Direita 90°").assertIsDisplayed()
        composeRule.onNodeWithText("Corrigir").performClick()
        composeRule.onNodeWithText("Endireitar").assertIsDisplayed()
        uitestShot("17_cortar")
    }

    @Test
    fun painelAjustar_grupoSegueSubFerramenta() {
        var selectedSub by mutableStateOf("exposure")
        composeRule.setContent {
            LumeTheme {
                AdjustPanel(
                    recipe = Recipe(),
                    isPro = false,
                    selectedSub = selectedSub,
                    onSubSelect = { selectedSub = it },
                    hslChannel = 0,
                    onHslChannelSelect = {},
                    hslAttr = "hue",
                    onHslAttrSelect = {},
                    onDraft = {},
                    onCommit = {},
                    onRequestPaywall = {}
                )
            }
        }
        // Redesenho passo 1: sem abas dentro do painel — o grupo
        // mostrado segue a sub-ferramenta (quem troca é a sub-aba).
        // Grupo Luz aberto: os sliders de Luz existem e a seção HSL
        // (Cor) nem é composta.
        composeRule.onNodeWithText("Exposição").assertIsDisplayed()
        Assert.assertTrue(
            "HSL não deveria existir com o grupo Luz aberto",
            composeRule.onAllNodesWithText("Vermelho · Matiz")
                .fetchSemanticsNodes().isEmpty()
        )
        // Trocar a sub-ferramenta para o grupo Cor mostra o HSL e
        // esconde a Luz.
        selectedSub = "hsl"
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Vermelho · Matiz").assertIsDisplayed()
        Assert.assertTrue(
            "Exposição não deveria existir com o grupo Cor aberto",
            composeRule.onAllNodesWithText("Exposição")
                .fetchSemanticsNodes().isEmpty()
        )
        uitestShot("21_ajustar_grupos")
    }
    @Test
    fun painelAjustar_semFaixaDePaleta() {
        composeRule.setContent {
            LumeTheme {
                AdjustPanel(
                    recipe = Recipe(),
                    isPro = false,
                    selectedSub = "exposure",
                    onSubSelect = {},
                    hslChannel = 0,
                    onHslChannelSelect = {},
                    hslAttr = "hue",
                    onHslAttrSelect = {},
                    onDraft = {},
                    onCommit = {},
                    onRequestPaywall = {},
                )
            }
        }
        // 0.15.6: a faixa "Cores da foto" saiu do Ajustar (a paleta
        // ficou só no Texto, em bolinhas) — nenhum nó com o título.
        Assert.assertTrue(
            "a faixa de paleta não deveria existir no Ajustar",
            composeRule.onAllNodesWithText("Cores da foto")
                .fetchSemanticsNodes().isEmpty()
        )
        uitestShot("22_ajustar_sem_paleta")
    }

    @Test
    fun painelTexto_compactoMostraAaELimpaTexto() {
        var layers by mutableStateOf(listOf(TextOverlay(text = "")))
        var selected by mutableStateOf(0)
        composeRule.setContent {
            LumeTheme {
                TextPanel(
                    layers = layers,
                    selectedIndex = selected,
                    onLayersChange = { layers = it },
                    onSelectLayer = { selected = it },
                    paletteColors = emptyList()
                )
            }
        }
        // Seção padrão é Texto: campo em repouso, sem foco (o
        // teclado não abre ao entrar na aba).
        composeRule.onNodeWithTag("text_content_field").assertIsDisplayed()
        composeRule.onNodeWithTag("text_content_field").assertIsNotFocused()
        composeRule.onNodeWithText("Toca pra escrever…").assertIsDisplayed()
        composeRule.onNodeWithText("Fonte").performClick()
        composeRule.waitForIdle()
        // Cada célula de fonte mostra "Ag" na própria fonte
        // (11 fontes); o nome aparece em todas (grade 3 colunas).
        composeRule.onAllNodesWithText("Ag").assertCountEquals(11)
        composeRule.onNodeWithText("Manrope").assertIsDisplayed()
        composeRule.onNodeWithText("Roboto Condensed").assertIsDisplayed()
        Assert.assertTrue(
            "sem texto não deveria haver ✕ no campo",
            composeRule.onAllNodesWithContentDescription("Limpar texto")
                .fetchSemanticsNodes().isEmpty()
        )
        // Com texto, o ✕ interno aparece e limpa o campo ao tocar.
        layers = listOf(TextOverlay(text = "Olá"))
        composeRule.onNodeWithTag("text_section_text").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Limpar texto")
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Limpar texto")
            .performClick()
        composeRule.waitForIdle()
        Assert.assertTrue(
            "o ✕ deveria sumir depois de limpar o texto",
            composeRule.onAllNodesWithContentDescription("Limpar texto")
                .fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("text_content_field").assertIsNotFocused()
        uitestShot("23_texto_compacto")
    }

    @Test
    fun painelTexto_estiloContornoAplicaAoTocar() {
        var layers by mutableStateOf(listOf(TextOverlay(text = "Olá")))
        composeRule.setContent {
            LumeTheme {
                TextPanel(
                    layers = layers,
                    selectedIndex = 0,
                    onLayersChange = { layers = it },
                    onSelectLayer = {},
                    paletteColors = emptyList()
                )
            }
        }
        // Seção Estilo: o cartão Contorno aplica o look
        // (preenchimento transparente + contorno), sem tocar no texto.
        composeRule.onNodeWithTag("text_section_style").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("text_style_titulo").assertCountEquals(1)
        composeRule.onNodeWithTag("text_style_contorno").performScrollTo()
        composeRule.onNodeWithTag("text_style_contorno").performClick()
        composeRule.waitForIdle()
        val styled = layers.first()
        Assert.assertEquals(0, styled.colorArgb)
        Assert.assertEquals(0.06f, styled.outlineWidthFraction, 0.0001f)
        Assert.assertEquals("Olá", styled.text)
    }

    @Test
    fun painelTexto_fonteSoMudaNoToqueENegritoAlterna() {
        var layers by mutableStateOf(listOf(TextOverlay(text = "Olá")))
        composeRule.setContent {
            LumeTheme {
                TextPanel(
                    layers = layers,
                    selectedIndex = 0,
                    onLayersChange = { layers = it },
                    onSelectLayer = {},
                    paletteColors = emptyList()
                )
            }
        }
        composeRule.onNodeWithText("Fonte").performClick()
        composeRule.waitForIdle()
        // Pacifico é a 10ª das 11 fontes (4ª fileira da grade):
        // rola até ela antes de tocar, como o usuário faria.
        composeRule.onNodeWithTag("text_font_pacifico").performScrollTo()
        composeRule.onNodeWithTag("text_font_pacifico").performClick()
        composeRule.waitForIdle()
        Assert.assertEquals(TextFont.PACIFICO, layers.first().font)
        composeRule.onNodeWithTag("text_bold").performScrollTo()
        composeRule.onNodeWithTag("text_bold").performClick()
        composeRule.waitForIdle()
        Assert.assertTrue(layers.first().bold)
    }

    @Test
    fun painelTexto_adicionarTextoCriaCamada() {
        var layers by mutableStateOf(listOf(TextOverlay(text = "Um")))
        var selected by mutableStateOf(0)
        composeRule.setContent {
            LumeTheme {
                TextPanel(
                    layers = layers,
                    selectedIndex = selected,
                    onLayersChange = { layers = it },
                    onSelectLayer = { selected = it },
                    paletteColors = emptyList()
                )
            }
        }
        composeRule.onNodeWithTag("text_add_layer").performClick()
        composeRule.waitForIdle()
        Assert.assertEquals(2, layers.size)
        Assert.assertEquals(1, selected)
        composeRule.onNodeWithTag("text_layer_0").assertIsDisplayed()
        composeRule.onNodeWithTag("text_layer_1").assertIsDisplayed()
    }

    @Test
    fun painelTexto_tecladoSoAbreAoTocarNoCampo() {
        var layers by mutableStateOf(listOf(TextOverlay(text = "Olá")))
        var editing by mutableStateOf(false)
        composeRule.setContent {
            LumeTheme {
                TextPanel(
                    layers = layers,
                    selectedIndex = 0,
                    onLayersChange = { layers = it },
                    onSelectLayer = {},
                    paletteColors = emptyList(),
                    editing = editing,
                    onEditingChange = { editing = it }
                )
            }
        }
        // Abrir a aba não foca o campo nem pede o teclado.
        composeRule.onNodeWithTag("text_content_field").assertIsDisplayed()
        composeRule.onNodeWithTag("text_content_field").assertIsNotFocused()
        Assert.assertFalse(editing)
        // Tocar no campo pede a edição e o foco vai para ele.
        composeRule.onNodeWithTag("text_content_field").performClick()
        composeRule.waitForIdle()
        Assert.assertTrue(editing)
        composeRule.onNodeWithTag("text_content_field").assertIsFocused()
    }

    @Test
    fun painelTexto_seletorCoresHexAplicaCor() {
        var layers by mutableStateOf(listOf(TextOverlay(text = "Olá")))
        composeRule.setContent {
            LumeTheme {
                TextPanel(
                    layers = layers,
                    selectedIndex = 0,
                    onLayersChange = { layers = it },
                    onSelectLayer = {},
                    paletteColors = emptyList()
                )
            }
        }
        composeRule.onNodeWithTag("text_section_style").performClick()
        composeRule.waitForIdle()
        // A cor personalizada abre o seletor completo; trocar o
        // hex aplica a cor.
        composeRule.onNodeWithTag("text_custom_color").performScrollTo()
        composeRule.onNodeWithTag("text_custom_color").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_color_hex").performScrollTo()
        composeRule.onNodeWithTag("text_color_hex").assertIsDisplayed()
        composeRule.onNodeWithTag("text_color_hex").performTextClearance()
        composeRule.onNodeWithTag("text_color_hex").performTextInput("2DD4BF")
        composeRule.onNodeWithTag("text_color_hex").performImeAction()
        composeRule.waitForIdle()
        Assert.assertEquals(0xFF2DD4BF.toInt(), layers.first().colorArgb)
    }

    @Test
    fun painelFiltro_chipRecentesFiltraGrade() {
        // Um só setContent dirigido por estado: setContent não pode
        // ser chamado 2x no mesmo teste (o erro do CI) — a segunda
        // fase muda o estado e espera a recomposição.
        var recentPresets by mutableStateOf(listOf(BuiltInPresets.all.first()))
        composeRule.setContent {
            LumeTheme {
                FilterPanel(
                    presets = BuiltInPresets.all,
                    preview = null,
                    appliedPresetName = null,
                    presetIntensity = 1f,
                    onApplyPreset = {},
                    onClearPreset = {},
                    onIntensityChange = {},
                    onIntensityFinished = {},
                    onSavePresetClick = {},
                    onSharePresetClick = {},
                    onShuffleClick = {},
                    recentPresets = recentPresets
                )
            }
        }
        // Com recentes, a chip Recentes filtra a grade pra eles.
        composeRule.onNodeWithTag("preset_chip_recents").assertIsDisplayed()
        composeRule.onNodeWithTag("preset_chip_recents").performClick()
        composeRule.onNodeWithText("Luz da Manhã").assertIsDisplayed()
        composeRule.onNodeWithText("Tarde Dourada").assertDoesNotExist()
        // Sem recentes, a chip não existe.
        recentPresets = emptyList()
        composeRule.waitForIdle()
        Assert.assertTrue(
            "sem recentes a chip Recentes não deveria existir",
            composeRule.onAllNodesWithTag("preset_chip_recents")
                .fetchSemanticsNodes().isEmpty()
        )
        uitestShot("24_filtro_recentes")
    }

    @Test
    fun editorTopBar_mostraTituloEConfirmar() {
        // 0.15.9: a top bar MODAL (Cortar/Texto) mostra X + título +
        // ✓ de confirmar; a ao vivo (Ajustar) não tem X nem ✓.
        var confirmado = false
        composeRule.setContent {
            LumeTheme {
                EditorTopBar(
                    title = "Cortar",
                    panelOpen = true,
                    onDiscard = {},
                    discardRequireHold = false,
                    onConfirm = { confirmado = true },
                    onBack = {},
                    canUndo = false,
                    onUndoTap = {},
                    canRedo = false,
                    onRedoTap = {},
                    onExport = {},
                    exportEnabled = false
                )
            }
        }
        composeRule.onNodeWithTag("editor_topbar").assertIsDisplayed()
        composeRule.onNodeWithText("Cortar").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_close").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_confirm").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_confirm").performClick()
        Assert.assertTrue("o ✓ deveria confirmar", confirmado)
    }
    @Test
    fun editorTopBar_mostraVoltarEDesfazerComPainelFechado() {
        // 0.15.8: com o painel fechado a MESMA barra mostra Voltar,
        // desfazer, refazer e Exportar — e nenhum título nem X/✓.
        var exportado = false
        composeRule.setContent {
            LumeTheme {
                EditorTopBar(
                    title = "Ajustar",
                    panelOpen = false,
                    onDiscard = {},
                    discardRequireHold = false,
                    onConfirm = {},
                    onBack = {},
                    canUndo = true,
                    onUndoTap = {},
                    canRedo = true,
                    onRedoTap = {},
                    onExport = { exportado = true },
                    exportEnabled = true
                )
            }
        }
        composeRule.onNodeWithTag("editor_topbar").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_back").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_undo").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_redo").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_export").assertIsDisplayed()
        composeRule.onNodeWithText("Exportar").assertIsDisplayed()
        Assert.assertTrue(
            "com o painel fechado não há título",
            composeRule.onAllNodesWithText("Ajustar")
                .fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("editor_topbar_export").performClick()
        Assert.assertTrue("o Exportar deveria abrir a exportação", exportado)
    }

    @Test
    fun editorTrilho_mostraSeteFerramentasComRetoque() {
        // Sem a Mistura (13/12) e com o Retoque de rosto no
        // lugar dela: o trilho tem 7 itens de largura igual —
        // Predefinições, Cortar, Editar, Texto, Retoque,
        // Remover, Histórico. Afirma-se a
        // ausência dela, a ordem pelos centros, a barrinha do
        // selecionado e o toque selecionando cada ferramenta.
        var selecionada = EditorTool.ADJUST
        composeRule.setContent {
            LumeTheme {
                EditorToolRail(
                    selected = selecionada,
                    onSelect = { selecionada = it }
                )
            }
        }
        composeRule.onNodeWithTag("editor_tool_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_rail_indicator").assertExists()
        composeRule.onNodeWithTag("editor_tool_BLEND").assertDoesNotExist()
        composeRule.onNodeWithText("Mistura").assertDoesNotExist()
        // "Predefinições" é largo para o emulador de 320px: existe e
        // está na ordem (abaixo), mas pode cortar nas bordas.
        composeRule.onNodeWithText("Predefinições").assertExists()
        composeRule.onNodeWithText("Cortar").assertIsDisplayed()
        composeRule.onNodeWithText("Editar").assertIsDisplayed()
        composeRule.onNodeWithText("Texto").assertIsDisplayed()
        composeRule.onNodeWithText("Retoque").assertIsDisplayed()
        composeRule.onNodeWithText("Remover").assertIsDisplayed()
        composeRule.onNodeWithText("Histórico").assertIsDisplayed()
        // Ordem da esquerda para a direita, pelos centros dos itens.
        val ordem = listOf(
            "editor_tool_FILTER" to EditorTool.FILTER,
            "editor_tool_CROP" to EditorTool.CROP,
            "editor_tool_ADJUST" to EditorTool.ADJUST,
            "editor_tool_TEXT" to EditorTool.TEXT,
            "editor_tool_FACE" to EditorTool.FACE,
            "editor_tool_REMOVE_BG" to EditorTool.REMOVE_BG,
            "editor_tool_HISTORY" to EditorTool.HISTORY
        )
        val centros = ordem.map { (tag, _) ->
            composeRule.onNodeWithTag(tag)
                .fetchSemanticsNode().boundsInRoot.center.x
        }
        Assert.assertTrue(
            "o trilho deveria estar na ordem aprovada: $centros",
            centros.zipWithNext().all { (a, b) -> a < b }
        )
        // Cada item abre a sua ferramenta pelo toque.
        for ((tag, tool) in ordem) {
            composeRule.onNodeWithTag(tag).performClick()
            Assert.assertEquals(
                "o toque em $tag deveria selecionar $tool",
                tool,
                selecionada
            )
        }
    }

    @Test
    fun editorTopBar_mostraVoltarEDesfazerComPainelAoVivo() {
        // 0.15.9: com o painel de uma ferramenta ao vivo (Ajustar)
        // aberto, a barra mostra Voltar + título + desfazer/refazer
        // + Exportar — sem X nem ✓.
        composeRule.setContent {
            LumeTheme {
                EditorTopBar(
                    title = "Ajustar",
                    panelOpen = true,
                    panelLive = true,
                    onDiscard = {},
                    discardRequireHold = false,
                    onConfirm = {},
                    onBack = {},
                    canUndo = true,
                    onUndoTap = {},
                    canRedo = false,
                    onRedoTap = {},
                    onExport = {},
                    exportEnabled = true
                )
            }
        }
        composeRule.onNodeWithTag("editor_topbar").assertIsDisplayed()
        composeRule.onNodeWithText("Ajustar").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_back").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_undo").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_redo").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_export").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_close").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_topbar_confirm").assertDoesNotExist()
    }

    @Test
    fun editorTopBar_toqueEmDesfazerERefazerDisparaCallback() {
        // 0.15.9 fix3 (REPRODUÇÃO): no aparelho o desfazer/refazer
        // ficam habilitados mas o toque não faz nada — o verde do
        // CI só conferia que os botões aparecem. O toque do usuário
        // é um toque real (não ação de semântica), então o teste
        // toca no centro do botão com down/up de verdade, no mesmo
        // padrão do teste da câmera (0.15.8) — performClick usaria
        // a ação OnClick do IconButton e não exerceria o gesto.
        var desfazerToques = 0
        var refazerToques = 0
        composeRule.setContent {
            LumeTheme {
                EditorTopBar(
                    title = "Ajustar",
                    panelOpen = true,
                    panelLive = true,
                    onDiscard = {},
                    discardRequireHold = false,
                    onConfirm = {},
                    onBack = {},
                    canUndo = true,
                    onUndoTap = { desfazerToques++ },
                    canRedo = true,
                    onRedoTap = { refazerToques++ },
                    onExport = {},
                    exportEnabled = true
                )
            }
        }
        val undoCenter = composeRule.onAllNodesWithTag("editor_topbar_undo")
            .fetchSemanticsNodes().first().boundsInRoot.center
        composeRule.onRoot().performTouchInput {
            down(0, undoCenter)
            up(0)
        }
        Assert.assertEquals(
            "o toque no desfazer deveria disparar o callback 1 vez",
            1,
            desfazerToques
        )
        val redoCenter = composeRule.onAllNodesWithTag("editor_topbar_redo")
            .fetchSemanticsNodes().first().boundsInRoot.center
        composeRule.onRoot().performTouchInput {
            down(0, redoCenter)
            up(0)
        }
        Assert.assertEquals(
            "o toque no refazer deveria disparar o callback 1 vez",
            1,
            refazerToques
        )
    }

    @Test
    fun painelAjustar_redefinirResetaGrupo() {
        // 0.15.9: "Redefinir" só aparece quando o grupo atual difere
        // da identidade — e zera só o grupo, num só passo do desfazer.
        var recipe by mutableStateOf(Recipe(exposure = 0.5f, contrast = 10f))
        val drafted = mutableListOf<Recipe>()
        var finished = 0
        composeRule.setContent {
            LumeTheme {
                AdjustPanel(
                    recipe = recipe,
                    isPro = false,
                    selectedSub = "exposure",
                    onSubSelect = {},
                    hslChannel = 0,
                    onHslChannelSelect = {},
                    hslAttr = "hue",
                    onHslAttrSelect = {},
                    onDraft = { drafted.add(it) },
                    onCommit = { finished++ },
                    onRequestPaywall = {}
                )
            }
        }
        composeRule.onNodeWithText("Redefinir").assertIsDisplayed()
        composeRule.onNodeWithText("Redefinir").performClick()
        Assert.assertEquals("Redefinir deveria confirmar 1 passo", 1, finished)
        Assert.assertTrue(
            "Redefinir deveria zerar o grupo Luz",
            drafted.isNotEmpty()
        )
        Assert.assertEquals(0f, drafted.last().exposure, 0f)
        Assert.assertEquals(0f, drafted.last().contrast, 0f)
        // Com a receita na identidade, o botão some.
        recipe = Recipe()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Redefinir").assertDoesNotExist()
        uitestShot("25_ajustar_redefinir")
    }

    @Test
    fun painelFiltro_chipCategoriaFiltraGrade() {
        // Chips de categoria (11/12): tocar filtra a grade pros
        // presets da coleção, sem drill-down.
        composeRule.setContent {
            LumeTheme {
                FilterPanel(
                    presets = BuiltInPresets.all,
                    preview = null,
                    appliedPresetName = null,
                    presetIntensity = 1f,
                    onApplyPreset = {},
                    onClearPreset = {},
                    onIntensityChange = {},
                    onIntensityFinished = {},
                    onSavePresetClick = {},
                    onSharePresetClick = {},
                    onShuffleClick = {}
                )
            }
        }
        composeRule.onNodeWithTag("preset_chip_collection_Filme e Vintage")
            .performScrollTo()
        composeRule.onNodeWithTag("preset_chip_collection_Filme e Vintage")
            .performClick()
        composeRule.onNodeWithText("Filme 400").assertIsDisplayed()
        composeRule.onNodeWithText("Luz da Manhã").assertDoesNotExist()
        // Voltar pra Todas mostra tudo de novo.
        composeRule.onNodeWithTag("preset_chip_all").performScrollTo()
        composeRule.onNodeWithTag("preset_chip_all").performClick()
        composeRule.onNodeWithText("Luz da Manhã").assertIsDisplayed()
        uitestShot("26_filtro_colecoes")
    }

    @Test
    fun painelFiltro_favoritoSemAplicarEFiltra() {
        var appliedName: String? by mutableStateOf(null)
        var favorites by mutableStateOf(emptyList<String>())
        composeRule.setContent {
            LumeTheme {
                FilterPanel(
                    presets = BuiltInPresets.all,
                    preview = null,
                    appliedPresetName = appliedName,
                    presetIntensity = 1f,
                    onApplyPreset = { appliedName = it.name },
                    onClearPreset = { appliedName = null },
                    onIntensityChange = {},
                    onIntensityFinished = {},
                    onSavePresetClick = {},
                    onSharePresetClick = {},
                    onShuffleClick = {},
                    favoritePresetIds = favorites,
                    onToggleFavorite = { id ->
                        favorites = if (id in favorites) {
                            favorites - id
                        } else {
                            favorites + id
                        }
                    }
                )
            }
        }
        // Favoritos vazia: texto curto dentro do painel.
        composeRule.onNodeWithTag("preset_chip_favorites").performClick()
        composeRule.onNodeWithText(
            "Nenhum favorito ainda. Toque no coração de um preset " +
                "para ele aparecer aqui."
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("preset_chip_all").performClick()
        // Coração favorita SEM aplicar o preset.
        composeRule.onNodeWithTag("preset_favorite_builtin-luz-da-manha")
            .performClick()
        Assert.assertEquals(listOf("builtin-luz-da-manha"), favorites)
        Assert.assertEquals(null, appliedName)
        // A chip Favoritos mostra só o favoritado.
        composeRule.onNodeWithTag("preset_chip_favorites").performClick()
        composeRule.onNodeWithText("Luz da Manhã").assertIsDisplayed()
        composeRule.onNodeWithText("Tarde Dourada").assertDoesNotExist()
        uitestShot("27_filtro_favoritos")
    }

    @Test
    fun painelRetoque_mostraModosETrocaParaCorParecida() {
        // Retoque do recorte (12/12): os três modos aparecem,
        // trocar de modo troca o slider (pincel ↔ tolerância) e
        // desfazer/refazer mostram o contador de traços.
        var mode by mutableStateOf(RetouchMode.ERASE)
        var brush by mutableStateOf(30f)
        var cursor by mutableStateOf(40f)
        var tolerance by mutableStateOf(25f)
        composeRule.setContent {
            LumeTheme {
                BackgroundRetouchPanel(
                    mode = mode,
                    onModeChange = { mode = it },
                    brushSize = brush,
                    onBrushSizeChange = { brush = it },
                    cursorOffset = cursor,
                    onCursorOffsetChange = { cursor = it },
                    tolerance = tolerance,
                    onToleranceChange = { tolerance = it },
                    strokeCount = 2,
                    redoCount = 1,
                    onUndoStroke = {},
                    onRedoStroke = {},
                    zoomScale = 1f,
                    onZoomBy = {},
                    onZoomReset = {}
                )
            }
        }
        composeRule.onNodeWithTag("retouch_panel").assertIsDisplayed()
        composeRule.onNodeWithText("Apagar").assertIsDisplayed()
        composeRule.onNodeWithText("Restaurar").assertIsDisplayed()
        composeRule.onNodeWithText("Cor parecida").assertIsDisplayed()
        composeRule.onNodeWithText("Tamanho do pincel")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("retouch_stroke_count")
            .assertIsDisplayed()
        composeRule.onNodeWithText("2").assertIsDisplayed()
        composeRule.onNodeWithTag("retouch_mode_RESTORE")
            .performClick()
        Assert.assertEquals(RetouchMode.RESTORE, mode)
        composeRule.onNodeWithTag("retouch_mode_SIMILAR_COLOR")
            .performClick()
        Assert.assertEquals(RetouchMode.SIMILAR_COLOR, mode)
        composeRule.onNodeWithText("Tolerância").assertIsDisplayed()
        composeRule.onNodeWithText("Deslocar cursor")
            .assertIsDisplayed()
        uitestShot("28_retoque_recorte")
    }

    @Test
    fun painelRetoque_mostraAutoEFerramentasETroca() {
        // Retoque de rosto: Auto em destaque, Pele/Dentes/Olhos/
        // Corretor visíveis, troca de ferramenta muda o slider e
        // o corretor mostra tamanho + desfazer com contador.
        var subTool by mutableStateOf(FaceSubTool.SKIN)
        var settings by mutableStateOf(
            FaceRetouch(skin = 55f, teeth = 50f, eyes = 45f)
        )
        var autoTocado = false
        composeRule.setContent {
            LumeTheme {
                Column(
                    modifier = Modifier.verticalScroll(
                        rememberScrollState()
                    )
                ) {
                    FaceRetouchPanel(
                        settings = settings,
                        status = FaceToolStatus.READY,
                        isPro = false,
                        trialRemaining = 3,
                        subTool = subTool,
                        onSubToolChange = { subTool = it },
                        autoActive = false,
                        analyzing = false,
                        onAuto = { autoTocado = true },
                        onUndoAuto = {},
                        onSettingsDraft = { settings = it },
                        onSettingsFinished = {},
                        brushSize = 30f,
                        onBrushSizeChange = {},
                        correctionCount = 2,
                        redoCount = 0,
                        onUndoCorrection = {},
                        onRedoCorrection = {},
                        onRetry = {},
                        onRequestPaywall = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("face_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("face_auto").assertIsDisplayed()
        composeRule.onNodeWithText("Auto").assertIsDisplayed()
        composeRule.onNodeWithText("3 usos grátis restantes")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Pele").assertIsDisplayed()
        composeRule.onNodeWithText("Dentes").assertIsDisplayed()
        composeRule.onNodeWithText("Olhos").assertIsDisplayed()
        composeRule.onNodeWithText("Corretor").assertIsDisplayed()
        // Pele aberta: slider Suavizar pele com o valor do Auto.
        composeRule.onNodeWithText("Suavizar pele").assertIsDisplayed()
        composeRule.onNodeWithText("55").assertIsDisplayed()
        // Auto responde ao toque.
        composeRule.onNodeWithTag("face_auto").performClick()
        Assert.assertTrue("Auto deveria disparar", autoTocado)
        // Troca para Dentes: slider Clarear dentes com 50.
        composeRule.onNodeWithTag("face_tool_TEETH").performClick()
        composeRule.onNodeWithText("Clarear dentes").assertIsDisplayed()
        composeRule.onNodeWithText("50").assertIsDisplayed()
        // Troca para Olhos.
        composeRule.onNodeWithTag("face_tool_EYES").performClick()
        composeRule.onNodeWithTag("face_slider_eyes").assertIsDisplayed()
        // Corretor: tamanho do pincel + contador de correções.
        composeRule.onNodeWithTag("face_tool_CORRECTOR").performClick()
        composeRule.onNodeWithText("Tamanho do pincel")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("face_correction_count")
            .assertIsDisplayed()
        composeRule.onNodeWithText("2").assertIsDisplayed()
        uitestShot("13_retoque_rosto")
    }

    @Test
    fun painelApagarObjeto_abasFerramentasEApagar() {
        // Apagar objeto: abas Fundo | Objeto, pincel/borracha,
        // tamanho, contador e botão Apagar respondendo.
        var tab by mutableStateOf(RemoveTab.OBJECT)
        var paintMode by mutableStateOf(true)
        var erased = false
        composeRule.setContent {
            LumeTheme {
                Column(
                    modifier = Modifier.verticalScroll(
                        rememberScrollState()
                    )
                ) {
                    RemoveTabs(
                        tab = tab,
                        onTabChange = { tab = it }
                    )
                    ObjectErasePanel(
                        status = ObjectToolStatus.READY,
                        downloadProgress = 1f,
                        isPro = false,
                        trialRemaining = 3,
                        hasErasures = false,
                        paintMode = paintMode,
                        onPaintModeChange = { paintMode = it },
                        brushSize = 35f,
                        onBrushSizeChange = {},
                        strokeCount = 2,
                        redoCount = 0,
                        onUndoStroke = {},
                        onRedoStroke = {},
                        canErase = true,
                        onErase = { erased = true },
                        onRetry = {},
                        onRequestPaywall = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("remove_tabs").assertIsDisplayed()
        composeRule.onNodeWithText("Fundo").assertIsDisplayed()
        composeRule.onNodeWithText("Objeto").assertIsDisplayed()
        composeRule.onNodeWithTag("object_panel").assertIsDisplayed()
        composeRule.onNodeWithText("3 usos grátis restantes")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Pincel").assertIsDisplayed()
        composeRule.onNodeWithText("Borracha").assertIsDisplayed()
        composeRule.onNodeWithText("Tamanho do pincel")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("object_stroke_count")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("object_mode_eraser")
            .performClick()
        Assert.assertFalse(paintMode)
        composeRule.onNodeWithTag("object_erase_button")
            .performScrollTo()
        composeRule.onNodeWithTag("object_erase_button")
            .performClick()
        Assert.assertTrue("Apagar deveria disparar", erased)
        composeRule.onNodeWithTag("remove_tab_BACKGROUND")
            .performClick()
        Assert.assertEquals(RemoveTab.BACKGROUND, tab)
        uitestShot("29_apagar_objeto")
    }
}
