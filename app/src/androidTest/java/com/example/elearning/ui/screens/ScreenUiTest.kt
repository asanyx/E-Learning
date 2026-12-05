package com.example.elearning.ui.screens

import com.example.elearning.ui.viewmodel.ProfileUiState
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import com.example.elearning.data.repository.CatalogSyncResult
import com.example.elearning.data.local.ApplySummary
import com.example.elearning.domain.catalog.NewMaterial
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import com.example.elearning.data.download.DownloadState
import com.example.elearning.domain.AuthError
import com.example.elearning.domain.model.*
import com.example.elearning.domain.network.Availability
import com.example.elearning.domain.progress.CourseProgress
import com.example.elearning.domain.quiz.*
import com.example.elearning.domain.validation.ValidationError
import com.example.elearning.ui.theme.ElearningTheme
import com.example.elearning.ui.viewmodel.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ScreenUiTest {
    @get:Rule val compose = createComposeRule()

    private fun render(content: @Composable () -> Unit) {
        compose.setContent { ElearningTheme { content() } }
    }

    private fun text(value: String) = compose.onNodeWithText(value)
    private val pdf = Material("m", "c", "Skrypt", MaterialType.PDF, false, false, "https://example.org/m.pdf")

    @Test fun loginShowsFieldErrorsAndAuthenticationFailure() {
        val state = AuthUiState(validationErrors = listOf(ValidationError.EMPTY_EMAIL, ValidationError.EMPTY_PASSWORD),
            authError = AuthError.NETWORK)
        render { LoginScreen(state, { _, _ -> }, {}, {}) }
        val empty = SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(""))
        compose.onNode(hasSetTextAction() and hasText("E-mail")).assert(empty).assert(hasText("Podaj adres e-mail."))
        compose.onNode(hasSetTextAction() and hasText("Hasło")).assert(empty).assert(hasText("Podaj hasło."))
        text("Brak połączenia z internetem.").assertExists()
    }

    @Test fun loginTogglesPasswordSubmitsValuesAndDisablesWhileLoading() {
        var loading by mutableStateOf(false)
        var credentials: Pair<String, String>? = null
        render { LoginScreen(AuthUiState(isLoading = loading), { email, password -> credentials = email to password }, {}, {}) }
        text("E-mail").performTextInput("a@example.org")
        val password = compose.onNode(hasSetTextAction() and hasText("Hasło"))
        password.performTextInput("abc12345")
        password.printToLog("ScreenUiTest")
        val masked = SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("••••••••"))
        password.assert(masked)
        compose.onNodeWithContentDescription("Pokaż hasło").performClick()
        password.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("abc12345")))
        compose.onNodeWithContentDescription("Ukryj hasło").performClick()
        password.assert(masked)
        compose.onNodeWithContentDescription("Pokaż hasło").assertExists()
        text("Zaloguj").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("a@example.org" to "abc12345", credentials)
            loading = true
        }
        text("Zaloguj").assertIsNotEnabled()
    }

    @Test fun resetShowsValidationAndBlocksSendingDuringCooldown() {
        var state by mutableStateOf(ForgotPasswordUiState(validationErrors = listOf(ValidationError.EMPTY_EMAIL)))
        var sends = 0
        render { ForgotPasswordScreen(state, {}, { sends++ }, {}) }
        compose.onNode(hasSetTextAction() and hasText("E-mail")).assert(hasText("Podaj adres e-mail."))
        text("Wyślij link").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, sends)
            state = ForgotPasswordUiState(sent = true, cooldownSeconds = 45)
        }
        text("Jeśli konto o tym adresie istnieje, wysłaliśmy wiadomość z linkiem do zmiany hasła. Sprawdź także folder Spam.").assertExists()
        text("Wyślij ponownie za 45 s").assertIsNotEnabled()
    }

    @Test fun registrationShowsErrorsForNameAndConfirmation() {
        render { RegisterScreen(AuthUiState(validationErrors = listOf(ValidationError.EMPTY_NAME,
            ValidationError.PASSWORDS_DO_NOT_MATCH)), { _, _, _, _ -> }, {}) }
        compose.onNode(hasSetTextAction() and hasText("Imię")).assert(hasText("Podaj imię."))
        compose.onNode(hasSetTextAction() and hasText("Potwierdź hasło")).assert(hasText("Hasła muszą być identyczne."))
    }

    @Test fun coursesShowResultsAndForwardFilterAndQuery() {
        val course = Course("c", "Kotlin", "Opis", "Kod")
        var state by mutableStateOf(CourseListUiState(listOf(course, course.copy(id = "d", title = "Java")),
            listOf("Kod"), isLoading = false))
        var category: String? = null
        render {
            CourseListScreen(state, { state = state.copy(query = it) }, { category = it }, {}, {}, {})
        }
        text("Kotlin").assertExists()
        text("Java").assertExists()
        compose.onNode(hasText("Kod") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        val search = compose.onNode(hasSetTextAction() and hasText("Szukaj kursu"))
        search.performTextInput("xyz")
        search.printToLog("ScreenUiTest")
        search.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("xyz")))
        compose.runOnIdle {
            assertEquals("Kod", category)
            assertEquals("xyz", state.query)
            state = state.copy(courses = emptyList())
        }
        text("Brak kursów pasujących do wyszukiwania").assertExists()
    }

    @Test fun refreshReportsEachCatalogResult() {
        val events = Channel<CatalogSyncResult>(Channel.UNLIMITED)
        val flow = events.receiveAsFlow()
        var clicks = 0
        render {
            CourseListScreen(CourseListUiState(isLoading = false), {}, {}, {}, {}, {},
                onRefresh = { clicks++ }, results = flow)
        }
        compose.onNodeWithContentDescription("Odśwież katalog").performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
        val updated = CatalogSyncResult.Updated(ApplySummary(2, 0, 0), listOf(NewMaterial("m", "c", "Kurs", "Lekcja")), 1L)
        val cases = listOf(updated to "Zaktualizowano katalog. Nowe materiały: 1",
            CatalogSyncResult.UpToDate to "Katalog jest aktualny",
            CatalogSyncResult.Offline to "Brak połączenia z internetem",
            CatalogSyncResult.Skipped("test") to "Nie udało się zaktualizować katalogu",
            CatalogSyncResult.Error("test") to "Nie udało się zaktualizować katalogu")
        for ((result, message) in cases) {
            events.trySend(result)
            text(message).assertIsDisplayed()
            compose.mainClock.advanceTimeBy(10_000)
        }
    }

    @Test fun downloadsListToggleAndConfirmDeletion() {
        val row = com.example.elearning.data.local.dao.DownloadedRow("pdf", "c", "Skrypt", "PDF", "/pdf")
        val file = com.example.elearning.data.download.InspectedFile(row, 1024)
        var state by mutableStateOf(DownloadsUiState(listOf(DownloadGroup("c", "Kotlin", listOf(file))),
            totalBytes = 1024, fileCount = 1, isLoading = false))
        var confirmation by mutableStateOf<String?>(null)
        var opened: String? = null
        render {
            DownloadsScreen(state, {}, { opened = it }, { state = state.copy(wifiOnly = it) }, {}, confirmation,
                { confirmation = it }, { id ->
                    assertEquals("pdf", id)
                    confirmation = null
                    state = DownloadsUiState(isLoading = false, wifiOnly = true)
                })
        }
        text("Kotlin").assertExists()
        text("Skrypt").performClick()
        compose.runOnIdle { assertEquals("pdf", opened) }
        text("Pobieraj tylko w sieci bez limitu transferu (np. Wi-Fi)").performClick().assertIsOn()
        text("Usuń z urządzenia").performClick()
        text("Usunąć pobrany plik?").assertIsDisplayed()
        text("Tak").performClick()
        text("Brak pobranych materiałów").assertIsDisplayed()
        text("Usuń wszystkie").assertIsNotEnabled()
    }

    @Test fun detailShowsMaterialsAvailabilityAndQuizzes() {
        val quiz = Quiz("q", "c", "Sprawdzian", 60)
        var state by mutableStateOf(CourseDetailUiState(materials = listOf(pdf, pdf.copy(id = "n",
            title = "Notatki", isDownloaded = true)), quizzes = listOf(quiz), isLoading = false))
        var downloads = 0
        render { CourseDetailScreen(state, {}, {}, {}, {}, isOnline = false, onDownloadCourse = { downloads++ }) }
        text("Pobierz materiały kursu").performClick()
        compose.runOnIdle { assertEquals(1, downloads) }
        text("Skrypt").assert(hasText("Wymaga internetu"))
        text("Notatki").assert(hasContentDescription("Dostępny offline"))
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("Sprawdzian"))
        text("Sprawdzian").assertIsDisplayed()
        compose.runOnIdle { state = state.copy(quizzes = emptyList()) }
        list.performScrollToNode(hasText("Brak quizów"))
        text("Brak quizów").assertIsDisplayed()
    }

    @Test fun quizRequiresSelectionShowsFinishAndConfirmsBack() {
        val first = QuizQuestion("q", "Wybierz", listOf("A", "B"), 0)
        var state by mutableStateOf(QuizUiState(questions = listOf(first, first.copy(id = "r")), isLoading = false))
        var confirm by mutableStateOf(false)
        render {
            QuizScreen(state, { confirm = true }, { state = state.copy(answers = mapOf("q" to it)) },
                {}, { state = state.copy(currentIndex = 1) }, {})
            if (confirm) QuitQuizDialog({}, { confirm = false })
        }
        text("Dalej").assertIsNotEnabled()
        text("B").performClick()
        text("B").assertIsSelected()
        text("Dalej").assertIsEnabled().performClick()
        text("Zakończ").assertIsDisplayed()
        text("Wstecz").performClick()
        text("Przerwać quiz?").assertIsDisplayed()
        text("Nie").performClick()
        text("Przerwać quiz?").assertDoesNotExist()
    }

    @Test fun resultShowsPassingAndFailingIconsReviewAndSaveRetry() {
        var passed by mutableStateOf(true)
        var retries = 0
        render {
            QuizResultScreen(QuizOutcome(if (passed) 1 else 0, 1, if (passed) 100 else 0, passed, emptyList()),
                listOf(ReviewItem("Typ tekstowy?", if (passed) "String" else "Int", "String", passed)), {}, {},
                if (passed) SaveStatus.SAVED else SaveStatus.FAILED, { retries++ })
        }
        fun checkStatus(label: String, tag: String) {
            text(label).assertIsDisplayed()
            compose.onNode(hasTestTag(tag) and hasAnySibling(hasText(label)), useUnmergedTree = true).assertIsDisplayed()
        }
        checkStatus("Zaliczony", "status-check")
        compose.runOnIdle { passed = false }
        checkStatus("Niezaliczony", "status-cross")
        text("Nie udało się zapisać wyniku w historii.").assertExists()
        text("Spróbuj ponownie").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Poprawna odpowiedź: String"))
        text("Twoja odpowiedź: Int").assertExists()
        text("Poprawna odpowiedź: String").assertExists()
    }

    @Test fun progressShowsBarCountsAndEmptyHistory() {
        val course = CourseProgressItem("c", "Kotlin", CourseProgress(1, 2, 0, 0, 50, false, emptyMap()), emptyMap())
        render { ProgressScreen(ProgressUiState(listOf(course), emptyList(), false), {}, {}) }
        text("Kotlin").assert(hasText("50%") and hasText("Materiały: 1 z 2") and hasText("Quizy: 0 z 0"))
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo,
            ProgressBarRangeInfo(0.5f, 0f..1f)), useUnmergedTree = true).assertExists()
        text("Nie masz jeszcze żadnych wyników").assertExists()
    }

    @Test fun materialShowsDownloadControlsForEachState() {
        var download by mutableStateOf<DownloadState>(DownloadState.NotDownloaded)
        var action = ""
        render { MaterialScreen(MaterialUiState(pdf, isLoading = false), {}, {}, downloadState = download,
            onStart = { action = "start" }, onCancel = { action = "cancel" }, onRetry = { action = "retry" },
            onDelete = { action = "delete" }) }
        text("Pobierz na urządzenie").performClick()
        compose.runOnIdle {
            assertEquals("start", action)
            download = DownloadState.Downloading(42)
        }
        text("Pobieranie: 42%").assertExists()
        text("Anuluj").performClick()
        compose.runOnIdle {
            assertEquals("cancel", action)
            download = DownloadState.Downloaded("plik.pdf")
        }
        text("Dostępny offline").assertExists()
        text("Usuń z urządzenia").performClick()
        compose.onNode(hasText("Usuń z urządzenia") and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle {
            assertEquals("delete", action)
            download = DownloadState.Failed("Brak miejsca")
        }
        text("Brak miejsca na urządzeniu").assertExists()
        text("Spróbuj ponownie").performClick()
        compose.runOnIdle { assertEquals("retry", action) }
    }

    @Test fun materialExplainsMissingNetworkAndOmitsOfflineControlsForText() {
        var state by mutableStateOf(MaterialUiState(pdf, isLoading = false, availability = Availability.REQUIRES_INTERNET))
        render { MaterialScreen(state, {}, {}) }
        text("Otwórz w przeglądarce / czytniku").assertIsNotEnabled()
        text("Ten materiał wymaga internetu. Pobierz go, gdy będziesz online.").assertExists()
        compose.runOnIdle { state = MaterialUiState(pdf.copy(type = MaterialType.TEXT, contentUrl = "Lekcja"), isLoading = false) }
        text("Lekcja").assertExists()
        text("Tryb offline").assertDoesNotExist()
    }

    @Test fun errorOffersRetry() {
        var count = 0
        render { ErrorState("Błąd odczytu") { count++ } }
        text("Błąd odczytu").assertExists()
        text("Spróbuj ponownie").performClick()
        compose.runOnIdle { assertEquals(1, count) }
    }

    @Test fun offlineBannerExplainsAvailableContent() {
        render { OfflineBanner() }
        text("Brak połączenia z internetem. Dostępne są pobrane materiały i quizy.").assertIsDisplayed()
    }

    @Test fun profileShowsIdentityAndSaveAction() {
        val user = AuthUser("1", "Anna", "anna@example.org")
        var saved = false
        render { ProfileScreen(user, user.name, {}, { saved = true }, false, null, null, {}, {}) }
        text(user.email).assertExists()
        text("Zapisz").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, saved) }
    }

    @Test fun profileShowsToolsOnlyForDebugAdmin() {
        val user = AuthUser("1", "Anna", "anna@example.org")
        var role by mutableStateOf(ProfileUiState())
        render { ProfileScreen(user, user.name, {}, {}, false, null, null, {}, {}, profile = role) }
        val tools = listOf(
            "Narzędzia deweloperskie (debug)", "Skopiuj token FCM", "Wyślij testowe powiadomienie",
            "Admin: wgraj katalog startowy do Firestore", "Admin: dodaj przykładowy materiał",
            "Synchronizuj katalog w tle teraz"
        )
        text("Panel administratora").assertDoesNotExist()
        tools.forEach { text(it).assertDoesNotExist() }
        compose.runOnIdle { role = ProfileUiState(isAdmin = true) }
        text("Panel administratora").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { role = ProfileUiState(isAdmin = true, showDevTools = true) }
        tools.forEach { text(it).performScrollTo().assertIsDisplayed() }
    }
}
