package com.example.elearning.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.elearning.data.remote.AdminResult
import com.example.elearning.data.repository.*
import com.example.elearning.domain.admin.*
import com.example.elearning.domain.model.Course
import com.example.elearning.domain.model.Material
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AdminCatalogState(
    val loading: Boolean = true, val loadError: Boolean = false,
    val courses: List<Course> = emptyList(), val materials: List<Material> = emptyList()
)

enum class AdminAction { COURSE_SAVE, COURSE_DELETE, MATERIAL_SAVE, MATERIAL_DELETE }
data class AdminCompletion(val action: AdminAction, val result: AdminResult<AdminReceipt>)

class AdminCatalogViewModel(
    initialId: String?, courses: CourseRepository, materials: MaterialRepository, uid: String,
    private val repository: AdminCatalogRepository, private val applicationScope: CoroutineScope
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
        combine(courses.observeCourses(""), rows) { list, children ->
            AdminCatalogState(loading = false, courses = list, materials = children.sortedBy { it.id })
        }.onStart { emit(AdminCatalogState()) }
            .catch { emit(AdminCatalogState(loading = false, loadError = true)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdminCatalogState())

    fun reload() { reloads.value++ }
    fun consume() { completion.value = null }

    private fun submit(action: AdminAction, operation: suspend () -> AdminResult<AdminReceipt>) {
        if (completion.value != null || !busy.compareAndSet(false, true)) return
        applicationScope.launch {
            try {
                val result = operation()
                if (action == AdminAction.COURSE_SAVE && result is AdminResult.Success) selected.value = result.value.id
                completion.value = AdminCompletion(action, result)
            } finally {
                busy.value = false
            }
        }
    }

    fun saveCourse(draft: CourseDraft) = submit(AdminAction.COURSE_SAVE) { repository.saveCourse(draft) }
    fun saveMaterial(draft: MaterialDraft) = submit(AdminAction.MATERIAL_SAVE) { repository.saveMaterial(draft) }
    fun deleteCourse(id: String) = submit(AdminAction.COURSE_DELETE) { repository.deleteCourse(id) }
    fun deleteMaterial(id: String) = submit(AdminAction.MATERIAL_DELETE) { repository.deleteMaterial(id) }
}
