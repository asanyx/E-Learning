package com.example.elearning.domain.catalog

import com.example.elearning.data.local.SeedData
import com.example.elearning.data.remote.CatalogDocumentMapper
import org.junit.Assert.*
import org.junit.Test

class SeedCatalogDocumentsTest {
    @Test fun everySeedRowMapsToValidCatalogDocument() {
        val docs = seedCatalogDocuments().groupBy { it.collection }
        val courses = docs.getValue("courses").map { CatalogDocumentMapper.course(it.id, it.fields) }
        val materials = docs.getValue("materials").map { CatalogDocumentMapper.material(it.id, it.fields) }
        val quizzes = docs.getValue("quizzes").map { CatalogDocumentMapper.quiz(it.id, it.fields) }
        val questions = docs.getValue("questions").map { CatalogDocumentMapper.question(it.id, it.fields) }
        assertEquals(SeedData.courses.map { it.id }, courses.map { it.id })
        assertEquals(SeedData.materials.map { it.id }, materials.map { it.id })
        assertEquals(SeedData.quizzes.map { it.id }, quizzes.map { it.id })
        assertEquals(SeedData.questions.map { it.id }, questions.map { it.id })
        assertEquals(materials.indices.toList(), materials.map { it.order })
        assertEquals(questions.indices.toList(), questions.map { it.order })
        val snapshot = CatalogSnapshot(1, courses, materials, quizzes, questions)
        assertEquals(snapshot, CatalogValidator.sanitize(snapshot))
    }

    @Test fun versionsStartAtOneAndIncrease() {
        assertEquals(1L, nextCatalogVersion(null))
        assertEquals(8L, nextCatalogVersion(7))
        assertThrows(ArithmeticException::class.java) { nextCatalogVersion(Long.MAX_VALUE) }
    }
}
