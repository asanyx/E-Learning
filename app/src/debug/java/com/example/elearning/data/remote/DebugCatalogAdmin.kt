package com.example.elearning.data.remote

import com.example.elearning.domain.catalog.CatalogValidator
import com.example.elearning.domain.catalog.nextCatalogVersion
import com.example.elearning.domain.catalog.seedCatalogDocuments
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

internal class DebugCatalogAdmin(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    private val meta = db.document("catalog/meta")

    private fun version(doc: DocumentSnapshot): Long? =
        if (doc.exists()) requireNotNull(doc.get("version") as? Long) else null

    suspend fun uploadSeed() {
        val previous = version(meta.get(Source.SERVER).awaitValue())
        nextCatalogVersion(previous)
        val chunks = seedCatalogDocuments().chunked(399)
        chunks.forEachIndexed { index, docs ->
            val batch = db.batch()
            docs.forEach { batch.set(db.collection(it.collection).document(it.id), it.fields) }
            if (index == chunks.lastIndex) {
                // Przy równoległym zapisie każda publikacja zwiększa wersję.
                batch.set(meta, mapOf("version" to FieldValue.increment(1L)))
            }
            batch.commit().awaitValue()
        }
    }

    suspend fun addExample() {
        val previous = version(meta.get(Source.SERVER).awaitValue())
        val course = db.collection("courses").limit(1).get(Source.SERVER).awaitValue().documents.first()
        val materials = db.collection("materials")
        val rows = materials.limit(CatalogValidator.LIMIT + 1L).get(Source.SERVER).awaitValue().documents
        require(rows.size < CatalogValidator.LIMIT)
        val maxOrder = rows.filter { it.getString("courseId") == course.id }.maxOfOrNull {
            Math.toIntExact(requireNotNull(it.get("order") as? Long))
        } ?: -1
        val order = Math.addExact(maxOrder, 1)
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val id = "demo_${System.currentTimeMillis()}_${UUID.randomUUID()}"
        db.runTransaction { transaction ->
            val current = version(transaction.get(meta))
            check(current == previous) { "Katalog zmienił się podczas publikacji" }
            transaction.set(materials.document(id), mapOf("type" to "TEXT", "courseId" to course.id,
                "title" to "Nowy materiał $time", "contentUrl" to "Przykładowa lekcja tekstowa.", "order" to order))
            transaction.set(meta, mapOf("version" to nextCatalogVersion(current)))
        }.awaitValue()
    }
}
