package com.example.elearning.domain.catalog

import com.example.elearning.domain.download.isSafeExternalUrl

object CatalogValidator {
    const val LIMIT = 500
    private val idPattern = Regex("[A-Za-z0-9_-]{1,64}")

    fun sanitize(snapshot: CatalogSnapshot): CatalogSnapshot {
        val rejected = snapshot.rejected.toMutableList()
        var overflow = snapshot.limitExceeded
        fun <T : CatalogDocument> validate(name: String, rows: List<T>, reason: (T) -> String?): List<T> {
            val seen = mutableSetOf<String>()
            if (rows.size > LIMIT) overflow = true
            return rows.filterIndexed { index, row ->
                val problem = when {
                    index >= LIMIT -> "Przekroczony limit"
                    !idPattern.matches(row.id) -> "Niepoprawny identyfikator"
                    !seen.add(row.id) -> "Powtórzony identyfikator"
                    else -> reason(row)
                }
                if (problem != null) rejected.add(Rejection(name, row.id, problem))
                problem == null
            }
        }
        val courses = validate("courses", snapshot.courses) {
            if (it.title.isBlank()) "Brak tytułu" else null
        }
        val courseIds = courses.map { it.id }.toSet()
        val materials = validate("materials", snapshot.materials) {
            when {
                it.courseId !in courseIds -> "Brak kursu"
                it.title.isBlank() || it.contentUrl.isBlank() -> "Brak tytułu lub treści"
                it.type !in setOf("TEXT", "PDF", "VIDEO") -> "Nieznany typ"
                it.type != "TEXT" && !isSafeExternalUrl(it.contentUrl) -> "Wymagany adres HTTPS"
                else -> null
            }
        }.sortedWith(compareBy({ it.order }, { it.id }))
        val quizzes = validate("quizzes", snapshot.quizzes) {
            when {
                it.courseId !in courseIds -> "Brak kursu"
                it.title.isBlank() || it.passThresholdPercent !in 0..100 -> "Niepoprawny tytuł lub próg"
                else -> null
            }
        }
        val quizIds = quizzes.map { it.id }.toSet()
        val questions = validate("questions", snapshot.questions) {
            when {
                it.quizId !in quizIds -> "Brak quizu"
                it.text.isBlank() -> "Brak treści pytania"
                it.options.size !in 2..8 || it.options.any(String::isBlank) -> "Niepoprawne odpowiedzi"
                it.correctIndex !in it.options.indices -> "Niepoprawny indeks odpowiedzi"
                else -> null
            }
        }.sortedWith(compareBy({ it.order }, { it.id }))
        return snapshot.copy(courses = courses, materials = materials, quizzes = quizzes,
            questions = questions, rejected = rejected, limitExceeded = overflow)
    }
}
