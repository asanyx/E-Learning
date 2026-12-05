package com.example.elearning.data.remote

import com.example.elearning.domain.admin.*
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.*
import java.io.IOException
import kotlinx.coroutines.CancellationException

enum class AdminError { NO_PERMISSION, NETWORK, UNKNOWN }

sealed interface AdminResult<out T> {
    data class Success<T>(val value: T) : AdminResult<T>
    data class Failure(val error: AdminError) : AdminResult<Nothing>
    data class Invalid(val errors: List<DraftError>) : AdminResult<Nothing>
}

interface AdminCatalogDataSource {
    suspend fun apply(plan: CatalogWritePlan): AdminResult<Unit>
    suspend fun deletionPlan(courseId: String): AdminResult<CatalogWritePlan>
    suspend fun questionIds(quizId: String): AdminResult<List<String>>
    suspend fun orders(courseId: String): AdminResult<Map<String, Int>>
}

class FirestoreAdminCatalogDataSource(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : AdminCatalogDataSource {
    private suspend fun <T> request(block: suspend () -> T): AdminResult<T> = try {
        AdminResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val error = when ((e as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> AdminError.NO_PERMISSION
            FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> AdminError.NETWORK
            else -> if (e is IOException || e is FirebaseNetworkException) AdminError.NETWORK else AdminError.UNKNOWN
        }
        AdminResult.Failure(error)
    }

    private suspend fun children(collection: String, field: String, id: String) =
        db.collection(collection).whereEqualTo(field, id).get(Source.SERVER).awaitValue().documents

    override suspend fun questionIds(quizId: String) = request { children("questions", "quizId", quizId).map { it.id } }

    override suspend fun orders(courseId: String) = request {
        children("materials", "courseId", courseId).associate { it.id to Math.toIntExact(requireNotNull(it.getLong("order"))) }
    }

    override suspend fun deletionPlan(courseId: String) = request {
        readCourseDeletionPlan(courseId) { collection, field, id ->
            children(collection, field, id).map { it.id }
        }
    }

    override suspend fun apply(plan: CatalogWritePlan) = request {
        for (ops in plan.batches()) {
            val batch = db.batch()
            for (op in ops) {
                val doc = db.collection(op.collection).document(op.id)
                when (op.kind) {
                    WriteKind.Set -> batch.set(doc, op.fields)
                    WriteKind.Delete -> batch.delete(doc)
                }
            }
            if (plan.bumpVersion) batch.set(db.document("catalog/meta"),
                mapOf("version" to FieldValue.increment(1)), SetOptions.merge())
            batch.commit().awaitValue()
        }
    }
}

internal suspend fun readCourseDeletionPlan(courseId: String,
    childIds: suspend (collection: String, field: String, id: String) -> List<String>): CatalogWritePlan {
    val materials = childIds("materials", "courseId", courseId)
    val quizzes = childIds("quizzes", "courseId", courseId)
    val questions = quizzes.flatMap { childIds("questions", "quizId", it) }
    return planCourseDelete(courseId, materials, quizzes, questions)
}
