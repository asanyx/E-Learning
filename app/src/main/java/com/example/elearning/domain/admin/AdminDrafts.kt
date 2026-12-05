package com.example.elearning.domain.admin

import com.example.elearning.domain.catalog.CatalogValidator.idPattern
import com.example.elearning.domain.download.isSafeExternalUrl
import com.example.elearning.domain.model.MaterialType
import java.security.SecureRandom

data class CourseDraft(val id: String?, val title: String, val description: String, val category: String)
data class MaterialDraft(val id: String?, val courseId: String, val title: String, val type: MaterialType,
    val contentUrl: String, val order: Int?)

data class QuizDraft(val id: String?, val courseId: String, val title: String, val passThresholdPercent: Int)
data class QuestionDraft(val id: String?, val text: String, val options: List<String>, val correctIndex: Int)

enum class DraftError { ID, COURSE_ID, TITLE, DESCRIPTION, CATEGORY, TYPE, TEXT, URL, THRESHOLD, QUESTIONS, OPTIONS, OPTION_TEXT, CORRECT_INDEX }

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

    fun validateQuiz(quiz: QuizDraft, questions: List<QuestionDraft>) = buildList {
        if (quiz.id != null && !idPattern.matches(quiz.id)) add(DraftError.ID)
        if (!idPattern.matches(quiz.courseId)) add(DraftError.COURSE_ID)
        if (quiz.title.trim().length !in 1..120) add(DraftError.TITLE)
        if (quiz.passThresholdPercent !in 0..100) add(DraftError.THRESHOLD)
        if (questions.size !in 1..100) add(DraftError.QUESTIONS)
        val ids = questions.mapNotNull { it.id }
        if (ids.distinct().size != ids.size) add(DraftError.ID)
        questions.forEach { addAll(validateQuestion(it)) }
    }

    fun validateQuestion(question: QuestionDraft) = buildList {
        if (question.id != null && !idPattern.matches(question.id)) add(DraftError.ID)
        if (question.text.trim().length !in 1..500) add(DraftError.TEXT)
        if (question.options.size !in 2..6) add(DraftError.OPTIONS)
        if (question.options.any { !validOption(it) }) add(DraftError.OPTION_TEXT)
        if (question.correctIndex !in question.options.indices) add(DraftError.CORRECT_INDEX)
    }

    fun validOption(option: String) = option.trim().length in 1..200

    fun validateType(raw: String) = when (raw) {
        "TEXT", "PDF", "VIDEO" -> null
        else -> DraftError.TYPE
    }
}

internal class SortableIdGenerator(private val clock: () -> Long) {
    private companion object {
        const val TIME_WIDTH = 13
        const val SUFFIX_WIDTH = 4
        const val SUFFIX_RANGE = 36 * 36 * 36 * 36
    }
    private val random = SecureRandom()
    private var timestamp = -1L
    private var suffix = 0

    @Synchronized
    fun next(prefix: String): String {
        require(prefix.length <= 64 - TIME_WIDTH - SUFFIX_WIDTH && (prefix.isEmpty() || idPattern.matches(prefix)))
        val now = clock().coerceAtLeast(0L)
        if (now > timestamp || suffix == SUFFIX_RANGE - 1) {
            timestamp = if (now > timestamp) now else Math.incrementExact(timestamp)
            suffix = random.nextInt(SUFFIX_RANGE)
        } else {
            // Losowy krok zachowuje kolejność również przy cofnięciu zegara.
            suffix += 1 + random.nextInt(minOf(16, SUFFIX_RANGE - 1 - suffix))
        }
        return prefix + timestamp.toString(36).padStart(TIME_WIDTH, '0') + suffix.toString(36).padStart(SUFFIX_WIDTH, '0')
    }
}

private val ids = SortableIdGenerator(System::currentTimeMillis)
fun generateId(prefix: String) = ids.next(prefix)
