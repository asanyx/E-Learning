package com.example.elearning.ui.screens

import com.example.elearning.data.repository.AdminQuizRow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.elearning.domain.admin.*
import com.example.elearning.domain.model.*
import com.example.platformaELearningowa.R

@Composable
internal fun Field(value: String, change: (String) -> Unit, label: Int, error: Int?, enabled: Boolean, lines: Int = 1) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text(stringResource(label)) }, singleLine = lines == 1, minLines = lines,
        isError = error != null, supportingText = error?.let { { Text(stringResource(it)) } })
}

private val MaterialType.label get() = when (this) {
    MaterialType.TEXT -> R.string.admin_text
    MaterialType.PDF -> R.string.admin_pdf
    MaterialType.VIDEO -> R.string.admin_video
}

@Composable
fun AdminCourseEditorScreen(courseId: String?, course: Course?, categories: List<String>, materials: List<Material>,
    saving: Boolean, materialSaved: Boolean, saveCourse: (CourseDraft) -> Unit, saveMaterial: (MaterialDraft) -> Unit,
    deleteCourse: (String) -> Unit, deleteMaterial: (String) -> Unit, back: () -> Unit, consumeMaterialSave: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    quizzes: List<AdminQuizRow> = emptyList(),
    openQuiz: (String?) -> Unit = {}, deleteQuiz: (String) -> Unit = {}) {
    var quizToDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf(course?.title.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(course?.description.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(course?.category.orEmpty()) }
    var validate by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(materialSaved) {
        if (materialSaved) {
            dialog = false
            consumeMaterialSave()
        }
    }
    val draft = CourseDraft(courseId, title, description, category)
    val errors = if (validate) AdminDraftValidator.validateCourse(draft) else emptyList()
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AdminButton(R.string.profile_back, action = back)
        Text(stringResource(if (courseId == null) R.string.admin_add_course else R.string.admin_course),
            style = MaterialTheme.typography.headlineSmall)
        Field(title, { title = it }, R.string.admin_title, R.string.admin_err_title.takeIf { DraftError.TITLE in errors }, !saving)
        Field(description, { description = it }, R.string.admin_description,
            R.string.admin_err_description.takeIf { DraftError.DESCRIPTION in errors }, !saving, 2)
        Field(category, { category = it }, R.string.admin_category, R.string.admin_err_category.takeIf { DraftError.CATEGORY in errors }, !saving)
        categories.filter { it != category && it.startsWith(category, true) }.take(5).forEach {
            TextButton(onClick = { category = it }, enabled = !saving) { Text(it) }
        }
        AdminButton(R.string.admin_save_course, !saving) {
            validate = true
            if (AdminDraftValidator.validateCourse(draft).isEmpty()) saveCourse(draft)
        }
        if (saving) CircularProgressIndicator()
        if (courseId != null) {
            Text(stringResource(R.string.admin_materials), style = MaterialTheme.typography.titleLarge)
            AdminButton(R.string.admin_add_material, !saving) { editing = null; dialog = true }
            materials.forEachIndexed { index, item ->
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(item.type.label))
                Text(stringResource(R.string.admin_position, index + 1))
                Row {
                    AdminButton(R.string.admin_edit, !saving) { editing = item.id; dialog = true }
                    AdminButton(R.string.admin_delete, !saving) { deleteMaterial(item.id) }
                }
            }
            Text(stringResource(R.string.detail_quizzes), style = MaterialTheme.typography.titleLarge)
            AdminButton(R.string.a3_add_quiz, !saving) { openQuiz(null) }
            quizzes.forEach { quiz ->
                Text(quiz.title, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.a3_threshold, quiz.passThresholdPercent))
                Text(stringResource(R.string.a3_count, quiz.questionCount))
                Row {
                    AdminButton(R.string.admin_edit, !saving) { openQuiz(quiz.id) }
                    AdminButton(R.string.admin_delete, !saving) { quizToDelete = quiz.id }
                }
            }
            AdminButton(R.string.admin_delete_course, !saving) { confirm = true }
        }
    }
    quizzes.find { it.id == quizToDelete }?.let { quiz ->
        AlertDialog(onDismissRequest = { quizToDelete = null },
            title = { Text(stringResource(R.string.a3_confirm_delete, quiz.title)) },
            confirmButton = { AdminButton(R.string.admin_delete, !saving) { quizToDelete = null; deleteQuiz(quiz.id) } },
            dismissButton = { AdminButton(R.string.cancel_download) { quizToDelete = null } })
    }
    if (confirm && courseId != null) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.admin_delete_course)) }, text = { Text(stringResource(R.string.admin_confirm)) },
        confirmButton = { AdminButton(R.string.admin_delete, !saving) { confirm = false; deleteCourse(courseId) } },
        dismissButton = { AdminButton(R.string.cancel_download) { confirm = false } })
    if (dialog && courseId != null) {
        val index = materials.indexOfFirst { it.id == editing }
        MaterialEditor(courseId, editing, materials.getOrNull(index), index + 1, saving, snackbar, saveMaterial) { dialog = false }
    }
}

@Composable
private fun MaterialEditor(courseId: String, id: String?, item: Material?, order: Int, saving: Boolean,
    snackbar: SnackbarHostState, save: (MaterialDraft) -> Unit, dismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(item?.title.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(item?.type ?: MaterialType.TEXT) }
    var content by rememberSaveable { mutableStateOf(item?.contentUrl.orEmpty()) }
    var validate by rememberSaveable { mutableStateOf(false) }
    val draft = MaterialDraft(id, courseId, title, type, content, if (id == null) null else order)
    val errors = if (validate) AdminDraftValidator.validateMaterial(draft) else emptyList()
    AlertDialog(onDismissRequest = { if (!saving) dismiss() },
        title = { Text(stringResource(if (id == null) R.string.admin_add_material else R.string.admin_edit_material)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field(title, { title = it }, R.string.admin_title, R.string.admin_err_title.takeIf { DraftError.TITLE in errors }, !saving)
                Text(stringResource(R.string.admin_type))
                Column(Modifier.selectableGroup()) {
                    MaterialType.entries.forEach { option ->
                        Row(Modifier.fillMaxWidth().selectable(selected = type == option, enabled = !saving,
                            role = Role.RadioButton, onClick = { type = option }).padding(8.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            RadioButton(selected = type == option, onClick = null, enabled = !saving)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(option.label))
                        }
                    }
                }
                val text = type == MaterialType.TEXT
                Field(content, { content = it }, if (text) R.string.admin_content else R.string.admin_url,
                    when {
                        DraftError.URL in errors -> R.string.admin_err_url
                        DraftError.TEXT in errors -> R.string.admin_err_text
                        else -> null
                    }, !saving, if (text) 3 else 1)
                if (saving) CircularProgressIndicator()
                snackbar.currentSnackbarData?.let { Snackbar(it) }
            }
        },
        confirmButton = { AdminButton(R.string.admin_save, !saving) {
            validate = true
            if (AdminDraftValidator.validateMaterial(draft).isEmpty()) save(draft)
        } },
        dismissButton = { AdminButton(R.string.cancel_download, !saving, dismiss) })
}

@Preview @Composable private fun CourseEditorPreview() {
    AdminCourseEditorScreen("abc", Course("abc", "Algebra", "", "Matematyka"), emptyList(), emptyList(),
        false, false, {}, {}, {}, {}, {}, {})
}
