package app.lume

import android.Manifest
import android.content.Context
import android.util.Log
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Testes do atalho Câmera (0.14.0): o atalho existe na fileira
 * "Começar" e abre a tela de explicação da permissão de câmera
 * (a permissão NÃO é concedida aqui de propósito — o teste prova
 * o caminho do pedido, não o visor, que precisa de câmera real).
 *
 * A permissão de fotos É concedida pela regra (mesmo motivo da
 * Home v5: a grade precisa dela para mostrar o "Começar").
 */
@RunWith(AndroidJUnit4::class)
class LumeCameraUiTest {

    private val permissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.READ_EXTERNAL_STORAGE)

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(permissionRule).around(composeRule)

    // O estado da permissão de câmera ("já pedida") vive em
    // SharedPreferences e SOBREVIVE entre classes de teste na
    // mesma execução: se algum teste anterior pediu a permissão,
    // a tela da câmera abre no estado negado em vez da explicação
    // e este teste expira esperando o texto (runs #36–#38). Limpa
    // antes de cada execução para o teste ser hermético.
    @Before
    fun limpaEstadoDaPermissaoDeCamera() {
        InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("lume_camera_permission", Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    // Sem hierarquia ainda (Activity não subiu), o fetch lança —
    // sem o try, o waitUntil morre na primeira avaliação em vez
    // de esperar a Activity.
    private fun nodesWith(text: String) = try {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    } catch (_: IllegalStateException) {
        false
    }

    @Test
    fun atalhoCameraAbreExplicacaoDaPermissao() {
        // 0.15.15: o "Começar" nasce abaixo da dobra no mosaico
        // (linha de filtros + grade preguiçosa) — esperar por ele
        // parado expira (run 47678619561). Espera o "Suas edições",
        // que nasce no topo, e rola até a linha da Câmera logo
        // abaixo: se ela não renderizasse, a rolagem falharia.
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Suas edições")
        }
        // 0.15.9: "Começar" são linhas verticais — a Câmera é a 4ª
        // linha da grade, não mais o último atalho da fileira. Rola
        // a grade até ela (a linha é de largura total, então não há
        // mais deslize horizontal para caber na tela).
        composeRule.onNodeWithTag("photos_grid")
            .performScrollToNode(hasTestTag("start_camera"))
        composeRule.onNodeWithTag("start_camera").assertIsDisplayed()
        composeRule.onNodeWithText("Câmera").assertIsDisplayed()
        // 0.15.9 fix2: o toque por coordenada não atravessa o FAB
        // estendido — a linha Câmera estaciona no rodapé sob ele e
        // o desvio (topo do FAB − 8) cai na linha Ajustar acima,
        // abrindo o seletor em vez da câmera (run 46186234963,
        // logcat: PickActivity criada). O clique por ação de
        // semântica ignora o hit-testing e aciona o onClick da
        // linha direto (mesmo padrão do "Agora não" no fix3 da
        // 0.15.8).
        composeRule.onNodeWithTag("start_camera")
            .performSemanticsAction(SemanticsActions.OnClick)
        try {
            composeRule.waitUntil(timeoutMillis = 10000) {
                nodesWith("Fotografe dentro do Solarize")
            }
        } catch (e: ComposeTimeoutException) {
            // Diagnóstico: despeja a árvore de semântica no logcat
            // (o artefato de relatórios guarda o logcat por teste) —
            // mostra se o clique não navegou ou se a tela abriu em
            // outro estado (negado/visor). Sem hierarquia (activity
            // parada atrás do seletor, por exemplo), o despejo
            // lança também — não pode mascarar a expiração original.
            try {
                Log.d("LumeCameraUiTest", "Árvore na expiração:\n" + composeRule.onRoot().printToString())
            } catch (_: Exception) {
                Log.d("LumeCameraUiTest", "Sem hierarquia na expiração (activity parada?).")
            }
            throw e
        }
        // A explicação é uma coluna rolável e o conteúdo é alto
        // (foto 220dp + título + texto + 3 marcadores + botões):
        // no emulador o botão "Permitir" fica ABAIXO da dobra —
        // existe na árvore, mas assertIsDisplayed falha porque não
        // está visível (run #43: o título passou, o botão não).
        // Rola até cada botão antes de conferir.
        composeRule.onNodeWithText("Fotografe dentro do Solarize").assertIsDisplayed()
        composeRule.onNodeWithText("Permitir acesso à câmera").performScrollTo()
        composeRule.onNodeWithText("Permitir acesso à câmera").assertIsDisplayed()
        composeRule.onNodeWithText("Agora não").performScrollTo()
        composeRule.onNodeWithText("Agora não").assertIsDisplayed()
        uitestShot("21_camera_permissao")
    }
}
