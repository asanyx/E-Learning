package com.example.elearning.domain.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class DeepLinkActionTest {
    @Test fun noDestination() {
        for (loggedIn in listOf(false, true)) for (exists in listOf(false, true)) {
            assertEquals(DeepLinkAction.None, resolveDeepLink(null, loggedIn, exists))
        }
    }

    @Test fun waitUntilAuthenticated() {
        for (exists in listOf(false, true)) {
            assertEquals(DeepLinkAction.WaitForLogin, resolveDeepLink("kotlin", false, exists))
        }
    }

    @Test fun authenticatedDestination() {
        assertEquals(DeepLinkAction.ShowUnavailable, resolveDeepLink("kotlin", true, false))
        assertEquals(DeepLinkAction.OpenCourse("kotlin"), resolveDeepLink("kotlin", true, true))
    }
}
