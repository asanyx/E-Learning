package com.example.elearning.domain.download

import androidx.work.NetworkType
import com.example.elearning.data.download.DownloadState
import com.example.elearning.data.download.downloadNetworkType
import com.example.elearning.domain.model.Material
import com.example.elearning.domain.model.MaterialType
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class DownloadSelectionTest {
    @Test fun formatsBinaryUnitsWithLocalSeparator() {
        val pl = Locale.forLanguageTag("pl")
        assertEquals("0 B", formatBytes(0, pl))
        assertEquals("512 KB", formatBytes(524288, pl))
        assertEquals("1,4 MB", formatBytes(1468006, pl))
        assertEquals("1.4 KB", formatBytes(1460, Locale.US))
    }

    @Test fun selectsOnlyAvailableDownloads() {
        val pdf = Material("ok", "c", "PDF", MaterialType.PDF, false, false, "https://example.org/a")
        val rows = listOf(pdf, pdf.copy(id = "video", type = MaterialType.VIDEO), pdf.copy(id = "text", type = MaterialType.TEXT),
            pdf.copy(id = "bad", contentUrl = "http://example.org/a"), pdf.copy(id = "saved", isDownloaded = true),
            pdf.copy(id = "queued"), pdf.copy(id = "running"), pdf.copy(id = "done"))
        val states = mapOf("queued" to DownloadState.Queued, "running" to DownloadState.Downloading(50),
            "done" to DownloadState.Downloaded("/a"))
        assertEquals(listOf("ok", "video"), selectDownloadable(rows, states).map { it.id })
    }

    @Test fun constraintUsesPreference() {
        assertEquals(NetworkType.CONNECTED, downloadNetworkType(false))
        assertEquals(NetworkType.UNMETERED, downloadNetworkType(true))
    }
}
