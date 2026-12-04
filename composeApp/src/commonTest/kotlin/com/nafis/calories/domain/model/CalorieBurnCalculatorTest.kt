package com.nafis.calories.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalorieBurnCalculatorTest {

    private val walking = WorkoutType(
        key = "walking",
        name = "Jalan Kaki",
        tracking = WorkoutTracking.STEPS_GPS,
        met = 3.8,
        speedFormula = SpeedFormula.WALKING,
        validSpeed = SpeedRange(3.0, 8.0),
        speedMets = listOf(SpeedMet(2.4, 2.3), SpeedMet(5.0, 3.8), SpeedMet(8.4, 8.5))
    )
    private val treadmill = WorkoutType(
        key = "treadmill",
        name = "Treadmill",
        tracking = WorkoutTracking.STEPS,
        met = 3.8,
        validSpeed = SpeedRange(1.0, 25.0),
        speedMets = walking.speedMets
    )
    private val yoga = WorkoutType(key = "yoga", name = "Yoga", tracking = WorkoutTracking.TIMED, met = 2.3)

    private fun gps(distanceM: Double, coveredS: Long = DURATION_S) = WorkoutMetrics(
        activeDurationS = DURATION_S,
        distanceM = distanceM,
        gpsCoveredS = coveredS,
        distanceSource = MetricSource.GPS
    )

    @Test
    fun speedOnAnAnchorUsesItsMet() {
        val estimate = CalorieBurnCalculator.estimate(walking, gps(2500.0), WEIGHT_KG)

        assertEquals(3.8, estimate.met)
        assertEquals(98.0, estimate.activeKcal)
        assertTrue(estimate.isSpeedBased)
    }

    @Test
    fun speedBelowFirstAnchorInterpolatesFromRest() {
        assertEquals(1.65, CalorieBurnCalculator.estimate(walking, gps(600.0), WEIGHT_KG).met)
    }

    @Test
    fun zeroDistanceOnReliableGpsBurnsNothing() {
        val estimate = CalorieBurnCalculator.estimate(walking, gps(0.0), WEIGHT_KG)

        assertEquals(1.0, estimate.met)
        assertEquals(0.0, estimate.activeKcal)
    }

    @Test
    fun speedAboveValidRangeIsClampedToUpperBound() {
        assertEquals(7.947, CalorieBurnCalculator.estimate(walking, gps(4500.0), WEIGHT_KG).met)
    }

    @Test
    fun gpsCoverageBelowEightyPercentFallsBackToCatalogMet() {
        val estimate = CalorieBurnCalculator.estimate(walking, gps(2000.0, coveredS = 1400), WEIGHT_KG)

        assertEquals(3.8, estimate.met)
        assertFalse(estimate.isSpeedBased)
    }

    @Test
    fun estimatedDistanceUsesCatalogMet() {
        val metrics = WorkoutMetrics(activeDurationS = DURATION_S, distanceM = 3000.0, distanceSource = MetricSource.ESTIMATED)

        assertEquals(3.8, CalorieBurnCalculator.estimate(walking, metrics, WEIGHT_KG).met)
    }

    @Test
    fun manualDistanceSpeedUsesActiveTime() {
        val metrics = WorkoutMetrics(activeDurationS = DURATION_S, distanceM = 2500.0, distanceSource = MetricSource.MANUAL)

        assertEquals(5.0, CalorieBurnCalculator.speedKmh(metrics)!!, 0.0001)
        assertEquals(3.8, CalorieBurnCalculator.estimate(treadmill, metrics, WEIGHT_KG).met)
    }

    @Test
    fun typeWithoutSpeedTableIgnoresSpeed() {
        val estimate = CalorieBurnCalculator.estimate(yoga, gps(5000.0), WEIGHT_KG)

        assertEquals(2.3, estimate.met)
        assertFalse(estimate.isSpeedBased)
    }

    @Test
    fun missingDistanceHasNoSpeed() {
        assertNull(CalorieBurnCalculator.speedKmh(WorkoutMetrics(activeDurationS = DURATION_S)))
    }

    @Test
    fun zeroDurationBurnsNothing() {
        assertEquals(0.0, CalorieBurnCalculator.estimate(yoga, WorkoutMetrics(activeDurationS = 0), WEIGHT_KG).activeKcal)
    }

    private companion object {
        const val WEIGHT_KG = 70.0
        const val DURATION_S = 1800L
    }
}
