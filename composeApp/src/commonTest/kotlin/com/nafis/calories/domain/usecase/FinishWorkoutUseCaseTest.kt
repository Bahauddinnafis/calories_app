package com.nafis.calories.domain.usecase

import com.nafis.calories.domain.model.DailyTargetCalculator
import com.nafis.calories.domain.model.DailyTargets
import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.Sex
import com.nafis.calories.domain.model.UserProfile
import com.nafis.calories.domain.model.WorkoutMetrics
import com.nafis.calories.domain.model.WorkoutRecording
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.model.WorkoutTracking
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.domain.repository.UserProfileRepository
import com.nafis.calories.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FinishWorkoutUseCaseTest {

    private val repository = RecordingWorkoutRepository()
    private val profiles = FakeProfileRepository(profile(weightKg = 70.0))
    private val finish = FinishWorkoutUseCase(repository, profiles)

    private val yoga = WorkoutType(key = "yoga", name = "Yoga", tracking = WorkoutTracking.TIMED, met = 2.3)

    private fun recording(activeDurationS: Long) = WorkoutRecording(
        clientId = "c1",
        type = yoga,
        catalogVersion = "compendium-2024.1",
        startedAt = 1_000,
        endedAt = 1_000 + activeDurationS * 1000,
        timezone = "Asia/Jakarta",
        metrics = WorkoutMetrics(activeDurationS = activeDurationS)
    )

    @Test
    fun sessionShorterThanOneMinuteIsNotSaved() = runTest {
        assertEquals(FinishResult.TooShort, finish(recording(activeDurationS = 59)))
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun missingProfileFails() = runTest {
        profiles.profile.value = null

        assertIs<FinishResult.Failed>(finish(recording(activeDurationS = 1800)))
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun sessionIsSavedWithWeightSnapshotAndCalories() = runTest {
        val result = assertIs<FinishResult.Saved>(finish(recording(activeDurationS = 1800)))

        with(result.session) {
            assertEquals(70.0, weightKg)
            assertEquals(2.3, metUsed)
            assertEquals(45.5, activeKcal)
            assertEquals("met_v1", calcVersion)
            assertEquals("compendium-2024.1", catalogVersion)
            assertEquals("yoga", workoutType)
        }
        assertEquals(listOf(result.session), repository.saved)
    }

    private fun profile(weightKg: Double) = UserProfile(
        userName = "Uji",
        sex = Sex.FEMALE,
        ageYears = 30,
        heightCm = 160.0,
        weightKg = weightKg,
        targetWeightKg = weightKg,
        isOnboardingCompleted = true
    )

    private class RecordingWorkoutRepository : WorkoutRepository {
        val saved = mutableListOf<WorkoutSession>()
        override fun observeSessions(): Flow<List<WorkoutSession>> = MutableStateFlow(saved.toList())
        override suspend fun save(session: WorkoutSession): Result<Unit> {
            saved += session
            return Result.success(Unit)
        }
        override suspend fun delete(clientId: String) = Unit
    }

    private class FakeProfileRepository(initial: UserProfile?) : UserProfileRepository {
        override val profile = MutableStateFlow(initial)
        override val dailyTargets: StateFlow<DailyTargets> = MutableStateFlow(DailyTargetCalculator.default)
        override fun save(profile: UserProfile) {
            this.profile.value = profile
        }
    }
}
