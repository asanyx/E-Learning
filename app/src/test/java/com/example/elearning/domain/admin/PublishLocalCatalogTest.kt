package com.example.elearning.domain.admin

import com.example.elearning.domain.catalog.*
import org.junit.Assert.*
import org.junit.Test

class PublishLocalCatalogTest {
    private val course = RemoteCourse("c", "Kurs", "Opis", "Kategoria")
    private val material = RemoteMaterial("m", "c", "Lekcja", "TEXT", "Treść", 99)
    private val quiz = RemoteQuiz("z", "c", "Quiz", 75)
    private val question = RemoteQuestion("q", "z", "Pytanie", listOf("A", "B"), 1, 99)

    @Test fun publishesValidDocumentsInLocalOrder() {
        val plan = planPublishLocalCatalog(LocalCatalog(listOf(course, course.copy(id = "/")),
            listOf("m2", "m1").map { LocalMaterial(material.copy(id = it), true, "plik") },
            listOf(quiz), listOf(question, question.copy(id = "a"), question.copy(id = "b", quizId = "missing"))))
        assertEquals(PublishSummary(1, 2, 1, 2, 2), plan.summary)
        assertTrue(plan.ops.all { it.kind == WriteKind.Set })
        val ops = plan.ops.associateBy { it.id }
        assertEquals(mapOf("courseId" to "c", "title" to "Lekcja", "type" to "TEXT",
            "contentUrl" to "Treść", "order" to 1), ops.getValue("m2").fields)
        assertEquals(2, ops.getValue("m1").fields["order"])
        assertEquals(1, ops.getValue("q").fields["order"])
        assertEquals(2, ops.getValue("a").fields["order"])
    }

    @Test fun batchesReserveOneVersionWriteEvenForEmptyCatalog() {
        val empty = planPublishLocalCatalog(LocalCatalog())
        assertEquals(PublishSummary(0, 0, 0, 0, 0), empty.summary)
        assertTrue(empty.bumpVersion)
        assertEquals(listOf(0), empty.batches().map { it.size })
        val large = planPublishLocalCatalog(LocalCatalog((1..450).map { course.copy(id = "c$it") }))
        assertTrue(large.bumpVersion)
        assertEquals(listOf(399, 51), large.batches().map { it.size })
        assertEquals(large.ops, large.batches().flatten())
    }

    @Test fun decisionsForFirstSave() {
        assertEquals(SaveDecision.SAVE, decideSave(null, false, null))
        assertEquals(SaveDecision.SAVE, decideSave(false, false, null))
        assertEquals(SaveDecision.SAVE, decideSave(true, true, null))
        assertEquals(SaveDecision.ASK, decideSave(true, false, null))
        assertEquals(SaveDecision.CANCEL, decideSave(true, false, SaveChoice.CANCEL))
        assertEquals(SaveDecision.SAVE, decideSave(true, false, SaveChoice.SAVE))
        assertEquals(SaveDecision.PUBLISH_AND_SAVE, decideSave(true, false, SaveChoice.PUBLISH))
    }
}
