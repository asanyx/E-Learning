package com.example.elearning.data.network

import kotlinx.coroutines.flow.Flow

import kotlinx.coroutines.flow.first

interface NetworkMonitor {
    suspend fun onlineNow(): Boolean = isOnline.first()
    val isOnline: Flow<Boolean>
}
