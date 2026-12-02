package com.nafis.calories.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class LocationFix(
    val timeMs: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Double
)

enum class GpsSignal { NONE, WEAK, GOOD }

@Serializable
enum class WorkoutStatus { RUNNING, PAUSED, AUTO_PAUSED }

data class ActiveWorkout(
    val clientId: String,
    val type: WorkoutType,
    val startedAt: Long,
    val status: WorkoutStatus,
    val activeDurationS: Long,
    val steps: Long?,
    val distanceM: Double?,
    val currentSpeedKmh: Double?,
    val gpsSignal: GpsSignal?,
    val activeKcal: Double
)

sealed interface TrackerState {
    data object Idle : TrackerState
    data class Active(val workout: ActiveWorkout) : TrackerState
}

data class WorkoutRecording(
    val clientId: String,
    val type: WorkoutType,
    val catalogVersion: String,
    val startedAt: Long,
    val endedAt: Long,
    val timezone: String,
    val metrics: WorkoutMetrics
)

sealed interface FinishResult {
    data class Saved(val session: WorkoutSession) : FinishResult
    data object TooShort : FinishResult
    data class Failed(val message: String) : FinishResult
}