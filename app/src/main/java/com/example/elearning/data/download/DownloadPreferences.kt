package com.example.elearning.data.download

import androidx.core.content.edit
import android.content.SharedPreferences
import androidx.work.NetworkType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

fun downloadNetworkType(wifiOnly: Boolean) = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED

interface DownloadSettings {
    val wifiOnly: StateFlow<Boolean>
    fun setWifiOnly(value: Boolean)
}

class DownloadPreferences(private val prefs: SharedPreferences) : DownloadSettings {
    private val key = "wifi_only_downloads"
    private val state = MutableStateFlow(prefs.getBoolean(key, false))
    override val wifiOnly = state.asStateFlow()
    override fun setWifiOnly(value: Boolean) {
        prefs.edit { putBoolean(key, value) }
        state.value = value
    }
}
