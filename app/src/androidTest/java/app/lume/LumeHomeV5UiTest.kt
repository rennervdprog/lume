package app.lume

import android.Manifest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        // 0.15.15: o mosaico (LazyVerticalStaggeredGrid) é mais
        // preguiçoso que a grade antiga e a linha de filtros
        // empurrou o "Começar" para baixo da dobra no emulador
        // pequeno — esperar por ele parado nunca resolve (mesma
        // lição do texto de galeria vazia lá embaixo). Espera um
        // nó que nasce no topo ("Suas edições") e rola até o
        // "Começar": se ele não renderizasse de verdade, a rolagem
        // falharia do mesmo jeito, então o teste continua provando.
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Suas edições")
        }
        // Sem rascunhos: o cartão de estado vazio no lugar da tira.
        composeRule.onNodeWithText("Suas edições").assertIsDisplayed()
        composeRule.onNodeWithText("Nenhuma edição em andamento").assertExists()
        composeRule.onNodeWithText("Editar foto").assertExists()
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
        // 0.15.9: a busca virou ícone na top bar — tocar abre o
        // campo de busca (que nasce como 1º item da grade).
        composeRule.onNodeWithTag("home_search").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search").performClick()
        composeRule.onNodeWithTag("photo_search").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search").performClick()
        // Rola até o "Começar" antes de conferir: ele nasce abaixo
        // da dobra no mosaico da 0.15.15.
        composeRule.onNodeWithTag("photos_grid")
            .performScrollToNode(hasText("Começar"))
        composeRule.onNodeWithText("Começar").assertIsDisplayed()
        // O 1º atalho agora é "Aplicar preset" ("Abrir foto" saiu da
        // fileira na 0.15.8 — o trabalho dele passou a ser só do FAB).
        composeRule.onNodeWithText("Aplicar preset").assertIsDisplayed()
        // 0.15.9: "Começar" são 4 linhas verticais (ícone, nome e
        // seta) — nada cortado na borda. A Câmera é a 4ª linha e o
        // LUT saiu daqui (continua no Filtro, aba LUTs).
        composeRule.onNodeWithText("Cortar").assertIsDisplayed()
        composeRule.onNodeWithText("Ajustar").assertIsDisplayed()
        composeRule.onNodeWithTag("photos_grid")
            .performScrollToNode(hasText("Câmera"))
        composeRule.onNodeWithText("Câmera").assertIsDisplayed()
        composeRule.onAllNodesWithText("LUT").assertCountEquals(0)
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
