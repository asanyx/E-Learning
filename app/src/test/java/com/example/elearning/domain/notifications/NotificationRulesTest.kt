package com.example.elearning.domain.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationRulesTest {
    @Test fun acceptsOnlyWholeCourseIds() {
        for (id in listOf("a", "Az_90-x", "Z".repeat(64))) assertEquals(id, parseCourseDeepLink(id))
        for (id in listOf(null, "", "../x", "a#b", "ż", "a\n", "x".repeat(65))) {
            assertNull(parseCourseDeepLink(id))
        }
    }

    @Test fun requestsPermissionOnceFromApi33() {
        for (sdk in listOf(26, 32, 33, 34)) {
            for (granted in listOf(false, true)) {
                for (asked in listOf(false, true)) {
                    assertEquals(sdk in listOf(33, 34) && !granted && !asked,
                        shouldRequestNotificationPermission(sdk, granted, asked))
                }
            }
        }
    }

    @Test fun boundsTextWithoutSplittingEmoji() {
        assertEquals("", truncate("", 8))
        assertEquals("", truncate("tekst", 0))
        assertEquals("abc", truncate("abc", 3))
        assertEquals("abc", truncate("abcdef", 3))
        assertEquals("a", truncate("a📖b", 2))
        assertEquals("a📖", truncate("a📖b", 3))
    }
}
