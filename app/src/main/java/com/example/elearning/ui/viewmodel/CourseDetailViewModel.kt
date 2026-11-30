package com.example.elearning.ui.viewmodel

import com.example.elearning.data.download.MaterialDownloadRepository
import com.example.elearning.data.network.NetworkMonitor
import com.example.elearning.domain.download.selectDownloadable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.elearning.data.repository.CourseRepository
import com.example.elearning.data.repository.MaterialRepository
import com.example.elearning.data.repository.QuizRepository
import com.example.elearning.domain.model.Course
import com.example.elearning.domain.model.Material
import com.example.elearning.domain.model.Quiz
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CourseDetailUiState(
    val course: Course? = null,
    val materials: List<Material> = emptyList(),
    val quizzes: List<Quiz> = emptyList(),
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val loadError: Boolean = false
)

data class DownloadBatchResult(val count: Int, val offline: Boolean, val failed: Boolean)

@OptIn(ExperimentalCoroutinesApi::class)
class CourseDetailViewModel(
    courseId: String,
    private val userId: String,
    courses: CourseRepository,
    private val materialRepository: MaterialRepository,
    quizzes: QuizRepository,
    private val downloads: MaterialDownloadRepository,
    private val network: NetworkMonitor,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {
    private val materials = materialRepository.observeMaterials(courseId, userId)
    private val errors = Channel<Unit>(Channel.BUFFERED)
    val saveErrors = errors.receiveAsFlow()
    private val completionLock = Mutex()
    private val revision = MutableStateFlow(0)
    private val busy = MutableStateFlow(false)
    val downloadingCourse = busy.asStateFlow()
    private val batch = Channel<DownloadBatchResult>(Channel.BUFFERED)
    val batchResults = batch.receiveAsFlow()

    val uiState = revision.flatMapLatest {
        combine(courses.observeCourse(courseId), materials, quizzes.observeQuizzes(courseId)) { course, rows, tests ->
            CourseDetailUiState(course, rows, tests, rows.count { it.isCompleted }, rows.size,
                isLoading = false, notFound = course == null)
        }.onStart { emit(CourseDetailUiState()) }
            .catch { emit(CourseDetailUiState(isLoading = false, loadError = true)) }
    }.flowOn(dispatcher).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CourseDetailUiState())

    fun reload() = revision.update { it + 1 }

    fun downloadCourse() {
        if (!busy.compareAndSet(false, true)) return
        viewModelScope.launch(dispatcher) {
            var count = 0
            try {
                val candidates = selectDownloadable(materials.first(), emptyMap())
                val states = candidates.associate { it.id to downloads.observeState(it.id).first() }
                for (material in selectDownloadable(candidates, states)) {
                    downloads.enqueue(material.id)
                    count++
                }
                batch.send(DownloadBatchResult(count, !network.onlineNow(), failed = false))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                batch.send(DownloadBatchResult(count, offline = false, failed = true))
            } finally {
                busy.value = false
            }
        }
    }

    fun toggleCompleted(materialId: String) {
        viewModelScope.launch {
            try {
                completionLock.withLock {
                    val material = materials.first().find { it.id == materialId } ?: return@withLock
                    materialRepository.setCompleted(userId, materialId, !material.isCompleted)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errors.send(Unit)
            }
        }
    }

    class Factory(
        private val courseId: String,
        private val userId: String,
        private val courses: CourseRepository,
        private val materials: MaterialRepository,
        private val quizzes: QuizRepository,
        private val downloads: MaterialDownloadRepository,
        private val network: NetworkMonitor
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(CourseDetailViewModel::class.java))
            return modelClass.cast(CourseDetailViewModel(courseId, userId, courses, materials, quizzes, downloads, network))!!
        }
    }
}
