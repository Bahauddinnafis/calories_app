package com.nafis.calories.domain.model

enum class WorkoutTracking(val key: String, val usesSteps: Boolean, val usesGps: Boolean) {
    STEPS_GPS("steps_gps", usesSteps = true, usesGps = true),
    GPS("gps", usesSteps = false, usesGps = true),
    STEPS("steps", usesSteps = true, usesGps = false),
    TIMED("timed", usesSteps = false, usesGps = false);

    companion object {
        fun fromKey(key: String?): WorkoutTracking? = entries.firstOrNull { it.key == key }
    }
}

enum class SpeedFormula(val key: String) {
    WALKING("walking"),
    RUNNING("running"),
    NONE("none");

    companion object {
        fun fromKey(key: String?): SpeedFormula = entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class MetricSource(val key: String) {
    STEP_COUNTER("step_counter"),
    PEDOMETER("pedometer"),
    GPS("gps"),
    ESTIMATED("estimated"),
    NONE("none");

    companion object {
        fun fromKey(key: String?): MetricSource = entries.firstOrNull { it.key == key } ?: NONE
    }
}

data class SpeedRange(val minKmh: Double, val maxKmh: Double)

data class WorkoutType(
    val key: String,
    val name: String,
    val tracking: WorkoutTracking,
    val met: Double,
    val speedFormula: SpeedFormula = SpeedFormula.NONE,
    val validSpeed: SpeedRange? = null,
    val speedLimitKmh: Double? = null,
    val compendiumCode: String? = null
)

data class WorkoutCatalog(
    val version: String,
    val types: List<WorkoutType>
) {
    fun find(key: String): WorkoutType? = types.firstOrNull { it.key == key }

    companion object {
        val EMPTY = WorkoutCatalog(version = "", types = emptyList())
    }
}

data class WorkoutMetrics(
    val activeDurationS: Long,
    val pausedDurationS: Long = 0,
    val steps: Long? = null,
    val distanceM: Double? = null,
    val gpsCoveredS: Long? = null,
    val peakSpeedKmh: Double? = null,
    val stepsSource: MetricSource = MetricSource.NONE,
    val distanceSource: MetricSource = MetricSource.NONE
)

data class CalorieEstimate(
    val met: Double,
    val activeKcal: Double,
    val isSpeedBased: Boolean
)

data class WorkoutSession(
    val clientId: String,
    val workoutType: String,
    val workoutName: String,
    val startedAt: Long,
    val endedAt: Long,
    val timezone: String,
    val metrics: WorkoutMetrics,
    val weightKg: Double,
    val metUsed: Double,
    val activeKcal: Double,
    val calcVersion: String,
    val catalogVersion: String
)

data class WorkoutDaySummary(
    val burnedKcal: Double = 0.0,
    val activeMinutes: Int = 0,
    val sessionCount: Int = 0
)