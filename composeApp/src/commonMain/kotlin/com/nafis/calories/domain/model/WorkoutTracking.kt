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
    val hasMoved: Boolean,
    val durationS: Long,
    val activeDurationS: Long,
    val steps: Long?,
    val distanceM: Double?,
    val currentSpeedKmh: Double?,
    val gpsSignal: GpsSignal?,
    val activeKcal: Double
) {
    val isTimerRunning: Boolean
        get() = status == WorkoutStatus.RUNNING || (status == WorkoutStatus.AUTO_PAUSED && !hasMoved)

    val isWaitingForFirstMove: Boolean
        get() = status == WorkoutStatus.AUTO_PAUSED && !hasMoved

    val isAutoPaused: Boolean
        get() = status == WorkoutStatus.AUTO_PAUSED && hasMoved
}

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
    val metrics: WorkoutMetrics,
    val pauses: List<PauseEvent> = emptyList()
) {
    fun withManualDistance(distanceM: Double?): WorkoutRecording =
        if (distanceM == null || !type.acceptsManualDistance) {
            this
        } else {
            copy(metrics = metrics.copy(distanceM = distanceM, gpsCoveredS = null, distanceSource = MetricSource.MANUAL))
        }
}

sealed interface FinishResult {
    data class Saved(val session: WorkoutSession) : FinishResult
    data object TooShort : FinishResult
    data object NoMovement : FinishResult
    data class Failed(val message: String) : FinishResult
}