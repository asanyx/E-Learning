package com.example.elearning.domain.catalog

import org.junit.Assert.*
import org.junit.Test

class CatalogValidatorTest {
    private val course = RemoteCourse("c", "Kurs", "", "")
    private val quiz = RemoteQuiz("q", "c", "Quiz", 60)
    private val material = RemoteMaterial("m", "c", "PDF", "PDF", "https://example.org/file", 0)
    private val question = RemoteQuestion("p", "q", "Co?", listOf("A", "B"), 1, 0)

    @Test fun rejectsInvalidFieldsAndOrphans() {
        val input = CatalogSnapshot(1, listOf(course, course.copy(id = "../c"), course.copy(id = "x".repeat(65))),
            listOf(material, material.copy(id = "x", type = "EXE"), material.copy(id = "h", contentUrl = "http://x"),
                material.copy(id = "o", courseId = "missing")),
            listOf(quiz, quiz.copy(id = "bad", passThresholdPercent = 101), quiz.copy(id = "orphan", courseId = "missing")),
            listOf(question, question.copy(id = "index", correctIndex = 2), question.copy(id = "options", options = listOf("A")),
                question.copy(id = "orphan", quizId = "bad")), skippedIds = mapOf("questions" to setOf("skipped")))
        val clean = CatalogValidator.sanitize(input)
        assertEquals(listOf(course), clean.courses)
        assertEquals(listOf(material), clean.materials)
        assertEquals(listOf(quiz), clean.quizzes)
        assertEquals(listOf(question), clean.questions)
        assertEquals(mapOf(
            "courses" to setOf("../c", "x".repeat(65)),
            "materials" to setOf("x", "h", "o"),
            "quizzes" to setOf("bad", "orphan"),
            "questions" to setOf("index", "options", "orphan")
        ), clean.rejectedIds)
        assertEquals(input.skippedIds, clean.skippedIds)
        assertEquals(10, clean.rejected.size)
        assertTrue(clean.rejected.all { it.reason.isNotBlank() })
    }

    @Test fun excessiveCollectionIsNeverAuthoritative() {
        val input = CatalogSnapshot(1, courses = (0..500).map { course.copy(id = "c$it") })
        val clean = CatalogValidator.sanitize(input)
        assertEquals(500, clean.courses.size)
        assertTrue(clean.limitExceeded)
        assertFalse(CatalogMerger.diff(LocalCatalog(), clean).isSafeToApply)
    }
}
