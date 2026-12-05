package com.example.elearning.ui.navigation

import android.content.pm.ApplicationInfo
import com.example.elearning.ui.viewmodel.ProfileViewModel
import com.example.elearning.ui.viewmodel.ProfileUiState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.res.stringResource
import com.example.elearning.domain.notifications.DeepLinkAction
import com.example.elearning.domain.notifications.resolveDeepLink
import com.example.elearning.ui.viewmodel.DeepLinkViewModel
import com.example.platformaELearningowa.R
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.example.elearning.ui.screens.NotificationPermissionPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import com.example.elearning.ui.screens.OfflineBanner
import androidx.activity.compose.BackHandler
import com.example.elearning.domain.quiz.buildReview
import com.example.elearning.ui.screens.QuitQuizDialog
import com.example.elearning.ui.viewmodel.QuizViewModel
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.ui.platform.LocalContext
import com.example.elearning.ElearningApp
import com.example.elearning.ui.viewmodel.CourseListViewModel
import com.example.elearning.ui.viewmodel.ProgressViewModel
import com.example.elearning.ui.viewmodel.MaterialViewModel
import com.example.elearning.ui.viewmodel.CourseDetailViewModel
import com.example.elearning.ui.viewmodel.AuthViewModel
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.elearning.ui.screens.ForgotPasswordScreen
import com.example.elearning.ui.viewmodel.ForgotPasswordViewModel
import com.example.elearning.ui.screens.LoginScreen
import com.example.elearning.ui.screens.RegisterScreen
import com.example.elearning.ui.screens.CourseListScreen
import com.example.elearning.ui.screens.CourseDetailScreen
import com.example.elearning.ui.screens.MaterialScreen
import com.example.elearning.ui.screens.QuizScreen
import com.example.elearning.ui.screens.QuizResultScreen
import com.example.elearning.ui.screens.ProgressScreen
import com.example.elearning.ui.screens.DownloadsScreen
import com.example.elearning.ui.viewmodel.DownloadsViewModel
import com.example.elearning.ui.screens.ProfileScreen

