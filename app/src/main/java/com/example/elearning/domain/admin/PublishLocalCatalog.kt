package com.example.elearning.domain.admin

import com.example.elearning.domain.catalog.*

data class PublishSummary(val courses: Int, val materials: Int, val quizzes: Int, val questions: Int, val rejected: Int)

fun planPublishLocalCatalog(local: LocalCatalog): CatalogWritePlan {
    val materialPositions = mutableMapOf<String, Int>()
    val questionPositions = mutableMapOf<String, Int>()
    val rows = CatalogValidator.sanitize(CatalogSnapshot(
        version = 0, courses = local.courses, quizzes = local.quizzes,
        materials = local.materials.map { (row) ->
            row.copy(order = materialPositions.merge(row.courseId, 1, Int::plus)!!)
        },
        questions = local.questions.map { row ->
            row.copy(order = questionPositions.merge(row.quizId, 1, Int::plus)!!)
        }
    ))
    val ops = buildList {
        rows.courses.forEach { add(WriteOp(WriteKind.Set, "courses", it.id, mapOf(
            "title" to it.title, "description" to it.description, "category" to it.category))) }
        rows.materials.forEach { add(WriteOp(WriteKind.Set, "materials", it.id, mapOf(
            "courseId" to it.courseId, "title" to it.title, "type" to it.type, "contentUrl" to it.contentUrl, "order" to it.order))) }
        rows.quizzes.forEach { add(WriteOp(WriteKind.Set, "quizzes", it.id, mapOf(
            "courseId" to it.courseId, "title" to it.title, "passThresholdPercent" to it.passThresholdPercent))) }
        rows.questions.forEach { add(WriteOp(WriteKind.Set, "questions", it.id, mapOf(
            "quizId" to it.quizId, "text" to it.text, "options" to it.options, "correctIndex" to it.correctIndex, "order" to it.order))) }
    }
    return CatalogWritePlan(ops, summary = PublishSummary(rows.courses.size, rows.materials.size,
        rows.quizzes.size, rows.questions.size, rows.rejected.size))
}

enum class SaveChoice { PUBLISH, SAVE, CANCEL }
enum class SaveDecision { ASK, PUBLISH_AND_SAVE, SAVE, CANCEL }

fun decideSave(remoteEmpty: Boolean?, localEmpty: Boolean, choice: SaveChoice?): SaveDecision =
    if (remoteEmpty != true || localEmpty) SaveDecision.SAVE else when (choice) {
        null -> SaveDecision.ASK
        SaveChoice.PUBLISH -> SaveDecision.PUBLISH_AND_SAVE
        SaveChoice.SAVE -> SaveDecision.SAVE
        SaveChoice.CANCEL -> SaveDecision.CANCEL
    }
