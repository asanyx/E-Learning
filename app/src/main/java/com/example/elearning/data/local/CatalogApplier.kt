package com.example.elearning.data.local

import androidx.room.withTransaction
import com.example.elearning.data.download.MaterialDownloader
import com.example.elearning.data.local.entity.*
import com.example.elearning.domain.catalog.*
import kotlinx.coroutines.flow.first

data class ApplySummary(val added: Int, val changed: Int, val deleted: Int)

interface LocalCatalogStore {
    suspend fun readLocal(): LocalCatalog
    suspend fun apply(diff: CatalogDiff): ApplySummary
}

class CatalogApplier internal constructor(
    private val db: AppDatabase,
    private val cleanup: suspend () -> Unit
) : LocalCatalogStore {
    constructor(db: AppDatabase, downloader: MaterialDownloader) : this(db, { downloader.cleanupOrphans() })

    override suspend fun readLocal(): LocalCatalog = db.withTransaction {
        LocalCatalog(
            db.courseDao().observeAll().first().map { RemoteCourse(it.id, it.title, it.description, it.category) },
            db.materialDao().observeAll().first().map {
                LocalMaterial(RemoteMaterial(it.id, it.courseId, it.title, it.type, it.contentUrl, 0),
                    it.isDownloaded, it.localPath)
            },
            db.quizDao().observeAll().first().map { RemoteQuiz(it.id, it.courseId, it.title, it.passThresholdPercent) },
            db.quizDao().allQuestions().map { RemoteQuestion(it.id, it.quizId, it.text, it.options, it.correctIndex, 0) }
        )
    }

    override suspend fun apply(diff: CatalogDiff): ApplySummary {
        require(diff.isSafeToApply) { "Niepełny lub uszkodzony katalog" }
        val summary = db.withTransaction {
            db.courseDao().insertAll(diff.courses.upserts.map { CourseEntity(it.id, it.title, it.description, it.category) })
            db.quizDao().insertQuizzes(diff.quizzes.upserts.map { QuizEntity(it.id, it.courseId, it.title, it.passThresholdPercent) })
            db.materialDao().insertAll(diff.materials.upserts.map { MaterialEntity(it.id, it.courseId, it.title, it.type, it.contentUrl) })
            db.quizDao().insertQuestions(diff.questions.upserts.map { QuestionEntity(it.id, it.quizId, it.text, it.options, it.correctIndex) })

            val deleted = diff.questions.deletes.chunked(500).sumOf { db.quizDao().deleteQuestions(it) } +
                diff.materials.deletes.chunked(500).sumOf { db.materialDao().deleteMaterials(it) } +
                diff.quizzes.deletes.chunked(500).sumOf { db.quizDao().deleteQuizzes(it) } +
                diff.courses.deletes.chunked(500).sumOf { db.courseDao().deleteCourses(it) }
            val groups = listOf(diff.courses, diff.materials, diff.quizzes, diff.questions)
            ApplySummary(groups.sumOf { it.added }, groups.sumOf { it.upserts.size - it.added }, deleted)
        }
        // Downloader pobiera aktualne ścieżki z Room pod blokadą plików.
        cleanup()
        return summary
    }
}
