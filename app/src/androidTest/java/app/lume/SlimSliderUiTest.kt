package app.lume

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.lume.ui.editor.SlimSlider
import app.lume.ui.theme.LumeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Teste do SlimSlider (0.15.12): rolar o painel com o dedo sobre o
 * slider NÃO pode mudar o valor; arrastar na horizontal muda.
 */
@RunWith(AndroidJUnit4::class)
class SlimSliderUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun arrastoVerticalNaoMudaValorEHorizontalMuda() {
        var current = 0f
        composeRule.setContent {
            LumeTheme {
                var value by remember { mutableStateOf(0f) }
                Box(Modifier.height(300.dp)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Spacer(Modifier.height(300.dp))
                        SlimSlider(
                            value = value,
                            onValueChange = { value = it; current = it },
                            valueRange = -100f..100f,
                            onValueChangeFinished = {}
                        )
                        Spacer(Modifier.height(300.dp))
                    }
                }
            }
        }
        composeRule.onNodeWithTag("slim_slider").performScrollTo()
        // Rolar para cima com o dedo sobre o slider: o valor fica.
        composeRule.onNodeWithTag("slim_slider").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertEquals(0f, current, 0.001f)
        // Arrastar para a direita: o valor sobe.
        composeRule.onNodeWithTag("slim_slider").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        assertTrue("valor deveria subir: $current", current > 0f)
    }
}
