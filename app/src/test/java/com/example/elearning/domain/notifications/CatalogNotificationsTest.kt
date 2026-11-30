package com.example.elearning.domain.notifications

import com.example.elearning.domain.catalog.NewMaterial
import org.junit.Assert.*
import org.junit.Test

class CatalogNotificationsTest {
    private fun material(course: String, id: String) = NewMaterial(id, course, "Kurs $course", "Lekcja $id")

    @Test fun emptyFirstAndDisabledLimit() {
        val rows = listOf(material("a", "1"))
        assertTrue(buildNewMaterialNotifications(emptyList(), false).isEmpty())
        assertTrue(buildNewMaterialNotifications(rows, true).isEmpty())
        assertTrue(buildNewMaterialNotifications(rows, false, 0).isEmpty())
    }

    @Test fun groupsByCourseInStableOrder() {
        val rows = listOf(material("b", "1"), material("a", "2"), material("b", "3"))
        val expected = listOf(NotificationSpec("a", "Nowe materiały w kursie Kurs a", "Lekcja 2"),
            NotificationSpec("b", "Nowe materiały w kursie Kurs b", "Nowe materiały: 2"))
        assertEquals(expected, buildNewMaterialNotifications(rows, false, 2))
        assertEquals(expected, buildNewMaterialNotifications(rows.reversed(), false, 2))
    }

    @Test fun overflowUsesLastSlotAndTargetsFirstRemainingCourse() {
        val rows = (1..6).map { material("c$it", "m$it") } + material("c6", "extra")
        val result = buildNewMaterialNotifications(rows, false)
        assertEquals(5, result.size)
        assertEquals(NotificationSpec("c5", "Nowe materiały w kilku kursach", "Nowe materiały: 3"), result.last())
        assertEquals("Nowe materiały: 7", buildNewMaterialNotifications(rows, false, 1).single().body)
    }

    @Test fun truncatesTextWithoutBreakingSurrogatePairs() {
        val row = NewMaterial("m", "c", "x".repeat(200), "y".repeat(499) + "😀")
        val spec = buildNewMaterialNotifications(listOf(row), false).single()
        assertEquals(MAX_TITLE_LENGTH, spec.title.length)
        assertEquals("y".repeat(499), spec.body)
    }
}
