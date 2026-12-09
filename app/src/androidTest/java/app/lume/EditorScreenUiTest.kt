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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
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

    @Test
    fun estiloTocadoContinuaSelecionado() {
        setEditorContent()
        tapRail("Texto")
        // Toques rápidos em sequência, como no vídeo do Renner: o
        // tremor aparecia depois de trocar de estilo sem esperar.
        composeRule.onNodeWithTag("text_style_contorno").performClick()
        composeRule.onNodeWithTag("text_style_sombra").performClick()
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
        // Tocar em Ajustar reabre o painel.
        tapRail("Ajustar")
        composeRule.onNodeWithText("Luz").assertIsDisplayed()
    }

    @Test
    fun voltarFechaPainelAntesDeSair() {
        setEditorContent(withPhoto = true)
        // Painel aberto (Ajustar): o voltar do sistema fecha o painel,
        // não sai do editor.
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(backPressed)
        composeRule.onNodeWithTag("editor_tool_rail").assertIsDisplayed()
        composeRule.onNodeWithText("Luz").assertDoesNotExist()
        // Painel fechado: o ← da topbar sai do editor.
        composeRule.onNodeWithTag("editor_topbar_back").performClick()
        composeRule.waitForIdle()
        assertTrue(backPressed)
    }

    @Test
    fun setaDaTopbarFechaPainelAntesDeSair() {
        setEditorContent(withPhoto = true)
        // Painel aberto: o ← confirma a ferramenta em vez de sair.
        composeRule.onNodeWithTag("editor_topbar_back").performClick()
        composeRule.waitForIdle()
        assertFalse(backPressed)
        composeRule.onNodeWithText("Luz").assertDoesNotExist()
        // Painel fechado: o ← sai do editor.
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
     * Comparar (split) antes/depois (R-1): o botão da top bar liga
     * o modo dividido, o arrastar na foto move o divisor e o botão
     * de novo desliga. Teste que TOCA: o arrastar é na alça e a
     * posição dela é comparada antes/depois — um teste que só
     * afirmasse que o botão existe não provaria que o divisor move.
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
        // Arrastar longo para a esquerda (300 px em 10 passos de
        // 30 px): o swipe() de uma vez só não moveu a alça no
        // emulador — o dedo real move (veredito do dono no
        // aparelho) — então o arrastar é feito passo a passo, como
        // um dedo de verdade. Cada moveBy é um evento de movimento
        // que o detector observa: trava o modo SPLIT após a folga
        // de 8 dp e atualiza a fração a cada passo. 300 px levam a
        // fração de 0,5 para ~0,2 — longe do ímã ao centro
        // (0,5 ± 0,04) — e a velocidade baixa na soltura
        // (~500 px/s) não dispara o ímã de volta.
        composeRule.onNodeWithTag("editor_split_handle")
            .performTouchInput {
                down(0, center)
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
}
