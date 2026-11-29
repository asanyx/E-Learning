package com.example.elearning.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

class DeepLinkViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    private val key = "pendingCourseId"
    val pendingCourseId = savedState.getStateFlow<String?>(key, null)

    fun receive(id: String) {
        savedState[key] = id
    }

    fun consume(id: String): Boolean {
        if (pendingCourseId.value != id) return false
        savedState[key] = null
        return true
    }

    fun onSignOut() {
        savedState[key] = null
    }
}
