package com.example.elearning.domain.admin

import org.junit.Assert.*
import org.junit.Test

class QuizDraftsTest {
    private val quiz = QuizDraft(null, "c", " Quiz ", 50)
    private val q = QuestionDraft(null, " A? ", listOf(" tak ", " nie "), 1)

    @Test fun quizLimits() {
        for (size in listOf(0, 1, 100, 101)) assertEquals(size !in 1..100,
            DraftError.QUESTIONS in AdminDraftValidator.validateQuiz(quiz, List(size) { q }))
        for (length in listOf(0, 1, 120, 121)) assertEquals(length !in 1..120,
            DraftError.TITLE in AdminDraftValidator.validateQuiz(quiz.copy(title = "a".repeat(length)), listOf(q)))
        for (threshold in listOf(-1, 0, 100, 101)) assertEquals(threshold !in 0..100,
            DraftError.THRESHOLD in AdminDraftValidator.validateQuiz(quiz.copy(passThresholdPercent = threshold), listOf(q)))
    }

    @Test fun questionLimits() {
        fun errors(question: QuestionDraft) = AdminDraftValidator.validateQuiz(quiz, listOf(question))
        for (length in listOf(0, 1, 500, 501))
            assertEquals(length !in 1..500, DraftError.TEXT in errors(q.copy(text = " " + "a".repeat(length))))
        for (length in listOf(0, 1, 200, 201))
            assertEquals(length !in 1..200, DraftError.OPTION_TEXT in errors(q.copy(options = listOf(" " + "a".repeat(length), "b"))))
        for (size in listOf(1, 2, 6, 7))
            assertEquals(size !in 2..6, DraftError.OPTIONS in errors(q.copy(options = List(size) { "a" })))
        for (index in -1..2)
            assertEquals(index !in 0..1, DraftError.CORRECT_INDEX in errors(q.copy(correctIndex = index)))
    }

    @Test fun saveUpdatesAddsAndDeletesInOneBatch() {
        val plan = planQuizSave(quiz, listOf(q.copy(id = "keep"), q), listOf("keep", "remove"))
        assertTrue(plan.bumpVersion)
        val parent = plan.ops.single { it.collection == "quizzes" }
        assertEquals(WriteKind.Set, parent.kind)
        assertEquals(mapOf("courseId" to "c", "title" to "Quiz", "passThresholdPercent" to 50), parent.fields)
        val children = plan.ops.filter { it.collection == "questions" && it.kind == WriteKind.Set }
        assertEquals(2, children.size)
        assertEquals("keep", children.first().id)
        assertTrue(children.last().id.startsWith("q_"))
        children.forEachIndexed { index, op ->
            assertEquals(mapOf("quizId" to parent.id, "text" to "A?", "correctIndex" to 1,
                "options" to listOf("tak", "nie"), "order" to index + 1), op.fields)
        }
        assertEquals(listOf(WriteOp(WriteKind.Delete, "questions", "remove")), plan.ops.filter { it.kind == WriteKind.Delete })
        assertEquals(101, planQuizSave(quiz, List(100) { q }, emptyList()).batches().single().size)
    }

    @Test fun deletesQuizAndItsQuestions() {
        val plan = planQuizDelete("z", listOf("a", "b"))
        assertEquals(listOf(WriteOp(WriteKind.Delete, "questions", "a"), WriteOp(WriteKind.Delete, "questions", "b"),
            WriteOp(WriteKind.Delete, "quizzes", "z")), plan.ops)
        assertTrue(plan.bumpVersion)
    }
}
