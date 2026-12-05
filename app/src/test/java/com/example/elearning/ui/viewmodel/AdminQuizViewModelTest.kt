package com.example.elearning.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.elearning.data.repository.AdminFixture
import com.example.elearning.data.repository.QuizRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminQuizViewModelTest {
    private val f = AdminFixture()
    private lateinit var model: AdminQuizViewModel
    private val form get() = model.state.value.form

    @Before fun setup() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun cleanup() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(id: String? = "q", reader: QuizRepository = FakeQuizRepository()) {
        model = AdminQuizViewModel(id, "1", reader, f.repo, backgroundScope)
        runCurrent()
    }

    @Test fun optionLimitsAndCorrectAnswerFollowEdits() = runTest {
        open()
        model.edit(form.edit(1))
        var editor = requireNotNull(form.question)
        assertEquals(editor, editor.removeOption(0))
        repeat(5) { editor = editor.addOption() }
        assertEquals(6, editor.draft.options.size)
        editor = editor.removeOption(0)
        model.edit(form.copy(question = editor))
        assertEquals(0, form.question?.draft?.correctIndex)
        assertEquals("B", form.question?.draft?.options?.first())
    }

    @Test fun backPromptsOnlyForChangedDraft() = runTest {
        open()
        assertTrue(model.requestBack())
        val original = form
        model.edit(form.copy(questions = form.questions.drop(1)))
        assertFalse(model.requestBack())
        assertTrue(model.state.value.discard)
        model.keepEditing()
        assertFalse(model.state.value.discard)
        model.edit(original)
        assertTrue(model.requestBack())
    }

    @Test fun backFromEditedQuestionProtectsDialogChanges() = runTest {
        open()
        val original = form
        model.edit(form.edit(0))
        val question = requireNotNull(form.question)
        model.edit(form.copy(question = question.copy(draft = question.draft.copy(text = "Zmiana"))))
        assertFalse(model.requestBack())
        assertTrue(model.state.value.discard)
        model.keepEditing()
        assertEquals("Zmiana", form.question?.draft?.text)
        assertFalse(model.requestBack())
        assertFalse(model.confirmDiscard())
        assertEquals(original, form)
    }

    @Test fun savesOnceEvenIfViewModelScopeIsCancelled() = runTest {
        open()
        model.save()
        model.save()
        assertTrue(model.state.value.saving)
        assertFalse(model.requestBack())
        model.viewModelScope.cancel()
        runCurrent()
        model.save()
        runCurrent()
        assertEquals(1, f.plans.size)
        assertEquals(listOf(true), f.forced)
    }

    @Test fun loadErrorCanRetryAndMissingQuizIsDistinct() = runTest {
        var fail = true
        val fake = FakeQuizRepository()
        open(reader = object : QuizRepository by fake {
            override suspend fun getQuestions(quizId: String) = if (fail) error("Room") else fake.getQuestions(quizId)
        })
        assertTrue(model.state.value.loadError)
        fail = false
        model.reload()
        runCurrent()
        assertFalse(model.state.value.loadError)
        assertEquals(listOf("a", "b"), form.questions.map { it.id })
        model.viewModelScope.cancel()
        open("absent")
        assertTrue(model.state.value.missing)
    }
}
