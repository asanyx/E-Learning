package com.example.elearning.domain.catalog

data class Changes<T>(val upserts: List<T>, val deletes: List<String>, val added: Int)
data class NewMaterial(val id: String, val courseId: String, val courseTitle: String, val title: String)
data class CatalogDiff(
    val courses: Changes<RemoteCourse>, val materials: Changes<RemoteMaterial>,
    val quizzes: Changes<RemoteQuiz>, val questions: Changes<RemoteQuestion>,
    val newMaterials: List<NewMaterial>, val changedMaterials: List<RemoteMaterial>,
    val invalidatedDownloads: List<String>, val isSafeToApply: Boolean
)

object CatalogMerger {
    private fun <T : CatalogDocument> changes(local: List<T>, remote: List<T>, same: (T, T) -> Boolean): Changes<T> {
        val before = local.associateBy { it.id }
        val after = remote.map { it.id }.toSet()
        return Changes(remote.filter { row -> before[row.id]?.let { same(it, row) } != true },
            before.keys.filter { it !in after }, after.count { it !in before })
    }

    fun diff(local: LocalCatalog, remote: CatalogSnapshot): CatalogDiff {
        val clean = CatalogValidator.sanitize(remote)
        val accepted = clean.courses.size + clean.materials.size + clean.quizzes.size + clean.questions.size
        val localMaterials = local.materials.associateBy { it.document.id }
        // Room v1 nie przechowuje order. Kolejność list wejściowych pochodzi z walidatora.
        val materials = changes(local.materials.map { it.document }, clean.materials) { a, b -> a.copy(order = b.order) == b }
        val (changed, added) = materials.upserts.partition { it.id in localMaterials }
        val invalidated = changed.filter { row ->
            val old = localMaterials.getValue(row.id)
            old.isDownloaded && (row.contentUrl != old.document.contentUrl || row.type != old.document.type)
        }
        val titles = clean.courses.associate { it.id to it.title }
        return CatalogDiff(changes(local.courses, clean.courses) { a, b -> a == b }, materials,
            changes(local.quizzes, clean.quizzes) { a, b -> a == b },
            changes(local.questions, clean.questions) { a, b -> a.copy(order = b.order) == b },
            added.map { NewMaterial(it.id, it.courseId, titles.getValue(it.courseId), it.title) }, changed, invalidated.map { it.id },
            !clean.limitExceeded && clean.version >= 0 && clean.rejected.size <= accepted &&
                (clean.courses.isNotEmpty() || local == LocalCatalog()))
    }
}
