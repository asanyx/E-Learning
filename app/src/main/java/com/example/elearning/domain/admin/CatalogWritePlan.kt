package com.example.elearning.domain.admin

enum class WriteKind { Set, Delete }
data class WriteOp(val kind: WriteKind, val collection: String, val id: String, val fields: Map<String, Any> = emptyMap())
data class CatalogWritePlan(val ops: List<WriteOp>, val bumpVersion: Boolean = true, val summary: PublishSummary? = null)

fun planCourseSave(draft: CourseDraft) = CatalogWritePlan(listOf(
    WriteOp(WriteKind.Set, "courses", draft.id ?: generateId("c_"), mapOf(
        "title" to draft.title.trim(), "description" to draft.description, "category" to draft.category.trim()))
))

fun planMaterialSave(draft: MaterialDraft) = CatalogWritePlan(listOf(
    WriteOp(WriteKind.Set, "materials", draft.id ?: generateId("m_"), mapOf(
        "courseId" to draft.courseId, "title" to draft.title.trim(), "type" to draft.type.name,
        "contentUrl" to draft.contentUrl, "order" to requireNotNull(draft.order)))
))

fun planMaterialDelete(id: String) = CatalogWritePlan(listOf(WriteOp(WriteKind.Delete, "materials", id)))

fun planCourseDelete(courseId: String, childMaterialIds: List<String>, childQuizIds: List<String>,
    childQuestionIds: List<String>) = CatalogWritePlan(buildList {
    childQuestionIds.forEach { add(WriteOp(WriteKind.Delete, "questions", it)) }
    childQuizIds.forEach { add(WriteOp(WriteKind.Delete, "quizzes", it)) }
    childMaterialIds.forEach { add(WriteOp(WriteKind.Delete, "materials", it)) }
    add(WriteOp(WriteKind.Delete, "courses", courseId))
})

fun chunkOps(ops: List<WriteOp>, size: Int = 400) = ops.chunked(size)

fun CatalogWritePlan.batches(): List<List<WriteOp>> =
    chunkOps(ops, if (bumpVersion) 399 else 400).ifEmpty {
        if (bumpVersion) listOf(emptyList()) else emptyList()
    }

fun planQuizSave(quiz: QuizDraft, questions: List<QuestionDraft>, existingQuestionIds: List<String>): CatalogWritePlan {
    val quizId = quiz.id ?: generateId("z_")
    val kept = questions.mapNotNull { it.id }.toSet()
    return CatalogWritePlan(buildList {
        questions.forEachIndexed { index, question ->
            add(WriteOp(WriteKind.Set, "questions", question.id ?: generateId("q_"), mapOf(
                "quizId" to quizId, "text" to question.text.trim(), "options" to question.options.map(String::trim),
                "correctIndex" to question.correctIndex, "order" to index + 1)))
        }
        existingQuestionIds.filterNot(kept::contains).forEach { add(WriteOp(WriteKind.Delete, "questions", it)) }
        add(WriteOp(WriteKind.Set, "quizzes", quizId, mapOf("courseId" to quiz.courseId,
            "title" to quiz.title.trim(), "passThresholdPercent" to quiz.passThresholdPercent)))
    })
}

fun planQuizDelete(quizId: String, questionIds: List<String>) = CatalogWritePlan(buildList {
    questionIds.forEach { add(WriteOp(WriteKind.Delete, "questions", it)) }
    add(WriteOp(WriteKind.Delete, "quizzes", quizId))
})
