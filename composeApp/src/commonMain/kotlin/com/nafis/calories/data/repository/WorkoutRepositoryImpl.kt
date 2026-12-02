package com.nafis.calories.data.repository

import com.nafis.calories.core.result.suspendRunCatching
import com.nafis.calories.data.local.dao.WorkoutSessionDao
import com.nafis.calories.data.local.mapper.toDomain
import com.nafis.calories.data.local.mapper.toEntity
import com.nafis.calories.data.sync.SyncTrigger
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

class WorkoutRepositoryImpl(
    private val dao: WorkoutSessionDao,
    private val clock: Clock,
    private val syncTrigger: SyncTrigger
) : WorkoutRepository {

    override fun observeSessions(): Flow<List<WorkoutSession>> =
        dao.observeVisible().map { rows -> rows.map { it.toDomain() } }

    override suspend fun save(session: WorkoutSession): Result<Unit> = suspendRunCatching {
        dao.insert(session.toEntity())
        syncTrigger.requestSync()
    }

    override suspend fun delete(clientId: String) {
        if (dao.softDelete(clientId, clock.now().toEpochMilliseconds()) > 0) syncTrigger.requestSync()
    }
}