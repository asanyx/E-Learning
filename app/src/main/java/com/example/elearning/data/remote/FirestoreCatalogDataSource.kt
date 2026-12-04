package com.example.elearning.data.remote

import com.example.elearning.domain.catalog.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException

class FirestoreCatalogDataSource(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : RemoteCatalogDataSource {
    private suspend fun <T> read(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    override suspend fun fetchMeta() = read {
        val doc = db.document("catalog/meta").get(Source.SERVER).awaitValue()
        if (!doc.exists()) null else {
            val version = doc.get("version")
            require(version is Long && version >= 0 && doc.data?.size == 1) { "Niepoprawna wersja katalogu" }
            CatalogMeta(version)
        }
    }

    override suspend fun fetchSnapshot() = read {
        val meta = requireNotNull(fetchMeta().getOrThrow()) { "Brak wersji katalogu" }
        val skippedIds = mutableMapOf<String, MutableSet<String>>()
        suspend fun <T> collection(name: String, decode: (String, Map<String, Any?>) -> T): List<T> {
            val docs = db.collection(name).limit(CatalogValidator.LIMIT + 1L).get(Source.SERVER).awaitValue()
            require(docs.size() <= CatalogValidator.LIMIT) { "Przekroczony limit kolekcji" }
            return docs.documents.mapNotNull { doc ->
                try {
                    decode(doc.id, requireNotNull(doc.data))
                } catch (_: IllegalArgumentException) {
                    skippedIds.getOrPut(name) { mutableSetOf() }.add(doc.id)
                    null
                }
            }
        }
        val snapshot = CatalogSnapshot(meta.version, collection("courses", CatalogDocumentMapper::course),
            collection("materials", CatalogDocumentMapper::material), collection("quizzes", CatalogDocumentMapper::quiz),
            collection("questions", CatalogDocumentMapper::question), skippedIds = skippedIds)
        check(fetchMeta().getOrThrow() == meta) { "Wersja zmieniła się podczas odczytu" }
        snapshot
    }
}
