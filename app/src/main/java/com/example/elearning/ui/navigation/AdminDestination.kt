package com.example.elearning.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.elearning.AppContainer
import com.example.elearning.data.remote.AdminError
import com.example.elearning.data.remote.AdminResult
import com.example.elearning.ui.screens.*
import com.example.elearning.ui.viewmodel.*
import com.example.platformaELearningowa.R
import kotlinx.coroutines.launch

@Composable
internal fun AdminDestination(container: AppContainer, uid: String?, nav: NavHostController,
    entry: NavBackStackEntry, editor: Boolean) {
    val allowed by container.adminRepository.isAdmin.collectAsStateWithLifecycle()
    val back = {
        if (nav.currentBackStackEntry == entry) {
            if (nav.previousBackStackEntry != null) nav.popBackStack()
            else nav.navigate(Routes.CourseList) { popUpTo(entry.destination.id) { inclusive = true } }
        }
        Unit
    }
    BackHandler(onBack = back)
    if (!allowed || uid == null) {
        CircularProgressIndicator()
        LaunchedEffect(Unit) { back() }
        return
    }
    val quizId = entry.arguments?.getString("quizId")
    if (quizId != null) {
        val existing = entry.arguments?.getBoolean("existing") == true
        val quizModel = viewModel<AdminQuizViewModel>(key = uid) {
            AdminQuizViewModel(quizId.takeUnless { it == "new" && !existing },
                requireNotNull(entry.arguments?.getString("courseId")), container.quizRepository,
                container.adminCatalog, container.applicationScope)
        }
        QuizEditorDestination(quizModel, back) { notice ->
            if (nav.currentBackStackEntry == entry) {
                nav.previousBackStackEntry?.savedStateHandle?.set("quizNotice", notice)
                back()
            }
        }
        return
    }
    val initialId = entry.arguments?.getString("courseId")?.takeUnless {
        it == "new" && entry.arguments?.getBoolean("existing") != true
    }
    val model = viewModel<AdminCatalogViewModel>(key = uid) {
        AdminCatalogViewModel(initialId, container.courseRepository, container.materialRepository, uid,
            container.adminCatalog, container.applicationScope, container.quizRepository)
    }
    val state by model.state.collectAsStateWithLifecycle()
    val saving by model.saving.collectAsStateWithLifecycle()
    val finished by model.finished.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val result = finished?.result
    val status = stringResource(when (result) {
        is AdminResult.Success -> if (result.value.syncPending) R.string.admin_pending else R.string.admin_saved
        is AdminResult.Failure -> when (result.error) {
            AdminError.NO_PERMISSION -> R.string.admin_permission
            AdminError.NETWORK -> R.string.admin_network
            AdminError.UNKNOWN -> R.string.admin_write_error
        }
        else -> R.string.admin_write_error
    })
    val summary = (result as? AdminResult.Success)?.value?.summary
    val message = if (summary == null) status else stringResource(R.string.publish_summary,
        summary.courses, summary.materials, summary.quizzes, summary.questions, summary.rejected) +
        (if (result.value.syncPending) "\n$status" else "")
    if (!editor) {
        val notice = entry.savedStateHandle.getStateFlow("syncPending", false).collectAsStateWithLifecycle()
        val host = snackbar
        LaunchedEffect(finished) {
            if (finished != null) {
                model.consume()
                scope.launch { host.showSnackbar(message) }
            }
        }
        val pendingMessage = stringResource(R.string.admin_pending)
        LaunchedEffect(notice.value) {
            if (notice.value) {
                host.showSnackbar(pendingMessage)
                entry.savedStateHandle["syncPending"] = false
            }
        }
        Box(Modifier.fillMaxSize()) {
            AdminPanelScreen(state, { nav.navigate(Routes.adminCourse(it)) { launchSingleTop = true } },
                { nav.navigate("admin/course/new") { launchSingleTop = true } }, model::reload, back, model::publish, saving)
            SnackbarHost(host, Modifier.align(Alignment.BottomCenter))
        }
        return
    }
    val quizNotice by entry.savedStateHandle.getStateFlow("quizNotice", 0).collectAsStateWithLifecycle()
    if (quizNotice != 0) {
        val notice = stringResource(quizNotice)
        LaunchedEffect(quizNotice) {
            scope.launch { snackbar.showSnackbar(notice) }
            entry.savedStateHandle["quizNotice"] = 0
        }
    }
    val warning by model.warning.collectAsStateWithLifecycle()
    val id by model.courseId.collectAsStateWithLifecycle()
    val materialSaved = finished?.action == AdminAction.MATERIAL_SAVE && result is AdminResult.Success
    LaunchedEffect(finished) {
        val event = finished ?: return@LaunchedEffect
        if (!materialSaved) model.consume()
        if (event.action == AdminAction.COURSE_DELETE && result is AdminResult.Success) {
            if (result.value.syncPending) nav.previousBackStackEntry?.savedStateHandle?.set("syncPending", true)
            back()
        } else scope.launch { snackbar.showSnackbar(message) }
    }
    Box(Modifier.fillMaxSize()) {
        val course = state.courses.find { it.id == id }
        when {
            state.loading && initialId != null -> CircularProgressIndicator()
            state.loadError || (initialId != null && !state.loading && course == null) -> Column {
                AdminButton(R.string.profile_back, action = back)
                LoadFailure(model::reload)
            }
            else -> AdminCourseEditorScreen(id, course, state.courses.map { it.category }.distinct(),
                state.materials, saving, materialSaved, model::saveCourse, model::saveMaterial,
                model::deleteCourse, model::deleteMaterial, back, model::consume, snackbar,
                state.quizzes, { quizId ->
                    if (nav.currentBackStackEntry == entry) nav.navigate(Routes.adminQuiz(requireNotNull(id), quizId)) {
                        launchSingleTop = true
                    }
                }, model::deleteQuiz)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    warning?.let { answer -> FirstSaveWarning { answer.complete(it) } }
}

@Composable
private fun QuizEditorDestination(model: AdminQuizViewModel, back: () -> Unit, finish: (Int) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val requestBack = { if (model.requestBack()) back() }
    BackHandler(onBack = requestBack)
    val result = state.result
    val error = stringResource(when ((result as? AdminResult.Failure)?.error) {
        AdminError.NETWORK -> R.string.admin_network
        AdminError.NO_PERMISSION -> R.string.admin_permission
        else -> R.string.admin_write_error
    })
    LaunchedEffect(state.missing, result) {
        when {
            state.missing -> finish(R.string.quiz_missing)
            result is AdminResult.Success -> finish(if (result.value.syncPending) R.string.admin_pending else R.string.admin_saved)
            result != null -> {
                model.consume()
                scope.launch { snackbar.showSnackbar(error) }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        AdminQuizEditorScreen(state, model::edit, model::save, requestBack,
            { if (model.confirmDiscard()) back() }, model::keepEditing, model::reload)
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
