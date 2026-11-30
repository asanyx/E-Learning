package com.example.elearning.worker

import com.example.elearning.data.local.ApplySummary
import com.example.elearning.data.repository.CatalogSync
import com.example.elearning.data.repository.CatalogSyncResult
import com.example.elearning.domain.catalog.NewMaterial
import com.example.elearning.domain.notifications.NotificationSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CatalogSyncTaskTest {
    private val updated = CatalogSyncResult.Updated(ApplySummary(1, 0, 0),
        listOf(NewMaterial("m", "c", "Kotlin", "Zmienne")), 1L)
    private val error = CatalogSyncResult.Error("Błąd odczytu")

    @Test fun retriesOnlyErrorsWithinBudget() {
        for (attempt in 0..3) {
            for (result in listOf(updated, CatalogSyncResult.UpToDate, CatalogSyncResult.Offline,
                    CatalogSyncResult.Skipped("niezalogowany"))) {
                assertEquals(CatalogWorkDecision.SUCCESS, catalogWorkDecision(result, attempt))
            }
            val expected = if (attempt < 3) CatalogWorkDecision.RETRY else CatalogWorkDecision.SUCCESS
            assertEquals(expected, catalogWorkDecision(error, attempt))
        }
    }

    @Test fun sendsOnlyUpdatesAfterFirstSync() = runTest {
        var result: CatalogSyncResult = updated.copy(previousVersion = -1)
        val sent = mutableListOf<NotificationSpec>()
        val task = CatalogSyncTask(object : CatalogSync {
            override suspend fun sync(force: Boolean): CatalogSyncResult {
                assertFalse(force)
                return result
            }
        }) { sent.add(it) }
        assertEquals(CatalogWorkDecision.SUCCESS, task.run(0))
        assertTrue(sent.isEmpty())
        result = updated
        task.run(0)
        result = error
        assertEquals(CatalogWorkDecision.RETRY, task.run(0))
        assertEquals(listOf(NotificationSpec("c", "Nowe materiały w kursie Kotlin", "Zmienne")), sent)
    }

    @Test fun propagatesCancellation() = runTest {
        val task = CatalogSyncTask(object : CatalogSync {
            override suspend fun sync(force: Boolean): CatalogSyncResult = throw CancellationException()
        }) { fail("Nieoczekiwane powiadomienie") }
        try {
            task.run(0)
            fail("Oczekiwano anulowania")
        } catch (_: CancellationException) {
            // Oczekiwane anulowanie przez WorkManager.
        }
    }
}
