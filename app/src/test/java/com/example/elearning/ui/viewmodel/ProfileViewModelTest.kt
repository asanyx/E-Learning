package com.example.elearning.ui.viewmodel

import com.example.elearning.data.repository.AdminRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileViewModelTest {
    @Test fun roleControlsToolsForEachBuild() = runTest {
        val repository = object : AdminRepository {
            override val isAdmin = MutableStateFlow(false)
        }
        val debug = ProfileViewModel(repository, true)
        val release = ProfileViewModel(repository, false)
        assertEquals(ProfileUiState(false, false), debug.uiState.first())
        repository.isAdmin.value = true
        assertEquals(ProfileUiState(true, true), debug.uiState.first())
        assertEquals(ProfileUiState(true, false), release.uiState.first())
    }
}
