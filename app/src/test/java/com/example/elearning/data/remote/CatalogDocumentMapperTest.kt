package com.example.elearning.data.remote

import org.junit.Assert.*
import org.junit.Test

class CatalogDocumentMapperTest {
    private val fields = mapOf("quizId" to "q", "text" to "Co?", "options" to listOf("A", "B"),
        "correctIndex" to 0L, "order" to 2L)

    @Test fun readsFirestoreIntegersAndPreservesOptions() {
        val mapped = CatalogDocumentMapper.question("p", fields)
        assertEquals(2, mapped.order)
        assertEquals(listOf("A", "B"), mapped.options)
    }

    @Test fun rejectsLossyOrMissingFields() {
        for (bad in listOf(fields - "order", fields + ("extra" to true), fields + ("order" to Long.MAX_VALUE),
            fields + ("order" to 1.0), fields + ("options" to listOf("A", 1)))) {
            assertThrows(IllegalArgumentException::class.java) { CatalogDocumentMapper.question("p", bad) }
        }
    }
}
