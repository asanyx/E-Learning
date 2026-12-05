package com.example.elearning.domain.admin

import com.example.elearning.domain.catalog.CatalogValidator.idPattern
import com.example.elearning.domain.download.isSafeExternalUrl
import com.example.elearning.domain.model.MaterialType
import java.security.SecureRandom

data class CourseDraft(val id: String?, val title: String, val description: String, val category: String)
data class MaterialDraft(val id: String?, val courseId: String, val title: String, val type: MaterialType,
    val contentUrl: String, val order: Int?)

enum class DraftError { ID, COURSE_ID, TITLE, DESCRIPTION, CATEGORY, TYPE, TEXT, URL }

object AdminDraftValidator {
    fun validateCourse(draft: CourseDraft) = buildList {
        if (draft.id != null && !idPattern.matches(draft.id)) add(DraftError.ID)
        if (draft.title.trim().length !in 1..120) add(DraftError.TITLE)
        if (draft.description.length > 2000) add(DraftError.DESCRIPTION)
        if (draft.category.trim().length !in 1..40) add(DraftError.CATEGORY)
    }

    fun validateMaterial(draft: MaterialDraft) = buildList {
        if (draft.id != null && !idPattern.matches(draft.id)) add(DraftError.ID)
        if (!idPattern.matches(draft.courseId)) add(DraftError.COURSE_ID)
        if (draft.title.trim().length !in 1..120) add(DraftError.TITLE)
        validateType(draft.type.name)?.let { add(it) }
        val content = draft.contentUrl
        when (draft.type) {
            MaterialType.TEXT -> if (content.isBlank() || content.length > 20000) add(DraftError.TEXT)
            MaterialType.PDF, MaterialType.VIDEO ->
                if (content.length > 2000 || !isSafeExternalUrl(content)) add(DraftError.URL)
        }
    }

    fun validateType(raw: String) = when (raw) {
        "TEXT", "PDF", "VIDEO" -> null
        else -> DraftError.TYPE
    }
}

private val random = SecureRandom()
private const val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

fun generateId(prefix: String): String {
    require(prefix.length <= 54 && (prefix.isEmpty() || idPattern.matches(prefix)))
    return buildString {
        append(prefix)
        repeat(10) { append(alphabet[random.nextInt(alphabet.length)]) }
    }
}
