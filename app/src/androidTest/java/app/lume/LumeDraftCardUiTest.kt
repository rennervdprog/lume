package app.lume

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.lume.core.Geometry
import app.lume.core.Recipe
import app.lume.core.TextOverlay
import app.lume.data.Draft
import app.lume.ui.library.DraftCard
import app.lume.ui.theme.LumeTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Testes do cartão de rascunho (0.15.11): selos Texto/Corte e o
 * deslize que revela o Excluir. A foto é uma URI falsa — a
 * miniatura cai no placeholder e os selos/deslize não dependem dela.
 */
@RunWith(AndroidJUnit4::class)
class LumeDraftCardUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun draft(
        id: String = "d1",
        geometry: Geometry = Geometry.IDENTITY,
        textOverlays: List<TextOverlay> = emptyList()
    ) = Draft(
        id = id,
        photoUri = "content://fake/foto.jpg",
        recipe = Recipe(),
        geometry = geometry,
        textOverlays = textOverlays,
        updatedAtMillis = System.currentTimeMillis()
    )

    private fun setCard(
        draft: Draft,
        onDelete: () -> Unit = {},
        onOpen: () -> Unit = {}
    ) {
        composeRule.setContent {
            LumeTheme {
                // O pai real (PhotosTab) guarda qual cartão está
                // aberto e devolve no swipeOpen; sem esse fio o
                // Excluir ficaria desabilitado e o LaunchedEffect
                // de fechar fecharia o cartão logo após o deslize.
                var swipeOpen by remember { mutableStateOf(false) }
                DraftCard(
                    draft = draft,
                    selected = false,
                    selectionMode = false,
                    swipeOpen = swipeOpen,
                    onSwipeOpenChange = { swipeOpen = it },
                    onDelete = onDelete,
                    onOpen = onOpen
                )
            }
        }
    }

    @Test
    fun cartao_comTexto_mostraSeloTextoSemCorte() {
        setCard(draft(textOverlays = listOf(TextOverlay(text = "Olá"))))
        composeRule.onNodeWithText("Texto").assertIsDisplayed()
        composeRule.onNodeWithText("Corte").assertDoesNotExist()
    }

    @Test
    fun cartao_comCorte_mostraSeloCorteSemTexto() {
        setCard(draft(geometry = Geometry(rotationDegrees = 90)))
        composeRule.onNodeWithText("Corte").assertIsDisplayed()
        composeRule.onNodeWithText("Texto").assertDoesNotExist()
    }

    @Test
    fun cartao_mostraDataDentroDaFoto() {
        // Cartão aprovado na prévia (0.15.15): selos e "Editada · ..."
        // vivem dentro da foto, sobre o degradê — sem a faixa de
        // texto embaixo. A URI é falsa, então não há título.
        setCard(
            draft(
                geometry = Geometry(rotationDegrees = 90),
                textOverlays = listOf(TextOverlay(text = "Olá"))
            )
        )
        composeRule.onNodeWithText("Texto").assertIsDisplayed()
        composeRule.onNodeWithText("Corte").assertIsDisplayed()
        composeRule.onNodeWithText("Editada", substring = true).assertIsDisplayed()
    }

    @Test
    fun cartao_deslizeEsquerda_revelaExcluirETocarApaga() {
        var deleted = false
        var opened = false
        setCard(draft(), onDelete = { deleted = true }, onOpen = { opened = true })
        composeRule.onNodeWithTag("draft_card_d1").performTouchInput {
            swipeLeft()
        }
        composeRule.waitForIdle()
        // O Excluir só é alcançável com o cartão aberto: com ele
        // fechado o toque cairia no cartão (abriria o editor).
        // useUnmergedTree: a tag do Excluir vive na árvore
        // não-mesclada — o cartão clicável mescla a semântica.
        composeRule.onNodeWithTag("draft_delete_d1", useUnmergedTree = true).performClick()
        assertTrue(deleted)
        assertTrue(!opened)
    }
}
