package com.example.elearning.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.elearning.data.repository.AuthActionResult
import com.example.elearning.data.repository.AuthRepository
import com.example.elearning.domain.AuthError
import com.example.elearning.domain.validation.AuthValidator
import com.example.elearning.domain.validation.ValidationError
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForgotPasswordUiState(
    val email: String = "",
    val validationErrors: List<ValidationError> = emptyList(),
    val isLoading: Boolean = false,
    val error: AuthError? = null,
    val sent: Boolean = false,
    val cooldownSeconds: Int = 0
) {
    val canSend get() = !isLoading && cooldownSeconds == 0
}

class ForgotPasswordViewModel(
    private val repository: AuthRepository,
    initialEmail: String = "",
    private val waitOneSecond: suspend () -> Unit = { delay(1000) }
) : ViewModel() {
    private val state = MutableStateFlow(ForgotPasswordUiState(email = initialEmail))
    val uiState = state.asStateFlow()

    fun clearErrors() = state.update { it.copy(error = null, validationErrors = emptyList()) }

    fun setEmail(email: String) {
        if (!state.value.isLoading) state.update {
            it.copy(email = email, error = null, validationErrors = emptyList(), sent = false)
        }
    }

    fun sendReset() {
        val current = state.value
        if (!current.canSend) return
        val error = AuthValidator.validateEmail(current.email)
        if (error != null) {
            state.update { it.copy(validationErrors = listOf(error), error = null) }
            return
        }
        state.update { it.copy(isLoading = true, sent = false, error = null, validationErrors = emptyList()) }
        viewModelScope.launch {
            when (val result = repository.sendPasswordReset(current.email.trim())) {
                is AuthActionResult.Failure -> state.update { it.copy(isLoading = false, error = result.error) }
                AuthActionResult.Success -> {
                    state.update { it.copy(isLoading = false, sent = true, cooldownSeconds = 60) }
                    repeat(60) {
                        waitOneSecond()
                        state.update { it.copy(cooldownSeconds = it.cooldownSeconds - 1) }
                    }
                }
            }
        }
    }

    class Factory(private val repository: AuthRepository, private val email: String) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(ForgotPasswordViewModel::class.java))
            return ForgotPasswordViewModel(repository, email) as T
        }
    }
}
