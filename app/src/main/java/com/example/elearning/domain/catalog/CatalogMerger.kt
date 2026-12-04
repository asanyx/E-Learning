package com.example.elearning.domain.catalog

data class Changes<T>(val upserts: List<T>, val deletes: List<String>, val added: Int)
data class NewMaterial(val id: String, val courseId: String, val courseTitle: String, val title: String)
data class CatalogDiff(
    val courses: Changes<RemoteCourse>, val materials: Changes<RemoteMaterial>,
    val quizzes: Changes<RemoteQuiz>, val questions: Changes<RemoteQuestion>,
    val newMaterials: List<NewMaterial>, val changedMaterials: List<RemoteMaterial>,
    val invalidatedDownloads: List<String>, val isSafeToApply: Boolean, val rejectedCount: Int
)

object CatalogMerger {
    private fun <T : CatalogDocument> changes(
        local: List<T>, remote: List<T>, protectedIds: Set<String>, same: (T, T) -> Boolean
    ): Changes<T> {
        val before = local.associateBy { it.id }
        val present = protectedIds + remote.map { it.id }
        val upserts = remote.filter { it.id !in protectedIds && before[it.id]?.let { old -> same(old, it) } != true }
        return Changes(upserts, before.keys.filter { it !in present }, upserts.count { it.id !in before })
    }

    fun diff(local: LocalCatalog, remote: CatalogSnapshot): CatalogDiff {
        val clean = CatalogValidator.sanitize(remote)
        fun invalidIds(collection: String) =
            clean.rejectedIds[collection].orEmpty() + clean.skippedIds[collection].orEmpty()

        val invalidCourses = invalidIds("courses")
        val protectedMaterials = invalidIds("materials") +
            local.materials.filter { it.document.courseId in invalidCourses }.map { it.document.id }
        val protectedQuizzes = invalidIds("quizzes") +
            local.quizzes.filter { it.courseId in invalidCourses }.map { it.id }
        val protectedQuestions = invalidIds("questions") +
            local.questions.filter { it.quizId in protectedQuizzes }.map { it.id } +
            clean.questions.filter { it.quizId in protectedQuizzes }.map { it.id }

        // Sierota zachowuje lokalną wersję. Wstrzymujemy usunięcie jej lokalnych
        // przodków, bo klucze obce Room usunęłyby ją kaskadowo.
        val keepQuizzes = local.questions.filter { it.id in protectedQuestions }.map { it.quizId }.toSet()
        val courses = changes(local.courses, clean.courses, invalidCourses) { a, b -> a == b }
        val quizzes = changes(local.quizzes, clean.quizzes, protectedQuizzes) { a, b -> a == b }
        val retainedQuizzes = protectedQuizzes + quizzes.deletes.intersect(keepQuizzes)
        val keepCourses = local.quizzes.filter { it.id in retainedQuizzes }.map { it.courseId } +
            local.materials.filter { it.document.id in protectedMaterials }.map { it.document.courseId }

        // Room v1 nie przechowuje order. Kolejność list wejściowych pochodzi z walidatora.
        val materials = changes(local.materials.map { it.document }, clean.materials, protectedMaterials) { a, b ->
            a.copy(order = b.order) == b
        }
        val questions = changes(local.questions, clean.questions, protectedQuestions) { a, b -> a.copy(order = b.order) == b }
        val localMaterials = local.materials.associateBy { it.document.id }
        val (changed, added) = materials.upserts.partition { it.id in localMaterials }
        val invalidated = changed.filter { row ->
            val old = localMaterials.getValue(row.id)
            old.isDownloaded && (row.contentUrl != old.document.contentUrl || row.type != old.document.type)
        }
        val titles = clean.courses.associate { it.id to it.title }
        val accepted = clean.courses.size + clean.materials.size + clean.quizzes.size + clean.questions.size
        val rejectedCount = clean.rejected.size + clean.skippedIds.values.sumOf { it.size }
        return CatalogDiff(courses.copy(deletes = courses.deletes - keepCourses.toSet()), materials,
            quizzes.copy(deletes = quizzes.deletes - keepQuizzes), questions,
            added.map { NewMaterial(it.id, it.courseId, titles.getValue(it.courseId), it.title) }, changed, invalidated.map { it.id },
            !clean.limitExceeded && clean.version >= 0 && rejectedCount <= accepted && clean.courses.isNotEmpty(),
            rejectedCount)
    }
}
