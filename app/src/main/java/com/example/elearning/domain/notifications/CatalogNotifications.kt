package com.example.elearning.domain.notifications

import com.example.elearning.domain.catalog.NewMaterial

data class NotificationSpec(val courseId: String, val title: String, val body: String)

fun buildNewMaterialNotifications(
    newMaterials: List<NewMaterial>,
    isFirstSync: Boolean,
    maxNotifications: Int = 5
): List<NotificationSpec> {
    if (isFirstSync || maxNotifications <= 0) return emptyList()
    val courses = newMaterials.groupBy { it.courseId }.toSortedMap().entries.toList()
    val individualCount = if (courses.size > maxNotifications) maxNotifications - 1 else courses.size
    return buildList {
        for ((id, materials) in courses.take(individualCount)) {
            val title = "Nowe materiały w kursie ${materials.first().courseTitle}"
            val body = materials.singleOrNull()?.title ?: "Nowe materiały: ${materials.size}"
            add(NotificationSpec(id, truncate(title, MAX_TITLE_LENGTH), truncate(body, MAX_BODY_LENGTH)))
        }
        val remaining = courses.drop(individualCount)
        if (remaining.isNotEmpty()) {
            add(NotificationSpec(remaining.first().key, "Nowe materiały w kilku kursach",
                "Nowe materiały: ${remaining.sumOf { it.value.size }}"))
        }
    }
}
