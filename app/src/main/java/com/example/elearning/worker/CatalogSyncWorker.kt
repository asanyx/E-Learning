package com.example.elearning.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.elearning.ElearningApp

class CatalogSyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val task = (applicationContext as ElearningApp).container.catalogSyncTask
        return when (task.run(runAttemptCount)) {
            CatalogWorkDecision.SUCCESS -> Result.success()
            CatalogWorkDecision.RETRY -> Result.retry()
        }
    }
}
