package com.nafis.calories.data.workout

import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.LocationFix
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GpsTrackAccumulatorTest {

    private fun fix(second: Long, northM: Double, accuracyM: Double = 5.0) = LocationFix(
        timeMs = START_MS + second * 1000,
        latitude = BASE_LAT + northM / METERS_PER_DEGREE_LAT,
        longitude = BASE_LON,
        accuracyM = accuracyM
    )

    private fun track(fixes: List<LocationFix>, isRunning: Boolean = true, limitKmh: Double? = WALKING_LIMIT_KMH) =
        fixes.fold(GpsTrackState()) { state, fix -> GpsTrackAccumulator.onFix(state, fix, isRunning, limitKmh) }

    @Test
    fun steadyWalkAccumulatesDistanceAndCoverage() {
        val state = track((0L..60L).map { fix(it, northM = it * 2.0) })

        assertEquals(120.0, state.distanceM, 0.01)
        assertEquals(60_000L, state.coveredMs)
        assertEquals(7.2, state.peakSpeedKmh!!, 0.01)
    }

    @Test
    fun singleNoisyFixDoesNotInflatePeakSpeed() {
        val state = track((0L..40L).map { fix(it, northM = it * 1.4 + if (it == 30L) 3.0 else 0.0) })

        assertTrue(state.peakSpeedKmh!! < 7.0)
    }

    @Test
    fun inaccurateFixesAreIgnored() {
        val state = track((0L..30L).map { fix(it, northM = it * 2.0, accuracyM = 30.0) })

        assertEquals(0.0, state.distanceM)
        assertEquals(0L, state.coveredMs)
    }

    @Test
    fun gapLongerThanFifteenSecondsIsNotBridged() {
        val beforeGap = (0L..5L).map { fix(it, northM = it * 2.0) }
        val afterGap = (25L..28L).map { fix(it, northM = 50.0 + (it - 25) * 2.0) }

        val state = track(beforeGap + afterGap)

        assertEquals(12.0, state.distanceM, 0.01)
        assertEquals(8_000L, state.coveredMs)
    }

    @Test
    fun jumpFasterThanSpeedLimitIsRejected() {
        val state = track(listOf(fix(0, 0.0), fix(1, 100.0), fix(2, 4.0)))

        assertEquals(0.0, state.distanceM)
        assertNull(state.peakSpeedKmh)
        assertEquals(2_000L, state.coveredMs)
    }

    @Test
    fun nothingIsCountedWhilePaused() {
        val state = track((0L..30L).map { fix(it, northM = it * 2.0) }, isRunning = false)

        assertEquals(0.0, state.distanceM)
        assertEquals(0L, state.coveredMs)
    }

    @Test
    fun standingStillJitterAddsNoDistance() {
        val state = track((0L..20L).map { fix(it, northM = if (it % 2 == 0L) 0.0 else 2.0, accuracyM = 10.0) })

        assertEquals(0.0, state.distanceM)
        assertEquals(20_000L, state.coveredMs)
    }

    @Test
    fun signalReflectsRecentFixQuality() {
        val now = START_MS + 1_000
        assertEquals(GpsSignal.NONE, GpsTrackAccumulator.signal(GpsTrackState(), now))

        val good = track(listOf(fix(0, 0.0), fix(1, 2.0)))
        assertEquals(GpsSignal.GOOD, GpsTrackAccumulator.signal(good, now))

        val weak = GpsTrackAccumulator.onFix(good, fix(15, 2.0, accuracyM = 40.0), isRunning = true, speedLimitKmh = null)
        assertEquals(GpsSignal.WEAK, GpsTrackAccumulator.signal(weak, START_MS + 15_000))
    }

    private companion object {
        const val START_MS = 1_764_000_000_000L
        const val BASE_LAT = -6.2
        const val BASE_LON = 106.8
        const val METERS_PER_DEGREE_LAT = 6_371_000.0 * kotlin.math.PI / 180.0
        const val WALKING_LIMIT_KMH = 12.0
    }
}
