package br.com.learnup

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-port-mdpi", instrumentedPackages = ["androidx.loader.content"])
class PracticeComposeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun revealsAndHidesTheAnswerAndRequestsTheWorkbook() {
        var saveRequests = 0
        var backRequests = 0
        val exercise = requireNotNull(PracticeKit.forLesson("excel"))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            LearnUpTheme {
                PracticeScreen(
                    exercise = exercise,
                    saving = false,
                    onSave = { saveRequests++ },
                    onBack = { backRequests++ },
                )
            }
        }
        compose.onNodeWithText("Totais com taxa fixa").assertIsDisplayed()
        compose.onNodeWithText(exercise.answer()).assertDoesNotExist()
        compose.onNodeWithText("Salvar planilha (.xlsx)").performClick()
        compose.runOnIdle { assertEquals(1, saveRequests) }

        compose.onNodeWithText("Ver resultado esperado").performScrollTo().performClick()
        compose.onNodeWithText(exercise.answer()).performScrollTo().assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(exercise.answer()).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ocultar conferência").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(exercise.answer()).assertDoesNotExist()

        compose.onNodeWithText("Voltar").performClick()
        compose.runOnIdle { assertEquals(1, backRequests) }
    }

    @Test
    fun disablesAnotherSaveWhileAWorkbookIsBeingWritten() {
        val exercise = requireNotNull(PracticeKit.forLesson("sap"))
        compose.setContent {
            LearnUpTheme {
                PracticeScreen(exercise = exercise, saving = true, onSave = {}, onBack = {})
            }
        }
        compose.onNodeWithText("Salvando planilha…").assertIsNotEnabled()
    }
}
