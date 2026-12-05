package com.example.elearning.data.repository

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreAdminRepositoryTest {
    @Test fun refreshesOnStartupAndAccountChanges() = runTest {
        val ids = MutableSharedFlow<String?>(replay = 1)
        val reads = mutableListOf<String>()
        val pending = CompletableDeferred<Boolean>()
        ids.emit("admin")
        val repository = FirestoreAdminRepository(ids, backgroundScope) { uid ->
            reads.add(uid)
            when (uid) {
                "admin" -> true
                "offline" -> error("Brak sieci")
                "pending" -> pending.await()
                else -> false
            }
        }
        runCurrent()
        assertTrue(repository.isAdmin.value)
        suspend fun check(uid: String?, expected: Boolean) {
            ids.emit(uid)
            runCurrent()
            assertEquals(expected, repository.isAdmin.value)
        }
        check("admin", true)
        check("regular", false)
        check("admin", true)
        check("offline", false)
        check("admin", true)
        check(null, false)
        check("admin", true)
        check("pending", false)
        check("regular", false)
        pending.complete(true)
        runCurrent()
        assertFalse(repository.isAdmin.value)
        assertEquals(listOf("admin", "regular", "admin", "offline", "admin", "admin", "pending", "regular"), reads)
    }
}
