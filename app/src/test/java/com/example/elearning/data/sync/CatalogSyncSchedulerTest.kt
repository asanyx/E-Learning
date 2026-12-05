package com.example.elearning.data.sync

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogSyncSchedulerTest {
    @Test fun reconcilesInitialStateAndChangesOncePerUid() = runTest {
        val calls = mutableListOf<String>()
        val scheduler = object : CatalogSyncScheduler {
            override suspend fun schedulePeriodic() { calls += "schedule" }
            override suspend fun cancelPeriodic() { calls += "cancel" }
            override suspend fun cancelNow() { calls += "cancelNow" }
            override suspend fun runNow() = error("Nieoczekiwana praca jednorazowa")
        }
        observeCatalogSchedule(flowOf(null, "a", "a", "b", null, null), scheduler)
        assertEquals(listOf("cancel", "cancelNow", "schedule", "schedule", "cancel", "cancelNow"), calls)
    }
}
