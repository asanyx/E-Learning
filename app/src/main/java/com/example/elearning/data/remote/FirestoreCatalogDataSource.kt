package com.example.elearning.data.remote

import android.util.Log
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
        val rejected = mutableListOf<Rejection>()
        suspend fun <T> collection(name: String, decode: (String, Map<String, Any?>) -> T): List<T> {
            val docs = db.collection(name).limit(CatalogValidator.LIMIT + 1L).get(Source.SERVER).awaitValue()
            require(docs.size() <= CatalogValidator.LIMIT) { "Przekroczony limit kolekcji" }
            return docs.documents.mapNotNull { doc ->
                try {
                    decode(doc.id, requireNotNull(doc.data))
                } catch (_: IllegalArgumentException) {
                    rejected.add(Rejection(name, doc.id, "Niepoprawne pola lub typy"))
                    null
                }
            }
        }
        val snapshot = CatalogSnapshot(meta.version, collection("courses", CatalogDocumentMapper::course),
            collection("materials", CatalogDocumentMapper::material), collection("quizzes", CatalogDocumentMapper::quiz),
            collection("questions", CatalogDocumentMapper::question), rejected)
        check(fetchMeta().getOrThrow() == meta) { "Wersja zmieniła się podczas odczytu" }
        CatalogValidator.sanitize(snapshot).also {
            if (it.rejected.isNotEmpty()) Log.w("Catalog", "Pominięte dokumenty katalogu: ${it.rejected.size}")
        }
    }
}
