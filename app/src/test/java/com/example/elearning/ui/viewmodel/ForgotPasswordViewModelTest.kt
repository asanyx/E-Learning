package com.example.elearning.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.elearning.data.remote.resetFailureResult
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.example.elearning.data.repository.AuthActionResult
import com.example.elearning.domain.AuthError
import com.example.elearning.domain.validation.ValidationError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForgotPasswordViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAuthRepository()
    private lateinit var model: ForgotPasswordViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        model = ForgotPasswordViewModel(repository)
    }

    @After
    fun cleanup() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun invalidEmailBlocksSubmission() = runTest {
        model.setEmail("invalid")
        model.sendReset()
        runCurrent()
        assertEquals(listOf(ValidationError.INVALID_EMAIL), model.uiState.value.validationErrors)
        assertEquals(0, repository.calls)
    }

    @Test
    fun singleRequestStartsCooldownAndAllowsRetryAfterSixtySeconds() = runTest {
        model.setEmail(repository.account.email)
        model.sendReset()
        model.sendReset()
        runCurrent()
        assertTrue(model.uiState.value.isLoading)
        assertEquals(1, repository.calls)
        repository.responseReady.complete(Unit)
        runCurrent()
        assertTrue(model.uiState.value.sent)
        assertEquals(60, model.uiState.value.cooldownSeconds)
        advanceTimeBy(59_000)
        runCurrent()
        assertEquals(1, model.uiState.value.cooldownSeconds)
        assertFalse(model.uiState.value.canSend)
        model.sendReset()
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(1, repository.calls)
        assertEquals(0, model.uiState.value.cooldownSeconds)
        assertTrue(model.uiState.value.canSend)
        model.sendReset()
        runCurrent()
        assertEquals(2, repository.calls)
    }

    @Test
    fun limitAndNetworkErrorsAllowRetry() = runTest {
        repository.responseReady.complete(Unit)
        model.setEmail(repository.account.email)
        for (error in listOf(AuthError.TOO_MANY_REQUESTS, AuthError.NETWORK)) {
            repository.resetResult = AuthActionResult.Failure(error)
            model.sendReset()
            runCurrent()
            assertEquals(error, model.uiState.value.error)
            assertFalse(model.uiState.value.sent)
            assertTrue(model.uiState.value.canSend)
            model.clearErrors()
            assertNull(model.uiState.value.error)
        }
    }

    @Test
    fun unknownUserReceivesSuccessfulResetResult() {
        val missing = FirebaseAuthInvalidUserException::class.java
        assertEquals(AuthActionResult.Success, resetFailureResult(missing))
    }
}
