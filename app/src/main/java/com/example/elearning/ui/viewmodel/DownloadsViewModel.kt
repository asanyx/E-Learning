package com.example.elearning.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.elearning.data.download.*
import com.example.elearning.data.repository.CourseRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

data class DownloadGroup(val courseId: String, val courseTitle: String, val files: List<InspectedFile>)
data class DownloadsUiState(
    val groups: List<DownloadGroup> = emptyList(), val totalBytes: Long = 0, val fileCount: Int = 0,
    val wifiOnly: Boolean = false, val isLoading: Boolean = true, val loadError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModel(
    files: () -> Flow<List<InspectedFile>>, courses: CourseRepository, private val downloads: MaterialDownloadRepository,
    private val settings: DownloadSettings, dispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {
    private val revision = MutableStateFlow(0)
    private val errors = Channel<Unit>(Channel.BUFFERED)
    val deleteErrors = errors.receiveAsFlow()
    val uiState = revision.flatMapLatest {
        flow {
            emit(DownloadsUiState())
            emitAll(combine(files(), courses.observeCourses(""), settings.wifiOnly) { rows, catalog, wifi ->
                val titles = catalog.associate { it.id to it.title }
                val groups = rows.groupBy { it.row.courseId }.map { (id, items) ->
                    DownloadGroup(id, titles[id] ?: id, items)
                }.sortedBy { it.courseTitle }
                DownloadsUiState(groups, rows.sumOf { it.bytes ?: 0L }, rows.size, wifi, isLoading = false)
            })
        }.catch { emit(DownloadsUiState(isLoading = false, loadError = true)) }
    }.flowOn(dispatcher).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DownloadsUiState())

    fun reload() = revision.update { it + 1 }
    fun setWifiOnly(value: Boolean) = settings.setWifiOnly(value)
    fun deleteOne(id: String) = delete(listOf(id))
    fun deleteAll() = delete(uiState.value.groups.flatMap { group -> group.files.map { it.row.id } })

    private fun delete(ids: List<String>) {
        viewModelScope.launch {
            var failed = false
            for (id in ids) {
                try {
                    downloads.delete(id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed = true
                }
            }
            if (failed) errors.send(Unit)
        }
    }

    class Factory(private val files: () -> Flow<List<InspectedFile>>, private val courses: CourseRepository,
        private val downloads: MaterialDownloadRepository, private val settings: DownloadSettings) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            modelClass.cast(DownloadsViewModel(files, courses, downloads, settings))!!
    }
}
