package com.example.elearning.data.sync

import androidx.work.*
import com.example.elearning.worker.CatalogSyncWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.concurrent.TimeUnit

interface CatalogSyncScheduler {
    suspend fun schedulePeriodic()
    suspend fun cancelNow()
    suspend fun cancelPeriodic()
    suspend fun runNow()
}

internal enum class ScheduleAction { SCHEDULE, CANCEL }

internal fun scheduleAction(uid: String?) = if (uid == null) ScheduleAction.CANCEL else ScheduleAction.SCHEDULE

internal suspend fun observeCatalogSchedule(uids: Flow<String?>, scheduler: CatalogSyncScheduler) {
    uids.distinctUntilChanged().collect { uid ->
        when (scheduleAction(uid)) {
            ScheduleAction.SCHEDULE -> scheduler.schedulePeriodic()
            ScheduleAction.CANCEL -> {
                scheduler.cancelPeriodic()
                scheduler.cancelNow()
            }
        }
    }
}

class WorkManagerCatalogSyncScheduler(private val manager: WorkManager) : CatalogSyncScheduler {
    private val periodicName = "catalog-sync-periodic"
    private val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override suspend fun schedulePeriodic() {
        val work = PeriodicWorkRequestBuilder<CatalogSyncWorker>(6, TimeUnit.HOURS, 1, TimeUnit.HOURS)
            .setConstraints(connected)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
            .build()
        manager.enqueueUniquePeriodicWork(periodicName, ExistingPeriodicWorkPolicy.KEEP, work).await()
    }

    override suspend fun cancelPeriodic() {
        manager.cancelUniqueWork(periodicName).await()
    }

    private val oneTimeName = "catalog-sync-now"

    override suspend fun cancelNow() {
        manager.cancelUniqueWork(oneTimeName).await()
    }

    override suspend fun runNow() {
        val work = OneTimeWorkRequestBuilder<CatalogSyncWorker>()
            .setConstraints(connected)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
            .build()
        manager.enqueueUniqueWork(oneTimeName, ExistingWorkPolicy.KEEP, work).await()
    }
}
