package com.nafis.calories.testing

import com.nafis.calories.data.local.dao.WorkoutSessionDao
import com.nafis.calories.data.local.entity.WorkoutSessionEntity
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.WorkoutMetrics
import com.nafis.calories.domain.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeWorkoutSessionDao : WorkoutSessionDao {

    val rows = MutableStateFlow<Map<String, WorkoutSessionEntity>>(emptyMap())

    override suspend fun insert(session: WorkoutSessionEntity): Long {
        if (session.clientId in rows.value) return -1
        rows.value = rows.value + (session.clientId to session)
        return rows.value.size.toLong()
    }

    override fun observeVisible(): Flow<List<WorkoutSessionEntity>> =
        rows.map { all -> all.values.filter { it.deletedAt == null }.sortedByDescending { it.startedAt } }

    override suspend fun getByClientId(clientId: String): WorkoutSessionEntity? = rows.value[clientId]

    override suspend fun getPendingSync(): List<WorkoutSessionEntity> =
        rows.value.values.filter { it.syncStatus == "pending" && it.deletedAt == null }.sortedBy { it.startedAt }

    override suspend fun getPendingDeletions(): List<WorkoutSessionEntity> =
        rows.value.values.filter { it.deletedAt != null }

    override suspend fun markSynced(clientId: String, remoteId: String?): Int =
        update(clientId) { it.copy(syncStatus = "synced", remoteId = remoteId) }

    override suspend fun markRejected(clientId: String): Int =
        update(clientId) { it.copy(syncStatus = "rejected") }

    override suspend fun softDelete(clientId: String, deletedAt: Long): Int {
        if (rows.value[clientId]?.deletedAt != null) return 0
        return update(clientId) { it.copy(deletedAt = deletedAt) }
    }

    override suspend fun hardDelete(clientId: String): Int {
        if (clientId !in rows.value) return 0
        rows.value = rows.value - clientId
        return 1
    }

    private fun update(clientId: String, transform: (WorkoutSessionEntity) -> WorkoutSessionEntity): Int {
        val row = rows.value[clientId] ?: return 0
        rows.value = rows.value + (clientId to transform(row))
        return 1
    }
}

fun workoutSession(
    clientId: String,
    startedAt: Long,
    activeDurationS: Long = 1800,
    activeKcal: Double = 100.0
) = WorkoutSession(
    clientId = clientId,
    workoutType = "walking",
    workoutName = "Jalan Kaki",
    startedAt = startedAt,
    endedAt = startedAt + activeDurationS * 1000,
    timezone = "Asia/Jakarta",
    metrics = WorkoutMetrics(
        activeDurationS = activeDurationS,
        steps = 3000,
        distanceM = 2500.0,
        gpsCoveredS = activeDurationS,
        stepsSource = MetricSource.STEP_COUNTER,
        distanceSource = MetricSource.GPS
    ),
    weightKg = 70.0,
    metUsed = 3.381,
    activeKcal = activeKcal,
    calcVersion = "met_v1",
    catalogVersion = "compendium-2024.1"
)