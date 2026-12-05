package com.example.elearning.domain.admin

import org.junit.Assert.*
import org.junit.Test

class AdminVisibilityTest {
    @Test fun visibilityDependsOnRoleAndBuild() {
        assertFalse(shouldShowDevTools(false, false))
        assertFalse(shouldShowDevTools(false, true))
        assertFalse(shouldShowDevTools(true, false))
        assertTrue(shouldShowDevTools(true, true))
        assertFalse(shouldShowAdminSection(false))
        assertTrue(shouldShowAdminSection(true))
    }
}
