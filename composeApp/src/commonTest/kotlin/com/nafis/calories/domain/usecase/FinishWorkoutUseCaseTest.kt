package com.nafis.calories.domain.usecase

import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.SpeedMet
import com.nafis.calories.domain.model.SpeedRange
import com.nafis.calories.domain.model.PauseEvent
import com.nafis.calories.domain.model.PauseKind
import com.nafis.calories.domain.model.WorkoutMetrics
import com.nafis.calories.domain.model.WorkoutRecording
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.model.WorkoutTracking
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.domain.repository.WorkoutRepository
import com.nafis.calories.testing.FakeProfileRepository
import com.nafis.calories.testing.testProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FinishWorkoutUseCaseTest {

    private val repository = RecordingWorkoutRepository()
    private val profiles = FakeProfileRepository(testProfile(weightKg = 70.0))
    private val finish = FinishWorkoutUseCase(repository, profiles)

    private val yoga = WorkoutType(key = "yoga", name = "Yoga", tracking = WorkoutTracking.TIMED, met = 2.3)
    private val treadmill = WorkoutType(
        key = "treadmill",
        name = "Treadmill",
        tracking = WorkoutTracking.STEPS,
        met = 3.8,
        validSpeed = SpeedRange(1.0, 25.0),
        speedMets = listOf(SpeedMet(2.4, 2.3), SpeedMet(5.0, 3.8), SpeedMet(8.4, 8.5))
    )

    private fun recording(activeDurationS: Long) = WorkoutRecording(
        clientId = "c1",
        type = yoga,
        catalogVersion = "compendium-2024.1",
        startedAt = 1_000,
        endedAt = 1_000 + activeDurationS * 1000,
        timezone = "Asia/Jakarta",
        metrics = WorkoutMetrics(activeDurationS = activeDurationS),
        pauses = listOf(PauseEvent(startMs = 1_000, endMs = 21_000, kind = PauseKind.BEFORE_MOVING))
    )

    @Test
    fun sessionWithoutMovementIsNotSaved() = runTest {
        assertEquals(FinishResult.NoMovement, finish(recording(activeDurationS = 0)))
        assertTrue(repository.saved.isEmpty())
    }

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
            assertEquals("met_v2", calcVersion)
            assertEquals("compendium-2024.1", catalogVersion)
            assertEquals("yoga", workoutType)
            assertEquals(20L, beforeMovingS)
            assertEquals(1820L, displayDurationS)
        }
        assertEquals(listOf(result.session), repository.saved)
    }

    @Test
    fun treadmillDistanceDrivesMetFromSpeed() = runTest {
        val result = assertIs<FinishResult.Saved>(finish(treadmillRecording().withManualDistance(2500.0)))

        with(result.session) {
            assertEquals(MetricSource.MANUAL, metrics.distanceSource)
            assertEquals(2500.0, metrics.distanceM)
            assertEquals(3.8, metUsed)
        }
    }

    @Test
    fun implausibleTreadmillDistanceIsRejectedAndNotSaved() = runTest {
        assertIs<FinishResult.Failed>(finish(treadmillRecording().withManualDistance(20_000.0)))
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun manualDistanceIsIgnoredForTypesWithoutSpeedTable() {
        val recording = recording(activeDurationS = 1800).withManualDistance(2500.0)

        assertEquals(MetricSource.NONE, recording.metrics.distanceSource)
    }

    private fun treadmillRecording() = recording(activeDurationS = 1800).copy(type = treadmill)

    private class RecordingWorkoutRepository : WorkoutRepository {
        val saved = mutableListOf<WorkoutSession>()
        override fun observeSessions(): Flow<List<WorkoutSession>> = MutableStateFlow(saved.toList())
        override suspend fun save(session: WorkoutSession): Result<Unit> {
            saved += session
            return Result.success(Unit)
        }
        override suspend fun delete(clientId: String) = Unit
    }
}
