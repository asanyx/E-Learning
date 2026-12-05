package com.example.elearning.ui.screens

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.elearning.domain.admin.*
import com.example.elearning.ui.viewmodel.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AdminQuizEditorScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun questionsValidationAndDiscardDialog() {
        val original = QuizForm(QuizDraft("z", "c", "Quiz", 60),
            listOf(QuestionDraft("q", "Pytanie testowe", listOf("A", "B"), 1)))
        var discarded = false
        compose.setContent {
            var state by remember { mutableStateOf(AdminQuizState(original)) }
            AdminQuizEditorScreen(state, { state = state.copy(form = it) }, {},
                { state = state.copy(discard = state.form != original) }, { discarded = true },
                { state = state.copy(discard = false) }, {})
        }
        compose.onNodeWithText("Pytanie testowe").assertExists()
        compose.onNodeWithText("Poprawna odpowiedź: B").assertExists()
        compose.onNodeWithText("Dodaj pytanie").performScrollTo().performClick()
        compose.onNodeWithText("Zapisz").performClick()
        compose.onNodeWithText("Wpisz pytanie (1–500 znaków)").assertExists()
        compose.onAllNodesWithText("Wpisz odpowiedź (1–200 znaków)").assertCountEquals(2)
        compose.onNodeWithText("Anuluj").performClick()
        compose.onNodeWithText("Usuń").performScrollTo().performClick()
        compose.onNodeWithText("Wstecz").performScrollTo().performClick()
        compose.onNodeWithText("Odrzucić zmiany?").assertIsDisplayed()
        compose.onNodeWithText("Odrzuć").performClick()
        compose.runOnIdle { assertTrue(discarded) }
    }
}
