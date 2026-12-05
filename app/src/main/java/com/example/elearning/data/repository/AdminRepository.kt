package com.example.elearning.data.repository

import com.example.elearning.data.remote.awaitValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

interface AdminRepository {
    val isAdmin: StateFlow<Boolean>
}

class FirestoreAdminRepository(
    userIds: Flow<String?>,
    scope: CoroutineScope,
    documentExists: suspend (String) -> Boolean = { uid ->
        FirebaseFirestore.getInstance().collection("admins").document(uid)
            .get(Source.SERVER).awaitValue().exists()
    }
) : AdminRepository {
    private val role = MutableStateFlow(false)
    override val isAdmin = role.asStateFlow()

    init {
        scope.launch {
            userIds.distinctUntilChanged().collectLatest { uid ->
                role.value = false
                if (uid != null) {
                    role.value = try {
                        documentExists(uid)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }
                }
            }
        }
    }
}
