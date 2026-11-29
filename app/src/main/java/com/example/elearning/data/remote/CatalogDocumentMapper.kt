package com.example.elearning.data.remote

import com.example.elearning.domain.catalog.*

internal object CatalogDocumentMapper {
    private fun Map<String, Any?>.integer(key: String): Int {
        val value = this[key]
        require(value is Long || value is Int)
        val long = (value as Number).toLong()
        require(long in Int.MIN_VALUE..Int.MAX_VALUE)
        return long.toInt()
    }

    private fun Map<String, Any?>.string(key: String) = requireNotNull(this[key] as? String)

    fun course(id: String, data: Map<String, Any?>) = with(data) {
        require(size == 3)
        RemoteCourse(id, string("title"), string("description"), string("category"))
    }

    fun material(id: String, data: Map<String, Any?>) = with(data) {
        require(size == 5)
        RemoteMaterial(id, string("courseId"), string("title"), string("type"), string("contentUrl"), integer("order"))
    }

    fun quiz(id: String, data: Map<String, Any?>) = with(data) {
        require(size == 3)
        RemoteQuiz(id, string("courseId"), string("title"), integer("passThresholdPercent"))
    }

    fun question(id: String, data: Map<String, Any?>) = with(data) {
        require(size == 5)
        val options = requireNotNull(this["options"] as? List<*>)
        require(options.size in 2..8)
        RemoteQuestion(id, string("quizId"), string("text"), options.map { requireNotNull(it as? String) },
            integer("correctIndex"), integer("order"))
    }
}
