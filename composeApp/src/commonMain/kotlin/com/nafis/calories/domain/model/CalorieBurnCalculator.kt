package com.nafis.calories.domain.model

import kotlin.math.roundToLong

object CalorieBurnCalculator {

    const val CALC_VERSION = "met_v1"
    const val MIN_GPS_COVERAGE = 0.8

    private const val RESTING_MET = 1.0
    private const val OXYGEN_PER_MET = 3.5
    private const val WALKING_OXYGEN_PER_SPEED = 0.1
    private const val RUNNING_OXYGEN_PER_SPEED = 0.2
    private const val SECONDS_PER_HOUR = 3600.0
    private const val SECONDS_PER_MINUTE = 60.0
    private const val METERS_PER_KM = 1000.0
    private const val MINUTES_PER_HOUR = 60.0

    fun estimate(type: WorkoutType, metrics: WorkoutMetrics, weightKg: Double): CalorieEstimate {
        val speed = gpsSpeedMetersPerMinute(type, metrics)
        val met = speed?.let { speedBasedMet(type.speedFormula, it) } ?: type.met
        val activeHours = metrics.activeDurationS.coerceAtLeast(0) / SECONDS_PER_HOUR
        val activeKcal = (met - RESTING_MET).coerceAtLeast(0.0) * weightKg.coerceAtLeast(0.0) * activeHours
        return CalorieEstimate(
            met = met.roundTo(decimals = 3),
            activeKcal = activeKcal.roundTo(decimals = 1),
            isSpeedBased = speed != null
        )
    }

    fun hasReliableGps(metrics: WorkoutMetrics): Boolean {
        val covered = metrics.gpsCoveredS ?: return false
        return metrics.distanceSource == MetricSource.GPS &&
            metrics.distanceM != null &&
            metrics.activeDurationS > 0 &&
            covered > 0 &&
            covered >= metrics.activeDurationS * MIN_GPS_COVERAGE
    }

    private fun gpsSpeedMetersPerMinute(type: WorkoutType, metrics: WorkoutMetrics): Double? {
        if (type.speedFormula == SpeedFormula.NONE || !hasReliableGps(metrics)) return null
        val distance = metrics.distanceM ?: return null
        val coveredMinutes = (metrics.gpsCoveredS ?: return null) / SECONDS_PER_MINUTE
        val speed = distance.coerceAtLeast(0.0) / coveredMinutes
        val maxSpeed = type.validSpeed?.maxKmh?.let(::kmhToMetersPerMinute) ?: return speed
        return speed.coerceAtMost(maxSpeed)
    }

    private fun speedBasedMet(formula: SpeedFormula, metersPerMinute: Double): Double? {
        val oxygenPerSpeed = when (formula) {
            SpeedFormula.WALKING -> WALKING_OXYGEN_PER_SPEED
            SpeedFormula.RUNNING -> RUNNING_OXYGEN_PER_SPEED
            SpeedFormula.NONE -> return null
        }
        return (oxygenPerSpeed * metersPerMinute + OXYGEN_PER_MET) / OXYGEN_PER_MET
    }

    private fun kmhToMetersPerMinute(kmh: Double): Double = kmh * METERS_PER_KM / MINUTES_PER_HOUR

    private fun Double.roundTo(decimals: Int): Double {
        var factor = 1.0
        repeat(decimals) { factor *= 10 }
        return (this * factor).roundToLong() / factor
    }
}