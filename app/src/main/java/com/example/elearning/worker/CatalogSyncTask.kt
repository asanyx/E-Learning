package com.example.elearning.worker

import com.example.elearning.data.repository.CatalogSync
import com.example.elearning.data.repository.CatalogSyncResult
import com.example.elearning.domain.notifications.NotificationSpec
import com.example.elearning.domain.notifications.buildNewMaterialNotifications
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class CatalogWorkDecision { SUCCESS, RETRY }

internal fun catalogWorkDecision(result: CatalogSyncResult, attempt: Int) =
    if (result is CatalogSyncResult.Error && attempt < 3) CatalogWorkDecision.RETRY else CatalogWorkDecision.SUCCESS

internal class CatalogSyncTask(private val syncer: CatalogSync, private val notify: (NotificationSpec) -> Unit) {
    // Praca jednorazowa i okresowa mogą ruszyć jednocześnie.
    private val mutex = Mutex()

    suspend fun run(attempt: Int): CatalogWorkDecision = mutex.withLock {
        val result = syncer.sync(force = false)
        if (result is CatalogSyncResult.Updated) {
            for (spec in buildNewMaterialNotifications(result.newMaterials, result.previousVersion == -1L)) {
                currentCoroutineContext().ensureActive()
                notify(spec)
            }
        }
        catalogWorkDecision(result, attempt)
    }
}
