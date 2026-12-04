package com.nafis.calories.data.sync

import co.touchlab.kermit.Logger
import com.nafis.calories.core.config.platformName
import com.nafis.calories.data.local.dao.WorkoutSessionDao
import com.nafis.calories.data.local.entity.WorkoutSessionEntity
import com.nafis.calories.data.remote.api.CaloriesApi
import com.nafis.calories.data.remote.dto.MetricSourcesDto
import com.nafis.calories.data.remote.dto.WorkoutRequestDto
import com.nafis.calories.data.remote.dto.WorkoutResponseDto
import io.ktor.client.call.body
import io.ktor.http.isSuccess

class WorkoutSyncer(
    private val api: CaloriesApi,
    private val dao: WorkoutSessionDao,
    private val events: WorkoutSyncEvents
) {

    private val log = Logger.withTag("WorkoutSync")
    private var serverChanged = false

    suspend fun sync() {
        serverChanged = false
        try {
            flushDeletions()
            uploadPending()
        } finally {
            if (serverChanged) events.notifyServerHistoryChanged()
        }
    }

    suspend fun onAccountChanged() {
        dao.purgeDeleted()
        dao.resetSyncState()
    }

    private suspend fun flushDeletions() {
        for (row in dao.getPendingDeletions()) {
            val status = api.deleteWorkout(row.clientId).status
            if (!status.isSuccess() && !SyncResponsePolicy.isFinalRejection(status)) {
                log.w { "Workout delete postponed: HTTP ${status.value}" }
                return
            }
            dao.hardDelete(row.clientId)
            if (status.isSuccess()) serverChanged = true
        }
    }

    private suspend fun uploadPending() {
        for (row in dao.getPendingSync()) {
            val response = api.createWorkout(row.toRequest())
            val status = response.status
            when {
                status.isSuccess() -> {
                    serverChanged = true
                    dao.markSynced(row.clientId, response.body<WorkoutResponseDto>().id)
                }
                SyncResponsePolicy.isFinalRejection(status) -> {
                    dao.markRejected(row.clientId)
                    log.w { "Workout rejected by server: HTTP ${status.value}" }
                }
                else -> {
                    log.w { "Workout upload postponed: HTTP ${status.value}" }
                    return
                }
            }
        }
    }

    private fun WorkoutSessionEntity.toRequest() = WorkoutRequestDto(
        clientId = clientId,
        workoutType = workoutType,
        startedAt = startedAt,
        endedAt = endedAt,
        activeDurationS = activeDurationS,
        pausedDurationS = pausedDurationS,
        timezone = timezone,
        steps = steps,
        distanceM = distanceM,
        gpsCoveredS = gpsCoveredS,
        peakSpeedKmh = peakSpeedKmh,
        metricSources = MetricSourcesDto(steps = stepsSource, distance = distanceSource),
        weightKg = weightKg,
        metUsed = metUsed,
        activeKcal = activeKcal,
        calcVersion = calcVersion,
        catalogVersion = catalogVersion,
        platform = platformName
    )
}