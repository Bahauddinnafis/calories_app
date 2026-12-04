package com.nafis.calories.domain.usecase

import com.nafis.calories.data.repository.WorkoutRepositoryImpl
import com.nafis.calories.data.sync.SyncTrigger
import com.nafis.calories.domain.model.WorkoutDaySummary
import com.nafis.calories.testing.FakeWorkoutSessionDao
import com.nafis.calories.testing.TestClock
import com.nafis.calories.testing.fixedDayStart
import com.nafis.calories.testing.workoutSession
import com.nafis.calories.utils.DailyTotals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GetTodayWorkoutSummaryUseCaseTest {

    private val clock = TestClock()
    private val repository = WorkoutRepositoryImpl(FakeWorkoutSessionDao(), clock, SyncTrigger())
    private val summary = GetTodayWorkoutSummaryUseCase(repository, fixedDayStart(clock))

    @Test
    fun onlyTodaysVisibleSessionsAreSummed() = runTest {
        val startOfToday = DailyTotals.startOfDay(clock.now().toEpochMilliseconds())
        repository.save(workoutSession("yesterday", startedAt = startOfToday - 60_000, activeKcal = 500.0))
        repository.save(workoutSession("morning", startedAt = startOfToday + 1_000, activeDurationS = 1800, activeKcal = 120.5))
        repository.save(workoutSession("noon", startedAt = startOfToday + 2_000, activeDurationS = 930, activeKcal = 80.0))
        repository.save(workoutSession("deleted", startedAt = startOfToday + 3_000, activeKcal = 300.0))
        repository.delete("deleted")

        assertEquals(
            WorkoutDaySummary(burnedKcal = 200.5, activeMinutes = 45, sessionCount = 2),
            summary().first()
        )
    }

    @Test
    fun emptyHistoryGivesZeroSummary() = runTest {
        assertEquals(WorkoutDaySummary(), summary().first())
    }
}
