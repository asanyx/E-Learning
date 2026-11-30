package com.example.elearning.domain.download

import com.example.elearning.data.download.DownloadState
import com.example.elearning.domain.model.Material
import java.text.NumberFormat
import java.util.Locale

fun selectDownloadable(materials: List<Material>, states: Map<String, DownloadState>): List<Material> =
    materials.filter { material ->
        val state = states[material.id]
        DownloadPolicy.isDownloadable(material.type, material.contentUrl) && !material.isDownloaded &&
            state !is DownloadState.Downloaded && state !is DownloadState.Downloading && state != DownloadState.Queued
    }

fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
    val units = listOf("B", "KB", "MB", "GB", "TB", "PB", "EB")
    var size = bytes.toDouble()
    var unit = 0
    while (size >= 1024 && unit < units.lastIndex) {
        size /= 1024
        unit++
    }
    val format = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
    return "${format.format(size)} ${units[unit]}"
}
