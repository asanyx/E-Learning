package com.example.elearning.domain.catalog

import org.junit.Assert.*
import org.junit.Test

class CatalogMergerTest {
    private val course = RemoteCourse("c", "Kurs", "", "")
    private val pdf = RemoteMaterial("a", "c", "Lekcja", "PDF", "https://example.org/a", 1)
    private val local = LocalCatalog(listOf(course), listOf(LocalMaterial(pdf, true, "/a")))
    private val snapshot = CatalogSnapshot(1, listOf(course), listOf(pdf))

    @Test fun identicalSnapshotIsEmpty() {
        val diff = CatalogMerger.diff(local, snapshot)
        assertTrue(diff.isSafeToApply)
        for (group in listOf(diff.materials, diff.courses, diff.quizzes, diff.questions)) {
            assertTrue(group.upserts.isEmpty() && group.deletes.isEmpty())
        }
    }

    @Test fun changesAndDownloadInvalidation() {
        val renamed = pdf.copy(title = "Nowy tytuł")
        val added = pdf.copy(id = "b")
        val diff = CatalogMerger.diff(local, snapshot.copy(materials = listOf(renamed, added)))
        assertEquals(listOf(renamed), diff.changedMaterials)
        assertEquals(listOf(NewMaterial("b", "c", course.title, "Lekcja")), diff.newMaterials)
        assertTrue(diff.invalidatedDownloads.isEmpty())
        for (changed in listOf(pdf.copy(contentUrl = "https://example.org/b"), pdf.copy(type = "VIDEO"))) {
            assertEquals(listOf("a"), CatalogMerger.diff(local, snapshot.copy(materials = listOf(changed))).invalidatedDownloads)
        }
        assertEquals(listOf("a"), CatalogMerger.diff(local, snapshot.copy(materials = emptyList())).materials.deletes)
    }

    @Test fun rejectsEmptyAndMajorityInvalidIncludingMappingFailures() {
        assertFalse(CatalogMerger.diff(local, CatalogSnapshot(2)).isSafeToApply)
        val bad = Rejection("materials", "missing", "Brak pól")
        val half = CatalogSnapshot(2, listOf(course), rejected = listOf(bad))
        assertTrue(CatalogMerger.diff(local, half).isSafeToApply)
        assertFalse(CatalogMerger.diff(local, half.copy(rejected = listOf(bad, bad))).isSafeToApply)
    }

    @Test fun orderedByPositionThenId() {
        val quiz = RemoteQuiz("q", "c", "Quiz", 70)
        val materials = listOf(pdf, pdf.copy(id = "b", order = 0), pdf.copy(id = "c", order = 0)).reversed()
        val questions = materials.map { RemoteQuestion(it.id, "q", "Co?", listOf("A", "B"), 0, it.order) }
        val diff = CatalogMerger.diff(LocalCatalog(), snapshot.copy(materials = materials, questions = questions, quizzes = listOf(quiz)))
        assertEquals(listOf("b", "c", "a"), diff.materials.upserts.map { it.id })
        assertEquals(listOf("b", "c", "a"), diff.questions.upserts.map { it.id })
    }
}
