package com.nafis.calories.domain.usecase

import com.nafis.calories.domain.model.WorkoutDaySummary
import com.nafis.calories.domain.repository.WorkoutRepository
import com.nafis.calories.utils.DailyTotals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

class GetTodayWorkoutSummaryUseCase(
    private val repository: WorkoutRepository,
    private val clock: Clock
) {

    operator fun invoke(): Flow<WorkoutDaySummary> = repository.observeSessions()
        .map { sessions ->
            val startOfToday = DailyTotals.startOfDay(clock.now().toEpochMilliseconds())
            val today = sessions.filter { it.startedAt >= startOfToday }
            WorkoutDaySummary(
                burnedKcal = today.sumOf { it.activeKcal },
                activeMinutes = (today.sumOf { it.metrics.activeDurationS } / SECONDS_PER_MINUTE).toInt(),
                sessionCount = today.size
            )
        }
        .distinctUntilChanged()

    private companion object {
        const val SECONDS_PER_MINUTE = 60L
    }
}