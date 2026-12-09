package app.lume

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.lume.data.local.LocaleHelper
import app.lume.data.local.PreferenceKeys
import app.lume.data.local.appDataStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Seletor de idioma da tela da Conta: abre a aba, troca para inglês e
 * volta. Ao trocar, o app recria a Activity e reabre na Biblioteca —
 * por isso o teste volta à aba Conta a cada troca.
 *
 * A escolha persiste no DataStore real do aparelho de teste: o teste
 * restaura "Idioma do sistema" no fim (e o @After garante o mesmo via
 * DataStore), senão um idioma deixado em inglês quebraria os outros
 * testes de UI, que afirmam texto em pt-BR.
 *
 * Roda no CI via `:app:connectedDebugAndroidTest` (job "UI tests").
 */
@RunWith(AndroidJUnit4::class)
class AccountLanguageUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    // Sem hierarquia ainda (Activity não subiu), o fetch lança — sem o
    // try, o waitUntil morre na primeira avaliação em vez de esperar.
    private fun nodesWith(text: String) = try {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    } catch (_: IllegalStateException) {
        false
    }

    private fun openAccount() {
        composeRule.onNodeWithTag("nav_conta").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith("Idioma")
        }
    }

    /** Após cada troca, volta à aba Conta e espera a seção de idioma. */
    private fun backToAccountSection(expectedText: String) {
        composeRule.onNodeWithTag("nav_conta").performClick()
        composeRule.waitUntil(timeoutMillis = 8000) {
            nodesWith(expectedText)
        }
    }

    /** Espera a Activity nova após o recreate da troca de idioma.
     * O waitForIdle() NÃO rastreia o recreate (a coroutine e o post no
     * runOnUiThread não são idling resources): sem essa espera, o clique
     * na aba Conta pode cair na Activity antiga, sendo destruída, e se
     * perder — o app reabre na Biblioteca e o waitUntil expira. */
    private fun waitForRecreate(oldActivity: MainActivity) {
        val deadline = System.currentTimeMillis() + 8000
        while (System.currentTimeMillis() < deadline) {
            val current = try {
                composeRule.activity
            } catch (_: IllegalStateException) {
                null
            }
            if (current != null && current !== oldActivity) {
                composeRule.waitForIdle()
                return
            }
            Thread.sleep(100)
        }
        error("A Activity não foi recriada após a troca de idioma")
    }

    @After
    fun restoreSystemLanguage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking {
            context.appDataStore.edit { prefs ->
                prefs[PreferenceKeys.APP_LANGUAGE] = LocaleHelper.SYSTEM
            }
        }
    }

    @Test
    fun seletorMostraQuatroOpcoes() {
        openAccount()
        composeRule.onNodeWithTag("language_system").assertIsDisplayed()
        composeRule.onNodeWithTag("language_pt_br").assertIsDisplayed()
        composeRule.onNodeWithTag("language_en").assertIsDisplayed()
        composeRule.onNodeWithTag("language_ja").assertIsDisplayed()
        composeRule.onNodeWithText("Vale para o app inteiro.")
            .assertIsDisplayed()
    }

    @Test
    fun trocarParaInglesEVoltar() {
        openAccount()

        // Inglês: o app recria e reabre na Biblioteca; volta pra Conta.
        val activityBeforeEnglish = composeRule.activity
        composeRule.onNodeWithTag("language_en")
            .performScrollTo()
            .performClick()
        waitForRecreate(activityBeforeEnglish)
        backToAccountSection("System language")
        composeRule.onNodeWithText("System language").assertIsDisplayed()
        composeRule.onNodeWithTag("language_en").assertIsDisplayed()

        // Português explícito.
        val activityBeforePortuguese = composeRule.activity
        composeRule.onNodeWithTag("language_pt_br")
            .performScrollTo()
            .performClick()
        waitForRecreate(activityBeforePortuguese)
        backToAccountSection("Idioma do sistema")
        composeRule.onNodeWithText("Idioma do sistema").assertIsDisplayed()

        // Restaura o padrão (sistema) para não vazar idioma pros outros testes.
        val activityBeforeSystem = composeRule.activity
        composeRule.onNodeWithTag("language_system")
            .performScrollTo()
            .performClick()
        waitForRecreate(activityBeforeSystem)
        backToAccountSection("Idioma do sistema")
        composeRule.onNodeWithText("Idioma do sistema").assertIsDisplayed()
    }
}
