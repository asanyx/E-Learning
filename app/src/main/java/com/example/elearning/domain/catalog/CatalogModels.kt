package com.example.elearning.domain.catalog

interface CatalogDocument { val id: String }

data class RemoteCourse(override val id: String, val title: String, val description: String, val category: String) : CatalogDocument
data class RemoteMaterial(override val id: String, val courseId: String, val title: String, val type: String,
    val contentUrl: String, val order: Int) : CatalogDocument
data class RemoteQuiz(override val id: String, val courseId: String, val title: String, val passThresholdPercent: Int) : CatalogDocument
data class RemoteQuestion(override val id: String, val quizId: String, val text: String, val options: List<String>,
    val correctIndex: Int, val order: Int) : CatalogDocument

data class Rejection(val collection: String, val id: String, val reason: String)
data class CatalogSnapshot(
    val version: Long,
    val courses: List<RemoteCourse> = emptyList(),
    val materials: List<RemoteMaterial> = emptyList(),
    val quizzes: List<RemoteQuiz> = emptyList(),
    val questions: List<RemoteQuestion> = emptyList(),
    val rejected: List<Rejection> = emptyList(),
    val limitExceeded: Boolean = false,
    val skippedIds: Map<String, Set<String>> = emptyMap()
) {
    val rejectedIds = rejected.groupBy { it.collection }
        .mapValues { (_, rows) -> rows.map { it.id }.toSet() }
}

data class LocalMaterial(val document: RemoteMaterial, val isDownloaded: Boolean, val localPath: String?)
data class LocalCatalog(
    val courses: List<RemoteCourse> = emptyList(),
    val materials: List<LocalMaterial> = emptyList(),
    val quizzes: List<RemoteQuiz> = emptyList(),
    val questions: List<RemoteQuestion> = emptyList()
)
