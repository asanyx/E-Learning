package com.example.elearning.data.repository

import android.content.SharedPreferences
import android.util.Log
import com.example.elearning.data.local.ApplySummary
import com.example.elearning.data.local.LocalCatalogStore
import com.example.elearning.data.network.NetworkMonitor
import com.example.elearning.data.remote.RemoteCatalogDataSource
import com.example.elearning.domain.catalog.CatalogMerger
import com.example.elearning.domain.catalog.NewMaterial
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface CatalogSyncResult {
    data class Updated(val summary: ApplySummary, val newMaterials: List<NewMaterial>, val previousVersion: Long,
        val rejectedCount: Int = 0) : CatalogSyncResult
    data object UpToDate : CatalogSyncResult
    data object Offline : CatalogSyncResult
    data class Skipped(val reason: String) : CatalogSyncResult
    data class Error(val reason: String) : CatalogSyncResult
}

interface CatalogSync {
    suspend fun sync(force: Boolean = false): CatalogSyncResult
}

interface CatalogVersionStore {
    fun read(): Long
    fun save(version: Long)
}

class PreferenceCatalogVersion(private val prefs: SharedPreferences) : CatalogVersionStore {
    override fun read() = prefs.getLong("version", -1)
    override fun save(version: Long) {
        check(prefs.edit().putLong("version", version).commit())
    }
}

class CatalogSyncer(
    private val remote: RemoteCatalogDataSource,
    private val local: LocalCatalogStore,
    private val versions: CatalogVersionStore,
    private val network: NetworkMonitor,
    private val currentUid: suspend () -> String?,
    private val awaitSeed: suspend () -> Unit,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : CatalogSync {
    private val mutex = Mutex()
    private data class Completed(val uid: String, val result: CatalogSyncResult)
    @Volatile private var last: Completed? = null

    override suspend fun sync(force: Boolean): CatalogSyncResult {
        val atStart = last
        return withContext(dispatcher) {
            try {
                mutex.withLock {
                    val uid = currentUid() ?: return@withLock CatalogSyncResult.Skipped("niezalogowany")
                    // Równoległe wywołania współdzielą wynik zakończonej właśnie próby.
                    val completed = last
                    if (completed != null && atStart !== completed && completed.uid == uid &&
                        !(force && completed.result == CatalogSyncResult.UpToDate)) return@withLock completed.result
                    val result = try {
                        refresh(uid, force)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        CatalogSyncResult.Error("Błąd synchronizacji katalogu")
                    }
                    last = Completed(uid, result)
                    result
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                CatalogSyncResult.Error("Błąd odczytu sesji")
            }
        }
    }

    private suspend fun refresh(uid: String, force: Boolean): CatalogSyncResult {
        awaitSeed()
        if (!network.onlineNow()) return CatalogSyncResult.Offline
        val metaResult = withTimeoutOrNull(15_000) { remote.fetchMeta() }
            ?: return CatalogSyncResult.Error("Przekroczono czas odczytu wersji")
        val meta = metaResult.getOrThrow() ?: return CatalogSyncResult.Skipped("Brak wersji katalogu")
        val previousVersion = versions.read()
        if (!force && meta.version <= previousVersion) return CatalogSyncResult.UpToDate
        val snapshot = withTimeoutOrNull(15_000) { remote.fetchSnapshot().getOrThrow() }
            ?: return CatalogSyncResult.Error("Przekroczono czas odczytu katalogu")
        if (snapshot.version < meta.version) return CatalogSyncResult.Skipped("Nieaktualna wersja")
        // diff waliduje i oczyszcza snapshot przed porównaniem z Room.
        val diff = CatalogMerger.diff(local.readLocal(), snapshot)
        if (diff.rejectedCount > 0) Log.w("Catalog", "Pominięte dokumenty katalogu: ${diff.rejectedCount}")
        if (!diff.isSafeToApply) return CatalogSyncResult.Skipped("Niepełny lub uszkodzony katalog")
        if (currentUid() != uid) return CatalogSyncResult.Skipped("Zmieniono sesję")
        val summary = local.apply(diff)
        versions.save(snapshot.version)
        return CatalogSyncResult.Updated(summary, diff.newMaterials, previousVersion, diff.rejectedCount)
    }
}
