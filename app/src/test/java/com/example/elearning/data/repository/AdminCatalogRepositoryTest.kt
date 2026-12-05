package com.example.elearning.data.repository

import com.example.elearning.data.remote.*
import com.example.elearning.domain.admin.*
import com.example.elearning.domain.catalog.*
import com.example.elearning.domain.model.MaterialType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

internal class AdminFixture : AdminCatalogDataSource, CatalogSync, AdminRepository {
    override val isAdmin = MutableStateFlow(true)
    var online = true
    val plans = mutableListOf<CatalogWritePlan>()
    val cascades = mutableListOf<Triple<String, String, String>>()
    val forced = mutableListOf<Boolean>()
    var applied: AdminResult<Unit> = AdminResult.Success(Unit)
    var syncResult: CatalogSyncResult = CatalogSyncResult.UpToDate
    var local = LocalCatalog()
    var meta: Result<CatalogMeta?> = Result.success(CatalogMeta(1))
    val repo = AdminCatalogRepository(this, this, this, { listOf("a", "b") }, { online }, { local }, { meta })
    val course = CourseDraft(null, "Kurs", "", "Nauka")
    override suspend fun apply(plan: CatalogWritePlan): AdminResult<Unit> {
        plans.add(plan)
        return applied
    }
    override suspend fun deletionPlan(courseId: String): AdminResult<CatalogWritePlan> {
        return AdminResult.Success(readCourseDeletionPlan(courseId) { collection, field, id ->
            cascades.add(Triple(collection, field, id))
            when (collection) {
                "materials" -> listOf("m")
                "quizzes" -> listOf("z1", "z2")
                "questions" -> listOf("q-$id")
                else -> error("Nieznana kolekcja")
            }
        })
    }
    override suspend fun orders(courseId: String) = AdminResult.Success(mapOf("b" to 17))
    override suspend fun sync(force: Boolean): CatalogSyncResult {
        forced.add(force)
        return syncResult
    }
}

class AdminCatalogRepositoryTest {
    private val f = AdminFixture()

    @Test fun publishingOverwritesStableIdsAndRefreshesAfterEachCommit() = runTest {
        f.local = LocalCatalog(courses = listOf(RemoteCourse("c", "Kurs", "", "Nauka")))
        repeat(2) {
            val receipt = (f.repo.publishLocalCatalog() as AdminResult.Success).value
            assertEquals(PublishSummary(1, 0, 0, 0, 0), receipt.summary)
        }
        assertEquals(f.plans.first(), f.plans.last())
        assertEquals(WriteKind.Set, f.plans.first().ops.single().kind)
        assertEquals(listOf(true, true), f.forced)
    }

    @Test fun publicationErrorsDoNotStartSync() = runTest {
        f.isAdmin.value = false
        assertEquals(AdminResult.Failure(AdminError.NO_PERMISSION), f.repo.publishLocalCatalog())
        assertTrue(f.plans.isEmpty())
        f.isAdmin.value = true
        f.applied = AdminResult.Failure(AdminError.NETWORK)
        assertEquals(f.applied, f.repo.publishLocalCatalog())
        assertTrue(f.forced.isEmpty())
    }

    @Test fun missingMetaAndReadFailureAreDistinct() = runTest {
        assertEquals(false, f.repo.isRemoteCatalogEmpty())
        f.meta = Result.success(null)
        assertEquals(true, f.repo.isRemoteCatalogEmpty())
        f.meta = Result.failure(java.io.IOException())
        assertNull(f.repo.isRemoteCatalogEmpty())
    }

    @Test fun validationAndRoleAndOfflineBlockWrites() = runTest {
        assertTrue(f.repo.saveCourse(f.course.copy(title = "")) is AdminResult.Invalid)
        f.online = false
        assertEquals(AdminResult.Failure(AdminError.NETWORK), f.repo.saveCourse(f.course))
        f.isAdmin.value = false
        assertEquals(AdminResult.Failure(AdminError.NO_PERMISSION), f.repo.deleteCourse("c"))
        assertTrue(f.plans.isEmpty() && f.cascades.isEmpty() && f.forced.isEmpty())
    }

    @Test fun committedChangeForcesSyncEvenIfRefreshFails() = runTest {
        f.syncResult = CatalogSyncResult.Offline
        val success = f.repo.saveCourse(f.course) as AdminResult.Success
        assertEquals(f.plans.single().ops.single().id, success.value.id)
        assertTrue(success.value.syncPending)
        assertEquals(listOf(true), f.forced)
    }

    @Test fun dataSourceFailureReachesCaller() = runTest {
        for (error in AdminError.entries) {
            f.applied = AdminResult.Failure(error)
            assertEquals(f.applied, f.repo.deleteMaterial("m"))
        }
        assertTrue(f.forced.isEmpty())
    }

    @Test fun appendsAfterMaximumAndPreservesOrderWhenEditing() = runTest {
        val draft = MaterialDraft(null, "c", "M", MaterialType.TEXT, "Treść", null)
        f.repo.saveMaterial(draft)
        f.repo.saveMaterial(draft.copy(id = "b", order = 2))
        assertEquals(listOf(18, 17), f.plans.map { it.ops.single().fields["order"] })
    }

    @Test fun cascadeUsesChildrenBeforeDeletingParent() = runTest {
        f.repo.deleteCourse("abc")
        assertEquals(listOf(Triple("materials", "courseId", "abc"), Triple("quizzes", "courseId", "abc"),
            Triple("questions", "quizId", "z1"), Triple("questions", "quizId", "z2")), f.cascades)
        assertEquals(listOf("q-z1", "q-z2", "z1", "z2", "m", "abc"), f.plans.single().ops.map { it.id })
        assertEquals(listOf(true), f.forced)
    }
}
