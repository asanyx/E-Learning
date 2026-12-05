package com.example.elearning.data.remote

import com.example.elearning.data.repository.AuthRepository
import com.example.elearning.data.repository.AuthResult
import com.example.elearning.domain.AuthError
import com.example.elearning.domain.model.AuthUser
import kotlinx.coroutines.CancellationException
import com.example.elearning.data.repository.AuthActionResult
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*

class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuthRepository {
    // Aktualizacja profilu nie musi wywołać AuthStateListener.
    private val profileRevision = MutableStateFlow(0L)

    override val currentUser: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(Unit) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.combine(profileRevision) { _, _ -> auth.currentUser?.toAuthUser() }.distinctUntilChanged()

    override suspend fun signIn(email: String, password: String) = authResult {
        auth.signInWithEmailAndPassword(email.trim(), password).awaitValue().user?.toAuthUser()
    }

    override suspend fun register(name: String, email: String, password: String) = authResult {
        auth.createUserWithEmailAndPassword(email.trim(), password).awaitValue().user?.saveName(name)
    }

    override suspend fun updateDisplayName(name: String) = authResult {
        auth.currentUser?.saveName(name)
    }

    override suspend fun sendPasswordReset(email: String): AuthActionResult = try {
        auth.sendPasswordResetEmail(email.trim()).awaitValue()
        AuthActionResult.Success
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        resetFailureResult(error.javaClass)
    }

    override suspend fun signOut() = auth.signOut()

    private suspend fun FirebaseUser.saveName(name: String): AuthUser {
        updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).awaitValue()
        profileRevision.update { it + 1 }
        return toAuthUser()
    }

    private fun FirebaseUser.toAuthUser() = AuthUser(uid, displayName.orEmpty(), email.orEmpty())

    private suspend fun authResult(action: suspend () -> AuthUser?): AuthResult = try {
        action()?.let(AuthResult::Success) ?: AuthResult.Failure(AuthError.UNKNOWN)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        AuthResult.Failure(mapAuthError(error.javaClass))
    }
}

internal fun resetFailureResult(type: Class<out Exception>): AuthActionResult =
    if (FirebaseAuthInvalidUserException::class.java.isAssignableFrom(type)) AuthActionResult.Success
    else AuthActionResult.Failure(mapAuthError(type))

private fun mapAuthError(type: Class<out Exception>): AuthError = when {
    FirebaseAuthWeakPasswordException::class.java.isAssignableFrom(type) -> AuthError.WEAK_PASSWORD
    FirebaseAuthInvalidCredentialsException::class.java.isAssignableFrom(type) ||
        FirebaseAuthInvalidUserException::class.java.isAssignableFrom(type) -> AuthError.INVALID_CREDENTIALS
    FirebaseAuthUserCollisionException::class.java.isAssignableFrom(type) -> AuthError.EMAIL_ALREADY_IN_USE
    FirebaseNetworkException::class.java.isAssignableFrom(type) -> AuthError.NETWORK
    FirebaseTooManyRequestsException::class.java.isAssignableFrom(type) -> AuthError.TOO_MANY_REQUESTS
    else -> AuthError.UNKNOWN
}
