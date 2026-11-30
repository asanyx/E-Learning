package com.example.elearning.data.download

import com.example.elearning.data.local.dao.DownloadedRow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DownloadedFilesInspectorTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun measuresRealFileAndRepairsMissingEntries() = runTest {
        var repaired = false
        val inspector = DownloadedFilesInspector { repaired = true }
        val file = folder.newFile().apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val row = DownloadedRow("ok", "c", "PDF", "PDF", file.path)
        val missing = row.copy(id = "gone", localPath = File(folder.root, "gone").path)
        assertEquals(listOf(3L, null), inspector.inspect(listOf(row, missing)).map { it.bytes })
        assertTrue(repaired)
    }
}
