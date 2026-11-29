package com.example.elearning.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.*
import org.junit.Test

class DeepLinkViewModelTest {
    private val handle = SavedStateHandle()
    private val model = DeepLinkViewModel(handle)

    private fun restore(): DeepLinkViewModel {
        val saved = handle.keys().associateWith { handle.get<Any?>(it) }
        return DeepLinkViewModel(SavedStateHandle(saved))
    }

    @Test fun pendingSurvivesRestoration() {
        model.receive("kotlin")
        val restored = restore()
        assertEquals("kotlin", restored.pendingCourseId.value)
        assertTrue(restored.consume("kotlin"))
        assertFalse(restored.consume("kotlin"))
    }

    @Test fun consumedDestinationStaysConsumed() {
        model.receive("android")
        assertTrue(model.consume("android"))
        assertNull(restore().pendingCourseId.value)
    }

    @Test fun staleRequestCannotConsumeNewDestination() {
        model.receive("android")
        model.receive("kotlin")
        assertFalse(model.consume("android"))
        assertEquals("kotlin", model.pendingCourseId.value)
    }

    @Test fun signOutClearsSavedDestination() {
        model.receive("android")
        model.onSignOut()
        assertNull(model.pendingCourseId.value)
        assertNull(restore().pendingCourseId.value)
    }
}
