package com.example.elearning.domain.notifications

data class NewMaterialNotification(val courseId: String, val title: String, val body: String)

internal const val MAX_TITLE_LENGTH = 100
internal const val MAX_BODY_LENGTH = 500

fun parseNewMaterialMessage(
    data: Map<String, String>,
    fallbackTitle: String?,
    fallbackBody: String?
): NewMaterialNotification? {
    val id = parseCourseDeepLink(data["courseId"]) ?: return null
    val title = data["title"].orEmpty().ifBlank { fallbackTitle.orEmpty() }.ifBlank { "Nowy materiał" }
    val body = data["body"].orEmpty().ifBlank { fallbackBody.orEmpty() }
        .ifBlank { "W Twoim kursie pojawiły się nowe materiały." }
    return NewMaterialNotification(id, truncate(title, MAX_TITLE_LENGTH), truncate(body, MAX_BODY_LENGTH))
}
