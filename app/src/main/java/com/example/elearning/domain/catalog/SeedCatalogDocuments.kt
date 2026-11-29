package com.example.elearning.domain.catalog

import com.example.elearning.data.local.SeedData

data class SeedDocument(val collection: String, val id: String, val fields: Map<String, Any>)

fun seedCatalogDocuments(): List<SeedDocument> = buildList {
    SeedData.courses.forEach {
        add(SeedDocument("courses", it.id, mapOf("title" to it.title, "category" to it.category,
            "description" to it.description)))
    }
    SeedData.materials.forEachIndexed { order, row ->
        add(SeedDocument("materials", row.id, mapOf("courseId" to row.courseId, "title" to row.title,
            "type" to row.type, "contentUrl" to row.contentUrl, "order" to order)))
    }
    SeedData.quizzes.forEach {
        add(SeedDocument("quizzes", it.id, mapOf("courseId" to it.courseId, "title" to it.title,
            "passThresholdPercent" to it.passThresholdPercent)))
    }
    SeedData.questions.forEachIndexed { order, row ->
        add(SeedDocument("questions", row.id, mapOf("quizId" to row.quizId, "text" to row.text,
            "options" to row.options, "correctIndex" to row.correctIndex, "order" to order)))
    }
}

fun nextCatalogVersion(previous: Long?): Long {
    require(previous == null || previous >= 0)
    return Math.addExact(previous ?: 0L, 1L)
}
