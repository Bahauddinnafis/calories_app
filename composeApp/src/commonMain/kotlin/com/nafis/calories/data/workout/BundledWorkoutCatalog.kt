package com.nafis.calories.data.workout

import co.touchlab.kermit.Logger
import com.nafis.calories.core.result.suspendRunCatching
import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.domain.model.WorkoutCatalog
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.domain.repository.WorkoutCatalogRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BundledWorkoutCatalog(
    private val readCatalog: suspend () -> ByteArray
) : WorkoutCatalogRepository {

    private val log = Logger.withTag("WorkoutCatalog")
    private val mutex = Mutex()
    private var cached: WorkoutCatalog? = null

    override suspend fun catalog(): WorkoutCatalog = mutex.withLock {
        cached ?: load().also { cached = it }
    }

    override suspend fun find(key: String): WorkoutType? = catalog().find(key)

    private suspend fun load(): WorkoutCatalog =
        suspendRunCatching { AppJson.decodeFromString<WorkoutCatalogDto>(readCatalog().decodeToString()) }
            .onFailure { log.e(it) { "Failed to load workout catalog" } }
            .map { dto ->
                WorkoutCatalog(
                    version = dto.version,
                    types = dto.items.mapNotNull { it.toDomain() }.distinctBy { it.key }
                )
            }
            .getOrDefault(WorkoutCatalog.EMPTY)
}