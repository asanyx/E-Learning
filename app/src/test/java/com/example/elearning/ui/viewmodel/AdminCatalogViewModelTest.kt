package com.example.elearning.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.elearning.domain.admin.SaveChoice
import com.example.elearning.domain.catalog.LocalCatalog
import com.example.elearning.domain.catalog.RemoteCourse
import com.example.elearning.data.remote.AdminError
import com.example.elearning.data.remote.AdminResult
import com.example.elearning.data.repository.AdminFixture
import com.example.elearning.data.repository.CourseRepository
import com.example.elearning.domain.model.Course
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminCatalogViewModelTest {
    private val f = AdminFixture()
    private lateinit var model: AdminCatalogViewModel
    @Before fun setup() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun cleanup() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(courses: CourseRepository = FakeCourseRepository()) {
        model = AdminCatalogViewModel(null, courses, FakeMaterialRepository(), "user", f.repo, backgroundScope, FakeQuizRepository())
    }

    @Test fun doubleTapStartsOneApplicationScopedWrite() = runTest {
        open()
        model.saveCourse(f.course)
        model.saveCourse(f.course)
        assertTrue(model.saving.value)
        model.viewModelScope.cancel()
        runCurrent()
        assertFalse(model.saving.value)
        assertEquals(f.plans.single().ops.single().id, model.courseId.value)
        assertEquals(listOf(true), f.forced)
    }

    @Test fun firstSaveWaitsForOneChoiceAndWritesOnce() = runTest {
        open()
        f.meta = Result.success(null)
        f.local = LocalCatalog(courses = listOf(RemoteCourse("c", "Kurs", "", "Nauka")))
        model.saveCourse(f.course)
        runCurrent()
        val cancelled = requireNotNull(model.warning.value)
        cancelled.complete(SaveChoice.CANCEL)
        runCurrent()
        assertTrue(f.plans.isEmpty())
        assertFalse(model.saving.value)

        model.saveCourse(f.course)
        runCurrent()
        val confirmed = requireNotNull(model.warning.value)
        assertTrue(confirmed.complete(SaveChoice.PUBLISH))
        assertFalse(confirmed.complete(SaveChoice.SAVE))
        model.saveCourse(f.course)
        runCurrent()
        assertEquals(2, f.plans.size)
        assertEquals("c", f.plans.first().ops.single().id)
        assertEquals(model.courseId.value, f.plans.last().ops.single().id)
        assertEquals(listOf(true, true), f.forced)
    }

    @Test fun reportsWriteErrorsAndRejectsNonAdmin() = runTest {
        open()
        f.applied = AdminResult.Failure(AdminError.NETWORK)
        model.saveCourse(f.course)
        runCurrent()
        assertEquals(f.applied, model.finished.value?.result)
        model.consume()
        f.isAdmin.value = false
        model.saveCourse(f.course)
        runCurrent()
        assertEquals(AdminResult.Failure(AdminError.NO_PERMISSION), model.finished.value?.result)
        assertEquals(1, f.plans.size)
    }

    @Test fun reloadCollectsAfterReadFailure() = runTest {
        var fail = true
        val courses = FakeCourseRepository()
        open(object : CourseRepository by courses {
            override fun observeCourses(query: String): Flow<List<Course>> = flow {
                check(!fail)
                emit(courses.courses)
            }
        })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect() }
        runCurrent()
        assertTrue(model.state.value.loadError)
        fail = false
        model.reload()
        runCurrent()
        assertEquals(courses.courses, model.state.value.courses)
        assertFalse(model.state.value.loadError)
    }
}
