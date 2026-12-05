package com.example.elearning.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.elearning.data.repository.AdminRepository
import com.example.elearning.domain.admin.shouldShowDevTools
import kotlinx.coroutines.flow.map

data class ProfileUiState(val isAdmin: Boolean = false, val showDevTools: Boolean = false)

class ProfileViewModel(repository: AdminRepository, isDebuggable: Boolean) : ViewModel() {
    val uiState = repository.isAdmin.map { isAdmin ->
        ProfileUiState(isAdmin, shouldShowDevTools(isDebuggable, isAdmin))
    }
}
