package br.com.learnup

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-port-mdpi", instrumentedPackages = ["androidx.loader.content"])
class ProgressComposeTest {
    @get:Rule
    val compose = createComposeRule()

    private val current = AttemptResult(
        "excel-current", "excel", "Fórmulas do Excel", 1, 2, 1_710_000_000_000,
        listOf(
            StudyReview.Answer("Qual é a referência fixa?", "A1", "\$A\$1", "O cifrão fixa a referência.", false),
            StudyReview.Answer("Qual função soma?", "SOMA", "SOMA", "SOMA agrega valores.", true),
        ),
    )
    private val past = AttemptResult(
        "excel-past", "excel", "Tentativa anterior", 0, 2, 1_700_000_000_000, emptyList(),
    )
    private val model = ProgressSnapshot(
        listOf(ModuleActivity("excel", "Fórmulas do Excel"), ModuleActivity("sap", "SAP")),
        listOf(current, past),
    )

    @Test
    fun reviewsOnlyErrorsAndKeepsTheAttemptAfterStateRestoration() {
        var opened: String? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            LearnUpTheme {
                ProgressScreen(model, false, {}, { opened = it }, {}, {})
            }
        }
        compose.onNodeWithText("1 de 2 módulos praticados").assertIsDisplayed()
        compose.onNodeWithText("Tentativa anterior").assertDoesNotExist()
        compose.onNodeWithText("Revisar erros").performClick()
        compose.onNodeWithText("Qual é a referência fixa?").assertIsDisplayed()
        compose.onNodeWithText("Qual função soma?").assertDoesNotExist()

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Qual é a referência fixa?").assertIsDisplayed()
        compose.onNodeWithText("Todas").performClick()
        compose.onNodeWithText("Qual função soma?").assertExists()
        compose.onNodeWithText("Só erros").performClick()
        compose.onNodeWithText("Revisitar módulo").performClick()
        compose.runOnIdle { assertEquals("excel", opened) }

        compose.onNodeWithText("Voltar").performClick()
        compose.onNodeWithText("Histórico").performClick()
        compose.onNodeWithText("Tentativa anterior").assertExists()
    }

    @Test
    fun passingTheLatestAttemptClearsAnOlderMissFromReview() {
        val passed = current.copy(score = 2)
        val resolved = model.copy(history = listOf(passed, past))
        assertEquals(2, resolved.history.size)
        assertEquals(emptyList<AttemptResult>(), resolved.pending)
        compose.setContent {
            LearnUpTheme {
                ProgressScreen(resolved, false, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("A última tentativa de cada módulo praticado está sem erros.")
            .assertIsDisplayed()
        compose.onNodeWithText("Revisar erros").assertDoesNotExist()
    }
}
