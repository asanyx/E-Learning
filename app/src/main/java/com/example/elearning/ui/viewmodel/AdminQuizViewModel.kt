package com.example.elearning.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.elearning.data.remote.AdminResult
import com.example.elearning.data.repository.*
import com.example.elearning.domain.admin.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class QuestionForm(
    val index: Int, val draft: QuestionDraft, val validate: Boolean = false
) {
    fun addOption() = if (draft.options.size >= 6) this
        else copy(draft = draft.copy(options = draft.options + ""))

    fun removeOption(index: Int): QuestionForm {
        if (draft.options.size <= 2 || index !in draft.options.indices) return this
        val correct = when {
            index < draft.correctIndex -> draft.correctIndex - 1
            index == draft.correctIndex -> 0
            else -> draft.correctIndex
        }
        return copy(draft = draft.copy(options = draft.options.filterIndexed { i, _ -> i != index }, correctIndex = correct))
    }
}

data class QuizForm(val quiz: QuizDraft, val questions: List<QuestionDraft> = emptyList(),
    val question: QuestionForm? = null) {
    fun edit(index: Int) = copy(question = QuestionForm(index, questions.getOrNull(index)
        ?: QuestionDraft(null, "", listOf("", ""), 0)))

    fun acceptQuestion(): QuizForm {
        val form = question ?: return this
        if (AdminDraftValidator.validateQuestion(form.draft).isNotEmpty())
            return copy(question = form.copy(validate = true))
        val updated = questions.toMutableList()
        if (form.index == updated.size) updated.add(form.draft) else updated[form.index] = form.draft
        return copy(questions = updated, question = null)
    }
}

data class AdminQuizState(val form: QuizForm, val loading: Boolean = false, val loadError: Boolean = false,
    val missing: Boolean = false, val validate: Boolean = false, val saving: Boolean = false,
    val discard: Boolean = false, val result: AdminResult<AdminReceipt>? = null)

class AdminQuizViewModel(private val id: String?, courseId: String, private val reader: QuizRepository,
    private val repository: AdminCatalogRepository, private val applicationScope: CoroutineScope) : ViewModel() {
    private var original = QuizForm(QuizDraft(id, courseId, "", 60))
    private val mutable = MutableStateFlow(AdminQuizState(original))
    val state = mutable.asStateFlow()

    init { if (id != null) reload() }

    fun reload() {
        val quizId = id ?: return
        if (mutable.value.loading) return
        mutable.value = AdminQuizState(original, loading = true)
        viewModelScope.launch {
            try {
                val quiz = reader.getQuiz(quizId)
                if (quiz == null || quiz.courseId != original.quiz.courseId) {
                    mutable.value = AdminQuizState(original, missing = true)
                    return@launch
                }
                val questions = reader.getQuestions(quizId).map { QuestionDraft(it.id, it.text, it.options, it.correctIndex) }
                original = QuizForm(QuizDraft(quiz.id, quiz.courseId, quiz.title, quiz.passThresholdPercent), questions)
                mutable.value = AdminQuizState(original)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.value = AdminQuizState(original, loadError = true)
            }
        }
    }

    fun edit(form: QuizForm) {
        mutable.update { if (it.saving) it else it.copy(form = form) }
    }

    fun requestBack(): Boolean {
        val current = mutable.value
        if (current.saving) return false
        val question = current.form.question
        if (question != null) {
            val initial = current.form.edit(question.index).question
            if (question.draft == initial?.draft) edit(current.form.copy(question = null))
            else mutable.update { it.copy(discard = true) }
            return false
        }
        if (current.form == original) return true
        mutable.update { it.copy(discard = true) }
        return false
    }

    fun confirmDiscard(): Boolean {
        if (mutable.value.form.question == null) return true
        mutable.update { it.copy(form = it.form.copy(question = null), discard = false) }
        return false
    }

    fun keepEditing() { mutable.update { it.copy(discard = false) } }
    fun consume() { mutable.update { it.copy(result = null) } }

    fun save() {
        val current = mutable.value
        val form = current.form
        if (current.saving || current.result != null || current.loading || current.loadError || current.missing || form.question != null) return
        if (AdminDraftValidator.validateQuiz(form.quiz, form.questions).isNotEmpty()) {
            mutable.update { it.copy(validate = true) }
            return
        }
        if (!mutable.compareAndSet(current, current.copy(saving = true))) return
        applicationScope.launch {
            val result = repository.saveQuiz(form.quiz, form.questions)
            mutable.update { it.copy(saving = false, result = result) }
        }
    }
}
