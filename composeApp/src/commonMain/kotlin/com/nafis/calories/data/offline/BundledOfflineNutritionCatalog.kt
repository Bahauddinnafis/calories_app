package com.nafis.calories.data.offline

import co.touchlab.kermit.Logger
import com.nafis.calories.core.result.suspendRunCatching
import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.domain.model.OfflineFoodProfile
import com.nafis.calories.domain.repository.OfflineNutritionCatalog
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BundledOfflineNutritionCatalog(
    private val readCatalog: suspend () -> ByteArray
) : OfflineNutritionCatalog {

    private val log = Logger.withTag("OfflineCatalog")
    private val mutex = Mutex()
    private var foodsByLabel: Map<String, OfflineFoodProfile>? = null

    override suspend fun find(label: String): OfflineFoodProfile? =
        foods()[label.normalized()].also { if (it == null) log.w { "No offline nutrition data for '$label'" } }

    override suspend fun supportedFoodNames(): List<String> = foods().values.map { it.name }

    private suspend fun foods(): Map<String, OfflineFoodProfile> = mutex.withLock {
        foodsByLabel ?: load().also { foodsByLabel = it }
    }

    private suspend fun load(): Map<String, OfflineFoodProfile> =
        suspendRunCatching { AppJson.decodeFromString<OfflineFoodCatalogDto>(readCatalog().decodeToString()) }
            .onFailure { log.e(it) { "Failed to load offline food catalog" } }
            .getOrNull()
            ?.foods.orEmpty()
            .mapNotNull { it.toDomain() }
            .associateBy { it.label.normalized() }

    private fun String.normalized(): String = trim().lowercase()
}