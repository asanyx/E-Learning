package com.example.elearning.data.remote

import com.example.elearning.domain.catalog.CatalogSnapshot

data class CatalogMeta(val version: Long)

interface RemoteCatalogDataSource {
    suspend fun fetchMeta(): Result<CatalogMeta?>
    suspend fun fetchSnapshot(): Result<CatalogSnapshot>
}
