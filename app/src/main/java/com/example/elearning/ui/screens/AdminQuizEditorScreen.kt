package com.example.elearning.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.elearning.domain.admin.*
import com.example.elearning.ui.viewmodel.*
import com.example.platformaELearningowa.R
import kotlin.math.roundToInt

@Composable
fun AdminQuizEditorScreen(state: AdminQuizState, edit: (QuizForm) -> Unit, save: () -> Unit,
    back: () -> Unit, discard: () -> Unit, keep: () -> Unit, reload: () -> Unit) {
    val form = state.form
    val enabled = !state.saving
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AdminButton(R.string.profile_back, enabled, back)
        if (state.loading || state.missing) { CircularProgressIndicator(); return@Column }
        if (state.loadError) { LoadFailure(reload); return@Column }
        Text(stringResource(R.string.quiz_title), style = MaterialTheme.typography.headlineSmall)
        val quiz = form.quiz
        val errors = if (state.validate) AdminDraftValidator.validateQuiz(quiz, form.questions) else emptyList()
        Field(quiz.title, { edit(form.copy(quiz = quiz.copy(title = it))) }, R.string.admin_title,
            R.string.admin_err_title.takeIf { DraftError.TITLE in errors }, enabled)
        val label = stringResource(R.string.a3_threshold, quiz.passThresholdPercent)
        Text(label)
        Slider(quiz.passThresholdPercent.toFloat(), { edit(form.copy(quiz = quiz.copy(passThresholdPercent = it.roundToInt()))) },
            Modifier.semantics { contentDescription = label }, enabled = enabled, valueRange = 0f..100f, steps = 99)
        Text(stringResource(R.string.a3_count, form.questions.size), style = MaterialTheme.typography.titleLarge)
        if (DraftError.QUESTIONS in errors) ErrorText(R.string.a3_err_questions)
        form.questions.forEachIndexed { index, question ->
            Text(question.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_quiz_check), stringResource(R.string.quiz_correct))
                Text(stringResource(R.string.quiz_correct_answer, question.options.getOrNull(question.correctIndex).orEmpty()),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (state.validate && AdminDraftValidator.validateQuestion(question).isNotEmpty()) ErrorText(R.string.a3_err_question)
            Row {
                AdminButton(R.string.admin_edit, enabled) { edit(form.edit(index)) }
                AdminButton(R.string.admin_delete, enabled) {
                    edit(form.copy(questions = form.questions.filterIndexed { i, _ -> i != index }))
                }
            }
        }
        AdminButton(R.string.a3_add_question, enabled && form.questions.size < 100) { edit(form.edit(form.questions.size)) }
        AdminButton(R.string.a3_save_quiz, enabled, save)
        if (state.saving) CircularProgressIndicator()
    }
    form.question?.takeUnless { state.discard }?.let { question ->
        QuestionDialog(question, { edit(form.copy(question = it)) }, { edit(form.acceptQuestion()) },
            { edit(form.copy(question = null)) }, back)
    }
    if (state.discard) AlertDialog(onDismissRequest = keep, title = { Text(stringResource(R.string.a3_discard)) },
        confirmButton = { AdminButton(R.string.a3_discard_action, action = discard) },
        dismissButton = { AdminButton(R.string.cancel_download, action = keep) })
}

@Composable
private fun ErrorText(resource: Int) { Text(stringResource(resource), color = MaterialTheme.colorScheme.error) }

@Composable
private fun QuestionDialog(form: QuestionForm, edit: (QuestionForm) -> Unit, accept: () -> Unit, cancel: () -> Unit, back: () -> Unit) {
    val draft = form.draft
    val errors = if (form.validate) AdminDraftValidator.validateQuestion(draft) else emptyList()
    AlertDialog(onDismissRequest = back, title = { Text(stringResource(R.string.a3_question)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field(draft.text, { edit(form.copy(draft = draft.copy(text = it))) }, R.string.a3_question_text,
                    R.string.a3_err_text.takeIf { DraftError.TEXT in errors }, true, 2)
                draft.options.forEachIndexed { index, option ->
                    val label = stringResource(R.string.a3_option, index + 1)
                    val select = stringResource(R.string.a3_select, index + 1)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(draft.correctIndex == index, { edit(form.copy(draft = draft.copy(correctIndex = index))) },
                            Modifier.semantics { contentDescription = select })
                        val invalid = form.validate && !AdminDraftValidator.validOption(option)
                        OutlinedTextField(option, { value ->
                            edit(form.copy(draft = draft.copy(options = draft.options.toMutableList().apply { set(index, value) })))
                        }, label = { Text(label) }, isError = invalid,
                            supportingText = if (invalid) {{ ErrorText(R.string.a3_err_option) }} else null)
                    }
                    AdminButton(R.string.a3_remove_option, draft.options.size > 2) { edit(form.removeOption(index)) }
                }
                if (DraftError.OPTIONS in errors) ErrorText(R.string.a3_err_options)
                if (DraftError.CORRECT_INDEX in errors) ErrorText(R.string.a3_err_correct)
                AdminButton(R.string.a3_add_option, draft.options.size < 6) { edit(form.addOption()) }
            }
        }, confirmButton = { AdminButton(R.string.admin_save, action = accept) },
        dismissButton = { AdminButton(R.string.cancel_download, action = cancel) })
}

private val sample = QuizForm(QuizDraft("z", "c", "Podstawy", 60),
    listOf(QuestionDraft("q", "Ile to dwa plus dwa?", listOf("Trzy", "Cztery"), 1)))

@Preview @Composable private fun QuizPreview() {
    AdminQuizEditorScreen(AdminQuizState(sample), {}, {}, {}, {}, {}, {})
}
@Preview @Composable private fun QuestionPreview() {
    AdminQuizEditorScreen(AdminQuizState(sample.edit(0)), {}, {}, {}, {}, {}, {})
}
