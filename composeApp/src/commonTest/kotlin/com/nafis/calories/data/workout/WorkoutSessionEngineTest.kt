package com.nafis.calories.data.workout

import com.nafis.calories.domain.model.CalorieBurnCalculator
import com.nafis.calories.domain.model.LocationFix
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.PauseEvent
import com.nafis.calories.domain.model.PauseKind
import com.nafis.calories.domain.model.SpeedFormula
import com.nafis.calories.domain.model.SpeedRange
import com.nafis.calories.domain.model.WorkoutStatus
import com.nafis.calories.domain.model.WorkoutTracking
import com.nafis.calories.domain.model.WorkoutType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WorkoutSessionEngineTest {

    private val walking = WorkoutType(
        key = "walking",
        name = "Jalan Kaki",
        tracking = WorkoutTracking.STEPS_GPS,
        met = 3.8,
        speedFormula = SpeedFormula.WALKING,
        validSpeed = SpeedRange(3.0, 8.0),
        speedLimitKmh = 12.0
    )
    private val cycling = WorkoutType(key = "cycling", name = "Bersepeda", tracking = WorkoutTracking.GPS, met = 7.0, speedLimitKmh = 60.0)
    private val yoga = WorkoutType(key = "yoga", name = "Yoga", tracking = WorkoutTracking.TIMED, met = 2.3)

    private fun started(type: WorkoutType = walking) = WorkoutSessionEngine.start(
        clientId = "c1",
        type = type,
        catalogVersion = "compendium-2024.1",
        nowMs = T0,
        timezone = "Asia/Jakarta",
        stepsSource = MetricSource.STEP_COUNTER
    )

    private fun at(seconds: Long) = T0 + seconds * 1000

    private fun fix(seconds: Long, northM: Double, accuracyM: Double = 5.0) = LocationFix(
        timeMs = at(seconds),
        latitude = BASE_LAT + northM / METERS_PER_DEGREE_LAT,
        longitude = BASE_LON,
        accuracyM = accuracyM
    )

    private fun WorkoutSessionState.steps(counter: Long, second: Long) =
        WorkoutSessionEngine.onStepCounter(this, counter, at(second))

    private fun WorkoutSessionState.tickAt(second: Long) = WorkoutSessionEngine.tick(this, at(second))

    private fun WorkoutSessionState.durationAt(second: Long) = WorkoutSessionEngine.durationMs(this, at(second)) / 1000

    private fun WorkoutSessionState.activeAt(second: Long) = WorkoutSessionEngine.activeMs(this, at(second)) / 1000

    private fun pause(fromSecond: Long, toSecond: Long, kind: PauseKind) = PauseEvent(at(fromSecond), at(toSecond), kind)

    @Test
    fun movementActivityWaitsForMovementBeforeCounting() {
        assertEquals(WorkoutStatus.AUTO_PAUSED, started(walking).status)
        assertEquals(WorkoutStatus.RUNNING, started(yoga).status)
    }

    @Test
    fun timerRunsFromStartButKcalOnlyCountsMovingTime() {
        var state = started()
        assertEquals(20L, state.durationAt(20))
        assertEquals(0L, state.activeAt(20))

        state = state.steps(1000, 20).steps(1010, 25).steps(1050, 40)

        assertEquals(42L, state.durationAt(42))
        assertEquals(22L, state.activeAt(42))
    }

    @Test
    fun midSessionStopFreezesTimerWithoutJumpingBack() {
        var state = started().steps(1000, 20).steps(1010, 25).steps(1050, 40)

        assertEquals(43L, state.durationAt(43))
        assertEquals(43L, state.durationAt(45))

        state = state.tickAt(47)
        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)
        assertEquals(43L, state.durationAt(50))
        assertEquals(23L, state.activeAt(50))
    }

    @Test
    fun recordingClassifiesEveryPause() {
        val state = started()
            .steps(1000, 20)
            .steps(1010, 25)
            .steps(1050, 40)
            .tickAt(47)
            .steps(1060, 60)
            .steps(1100, 70)
            .tickAt(80)

        val recording = WorkoutSessionEngine.recording(state, walking, at(90))

        assertEquals(
            listOf(
                pause(0, 20, PauseKind.BEFORE_MOVING),
                pause(43, 55, PauseKind.AUTO),
                pause(73, 90, PauseKind.AFTER_MOVING)
            ),
            recording.pauses
        )
        assertEquals(41L, recording.metrics.activeDurationS)
        assertEquals(49L, recording.metrics.pausedDurationS)
    }

    @Test
    fun sittingStillBurnsNothing() {
        var state = started().steps(1000, 1)
        (2L..300L).forEach { state = state.tickAt(it) }

        val metrics = WorkoutSessionEngine.metrics(state, walking, at(300))

        assertEquals(0L, metrics.activeDurationS)
        assertEquals(300L, metrics.pausedDurationS)
        assertEquals(0.0, CalorieBurnCalculator.estimate(walking, metrics, 100.0).activeKcal)
    }

    @Test
    fun stepsStartActiveTimeAndStillnessStopsItShortlyAfterLastStep() {
        var state = started()
            .steps(1000, 0)
            .steps(1010, 5)
        assertEquals(WorkoutStatus.RUNNING, state.status)

        state = state.steps(1030, 20).tickAt(25)
        assertEquals(WorkoutStatus.RUNNING, state.status)

        state = state.tickAt(27)
        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)

        state = state.steps(1040, 60).tickAt(65)
        val metrics = WorkoutSessionEngine.metrics(state, walking, at(65))

        assertEquals(29L, metrics.activeDurationS)
        assertEquals(36L, metrics.pausedDurationS)
        assertEquals(40L, metrics.steps)
    }

    @Test
    fun gpsDriftAfterStoppingDoesNotKeepWalkingSessionRunning() {
        var state = started().steps(1000, 0)
        (1L..40L).forEach { second ->
            if (second <= 10) state = state.steps(1000 + second * 2, second)
            val northM = if (second <= 10) second * 1.4 else 14.0 + if (second % 2 == 0L) 6.0 else -6.0
            state = WorkoutSessionEngine.onLocation(state, fix(second, northM, accuracyM = 10.0), walking.speedLimitKmh)
                .tickAt(second)
        }

        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)
        assertEquals(13L, WorkoutSessionEngine.metrics(state, walking, at(40)).activeDurationS)
    }

    @Test
    fun delayedStepBatchBackfillsOnlyTheTimeTheStepsNeed() {
        val state = started()
            .steps(1000, 0)
            .steps(1010, 5)
            .steps(1310, 300)

        assertEquals(WorkoutStatus.RUNNING, state.status)
        assertEquals(158L, state.activeAt(300))
        assertEquals(
            listOf(pause(8, 150, PauseKind.AUTO)),
            WorkoutSessionEngine.recording(state, walking, at(300)).pauses
        )
    }

    @Test
    fun stepsAfterRestoreDoNotBackfillTheUntrackedGap() {
        var state = started().steps(1000, 0).steps(1010, 5).tickAt(10)
        state = WorkoutSessionEngine.restore(state, at(600))

        state = state.steps(1500, 601)

        assertEquals(WorkoutStatus.RUNNING, state.status)
        assertEquals(11L, state.activeAt(603))
    }

    @Test
    fun lateBatchedStepEventDoesNotResumeAfterAutoPause() {
        var state = started()
            .steps(1000, 0)
            .steps(1010, 5)
            .steps(1030, 20)
            .tickAt(33)
        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)

        state = state.steps(1035, 19)

        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)
        assertEquals(35L, WorkoutSessionEngine.steps(state))
    }

    @Test
    fun displayedTimeStopsThreeSecondsAfterLastStep() {
        val state = started()
            .steps(1000, 0)
            .steps(1010, 5)
            .steps(1030, 20)

        assertEquals(at(13), WorkoutSessionEngine.displayTimeMs(state.copy(lastMovementMs = at(10)), at(30)))
        assertEquals(at(23), WorkoutSessionEngine.displayTimeMs(state, at(30)))
        assertEquals(at(22), WorkoutSessionEngine.displayTimeMs(state, at(22)))
        assertEquals(21L, state.activeAt(30))
    }

    @Test
    fun walkingWithoutStepDataFallsBackToGpsMovement() {
        var state = started()
        (1L..8L).forEach { second ->
            state = WorkoutSessionEngine.onLocation(state, fix(second, second * 1.5), walking.speedLimitKmh)
        }

        assertEquals(WorkoutStatus.RUNNING, state.status)
    }

    @Test
    fun repeatedCounterValueIsNotMovement() {
        val state = started().steps(1000, 0).steps(1000, 5)

        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)
    }

    @Test
    fun gpsDisplacementResumesGpsOnlyActivity() {
        var state = started(cycling)
        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)

        state = WorkoutSessionEngine.onLocation(state, fix(1, 0.0), cycling.speedLimitKmh)
        state = WorkoutSessionEngine.onLocation(state, fix(2, 3.0), cycling.speedLimitKmh)
        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)

        state = WorkoutSessionEngine.onLocation(state, fix(5, 25.0), cycling.speedLimitKmh)
        assertEquals(WorkoutStatus.RUNNING, state.status)

        (6L..20L).forEach { second ->
            state = WorkoutSessionEngine.onLocation(state, fix(second, 25.0 + (second - 5) * 6.0), cycling.speedLimitKmh).tickAt(second)
        }
        assertEquals(WorkoutStatus.RUNNING, state.status)
        assertEquals(15L, WorkoutSessionEngine.metrics(state, cycling, at(20)).activeDurationS)
    }

    @Test
    fun gpsJitterWhileSittingDoesNotResume() {
        var state = started(cycling)
        (1L..60L).forEach { second ->
            state = WorkoutSessionEngine.onLocation(state, fix(second, if (second % 2 == 0L) 0.0 else 4.0, accuracyM = 10.0), cycling.speedLimitKmh)
                .tickAt(second)
        }

        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)
        assertEquals(0L, WorkoutSessionEngine.metrics(state, cycling, at(60)).activeDurationS)
    }

    @Test
    fun manualResumeOfMovementActivityWaitsForMovement() {
        var state = started().steps(1000, 0).steps(1010, 5)
        state = WorkoutSessionEngine.pause(state, at(8))
        state = WorkoutSessionEngine.resume(state, at(20))

        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)
    }

    @Test
    fun pausedTimeIsNotActiveTime() {
        var state = started(yoga)
        state = WorkoutSessionEngine.pause(state, at(60))
        state = WorkoutSessionEngine.resume(state, at(90))

        val metrics = WorkoutSessionEngine.metrics(state, yoga, at(150))

        assertEquals(120L, metrics.activeDurationS)
        assertEquals(30L, metrics.pausedDurationS)
        assertEquals(listOf(pause(60, 90, PauseKind.MANUAL)), WorkoutSessionEngine.recording(state, yoga, at(150)).pauses)
    }

    @Test
    fun stepsTakenWhileManuallyPausedAreNotCounted() {
        var state = started()
            .steps(1000, 0)
            .steps(1100, 10)
        state = WorkoutSessionEngine.pause(state, at(20))
        state = state.steps(1150, 30)
        state = WorkoutSessionEngine.resume(state, at(40))
        state = state.steps(1200, 50)

        assertEquals(150L, WorkoutSessionEngine.steps(state))
    }

    @Test
    fun stepCounterResetAfterRebootKeepsCountedSteps() {
        val state = started()
            .steps(1000, 0)
            .steps(1100, 10)
            .steps(20, 20)
            .steps(50, 30)

        assertEquals(150L, WorkoutSessionEngine.steps(state))
    }

    @Test
    fun stepsAreNullWithoutAnyCounterReading() {
        val metrics = WorkoutSessionEngine.metrics(started(), walking, at(120))

        assertNull(metrics.steps)
        assertEquals(MetricSource.NONE, metrics.stepsSource)
    }

    @Test
    fun timedActivityIgnoresSteps() {
        val state = started(yoga).steps(1000, 0).steps(1100, 10)

        val metrics = WorkoutSessionEngine.metrics(state, yoga, at(120))

        assertNull(metrics.steps)
        assertNull(metrics.distanceM)
        assertEquals(MetricSource.NONE, metrics.distanceSource)
    }

    @Test
    fun longProcessGapIsUntrackedTime() {
        var state = WorkoutSessionEngine.heartbeat(started(yoga), at(60))
        state = WorkoutSessionEngine.restore(state, at(600))

        val metrics = WorkoutSessionEngine.metrics(state, yoga, at(660))

        assertEquals(120L, metrics.activeDurationS)
        assertEquals(0L, metrics.pausedDurationS)
    }

    @Test
    fun restoredMovementActivityWaitsForMovement() {
        var state = started().steps(1000, 0).steps(1010, 5).tickAt(10)
        state = WorkoutSessionEngine.restore(state, at(600))

        assertEquals(WorkoutStatus.AUTO_PAUSED, state.status)
    }

    @Test
    fun shortProcessGapIsTreatedAsContinuous() {
        var state = WorkoutSessionEngine.heartbeat(started(yoga), at(60))
        state = WorkoutSessionEngine.restore(state, at(80))

        assertEquals(80L, WorkoutSessionEngine.metrics(state, yoga, at(80)).activeDurationS)
    }

    @Test
    fun sessionEndsAtPauseStartAfterTwoHoursOfPause() {
        val state = WorkoutSessionEngine.pause(started(yoga), at(600))

        assertNull(WorkoutSessionEngine.autoEndAt(state, at(600) + WorkoutSessionEngine.MAX_PAUSE_MS - 1))
        assertEquals(at(600), WorkoutSessionEngine.autoEndAt(state, at(600) + WorkoutSessionEngine.MAX_PAUSE_MS))

        val recording = WorkoutSessionEngine.recording(state, yoga, at(600))
        assertEquals(600L, recording.metrics.activeDurationS)
        assertEquals(0L, recording.metrics.pausedDurationS)
    }

    @Test
    fun forgottenSessionWaitingForMovementEndsAfterTwoHours() {
        assertEquals(T0, WorkoutSessionEngine.autoEndAt(started(), T0 + WorkoutSessionEngine.MAX_PAUSE_MS))
    }

    @Test
    fun sessionEndsWhenTotalPauseReachesSixHours() {
        val state = WorkoutSessionEngine.pause(started(yoga).copy(pausedMs = 5 * 60 * 60 * 1000L), at(600))
        val oneHourMs = 60 * 60 * 1000L

        assertNull(WorkoutSessionEngine.autoEndAt(state, at(600) + oneHourMs - 1))
        assertEquals(at(600), WorkoutSessionEngine.autoEndAt(state, at(600) + oneHourMs))
    }

    @Test
    fun sessionEndsAfterTwelveHours() {
        assertEquals(
            T0 + WorkoutSessionEngine.MAX_ELAPSED_MS,
            WorkoutSessionEngine.autoEndAt(started(yoga), T0 + WorkoutSessionEngine.MAX_ELAPSED_MS)
        )
    }

    @Test
    fun reliableGpsIsReportedAsGpsDistance() {
        val state = started().copy(
            status = WorkoutStatus.RUNNING,
            movementGated = false,
            track = GpsTrackState(distanceM = 2500.0, coveredMs = 1_800_000, peakSpeedKmh = 6.1)
        )

        val metrics = WorkoutSessionEngine.metrics(state, walking, at(1800))

        assertEquals(2500.0, metrics.distanceM)
        assertEquals(1800L, metrics.gpsCoveredS)
        assertEquals(6.1, metrics.peakSpeedKmh)
        assertEquals(MetricSource.GPS, metrics.distanceSource)
    }

    @Test
    fun lowGpsCoverageReportsEstimatedDistance() {
        val state = started().copy(
            status = WorkoutStatus.RUNNING,
            movementGated = false,
            track = GpsTrackState(distanceM = 2500.0, coveredMs = 1_000_000)
        )

        val metrics = WorkoutSessionEngine.metrics(state, walking, at(1800))

        assertEquals(2500.0, metrics.distanceM)
        assertNull(metrics.gpsCoveredS)
        assertEquals(MetricSource.ESTIMATED, metrics.distanceSource)
        assertEquals(3.8, CalorieBurnCalculator.estimate(walking, metrics, 70.0).met)
    }

    @Test
    fun gpsWithoutDistanceReportsNoDistance() {
        val state = started().copy(
            status = WorkoutStatus.RUNNING,
            movementGated = false,
            track = GpsTrackState(distanceM = 0.0, coveredMs = 100_000)
        )

        val metrics = WorkoutSessionEngine.metrics(state, walking, at(1800))

        assertNull(metrics.distanceM)
        assertEquals(MetricSource.NONE, metrics.distanceSource)
    }

    private companion object {
        const val T0 = 1_764_000_000_000L
        const val BASE_LAT = -6.2
        const val BASE_LON = 106.8
        const val METERS_PER_DEGREE_LAT = 6_371_000.0 * kotlin.math.PI / 180.0
    }
}
