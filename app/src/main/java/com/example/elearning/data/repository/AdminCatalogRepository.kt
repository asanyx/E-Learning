package com.example.elearning.data.repository

import com.example.elearning.data.remote.AdminCatalogDataSource
import com.example.elearning.data.remote.AdminError
import com.example.elearning.data.remote.AdminResult
import com.example.elearning.domain.admin.*
import com.example.elearning.domain.catalog.CatalogValidator.idPattern
import com.example.elearning.domain.catalog.LocalCatalog
import com.example.elearning.data.remote.CatalogMeta
import kotlinx.coroutines.CancellationException

data class AdminReceipt(val id: String, val syncPending: Boolean, val summary: PublishSummary? = null)

class AdminCatalogRepository(
    private val admin: AdminRepository,
    private val remote: AdminCatalogDataSource,
    private val syncer: CatalogSync,
    private val localMaterialIds: suspend (String) -> List<String>,
    private val online: suspend () -> Boolean,
    private val readLocal: suspend () -> LocalCatalog,
    private val fetchMeta: suspend () -> Result<CatalogMeta?>
) {
    private suspend fun write(errors: List<DraftError>, makePlan: suspend () -> AdminResult<CatalogWritePlan>): AdminResult<AdminReceipt> {
        if (!admin.isAdmin.value) return AdminResult.Failure(AdminError.NO_PERMISSION)
        if (errors.isNotEmpty()) return AdminResult.Invalid(errors)
        try {
            if (!online()) return AdminResult.Failure(AdminError.NETWORK)
            val plan = when (val result = makePlan()) {
                is AdminResult.Success -> result.value
                is AdminResult.Invalid -> return result
                is AdminResult.Failure -> return result
            }
            if (!admin.isAdmin.value) return AdminResult.Failure(AdminError.NO_PERMISSION)
            when (val result = remote.apply(plan)) {
                is AdminResult.Failure -> return result
                is AdminResult.Invalid -> return result
                is AdminResult.Success -> Unit
            }
            val pending = try {
                when (syncer.sync(force = true)) {
                    is CatalogSyncResult.Updated, CatalogSyncResult.UpToDate -> false
                    else -> true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                true
            }
            return AdminResult.Success(AdminReceipt(plan.ops.lastOrNull()?.id.orEmpty(), pending, plan.summary))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return AdminResult.Failure(AdminError.UNKNOWN)
        }
    }

    suspend fun isRemoteCatalogEmpty(): Boolean? = if (!admin.isAdmin.value) null else fetchMeta().fold({ it == null }, { null })

    suspend fun isLocalCatalogEmpty(): Boolean = readLocal().run {
        courses.isEmpty() && materials.isEmpty() && quizzes.isEmpty() && questions.isEmpty()
    }

    suspend fun publishLocalCatalog() = write(emptyList()) {
        AdminResult.Success(planPublishLocalCatalog(readLocal()))
    }

    suspend fun saveCourse(draft: CourseDraft) = write(AdminDraftValidator.validateCourse(draft)) {
        AdminResult.Success(planCourseSave(draft))
    }

    suspend fun saveMaterial(draft: MaterialDraft) = write(AdminDraftValidator.validateMaterial(draft)) {
        when (val orders = remote.orders(draft.courseId)) {
            is AdminResult.Failure -> orders
            is AdminResult.Invalid -> orders
            is AdminResult.Success -> {
                // Room v1 zna tylko lokalną pozycję według ID. Uzgadniamy ją ze zdalnym order.
                val order = if (draft.id == null) {
                    val local = localMaterialIds(draft.courseId).sorted().mapIndexed { index, id ->
                        orders.value[id] ?: index + 1
                    }
                    Math.addExact((local + orders.value.values).maxOrNull() ?: 0, 1)
                } else orders.value[draft.id] ?: requireNotNull(draft.order)
                AdminResult.Success(planMaterialSave(draft.copy(order = order)))
            }
        }
    }

    private suspend fun quizPlan(quizId: String?, plan: (List<String>) -> CatalogWritePlan): AdminResult<CatalogWritePlan> {
        if (quizId == null) return AdminResult.Success(plan(emptyList()))
        return when (val ids = remote.questionIds(quizId)) {
            is AdminResult.Success -> AdminResult.Success(plan(ids.value))
            is AdminResult.Failure -> ids
            is AdminResult.Invalid -> ids
        }
    }

    suspend fun saveQuiz(quiz: QuizDraft, questions: List<QuestionDraft>) =
        write(AdminDraftValidator.validateQuiz(quiz, questions)) {
            quizPlan(quiz.id) { planQuizSave(quiz, questions, it) }
        }

    suspend fun deleteQuiz(quizId: String) = write(idErrors(quizId)) {
        quizPlan(quizId) { planQuizDelete(quizId, it) }
    }

    private fun idErrors(id: String) = if (idPattern.matches(id)) emptyList() else listOf(DraftError.ID)

    suspend fun deleteCourse(id: String) = write(idErrors(id)) { remote.deletionPlan(id) }
    suspend fun deleteMaterial(id: String) = write(idErrors(id)) { AdminResult.Success(planMaterialDelete(id)) }
}
