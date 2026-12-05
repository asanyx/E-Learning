package com.example.elearning.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.elearning.data.remote.AdminResult
import com.example.elearning.data.repository.*
import com.example.elearning.domain.admin.*
import com.example.elearning.domain.model.Course
import com.example.elearning.domain.model.Material
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import com.example.elearning.data.remote.AdminError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AdminCatalogState(
    val loading: Boolean = true, val loadError: Boolean = false,
    val courses: List<Course> = emptyList(), val materials: List<Material> = emptyList(),
    val quizzes: List<AdminQuizRow> = emptyList()
)

enum class AdminAction { PUBLISH, COURSE_SAVE, COURSE_DELETE, MATERIAL_SAVE, MATERIAL_DELETE, QUIZ_DELETE }
data class AdminCompletion(val action: AdminAction, val result: AdminResult<AdminReceipt>)

class AdminCatalogViewModel(
    initialId: String?, courses: CourseRepository, materials: MaterialRepository, uid: String,
    private val repository: AdminCatalogRepository, private val applicationScope: CoroutineScope, quizzes: QuizRepository
) : ViewModel() {
    private val selected = MutableStateFlow(initialId)
    val courseId = selected.asStateFlow()
    private val reloads = MutableStateFlow(0)
    private val busy = MutableStateFlow(false)
    val saving = busy.asStateFlow()
    private val completion = MutableStateFlow<AdminCompletion?>(null)
    val finished = completion.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val state = combine(selected, reloads) { id, _ -> id }.flatMapLatest { id ->
        val rows = if (id == null) flowOf(emptyList()) else materials.observeMaterials(id, uid)
        val quizRows = if (id == null) flowOf(emptyList()) else quizzes.observeAdminQuizzes(id)
        combine(courses.observeCourses(""), rows, quizRows) { list, children, quizList ->
            AdminCatalogState(loading = false, courses = list, materials = children.sortedBy { it.id }, quizzes = quizList)
        }.onStart { emit(AdminCatalogState()) }
            .catch { emit(AdminCatalogState(loading = false, loadError = true)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdminCatalogState())

    fun reload() { reloads.value++ }
    fun consume() { completion.value = null }

    private val prompt = MutableStateFlow<CompletableDeferred<SaveChoice>?>(null)
    val warning = prompt.asStateFlow()

    fun publish() = submit(AdminAction.PUBLISH) { repository.publishLocalCatalog() }

    private fun submit(action: AdminAction, operation: suspend () -> AdminResult<AdminReceipt>) {
        if (completion.value != null || !busy.compareAndSet(false, true)) return
        applicationScope.launch {
            try {
                var publication: AdminReceipt? = null
                if (action == AdminAction.COURSE_SAVE || action == AdminAction.MATERIAL_SAVE) {
                    val empty = repository.isRemoteCatalogEmpty()
                    val localEmpty = empty != true || repository.isLocalCatalogEmpty()
                    if (decideSave(empty, localEmpty, null) == SaveDecision.ASK) {
                        val answer = CompletableDeferred<SaveChoice>(viewModelScope.coroutineContext[Job])
                        prompt.value = answer
                        val decision = try { decideSave(empty, localEmpty, answer.await()) }
                            finally { prompt.value = null }
                        if (decision == SaveDecision.CANCEL) return@launch
                        if (decision == SaveDecision.PUBLISH_AND_SAVE) {
                            when (val published = repository.publishLocalCatalog()) {
                                is AdminResult.Success -> publication = published.value
                                else -> {
                                    completion.value = AdminCompletion(action, published)
                                    return@launch
                                }
                            }
                        }
                    }
                }
                val saved = operation()
                val result = if (publication != null && saved is AdminResult.Success)
                    AdminResult.Success(saved.value.copy(summary = publication.summary,
                        syncPending = publication.syncPending || saved.value.syncPending)) else saved
                if (action == AdminAction.COURSE_SAVE && result is AdminResult.Success) selected.value = result.value.id
                completion.value = AdminCompletion(action, result)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                completion.value = AdminCompletion(action, AdminResult.Failure(AdminError.UNKNOWN))
            } finally {
                busy.value = false
            }
        }
    }

    fun saveCourse(draft: CourseDraft) = submit(AdminAction.COURSE_SAVE) { repository.saveCourse(draft) }
    fun saveMaterial(draft: MaterialDraft) = submit(AdminAction.MATERIAL_SAVE) { repository.saveMaterial(draft) }
    fun deleteCourse(id: String) = submit(AdminAction.COURSE_DELETE) { repository.deleteCourse(id) }
    fun deleteQuiz(id: String) = submit(AdminAction.QUIZ_DELETE) { repository.deleteQuiz(id) }
    fun deleteMaterial(id: String) = submit(AdminAction.MATERIAL_DELETE) { repository.deleteMaterial(id) }
}
