package com.nafis.calories.domain.model

import kotlin.math.roundToLong

object CalorieBurnCalculator {

    const val CALC_VERSION = "met_v2"
    const val MIN_GPS_COVERAGE = 0.8

    private const val RESTING_MET = 1.0
    private const val SECONDS_PER_HOUR = 3600.0
    private const val MPS_TO_KMH = 3.6

    fun estimate(type: WorkoutType, metrics: WorkoutMetrics, weightKg: Double): CalorieEstimate {
        val speed = speedKmh(metrics)?.takeIf { type.speedMets.isNotEmpty() }
        val met = speed?.let { metAtSpeed(type, it) } ?: type.met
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

    fun speedKmh(metrics: WorkoutMetrics): Double? {
        val distance = metrics.distanceM ?: return null
        return when (metrics.distanceSource) {
            MetricSource.GPS ->
                if (hasReliableGps(metrics)) distance.coerceAtLeast(0.0) * MPS_TO_KMH / (metrics.gpsCoveredS ?: return null) else null
            MetricSource.MANUAL ->
                if (distance > 0 && metrics.activeDurationS > 0) distance * MPS_TO_KMH / metrics.activeDurationS else null
            else -> null
        }
    }

    private fun metAtSpeed(type: WorkoutType, speedKmh: Double): Double {
        val speed = type.validSpeed?.let { speedKmh.coerceAtMost(it.maxKmh) } ?: speedKmh
        var previousSpeed = 0.0
        var previousMet = RESTING_MET
        for (point in type.speedMets) {
            if (speed <= point.kmh) {
                return previousMet + (speed - previousSpeed) / (point.kmh - previousSpeed) * (point.met - previousMet)
            }
            previousSpeed = point.kmh
            previousMet = point.met
        }
        return previousMet
    }

    private fun Double.roundTo(decimals: Int): Double {
        var factor = 1.0
        repeat(decimals) { factor *= 10 }
        return (this * factor).roundToLong() / factor
    }
}