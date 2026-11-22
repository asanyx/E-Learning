package com.example.elearning.domain.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NewMaterialNotificationTest {
    private val course = mapOf("courseId" to "kotlin")

    @Test fun prefersDataAndFallsBackPerField() {
        val data = course + mapOf("title" to "Tytuł", "body" to "Treść")
        assertEquals(NewMaterialNotification("kotlin", "Tytuł", "Treść"),
            parseNewMaterialMessage(data, "Inny", "Inna"))
        assertEquals(NewMaterialNotification("kotlin", "Inny", "Treść"),
            parseNewMaterialMessage(data - "title", "Inny", "Inna"))
        assertEquals(NewMaterialNotification("kotlin", "Tytuł", "Inna"),
            parseNewMaterialMessage(data + ("body" to " "), "Inny", "Inna"))
    }

    @Test fun suppliesPolishDefaultsForMissingOrBlankText() {
        val expected = NewMaterialNotification("kotlin", "Nowy materiał", "W Twoim kursie pojawiły się nowe materiały.")
        assertEquals(expected, parseNewMaterialMessage(course, null, null))
        assertEquals(expected, parseNewMaterialMessage(course + mapOf("title" to "", "body" to " "), " ", ""))
    }

    @Test fun requiresValidCourseId() {
        assertNull(parseNewMaterialMessage(emptyMap(), "T", "B"))
        for (id in listOf("", " ", "../x")) {
            assertNull(parseNewMaterialMessage(mapOf("courseId" to id), "T", "B"))
        }
    }

    @Test fun limitsBothDataAndFallbackText() {
        val long = "x".repeat(900)
        val expected = NewMaterialNotification("kotlin", long.take(100), long.take(500))
        assertEquals(expected, parseNewMaterialMessage(course, long, long))
        assertEquals(expected, parseNewMaterialMessage(course + mapOf("title" to long, "body" to long), null, null))
    }
}
