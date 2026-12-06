package app.lume

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
}
