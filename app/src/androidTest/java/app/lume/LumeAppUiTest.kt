package app.lume

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Testes de UI instrumentados do app de verdade: abrem a
 * MainActivity no emulador e tocam nos fluxos (abas, permissão,
 * conta, paywall). O editor em si é coberto pelos testes de painel
 * ([LumePanelsUiTest]) — abrir uma foto exigiria o seletor do
 * sistema, que o teste automatizado não controla.
 *
 * Roda no CI via `:app:connectedDebugAndroidTest` (job "UI tests").
 * Banco e DataStore são os reais do aparelho de teste; nenhum teste
 * aqui cria dado (preset ou rascunho) nem concede a permissão de
 * fotos, então a ordem não importa e a aba Fotos nasce sempre na
 * tela de explicação da permissão (nunca pedida, aparelho limpo).
 */
@RunWith(AndroidJUnit4::class)
class LumeAppUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    // Sem hierarquia ainda (Activity não subiu), o fetch lança —
    // sem o try, o waitUntil morre na primeira avaliação em vez
    // de esperar a Activity.
    private fun nodesWith(text: String) = try {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    } catch (_: IllegalStateException) {
        false
    }

    /** Rola a lista indicada até o texto existir. */
    private fun awaitText(text: String, listTag: String, maxSwipes: Int = 8) {
        var tries = 0
        while (!nodesWith(text) && tries < maxSwipes) {
            composeRule.onNodeWithTag(listTag)
                .performTouchInput { swipeUp() }
            composeRule.waitForIdle()
            tries++
        }
        composeRule.waitUntil(timeoutMillis = 8000) { nodesWith(text) }
    }

    @Test
    fun homeAbreComNavegacaoEExplicacaoDaPermissao() {
        composeRule.onNodeWithTag("nav_fotos").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_presets").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_conta").assertIsDisplayed()
        composeRule.onNodeWithTag("home_wordmark").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Suas fotos, aqui dentro")
        }
        composeRule.onNodeWithText("Permitir acesso às fotos").assertExists()
        composeRule.onNodeWithTag("fab_new_edit").assertIsDisplayed()
        uitestShot("01_fotos")
    }

    @Test
    fun agoraNaoMostraEstadoNegadoComVolta() {
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Agora não")
        }
        // O FAB estendido da 0.15.8 cobre o centro da tela: o
        // performClick() (toque real no centro do nó) acerta o FAB e
        // abre o seletor de fotos (run 46162071367, logcat com
        // PickActivity às 15:54:08). A ação de semântica não passa
        // por hit-testing: invoca o onClick do botão direto. O
        // performScrollTo() fica — ele compõe o botão antes do
        // clique (sem ele, o nó pode nem existir na árvore).
        composeRule.onNodeWithText("Agora não")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Sem acesso às suas fotos")
        }
        // Nunca pedida: o sistema ainda mostraria a janela, então o
        // botão pede de novo em vez de ir às Configurações.
        composeRule.onNodeWithText("Pedir permissão de novo").assertExists()
        composeRule.onNodeWithTag("fab_new_edit").assertIsDisplayed()
        uitestShot("02_negado")
    }

    @Test
    fun abaPresetsMostraDemonstracaoEPresets() {
        composeRule.onNodeWithTag("nav_presets").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Pele Dourada")
        }
        composeRule.onNodeWithText("Usar este preset").assertExists()
        awaitText("Luz da Manhã", "presets_list")
        composeRule.onNodeWithTag("presets_title").assertExists()
        composeRule.onNodeWithText("Luz da Manhã").assertExists()
        composeRule.onNodeWithText("Cinza Elegante").assertExists()
        uitestShot("03_presets")
    }

    @Test
    fun contaAbrePelaAbaEVolta() {
        composeRule.onNodeWithTag("nav_conta").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Você está como visitante")
        }
        // A seção Idioma empurrou o botão para baixo da dobra: rola até
        // ele antes de afirmar que está visível.
        composeRule.onNodeWithText("Entrar com Google").performScrollTo().assertIsDisplayed()
        uitestShot("04_conta")
        composeRule.onNodeWithTag("nav_fotos").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Suas fotos, aqui dentro")
        }
    }

    @Test
    fun paywallAbrePelaEstrela() {
        composeRule.onNodeWithContentDescription("Solarize Pro").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Grátis de verdade. Pro para quem vive de foto.")
        }
        // Planos em linhas de largura total (0.15.9): Anual em cima,
        // Mensal embaixo, com UM SÓ selo "preços em definição" na
        // tela (o do cartão e o do rodapé morreram).
        // 0.15.9 fix2: o Mensal nasce abaixo da dobra (herói 190dp +
        // título + 4 fileiras + Anual acima) — o Anual é afirmado
        // primeiro (visível sem rolar) e a lista rola até o Mensal
        // antes de afirmá-lo (mesmo padrão do fix2 da 0.15.8). O
        // selo vive no fim da lista e o texto dele é "preços em
        // definição" (plural — o singular do teste era da 0.15.8 e
        // falharia em seguida), então a lista rola até ele antes
        // de contar.
        composeRule.onNodeWithTag("paywall_plan_yearly").assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_list")
            .performScrollToNode(hasTestTag("paywall_plan_monthly"))
        composeRule.onNodeWithTag("paywall_plan_monthly").assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_list")
            .performScrollToNode(hasText("preços em definição"))
        composeRule.onAllNodesWithText("preços em definição").assertCountEquals(1)
        // Herói com foto real + subtítulo de 1 linha.
        composeRule.onNodeWithText(
            "As ferramentas de quem edita todo dia — sem tirar nada " +
                "de quem edita de vez em quando."
        ).assertExists()
        // Só as 3 ferramentas reais do Pro, com ícone e descrição
        // (a Mistura saiu em 13/12). A última fileira pode nascer
        // abaixo da dobra no emulador: rola a lista até ela ser
        // composta (as de cima vêm junto).
        awaitText("Efeitos artísticos", "paywall_list")
        composeRule.onNodeWithText("Ajustar Pro").assertExists()
        composeRule.onNodeWithText("Desfoque e pele").assertExists()
        composeRule.onNodeWithText("Efeitos artísticos").assertExists()
        composeRule.onNodeWithText("Mistura").assertDoesNotExist()
        // CTA fixo no rodapé (fora da lista) + "Continuar grátis".
        composeRule.onNodeWithTag("paywall_cta").assertExists()
        composeRule.onNodeWithText("Assinar o Pro").assertExists()
        composeRule.onNodeWithText("Continuar grátis").assertExists()
        // Tabela completa e "Simular Pro" recolhidos por padrão: as
        // linhas da tabela e o cartão de testes não são compostos
        // até abrir os expansíveis. O botão de expandir também pode
        // nascer abaixo da dobra: rola até ele antes de afirmar
        // (o deslize em loop não chegou lá na run 46159553473).
        composeRule.onNodeWithTag("paywall_list")
            .performScrollToNode(hasText("Ver todos os recursos"))
        composeRule.onNodeWithText("Ver todos os recursos").assertExists()
        composeRule.onNodeWithText("Máscaras").assertDoesNotExist()
        composeRule.onNodeWithText("Simular Pro (só testes)").assertDoesNotExist()
        uitestShot("05_paywall")
    }
}
