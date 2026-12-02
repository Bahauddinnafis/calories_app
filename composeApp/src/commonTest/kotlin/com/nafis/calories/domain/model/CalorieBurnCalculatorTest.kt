package com.nafis.calories.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CalorieBurnCalculatorTest {

    private val walking = WorkoutType(
        key = "walking",
        name = "Jalan Kaki",
        tracking = WorkoutTracking.STEPS_GPS,
        met = 3.8,
        speedFormula = SpeedFormula.WALKING,
        validSpeed = SpeedRange(3.0, 8.0)
    )
    private val briskWalking = walking.copy(key = "brisk_walking", met = 4.8)
    private val jogging = WorkoutType(
        key = "jogging",
        name = "Jogging",
        tracking = WorkoutTracking.STEPS_GPS,
        met = 7.5,
        speedFormula = SpeedFormula.RUNNING,
        validSpeed = SpeedRange(6.0, 12.0)
    )
    private val running = jogging.copy(key = "running", met = 9.3, validSpeed = SpeedRange(8.0, 24.0))
    private val cycling = WorkoutType(key = "cycling", name = "Bersepeda", tracking = WorkoutTracking.GPS, met = 7.0)
    private val yoga = WorkoutType(key = "yoga", name = "Yoga", tracking = WorkoutTracking.TIMED, met = 2.3)

    private fun gps(distanceM: Double, coveredS: Long = DURATION_S) = WorkoutMetrics(
        activeDurationS = DURATION_S,
        distanceM = distanceM,
        gpsCoveredS = coveredS,
        distanceSource = MetricSource.GPS
    )

    private fun assertEstimate(expectedMet: Double, expectedKcal: Double, actual: CalorieEstimate) {
        assertEquals(expectedMet, actual.met, "met")
        assertEquals(expectedKcal, actual.activeKcal, "activeKcal")
    }

    @Test
    fun vector1_walkingAtFiveKmh() {
        assertEstimate(3.381, 83.3, CalorieBurnCalculator.estimate(walking, gps(2500.0), WEIGHT_KG))
    }

    @Test
    fun vector2_briskWalkingAtSixAndHalfKmh() {
        assertEstimate(4.095, 108.3, CalorieBurnCalculator.estimate(briskWalking, gps(3250.0), WEIGHT_KG))
    }

    @Test
    fun vector3_joggingAtEightKmh() {
        assertEstimate(8.619, 266.7, CalorieBurnCalculator.estimate(jogging, gps(4000.0), WEIGHT_KG))
    }

    @Test
    fun vector4_runningAtTenKmh() {
        assertEstimate(10.524, 333.3, CalorieBurnCalculator.estimate(running, gps(5000.0), WEIGHT_KG))
    }

    @Test
    fun vector5_walkingAboveRangeIsClampedToUpperBound() {
        assertEstimate(4.810, 133.3, CalorieBurnCalculator.estimate(walking, gps(4500.0), WEIGHT_KG))
    }

    @Test
    fun vector6_walkingWithoutDistanceUsesCatalogMet() {
        val estimate = CalorieBurnCalculator.estimate(walking, WorkoutMetrics(activeDurationS = DURATION_S), WEIGHT_KG)

        assertEstimate(3.8, 98.0, estimate)
        assertFalse(estimate.isSpeedBased)
    }

    @Test
    fun vector7_estimatedDistanceUsesCatalogMet() {
        val metrics = WorkoutMetrics(
            activeDurationS = DURATION_S,
            distanceM = 3000.0,
            distanceSource = MetricSource.ESTIMATED
        )

        assertEstimate(7.5, 227.5, CalorieBurnCalculator.estimate(jogging, metrics, WEIGHT_KG))
    }

    @Test
    fun vector8_timedActivityUsesCatalogMet() {
        assertEstimate(2.3, 45.5, CalorieBurnCalculator.estimate(yoga, WorkoutMetrics(activeDurationS = DURATION_S), WEIGHT_KG))
    }

    @Test
    fun vector9_walkingBelowRangeIsNotRaised() {
        assertEstimate(1.571, 20.0, CalorieBurnCalculator.estimate(walking, gps(600.0), WEIGHT_KG))
    }

    @Test
    fun vector10_noMovementBurnsNothing() {
        assertEstimate(1.0, 0.0, CalorieBurnCalculator.estimate(walking, gps(0.0), WEIGHT_KG))
    }

    @Test
    fun vector11_speedUsesGpsCoveredTimeButKcalUsesActiveTime() {
        val estimate = CalorieBurnCalculator.estimate(walking, gps(2000.0, coveredS = 1500), WEIGHT_KG)

        assertEstimate(3.286, 80.0, estimate)
        assertTrue(estimate.isSpeedBased)
    }

    @Test
    fun gpsCoverageBelowEightyPercentFallsBackToCatalogMet() {
        val estimate = CalorieBurnCalculator.estimate(walking, gps(2000.0, coveredS = 1400), WEIGHT_KG)

        assertEstimate(3.8, 98.0, estimate)
        assertFalse(estimate.isSpeedBased)
    }

    @Test
    fun gpsActivityWithoutSpeedFormulaUsesCatalogMet() {
        assertEstimate(7.0, 210.0, CalorieBurnCalculator.estimate(cycling, gps(9000.0), WEIGHT_KG))
    }

    @Test
    fun zeroDurationBurnsNothing() {
        val estimate = CalorieBurnCalculator.estimate(yoga, WorkoutMetrics(activeDurationS = 0), WEIGHT_KG)

        assertEquals(0.0, estimate.activeKcal)
    }

    private companion object {
        const val WEIGHT_KG = 70.0
        const val DURATION_S = 1800L
    }
}
