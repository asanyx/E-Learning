package com.example.elearning.data.repository

import com.example.elearning.data.local.ApplySummary
import com.example.elearning.data.local.LocalCatalogStore
import com.example.elearning.data.network.NetworkMonitor
import com.example.elearning.data.remote.*
import com.example.elearning.domain.catalog.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CatalogSyncerTest {
    private val course = RemoteCourse("c", "Kurs", "", "")
    private val old = RemoteMaterial("old", "c", "Stary", "TEXT", "A", 0)
    private val new = old.copy(id = "new", title = "Nowy")
    private val localCatalog = LocalCatalog(listOf(course), listOf(LocalMaterial(old, false, null)))
    private var snapshot = CatalogSnapshot(2L, listOf(course), listOf(old, new))
    private var version = -1L
    private var uid: String? = "anna"
    private val online = MutableStateFlow(true)
    private var failApply = false
    private var beforeFetch: suspend () -> Unit = {}
    private val calls = mutableListOf<String>()

    private fun TestScope.syncer() = CatalogSyncer(
        object : RemoteCatalogDataSource {
            override suspend fun fetchMeta(): Result<CatalogMeta?> {
                calls += "meta"
                beforeFetch()
                return Result.success(CatalogMeta(2))
            }

            override suspend fun fetchSnapshot(): Result<CatalogSnapshot> {
                calls += "snapshot"
                return Result.success(snapshot)
            }
        },
        object : LocalCatalogStore {
            override suspend fun readLocal() = localCatalog
            override suspend fun apply(diff: CatalogDiff): ApplySummary {
                calls += "apply"
                check(!failApply)
                return ApplySummary(diff.materials.added, 0, 0)
            }
        },
        object : CatalogVersionStore {
            override fun read() = version
            override fun save(version: Long) {
                calls += "save"
                this@CatalogSyncerTest.version = version
            }
        },
        object : NetworkMonitor { override val isOnline = online },
        { uid }, {}, StandardTestDispatcher(testScheduler)
    )

    @Test fun olderOrEqualOnlyReadsMeta() = runTest {
        for (local in listOf(2L, 3L)) {
            version = local
            calls.clear()
            assertEquals(CatalogSyncResult.UpToDate, syncer().sync())
            assertEquals(listOf("meta"), calls)
        }
    }

    @Test fun successfulApplyPrecedesVersionAndIncludesOnlyNewMaterials() = runTest {
        val result = syncer().sync() as CatalogSyncResult.Updated
        assertEquals(listOf(NewMaterial("new", "c", "Kurs", "Nowy")), result.newMaterials)
        assertEquals(-1L, result.previousVersion)
        assertEquals(ApplySummary(1, 0, 0), result.summary)
        assertEquals(2L, version)
        assertEquals(listOf("meta", "snapshot", "apply", "save"), calls)
    }

    @Test fun failedApplyKeepsVersion() = runTest {
        failApply = true
        assertTrue(syncer().sync() is CatalogSyncResult.Error)
        assertEquals(-1L, version)
        assertEquals("apply", calls.last())
    }

    @Test fun unsafeSnapshotPreservesLocalCatalogAndVersion() = runTest {
        snapshot = CatalogSnapshot(2)
        assertTrue(syncer().sync() is CatalogSyncResult.Skipped)
        assertEquals(listOf("meta", "snapshot"), calls)
        assertEquals(-1L, version)
    }

    @Test fun offlineAndUnauthenticatedSkipNetwork() = runTest {
        online.value = false
        assertEquals(CatalogSyncResult.Offline, syncer().sync())
        uid = null
        assertEquals(CatalogSyncResult.Skipped("niezalogowany"), syncer().sync())
        assertTrue(calls.isEmpty())
        assertEquals(-1L, version)
    }

    @Test fun networkErrorAndTimeoutDoNotPersistVersion() = runTest {
        beforeFetch = { error("offline") }
        assertTrue(syncer().sync() is CatalogSyncResult.Error)
        beforeFetch = { awaitCancellation() }
        assertTrue(syncer().sync() is CatalogSyncResult.Error)
        assertEquals(-1L, version)
    }

    @Test fun forcedOverlappingCallsShareOneFetchAndApply() = runTest {
        val syncer = syncer()
        version = 2
        val started = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        beforeFetch = { started.complete(Unit); resume.await() }
        val first = async { syncer.sync(force = true) }
        started.await()
        val second = async { syncer.sync(force = true) }
        resume.complete(Unit)
        assertEquals(2L, (first.await() as CatalogSyncResult.Updated).previousVersion)
        assertEquals(first.await(), second.await())
        assertEquals(listOf("meta", "snapshot", "apply", "save"), calls)
    }
}
