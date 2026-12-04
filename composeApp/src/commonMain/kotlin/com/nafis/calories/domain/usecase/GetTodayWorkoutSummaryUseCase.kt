package com.nafis.calories.domain.usecase

import com.nafis.calories.domain.model.WorkoutDaySummary
import com.nafis.calories.domain.repository.WorkoutRepository
import com.nafis.calories.utils.DayStartSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

class GetTodayWorkoutSummaryUseCase(
    private val repository: WorkoutRepository,
    private val dayStart: DayStartSource
) {

    operator fun invoke(): Flow<WorkoutDaySummary> = combine(
        repository.observeSessions(),
        dayStart.startOfToday()
    ) { sessions, startOfToday ->
        val today = sessions.filter { it.startedAt >= startOfToday }
        WorkoutDaySummary(
            burnedKcal = today.sumOf { it.activeKcal },
            activeMinutes = (today.sumOf { it.metrics.activeDurationS } / SECONDS_PER_MINUTE).toInt(),
            sessionCount = today.size
        )
    }.distinctUntilChanged()

    private companion object {
        const val SECONDS_PER_MINUTE = 60L
    }
}