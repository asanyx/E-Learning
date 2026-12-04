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

    private val other = course.copy(id = "other")
    private val quiz = RemoteQuiz("q", course.id, "Quiz", 70)
    private val question = RemoteQuestion("p", quiz.id, "Co?", listOf("A", "B"), 0, 0)
    private val tree = local.copy(courses = listOf(course, other), quizzes = listOf(quiz), questions = listOf(question))

    private fun assertUnchanged(changes: Changes<*>) {
        assertTrue(changes.upserts.isEmpty())
        assertTrue(changes.deletes.isEmpty())
    }

    @Test fun invalidOrUnmappedCoursePreservesEntireLocalTree() {
        for (remote in listOf(
            CatalogSnapshot(2, courses = listOf(other, course.copy(title = ""))),
            CatalogSnapshot(2, courses = listOf(other), skippedIds = mapOf("courses" to setOf(course.id)))
        )) {
            // Nawet poprawne przeniesienie materiału do innego kursu musi poczekać.
            val diff = CatalogMerger.diff(tree, remote.copy(materials = listOf(pdf.copy(courseId = other.id))))
            assertTrue(diff.isSafeToApply)
            assertEquals(1, diff.rejectedCount)
            listOf(diff.courses, diff.materials, diff.quizzes, diff.questions).forEach(::assertUnchanged)
            assertTrue(diff.invalidatedDownloads.isEmpty())
        }
    }

    @Test fun invalidPdfPreservesDownloadedCopy() {
        val diff = CatalogMerger.diff(local, snapshot.copy(materials = listOf(pdf.copy(contentUrl = "http://example.org/a"))))
        assertTrue(diff.isSafeToApply)
        assertUnchanged(diff.materials)
        assertTrue(diff.invalidatedDownloads.isEmpty())
        assertTrue(diff.changedMaterials.isEmpty())
    }

    @Test fun orphanMaterialKeepsLocalParentUntilBothDocumentsAreAbsent() {
        val remote = CatalogSnapshot(2, courses = listOf(other), materials = listOf(pdf))
        val diff = CatalogMerger.diff(tree, remote)
        assertTrue(diff.isSafeToApply)
        assertEquals(1, diff.rejectedCount)
        assertUnchanged(diff.courses)
        assertUnchanged(diff.materials)
        assertEquals(listOf(quiz.id), diff.quizzes.deletes)
        assertEquals(listOf(question.id), diff.questions.deletes)

        val removed = CatalogMerger.diff(tree, remote.copy(materials = emptyList()))
        assertTrue(removed.isSafeToApply)
        assertEquals(listOf(course.id), removed.courses.deletes)
        assertEquals(listOf(pdf.id), removed.materials.deletes)
    }

    @Test fun unmappedQuestionProtectsBothLocalAncestorsFromCascade() {
        val remote = CatalogSnapshot(2, courses = listOf(other), skippedIds = mapOf("questions" to setOf(question.id)))
        val diff = CatalogMerger.diff(tree, remote)
        assertTrue(diff.isSafeToApply)
        listOf(diff.questions, diff.quizzes, diff.courses).forEach(::assertUnchanged)
        assertEquals(listOf(pdf.id), diff.materials.deletes)
    }

    @Test fun rejectsEmptyAndMajorityInvalidIncludingMappingFailures() {
        assertFalse(CatalogMerger.diff(local, CatalogSnapshot(2)).isSafeToApply)
        assertFalse(CatalogMerger.diff(LocalCatalog(), CatalogSnapshot(2)).isSafeToApply)
        val bad = Rejection("materials", "missing", "Brak pól")
        val half = CatalogSnapshot(2, listOf(course), rejected = listOf(bad))
        assertTrue(CatalogMerger.diff(local, half).isSafeToApply)
        assertFalse(CatalogMerger.diff(local, half.copy(skippedIds = mapOf("questions" to setOf("missing")))).isSafeToApply)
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
