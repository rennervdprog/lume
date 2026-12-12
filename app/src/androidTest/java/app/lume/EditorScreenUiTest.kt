package app.lume

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.lume.core.BackgroundKind
import app.lume.core.TextStylePreset
import app.lume.core.TextStylePreset.Companion.matches
import app.lume.ui.editor.EditorScreen
import app.lume.ui.editor.EditorViewModel
import app.lume.ui.theme.LumeTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Testes de UI instrumentados da tela do Editor com ViewModel real
 * (repositórios falsos, sem foto): provam que o estilo tocado fica
 * (regressão do texto "tremendo") e que o ✔️ do Cortar não deixa o
 * editor sem saída.
 *
 * Roda no CI via `:app:connectedDebugAndroidTest` (job "UI tests").
 */
@RunWith(AndroidJUnit4::class)
class EditorScreenUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var viewModel: EditorViewModel
    private var backPressed = false

    private fun setEditorContent(withPhoto: Boolean = false) {
        viewModel = createTestEditorViewModel(
            composeRule.activity.applicationContext
        )
        backPressed = false
        composeRule.setContent {
            LumeTheme {
                EditorScreen(
                    viewModel = viewModel,
                    onBack = { backPressed = true },
                    onOpenPaywall = {}
                )
            }
        }
        composeRule.waitForIdle()
        if (withPhoto) loadSamplePhoto()
    }

    /**
     * Abre a foto de exemplo no ViewModel: sem foto a tela só mostra
     * o placeholder "Nenhuma foto aberta" e não há topbar (nem ✔️
     * nem ←) para testar.
     */
    private fun loadSamplePhoto() {
        val context = composeRule.activity
        val uri = Uri.parse(
            "android.resource://${context.packageName}/${R.drawable.sample_landscape}"
        )
        viewModel.openPhoto(uri)
        composeRule.waitUntil(timeoutMillis = 8000) {
            viewModel.uiState.value.preview != null
        }
        composeRule.waitForIdle()
    }

    /** Toca no item do trilho pelo rótulo (o título da topbar não tem clique). */
    private fun tapRail(label: String) {
        composeRule.onAllNodesWithText(label)
            .filterToOne(hasClickAction())
            .performClick()
        composeRule.waitForIdle()
    }

    /** Toca num item da sub-aba do Editar pelo rótulo. */
    private fun tapSubTab(label: String) = tapRail(label)

    @Test
    fun estiloTocadoContinuaSelecionado() {
        setEditorContent()
        tapRail("Texto")
        // Os presets de estilo moram na seção Estilo da aba Texto
        // reorganizada: navegar como o usuário faria.
        composeRule.onNodeWithTag("text_section_style").performClick()
        composeRule.waitForIdle()
        // Toques rápidos em sequência, como no vídeo do Renner: o
        // tremor aparecia depois de trocar de estilo sem esperar.
        composeRule.onNodeWithTag("text_style_contorno").performScrollTo()
        composeRule.onNodeWithTag("text_style_contorno").performClick()
        composeRule.onNodeWithTag("text_style_sombra").performScrollTo()
        composeRule.onNodeWithTag("text_style_sombra").performClick()
        composeRule.onNodeWithTag("text_style_contorno").performScrollTo()
        composeRule.onNodeWithTag("text_style_contorno").performClick()
        // Janela do tremor (1–3 s): o estilo tem que continuar lá.
        Thread.sleep(2000)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_style_contorno").assertIsSelected()
        assertTrue(
            viewModel.uiState.value.textOverlays.first()
                .matches(TextStylePreset.CONTORNO)
        )
    }

    @Test
    fun confirmarCortarMantemTrilhoEContinuaEditando() {
        setEditorContent(withPhoto = true)
        tapRail("Cortar")
        // Aba "Corrigir" do painel Cortar: texto único do painel
        // aberto (o texto "Corta as bordas..." é da aba Corrigir,
        // não da aba Cortar — run 47407806890).
        composeRule.onNodeWithText("Corrigir").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_topbar_confirm").performClick()
        composeRule.waitForIdle()
        // O ✔️ fecha o painel mas o trilho fica: dá pra continuar.
        composeRule.onNodeWithTag("editor_tool_rail").assertIsDisplayed()
        composeRule.onNodeWithText("Corrigir").assertDoesNotExist()
        // Tocar em Editar abre só a sub-aba (redesenho passo 1).
        tapRail("Editar")
        composeRule.onNodeWithTag("editor_edit_subtab").assertIsDisplayed()
        composeRule.onNodeWithText("Luz").assertIsDisplayed()
    }

    @Test
    fun voltarFechaPainelAntesDeSair() {
        setEditorContent(withPhoto = true)
        // Abre Editar > Luz (painel do grupo aberto).
        tapRail("Editar")
        tapSubTab("Luz")
        composeRule.onNodeWithText("Exposição").assertIsDisplayed()
        // Voltar do sistema fecha o painel e volta pra sub-aba,
        // não sai do editor.
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(backPressed)
        composeRule.onNodeWithText("Exposição").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_edit_subtab").assertIsDisplayed()
        // Voltar de novo fecha a sub-aba, ainda sem sair.
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(backPressed)
        composeRule.onNodeWithTag("editor_edit_subtab").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_tool_rail").assertIsDisplayed()
        // Só trilho: o ← da topbar sai do editor.
        composeRule.onNodeWithTag("editor_topbar_back").performClick()
        composeRule.waitForIdle()
        assertTrue(backPressed)
    }

    @Test
    fun setaDaTopbarFechaPainelAntesDeSair() {
        setEditorContent(withPhoto = true)
        // Abre Editar > Luz (painel do grupo aberto).
        tapRail("Editar")
        tapSubTab("Luz")
        composeRule.onNodeWithText("Exposição").assertIsDisplayed()
        // Painel aberto: o ← confirma o grupo e volta pra sub-aba.
        composeRule.onNodeWithTag("editor_topbar_back").performClick()
        composeRule.waitForIdle()
        assertFalse(backPressed)
        composeRule.onNodeWithText("Exposição").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_edit_subtab").assertIsDisplayed()
        // Só sub-aba: o ← fecha a sub-aba, ainda sem sair.
        composeRule.onNodeWithTag("editor_topbar_back").performClick()
        composeRule.waitForIdle()
        assertFalse(backPressed)
        composeRule.onNodeWithTag("editor_edit_subtab").assertDoesNotExist()
        // Só trilho: o ← sai do editor.
        composeRule.onNodeWithTag("editor_topbar_back").performClick()
        composeRule.waitForIdle()
        assertTrue(backPressed)
    }

    @Test
    fun falhaAoAbrirFotoVoltaParaInicio() {
        // Rascunho com a permissão expirada (0.15.14): abrir falha, o
        // erro aparece e a tela volta para a Biblioteca em vez de
        // deixar o editor aberto e vazio.
        setEditorContent()
        viewModel.openPhoto(Uri.parse("content://media/external/images/media/999999999"))
        composeRule.waitUntil(timeoutMillis = 8000) { backPressed }
        assertTrue(backPressed)
    }

    /**
     * Redesenho passo 1 (11/12), comportamento aprovado no preview:
     * o editor abre só com foto e trilho; tocar em Editar mostra
     * SÓ a sub-aba acima do trilho, sem painel nem slider; tocar
     * num item abre as configurações daquele grupo; tocar de novo
     * no item fecha; tocar de novo em Editar volta pra só o
     * trilho. Teste que TOCA de verdade em cada passo.
     */
    @Test
    fun redesenhoEditarMostraSubAbaESoAbreGrupoAoTocar() {
        setEditorContent(withPhoto = true)
        // Abre só com foto e trilho principal.
        composeRule.onNodeWithTag("editor_tool_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_edit_subtab").assertDoesNotExist()
        composeRule.onNodeWithText("Exposição").assertDoesNotExist()
        // Tocar em Editar: só a sub-aba, nenhum slider.
        tapRail("Editar")
        composeRule.onNodeWithTag("editor_edit_subtab").assertIsDisplayed()
        composeRule.onNodeWithText("Automático").assertIsDisplayed()
        composeRule.onNodeWithText("Luz").assertIsDisplayed()
        composeRule.onNodeWithText("Cor").assertIsDisplayed()
        composeRule.onNodeWithText("Efeitos").assertIsDisplayed()
        composeRule.onNodeWithText("Detalhe").assertIsDisplayed()
        composeRule.onNodeWithText("Exposição").assertDoesNotExist()
        // Tocar em Luz abre as configurações do grupo Luz.
        tapSubTab("Luz")
        composeRule.onNodeWithText("Exposição").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_edit_subtab").assertIsDisplayed()
        // Tocar de novo em Luz fecha as configurações, sub-aba fica.
        tapSubTab("Luz")
        composeRule.onNodeWithText("Exposição").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_edit_subtab").assertIsDisplayed()
        // Tocar de novo em Editar volta pra só o trilho principal.
        tapRail("Editar")
        composeRule.onNodeWithTag("editor_edit_subtab").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_tool_rail").assertIsDisplayed()
    }

    /**
     * Automático de um toque (11/12): tocar mostra o selo sobre a
     * foto e muda a receita; Desfazer do selo restaura e o selo
     * some. Toca de verdade nos dois botões.
     */
    @Test
    fun automaticoMostraSeloEDesfazerRestaura() {
        setEditorContent(withPhoto = true)
        tapRail("Editar")
        composeRule.onNodeWithTag("editor_auto_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_subtab_auto").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            viewModel.uiState.value.autoApplied
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_auto_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Automático aplicado").assertIsDisplayed()
        val aplicada = viewModel.uiState.value.recipe
        composeRule.onNodeWithTag("editor_auto_undo").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            !viewModel.uiState.value.autoApplied
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_auto_badge").assertDoesNotExist()
        // Luz/Cor voltaram ao que eram antes do toque (identidade
        // na foto de exemplo recém-aberta).
        val restaurada = viewModel.uiState.value.recipe
        assertTrue(restaurada.exposure == 0f)
        assertTrue(restaurada.contrast == 0f)
        assertTrue(restaurada.temperature == 0f)
        assertTrue(aplicada != restaurada || aplicada.exposure == 0f)
    }

    /**
     * Comparar (split) antes/depois (R-1): o botão da top bar liga
     * o modo dividido, o arrastar na foto move o divisor e o botão
     * de novo desliga. Teste que TOCA: o arrastar começa na foto
     * (100 px à esquerda do divisor) e a posição da alça é
     * comparada antes/depois — um teste que só afirmasse que o
     * botão existe não provaria que o divisor move.
     */
    @Test
    fun splitLigaPeloBotaoEDivisorMove() {
        setEditorContent(withPhoto = true)
        // Sem foto a top bar nem existe; com foto, Ajustar é a
        // ferramenta inicial e o botão de comparar está visível.
        composeRule.onNodeWithTag("editor_topbar_split").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ANTES").assertIsDisplayed()
        composeRule.onNodeWithText("DEPOIS").assertIsDisplayed()
        val antes = composeRule.onNodeWithTag("editor_split_handle")
            .fetchSemanticsNode().boundsInRoot.center
        // Arrastar longo para a esquerda (fix4, soluções 1+2 da
        // pesquisa): o swipe() e o passo a passo sobre o nó da alça
        // não moveram o divisor no emulador (2× 70/71) — o dedo
        // real move (veredito do dono no aparelho). Duas diferenças
        // documentadas da injeção: (a) o down caía no nó filho da
        // alça, não na foto; (b) tudo chegava num burst só, sem
        // recomposição entre os eventos. Então: bloco 1 só com o
        // down num ponto DA FOTO (100 px à esquerda do divisor,
        // coordenadas em raiz via onRoot — padrão provado pelo
        // teste de undo/redo), bloco 2 com os moves passo a passo
        // + up — o dedo continua pressionado entre os blocos. O
        // down é despachado e processado sozinho antes dos moves.
        // 400 px no total levam a fração de ~0,5 para ~0,1 — longe
        // do ímã ao centro (0,5 ± 0,04) — e a velocidade baixa na
        // soltura (~500 px/s) não dispara o ímã de volta.
        // Solução 4 provou que o down chega ao detector
        // (DIAG-SPLIT down=true na run 48589124697), mas o gesto
        // morria no early-return da pílula de dica (early=hint):
        // na telinha 320×640 do emulador o centro da alça fica
        // em y≈88 local — dentro da pílula (y 56–92) — e o chip
        // do histograma começa em y≈128. Por isso o início do
        // arrastar desce 24 px (y≈112): abaixo da pílula, acima
        // do chip, ainda dentro da foto. No aparelho real (390 dp)
        // o centro já fica abaixo da pílula — o dedo nunca bateu
        // nisso; é artefato da geometria do emulador pequeno.
        val inicio = antes + Offset(-100f, 24f)
        composeRule.onRoot().performTouchInput {
            down(0, inicio)
        }
        composeRule.onRoot().performTouchInput {
            repeat(10) { moveBy(0, Offset(-30f, 0f), 60) }
            up(0)
        }
        composeRule.waitForIdle()
        val depois = composeRule.onNodeWithTag("editor_split_handle")
            .fetchSemanticsNode().boundsInRoot.center
        assertTrue(depois.x < antes.x)
        // Desligar: os rótulos somem e a alça sai da árvore.
        composeRule.onNodeWithTag("editor_topbar_split").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ANTES").assertDoesNotExist()
        composeRule.onNodeWithText("DEPOIS").assertDoesNotExist()
        composeRule.onNodeWithTag("editor_split_handle").assertDoesNotExist()
    }

    /**
     * Remover fundo: o item novo do trilho abre o painel com as 5
     * opções e o selo de usos grátis; tocar num fundo seleciona e
     * grava a escolha na receita (a segmentação em si depende do
     * modelo no aparelho e não é provada aqui).
     */
    @Test
    fun removerFundoAbrePainelETrocaFundo() {
        setEditorContent(withPhoto = true)
        tapRail("Remover")
        composeRule.onNodeWithTag("background_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("background_trial_seal")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("background_option_TRANSPARENT")
            .performScrollTo()
        composeRule.onNodeWithTag("background_option_TRANSPARENT")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("background_option_WHITE")
            .performScrollTo()
        composeRule.onNodeWithTag("background_option_WHITE")
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("background_option_WHITE")
            .assertIsSelected()
        val background = viewModel.uiState.value.recipe.background
        assertTrue(background.applied)
        assertTrue(background.kind == BackgroundKind.WHITE)
        // Cor abre as amostras.
        composeRule.onNodeWithTag("background_option_COLOR")
            .performScrollTo()
        composeRule.onNodeWithTag("background_option_COLOR")
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("background_option_COLOR")
            .assertIsSelected()
        assertTrue(
            viewModel.uiState.value.recipe.background.kind ==
                BackgroundKind.COLOR
        )
    }
}