@Composable
fun AppNavHost(deepLinks: DeepLinkViewModel) {
    val container = (LocalContext.current.applicationContext as ElearningApp).container
    val factory = remember { AuthViewModel.Factory(container.authRepository) }
    val auth: AuthViewModel = viewModel(factory = factory)
    val state by auth.uiState.collectAsStateWithLifecycle()
    if (state.isInitializing) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val nav = rememberNavController()
    val startDestination = rememberSaveable {
        if (state.user == null) Routes.Login else Routes.CourseList
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val isAuthRoute = route == Routes.Login || route == Routes.Register || route == Routes.ForgotPassword

    LaunchedEffect(entry) {
        if (isAuthRoute || route == Routes.Profile) auth.clearErrors()
    }
    LaunchedEffect(route, state.user, state.isLoading, state.authError) {
        if (isAuthRoute && state.user != null && !state.isLoading && state.authError == null) {
            nav.navigate(Routes.CourseList) { popUpTo(0) { inclusive = true } }
        } else if (route != null && !isAuthRoute && state.user == null) {
            nav.navigate(Routes.Login) { popUpTo(0) { inclusive = true } }
        }
    }

    val pendingId by deepLinks.pendingCourseId.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val unavailable = stringResource(R.string.course_unavailable)
    LaunchedEffect(pendingId, state.user?.uid, route) {
        val id = pendingId ?: return@LaunchedEffect
        if (route == null || isAuthRoute) return@LaunchedEffect
        val uid = state.user?.uid
        val exists = uid != null && container.courseRepository.observeCourse(id).first() != null
        if (deepLinks.pendingCourseId.value != id || auth.uiState.value.user?.uid != uid) return@LaunchedEffect
        val action = resolveDeepLink(id, uid != null, exists)
        if (action == DeepLinkAction.WaitForLogin || action == DeepLinkAction.None) return@LaunchedEffect
        nav.navigate(Routes.CourseList) {
            popUpTo(nav.graph.id)
            launchSingleTop = true
        }
        when (action) {
            is DeepLinkAction.OpenCourse -> nav.navigate(Routes.course(action.id)) { launchSingleTop = true }
            DeepLinkAction.ShowUnavailable -> scope.launch { snackbar.showSnackbar(unavailable) }
            else -> Unit
        }
        deepLinks.consume(id)
    }

    val online by container.networkMonitor.isOnline.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        AnimatedVisibility(visible = state.user != null && !isAuthRoute && !online) {
            OfflineBanner()
        }
        NavHost(nav, startDestination = startDestination, modifier = Modifier.weight(1f)) {
            composable(Routes.Login) { loginEntry ->
                LoginScreen(
                    uiState = state,
                    onLogin = auth::login,
                    onRegister = { nav.navigate(Routes.Register) { launchSingleTop = true } },
                    onForgotPassword = { email ->
                        loginEntry.savedStateHandle["resetEmail"] = email
                        nav.navigate(Routes.ForgotPassword) { launchSingleTop = true }
                    }
                )
            }
            composable(Routes.ForgotPassword) { resetEntry ->
                if (state.user != null) return@composable
                val model: ForgotPasswordViewModel = viewModel(factory = remember(resetEntry) {
                    val email = nav.previousBackStackEntry?.savedStateHandle?.get<String>("resetEmail").orEmpty()
                    ForgotPasswordViewModel.Factory(container.authRepository, email)
                })
                val back: () -> Unit = {
                    if (nav.currentBackStackEntry == resetEntry) {
                        if (nav.previousBackStackEntry != null) nav.popBackStack()
                        else nav.navigate(Routes.Login) {
                            popUpTo(Routes.ForgotPassword) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
                BackHandler(onBack = back)
                ForgotPasswordScreen(model.uiState.collectAsStateWithLifecycle().value,
                    model::setEmail, model::sendReset, back)
            }
            composable(Routes.Register) {
                RegisterScreen(
                    uiState = state,
                    onRegister = auth::register,
                    onLogin = { nav.popBackStack() }
                )
            }
            composable(Routes.CourseList) {
                if (state.user != null && pendingId == null && route == Routes.CourseList) {
                    NotificationPermissionPrompt()
                }
                val courses: CourseListViewModel = viewModel(factory = remember {
                    CourseListViewModel.Factory(container.courseRepository, container.catalogSyncer)
                })
                val listState by courses.uiState.collectAsStateWithLifecycle()
                CourseListScreen(
                    onRefresh = courses::refresh,
                    results = courses.refreshResults,
                    snackbar = snackbar,
                    uiState = listState,
                    onQueryChange = courses::setQuery,
                    onCategoryChange = courses::selectCategory,
                    onCourseClick = { nav.navigate(Routes.course(it)) },
                    onProgress = { nav.navigate(Routes.Progress) },
                    onProfile = { nav.navigate(Routes.Profile) }
                )
            }
            composable(Routes.CourseDetail, arguments = listOf(navArgument("courseId") { type = NavType.StringType })) { entry ->
                val userId = state.user?.uid ?: return@composable
                val courseId = requireNotNull(entry.arguments?.getString("courseId"))
                val detail: CourseDetailViewModel = viewModel(key = userId, factory = remember(courseId, userId) {
                    CourseDetailViewModel.Factory(courseId, userId, container.courseRepository,
                        container.materialRepository, container.quizRepository, container.materialDownloadRepository, container.networkMonitor)
                })
                val detailState by detail.uiState.collectAsStateWithLifecycle()
                CourseDetailScreen(
                    uiState = detailState,
                    isOnline = online,
                    saveErrors = detail.saveErrors,
                    downloadingCourse = detail.downloadingCourse.collectAsStateWithLifecycle().value,
                    batchResults = detail.batchResults, onDownloadCourse = detail::downloadCourse, onReload = detail::reload,
                    onBack = { if (nav.currentBackStackEntry == entry && nav.previousBackStackEntry != null) nav.popBackStack() },
                    onToggleCompleted = detail::toggleCompleted,
                    onMaterialClick = { nav.navigate(Routes.material(it)) },
                    onQuizClick = { nav.navigate(Routes.quiz(it)) }
                )
            }
            composable(Routes.Material, arguments = listOf(navArgument("materialId") { type = NavType.StringType })) { entry ->
                val userId = state.user?.uid ?: return@composable
                val materialId = requireNotNull(entry.arguments?.getString("materialId"))
                val model: MaterialViewModel = viewModel(key = userId, factory = remember(materialId, userId) {
                    MaterialViewModel.Factory(materialId, userId, container.materialRepository, container.materialDownloadRepository, container.networkMonitor)
                })
                val materialState by model.uiState.collectAsStateWithLifecycle()
                MaterialScreen(
                    uiState = materialState,
                    downloadState = model.downloadState.collectAsStateWithLifecycle().value,
                    downloadErrors = model.downloadErrors,
                    onStart = model::startDownload,
                    onCancel = model::cancelDownload,
                    onDelete = model::deleteDownload,
                    onRetry = model::retryDownload,
                    onReload = model::reload,
                    saveErrors = model.saveErrors,
                    onToggleCompleted = model::toggleCompleted,
                    onBack = { if (nav.currentBackStackEntry == entry && nav.previousBackStackEntry != null) nav.popBackStack() }
                )
            }
            composable(Routes.Quiz, arguments = listOf(navArgument("quizId") { type = NavType.StringType })) { entry ->
                val quizId = requireNotNull(entry.arguments?.getString("quizId"))
                val model: QuizViewModel = viewModel(viewModelStoreOwner = entry, factory = remember(quizId) {
                    QuizViewModel.Factory(quizId, container.quizRepository, container.quizResultRepository,
                        container.quizResultSyncer, container.applicationScope) { auth.uiState.value.user?.uid }
                })
                val quiz by model.uiState.collectAsStateWithLifecycle()
                var confirmExit by rememberSaveable { mutableStateOf(false) }
                val active = quiz.currentQuestion != null && quiz.outcome == null
                val leave: () -> Unit = { if (nav.currentBackStackEntry == entry) nav.navigateUp() }
                BackHandler(enabled = active) { confirmExit = true }
                QuizScreen(
                    state = quiz,
                    onBack = { if (active) confirmExit = true else leave() },
                    onAnswer = model::selectAnswer,
                    onPrevious = model::previous,
                    onNext = model::next,
                    onFinish = {
                        model.finish()
                        if (model.uiState.value.outcome != null && nav.currentBackStackEntry == entry) {
                            nav.navigate(Routes.quizResult(quizId))
                        }
                    }
                )
                if (confirmExit && active) {
                    QuitQuizDialog(onQuit = leave, onStay = { confirmExit = false })
                }
            }
            composable(Routes.QuizResult, arguments = listOf(navArgument("quizId") { type = NavType.StringType })) { entry ->
                val quizId = requireNotNull(entry.arguments?.getString("quizId"))
                val quizEntry = remember(entry) { nav.getBackStackEntry(Routes.quiz(quizId)) }
                val model: QuizViewModel = viewModel(viewModelStoreOwner = quizEntry, factory = remember(quizId) {
                    QuizViewModel.Factory(quizId, container.quizRepository, container.quizResultRepository,
                        container.quizResultSyncer, container.applicationScope) { auth.uiState.value.user?.uid }
                })
                val quiz by model.uiState.collectAsStateWithLifecycle()
                val outcome = quiz.outcome
                val returnToCourse: () -> Unit = {
                    if (nav.currentBackStackEntry == entry) {
                        nav.popBackStack(Routes.CourseDetail, inclusive = false)
                    }
                }
                BackHandler(onBack = returnToCourse)
                if (outcome == null) {
                    LaunchedEffect(entry) { returnToCourse() }
                } else {
                    QuizResultScreen(
                        outcome = outcome,
                        saveStatus = quiz.saveStatus,
                        onRetrySave = model::retrySave,
                        review = remember(quiz.questions, outcome) { buildReview(quiz.questions, outcome) },
                        onRetry = {
                            if (nav.currentBackStackEntry == entry && nav.popBackStack(Routes.quiz(quizId), false)) {
                                model.restart()
                            }
                        },
                        onReturnToCourse = returnToCourse
                    )
                }
            }
            composable(Routes.Progress) { entry ->
                val userId = state.user?.uid ?: return@composable
                key(userId) {
                    val model: ProgressViewModel = viewModel(key = userId, factory = remember(userId) {
                        ProgressViewModel.Factory(userId, container.courseRepository, container.materialRepository,
                            container.quizRepository, container.quizResultRepository)
                    })
                    val progress by model.uiState.collectAsStateWithLifecycle()
                    ProgressScreen(
                        state = progress,
                        onBack = { if (nav.currentBackStackEntry == entry) nav.popBackStack(Routes.CourseList, false) },
                        onCourseClick = { nav.navigate(Routes.course(it)) }
                    )
                }
            }
            composable(Routes.Downloads) { entry ->
                val model: DownloadsViewModel = viewModel(factory = container.downloadsFactory)
                var confirmation by rememberSaveable { mutableStateOf<String?>(null) }
                DownloadsScreen(model.uiState.collectAsStateWithLifecycle().value,
                    onBack = { if (nav.currentBackStackEntry == entry && nav.previousBackStackEntry != null) nav.popBackStack() },
                    onOpen = { id -> if (nav.currentBackStackEntry == entry) nav.navigate(Routes.material(id)) },
                    onWifiOnly = model::setWifiOnly, onReload = model::reload,
                    confirmation = confirmation, onConfirmRequest = { confirmation = it },
                    onDelete = { id ->
                        confirmation = null
                        if (id == null) model.deleteAll() else model.deleteOne(id)
                    }, errors = model.deleteErrors)
            }
            composable(Routes.Admin) { panel ->
                AdminDestination(container, state.user?.uid, nav, panel, editor = false)
            }
            composable(Routes.AdminCourse, arguments = listOf(navArgument("existing") {
                type = NavType.BoolType
                defaultValue = false
            })) { editor ->
                AdminDestination(container, state.user?.uid, nav, editor, editor = true)
            }
            composable(Routes.AdminQuiz, arguments = listOf(
                navArgument("courseId") { type = NavType.StringType },
                navArgument("existing") { type = NavType.BoolType; defaultValue = false }
            )) { entry -> AdminDestination(container, state.user?.uid, nav, entry, editor = true) }
            composable(Routes.Profile) {
                val user = state.user ?: return@composable
                var name by rememberSaveable(user.uid, user.name) { mutableStateOf(user.name) }
                val downloads: DownloadsViewModel = viewModel(factory = container.downloadsFactory)
                val flags = LocalContext.current.applicationInfo.flags
                val profile = viewModel<ProfileViewModel> {
                    ProfileViewModel(container.adminRepository, flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
                }
                ProfileScreen(
                    onAdmin = { nav.navigate(Routes.Admin) { launchSingleTop = true } },
                    profile = profile.uiState.collectAsStateWithLifecycle(ProfileUiState()).value,
                    downloads = downloads.uiState.collectAsStateWithLifecycle().value,
                    onDownloads = { nav.navigate(Routes.Downloads) { launchSingleTop = true } },
                    user = user,
                    name = name,
                    onNameChange = { name = it },
                    onSave = { auth.updateName(name) },
                    isLoading = state.isLoading,
                    nameError = state.validationErrors.firstOrNull(),
                    authError = state.authError,
                    onSignOut = {
                        deepLinks.onSignOut()
                        auth.signOut()
                    },
                    onBack = { nav.popBackStack() }
                )
            }
        }
    }
}
