package com.nafis.calories.domain.model

enum class WorkoutIntensity(val key: String, val label: String) {
    LOW("low", "Ringan"),
    MODERATE("moderate", "Sedang"),
    HIGH("high", "Tinggi");

    companion object {
        fun fromKey(key: String?): WorkoutIntensity = entries.firstOrNull { it.key == key } ?: MODERATE
    }
}

data class WorkoutRecommendation(
    val workoutType: String,
    val name: String,
    val durationMin: Int,
    val intensity: WorkoutIntensity,
    val estimatedKcal: Double,
    val reason: String?
)

data class WorkoutRecommendations(
    val availableMinutes: Int,
    val recoveryMode: Boolean,
    val items: List<WorkoutRecommendation>
)