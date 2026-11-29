package com.example.elearning.data.local

import com.example.elearning.data.local.entity.MaterialEntity
import com.example.elearning.domain.catalog.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CatalogApplierTest : InMemoryDatabaseTest() {
    private val applier by lazy { CatalogApplier(db) {} }
    private val course = RemoteCourse("c", "Kurs", "", "")
    private val material = RemoteMaterial("m", "c", "Lekcja", "PDF", "https://example.org/a", 0)
    private val snapshot = CatalogSnapshot(1, listOf(course), listOf(material))

    private suspend fun apply(snapshot: CatalogSnapshot) =
        applier.apply(CatalogMerger.diff(applier.readLocal(), snapshot))

    @Test fun titlePreservesDownloadAndUrlClearsIt() = runTest {
        apply(snapshot)
        db.materialDao().markDownloaded("m", "/download")
        val rename = snapshot.copy(materials = listOf(material.copy(title = "PDF")))
        assertEquals(ApplySummary(0, 1, 0), apply(rename))
        assertEquals("/download", db.materialDao().observeById("m").first()?.localPath)
        apply(snapshot.copy(materials = listOf(material.copy(contentUrl = "https://example.org/b"))))
        val row = db.materialDao().observeById("m").first()!!
        assertFalse(row.isDownloaded)
        assertNull(row.localPath)
    }

    @Test fun deleteCourseCascades() = runTest {
        val quiz = RemoteQuiz("q", "c", "Quiz", 60)
        val question = RemoteQuestion("p", "q", "Co?", listOf("A", "B"), 0, 0)
        apply(snapshot.copy(quizzes = listOf(quiz), questions = listOf(question)))
        db.courseDao().deleteCourses(listOf("c"))
        assertEquals(LocalCatalog(), applier.readLocal())
    }

    @Test fun deletesMoreThanOneBatch() = runTest {
        apply(snapshot)
        db.materialDao().insertAll((1..1100).map { MaterialEntity("m$it", "c", "Tekst", "TEXT", "Lekcja") })
        assertEquals(ApplySummary(0, 0, 1100), apply(snapshot))
        assertEquals(listOf("m"), applier.readLocal().materials.map { it.document.id })
    }
}
