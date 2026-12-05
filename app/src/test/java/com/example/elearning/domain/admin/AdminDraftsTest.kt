package com.example.elearning.domain.admin

import com.example.elearning.domain.model.MaterialType
import org.junit.Assert.*
import org.junit.Test

class AdminDraftsTest {
    private val course = CourseDraft("c", " K ", "", " A ")
    private val material = MaterialDraft("m", "c", " T ", MaterialType.TEXT, "x", 5)

    @Test fun courseBoundaries() {
        for (length in listOf(0, 1, 120, 121)) {
            assertEquals(length !in 1..120, DraftError.TITLE in AdminDraftValidator.validateCourse(
                course.copy(title = " " + "a".repeat(length) + " ")))
        }
        for (length in listOf(0, 1, 40, 41)) {
            assertEquals(length !in 1..40, DraftError.CATEGORY in AdminDraftValidator.validateCourse(course.copy(category = "x".repeat(length))))
        }
        for (length in listOf(0, 2000, 2001)) assertEquals(length > 2000, DraftError.DESCRIPTION in
            AdminDraftValidator.validateCourse(course.copy(description = "x".repeat(length))))
    }

    @Test fun materialBoundariesAndTypes() {
        for (length in listOf(0, 1, 20000, 20001)) assertEquals(length !in 1..20000,
            DraftError.TEXT in AdminDraftValidator.validateMaterial(material.copy(contentUrl = "x".repeat(length))))
        for (type in listOf(MaterialType.PDF, MaterialType.VIDEO)) {
            fun invalid(url: String) = DraftError.URL in AdminDraftValidator.validateMaterial(material.copy(type = type, contentUrl = url))
            assertTrue(invalid("http://example.org/a"))
            assertTrue(invalid("https:///a"))
            assertFalse(invalid("https://example.org/".padEnd(2000, 'a')))
            assertTrue(invalid("https://example.org/".padEnd(2001, 'a')))
        }
        assertEquals(DraftError.TYPE, AdminDraftValidator.validateType("HTML"))
        assertNull(AdminDraftValidator.validateType("VIDEO"))
        assertEquals(setOf(DraftError.TITLE, DraftError.COURSE_ID, DraftError.ID),
            AdminDraftValidator.validateMaterial(material.copy(title = " ", courseId = "bad/id", id = "")).toSet())
    }

    @Test fun generatedIdsFitFirestorePaths() {
        var millis = 100L
        val generator = SortableIdGenerator { millis }
        val ids = List(10_000) { generator.next("course_") }
        millis++
        assertTrue(generator.next("course_") > ids.last())
        assertEquals(ids.sorted(), ids)
        assertTrue(ids.all { it.matches(Regex("course_[a-z0-9]{17}")) })
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(64, generateId("a".repeat(47)).length)
    }

    @Test fun timePartUsesFixedWidthAcrossBase36Boundary() {
        var millis = 35L
        val ids = SortableIdGenerator { millis }
        val before = ids.next("q_")
        millis++
        val after = ids.next("q_")
        assertTrue(after > before)
        assertEquals("z".padStart(13, '0'), before.removePrefix("q_").dropLast(4))
        assertEquals("10".padStart(13, '0'), after.removePrefix("q_").dropLast(4))
    }

    @Test fun plansUseExactFieldsAndDeleteChildrenFirst() {
        val c = planCourseSave(course)
        val m = planMaterialSave(material)
        val d = planMaterialDelete("m")
        val cascade = planCourseDelete("c", listOf("m"), listOf("z"), listOf("q"))
        assertTrue(listOf(c, m, d, cascade).all { it.bumpVersion })
        assertEquals(WriteOp(WriteKind.Set, "courses", "c", mapOf("title" to "K", "description" to "", "category" to "A")), c.ops.single())
        assertEquals(WriteOp(WriteKind.Set, "materials", "m", mapOf("courseId" to "c", "title" to "T", "type" to "TEXT",
            "contentUrl" to "x", "order" to 5)), m.ops.single())
        assertEquals(WriteOp(WriteKind.Delete, "materials", "m"), d.ops.single())
        assertEquals(listOf(WriteOp(WriteKind.Delete, "questions", "q"), WriteOp(WriteKind.Delete, "quizzes", "z"),
            d.ops.single(), WriteOp(WriteKind.Delete, "courses", "c")), cascade.ops)
    }

    @Test fun chunkSizesPreserveAllOperations() {
        for ((size, expected) in mapOf(0 to emptyList(), 1 to listOf(1), 400 to listOf(400),
            401 to listOf(400, 1), 1000 to listOf(400, 400, 200))) {
            val ops = List(size) { WriteOp(WriteKind.Delete, "materials", it.toString()) }
            assertEquals(expected, chunkOps(ops).map { it.size })
            assertEquals(ops, chunkOps(ops).flatten())
        }
    }
}
