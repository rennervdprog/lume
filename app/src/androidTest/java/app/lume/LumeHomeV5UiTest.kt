package app.lume

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Testes da Home v5 (Começar, estado vazio, grade por data).
 *
 * A permissão de fotos é concedida pela regra — e a concessão tem
 * que acontecer ANTES da Activity abrir, senão a aba Fotos nasce
 * na tela de explicação e nunca revalida (o refresh só roda na
 * entrada e no ON_RESUME). O JUnit aplica a ÚLTIMA regra
 * declarada por fora, então declarar a permissão antes do Compose
 * NÃO garante a ordem (foi o que derrubou a run 32: a Activity
 * abriu antes da concessão e o "Começar" nunca apareceu) — por
 * isso a cadeia explícita. A regra revoga depois de cada teste,
 * então os testes de [LumeAppUiTest] (que esperam a permissão
 * nunca pedida) não são afetados. Nenhum teste cria dado: a
 * galeria do emulador está vazia e não há rascunhos.
 */
@RunWith(AndroidJUnit4::class)
class LumeHomeV5UiTest {

    private val permissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.READ_EXTERNAL_STORAGE)

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(permissionRule).around(composeRule)

    private fun nodesWith(text: String) =
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun homeMostraComecarEEstadoVazio() {
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Começar")
        }
        composeRule.onNodeWithText("Começar").assertIsDisplayed()
        // O 1º atalho agora é "Aplicar preset" ("Abrir foto" saiu da
        // fileira na 0.15.8 — o trabalho dele passou a ser só do FAB).
        composeRule.onNodeWithText("Aplicar preset").assertIsDisplayed()
        // FAB estendido da 0.15.8: laranja, com o texto "Nova edição".
        // O nó de texto dentro do ExtendedFloatingActionButton nunca
        // lê como "exibido" na semântica (runs 46159553473 e
        // 46162071367 — nem com 8s de espera), embora o FAB renderize
        // o texto certo (print 01_fotos da mesma run). O botão
        // estendido funde a semântica dos filhos no nó do FAB, então
        // o texto só existe na árvore não-mesclada (run 46167216334:
        // "the unmerged tree contains '1' node that matches").
        // Afirma o FAB pela tag (passa no teste irmão) e a existência
        // do texto com useUnmergedTree = true (o nome real do
        // parâmetro; o texto do erro escreve useUnmergedNode).
        composeRule.onNodeWithTag("fab_new_edit").assertIsDisplayed()
        composeRule.onNodeWithText("Nova edição", useUnmergedTree = true).assertExists()
        // A fileira rola na horizontal e a largura visível muda por
        // aparelho: só o 1º atalho tem a visibilidade garantida. Os
        // demais são trazidos para a tela com a rolagem da própria
        // fileira antes de afirmar que aparecem (a run 33 caiu
        // aqui: o 4º atalho nascia fora da tela do emulador).
        val startRow = composeRule.onNodeWithTag("start_row")
        startRow.performScrollToNode(hasText("Aplicar preset"))
        composeRule.onNodeWithText("Aplicar preset").assertIsDisplayed()
        startRow.performScrollToNode(hasText("Cortar"))
        composeRule.onNodeWithText("Cortar").assertIsDisplayed()
        startRow.performScrollToNode(hasText("Ajustar"))
        composeRule.onNodeWithText("Ajustar").assertIsDisplayed()
        startRow.performScrollToNode(hasText("LUT"))
        composeRule.onNodeWithText("LUT").assertIsDisplayed()
        // Sem rascunhos: o cartão de estado vazio no lugar da tira.
        composeRule.onNodeWithText("Suas edições").assertIsDisplayed()
        composeRule.onNodeWithText("Nenhuma edição em andamento").assertExists()
        composeRule.onNodeWithText("Editar foto").assertExists()
        // Galeria do emulador vazia: a grade nasce sem fotos.
        // A grade é lazy: o texto do estado vazio só entra na árvore
        // quando rola para a tela — com o dock da 0.15.3 a viewport
        // encolheu e ele nasce abaixo da dobra, então esperar por
        // ele parado nunca resolve (foi o que derrubou a run
        // 44851570127 duas vezes). Rola a grade até ele.
        composeRule.onNodeWithTag("photos_grid")
            .performScrollToNode(hasText("Nenhuma foto encontrada neste aparelho."))
        composeRule.onNodeWithText("Nenhuma foto encontrada neste aparelho.")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("fab_new_edit").assertIsDisplayed()
        uitestShot("06_comecar")
    }
}
