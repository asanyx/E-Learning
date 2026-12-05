package com.example.elearning.ui.screens

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.elearning.domain.model.Course
import com.example.elearning.ui.viewmodel.AdminCatalogState
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AdminScreenTest {
    @get:Rule val compose = createComposeRule()
    private val course = Course("c", "Algebra", "", "Nauka")
    private fun text(label: String) = compose.onNodeWithText(label)

    @Test fun panelShowsEmptyStateAndOpensCourseFromList() {
        var state by mutableStateOf(AdminCatalogState(false))
        var opened: String? = null
        compose.setContent { AdminPanelScreen(state, { opened = it }, {}, {}, {}) }
        text("Brak kursów").assertIsDisplayed()
        compose.runOnIdle { state = state.copy(courses = listOf(course)) }
        text("Algebra").performClick()
        compose.runOnIdle { assertEquals("c", opened) }
    }

    @Test fun publicationRequiresConfirmation() {
        var count = 0
        compose.setContent { AdminPanelScreen(AdminCatalogState(false), {}, {}, {}, {}, { count++ }) }
        text("Opublikuj katalog lokalny w Firestore").performClick()
        text("Wyśle kursy, materiały i quizy z tego urządzenia do wspólnego katalogu").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, count) }
        text("Opublikuj").performClick()
        compose.runOnIdle { assertEquals(1, count) }
    }

    @Test fun warningOffersAllThreeChoices() {
        compose.setContent { FirstSaveWarning {} }
        listOf("Opublikuj i zapisz", "Zapisz bez publikacji", "Anuluj").forEach {
            text(it).assertIsDisplayed().assertHasClickAction()
        }
    }

    @Test fun invalidCourseHighlightsFields() {
        compose.setContent {
            AdminCourseEditorScreen(null, null, emptyList(), emptyList(), false, false,
                { fail() }, {}, {}, {}, {}, {})
        }
        text("Zapisz kurs").performScrollTo().performClick()
        text("Wpisz tytuł (1–120 znaków)").assertExists()
        text("Wpisz kategorię (1–40 znaków)").assertExists()
    }

    @Test fun materialDialogValidatesAndCourseDeletionRequiresConfirmation() {
        var deleted: String? = null
        compose.setContent {
            AdminCourseEditorScreen(course.id, course, emptyList(), emptyList(), false, false,
                {}, { fail() }, { deleted = it }, {}, {}, {})
        }
        text("Dodaj materiał").performScrollTo().performClick()
        text("PDF").performClick()
        text("Zapisz").performClick()
        text("Podaj poprawny adres HTTPS (do 2000 znaków)").assertExists()
        text("Anuluj").performClick()
        text("Usuń kurs").performScrollTo().performClick()
        text("Usunięte zostaną także materiały i quizy tego kursu").assertExists()
        compose.runOnIdle { assertNull(deleted) }
        text("Usuń").performClick()
        compose.runOnIdle { assertEquals(course.id, deleted) }
    }
}
