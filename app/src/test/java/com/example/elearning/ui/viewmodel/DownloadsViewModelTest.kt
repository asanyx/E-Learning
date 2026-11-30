package com.example.elearning.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.elearning.data.download.*
import com.example.elearning.data.local.dao.DownloadedRow
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeMaterialDownloadRepository()
    private val settings = object : DownloadSettings {
        override val wifiOnly = MutableStateFlow(false)
        override fun setWifiOnly(value: Boolean) { wifiOnly.value = value }
    }
    private val first = DownloadedRow("a", "1", "Skrypt", "PDF", "/a")
    private val second = first.copy(id = "b", courseId = "2")
    private val rows = listOf(InspectedFile(first, 5), InspectedFile(second, 12))
    private lateinit var model: DownloadsViewModel

    @Before fun setup() = Dispatchers.setMain(dispatcher)
    @After fun cleanup() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(files: () -> Flow<List<InspectedFile>> = { flowOf(rows) }) {
        model = DownloadsViewModel(files, FakeCourseRepository(), repository, settings, dispatcher)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }
        runCurrent()
    }

    @Test fun groupsSumsAndDeletes() = runTest {
        open()
        val state = model.uiState.value
        assertEquals(setOf("Android", "Kotlin"), state.groups.map { it.courseTitle }.toSet())
        assertEquals(17L, state.totalBytes)
        assertEquals(2, state.fileCount)
        model.deleteOne("a")
        model.deleteAll()
        runCurrent()
        assertEquals(listOf("delete:a", "delete:b", "delete:a"), repository.calls)
    }

    @Test fun preferenceSurvivesReopeningAndDeleteErrorIsAnEvent() = runTest {
        open()
        model.setWifiOnly(true)
        model.viewModelScope.cancel()
        open()
        assertTrue(model.uiState.value.wifiOnly)
        repository.fail = true
        model.deleteAll()
        assertEquals(Unit, model.deleteErrors.first())
    }

    @Test fun canReloadAfterReadFailure() = runTest {
        var fail = true
        open { flow { check(!fail); emit(rows) } }
        assertTrue(model.uiState.value.loadError)
        fail = false
        model.reload()
        runCurrent()
        assertEquals(2, model.uiState.value.fileCount)
    }
}
