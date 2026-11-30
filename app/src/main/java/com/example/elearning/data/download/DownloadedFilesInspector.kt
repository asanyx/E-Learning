package com.example.elearning.data.download

import com.example.elearning.data.local.dao.DownloadedRow
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InspectedFile(val row: DownloadedRow, val bytes: Long?)

class DownloadedFilesInspector(private val repairMissing: suspend () -> Unit) {
    suspend fun inspect(rows: List<DownloadedRow>): List<InspectedFile> = withContext(Dispatchers.IO) {
        val files = rows.map { row ->
            InspectedFile(row, row.localPath?.let(::File)?.takeIf { it.isFile }?.length())
        }
        // Ponowne sprawdzenie pod blokadą downloadera chroni właśnie pobrany plik.
        if (files.any { it.bytes == null }) repairMissing()
        files
    }
}
