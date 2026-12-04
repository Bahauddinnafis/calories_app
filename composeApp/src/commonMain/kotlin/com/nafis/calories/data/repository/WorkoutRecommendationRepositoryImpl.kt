package com.nafis.calories.data.repository

import com.nafis.calories.data.remote.api.CaloriesApi
import com.nafis.calories.data.remote.dto.WorkoutRecommendationDto
import com.nafis.calories.data.remote.dto.WorkoutRecommendationsResponseDto
import com.nafis.calories.data.sync.WorkoutSyncEvents
import com.nafis.calories.domain.model.WorkoutIntensity
import com.nafis.calories.domain.model.WorkoutRecommendation
import com.nafis.calories.domain.model.WorkoutRecommendations
import com.nafis.calories.domain.repository.WorkoutRecommendationRepository
import io.ktor.client.call.body
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlin.coroutines.cancellation.CancellationException

class WorkoutRecommendationRepositoryImpl(
    private val api: CaloriesApi,
    events: WorkoutSyncEvents
) : WorkoutRecommendationRepository {

    override val serverHistoryChanged: Flow<Unit> = events.serverHistoryChanged

    override suspend fun fetch(availableMinutes: Int): Result<WorkoutRecommendations> = try {
        val response = api.getWorkoutRecommendations(availableMinutes)
        if (response.status.isSuccess()) {
            val body = response.body<WorkoutRecommendationsResponseDto>()
            Result.success(
                WorkoutRecommendations(
                    availableMinutes = body.availableMinutes ?: availableMinutes,
                    recoveryMode = body.recoveryMode == true,
                    items = body.recommendations.orEmpty().mapNotNull { it.toDomain() }
                )
            )
        } else {
            Result.failure(Exception(LOAD_FAILED_MESSAGE))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(Exception(OFFLINE_MESSAGE))
    }

    private fun WorkoutRecommendationDto.toDomain(): WorkoutRecommendation? {
        val type = workoutType?.takeIf { it.isNotBlank() } ?: return null
        val minutes = durationMin?.takeIf { it > 0 } ?: return null
        return WorkoutRecommendation(
            workoutType = type,
            name = name?.takeIf { it.isNotBlank() } ?: type,
            durationMin = minutes,
            intensity = WorkoutIntensity.fromKey(intensity),
            estimatedKcal = estimatedKcal?.coerceAtLeast(0.0) ?: 0.0,
            reason = reason?.takeIf { it.isNotBlank() }
        )
    }

    private companion object {
        const val LOAD_FAILED_MESSAGE = "Saran olahraga belum bisa dimuat."
        const val OFFLINE_MESSAGE = "Tidak dapat terhubung. Periksa koneksi internet kamu."
    }
}