package com.nafis.calories.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WorkoutRequestDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("workout_type") val workoutType: String,
    @SerialName("started_at") val startedAt: Long,
    @SerialName("ended_at") val endedAt: Long,
    @SerialName("active_duration_s") val activeDurationS: Long,
    @SerialName("paused_duration_s") val pausedDurationS: Long,
    @SerialName("timezone") val timezone: String,
    @SerialName("steps") val steps: Long?,
    @SerialName("distance_m") val distanceM: Double?,
    @SerialName("gps_covered_s") val gpsCoveredS: Long?,
    @SerialName("peak_speed_kmh") val peakSpeedKmh: Double?,
    @SerialName("metric_sources") val metricSources: MetricSourcesDto,
    @SerialName("weight_kg") val weightKg: Double,
    @SerialName("met_used") val metUsed: Double,
    @SerialName("active_kcal") val activeKcal: Double,
    @SerialName("calc_version") val calcVersion: String,
    @SerialName("catalog_version") val catalogVersion: String,
    @SerialName("platform") val platform: String
)

@Serializable
data class MetricSourcesDto(
    @SerialName("steps") val steps: String,
    @SerialName("distance") val distance: String
)

@Serializable
data class WorkoutRecommendationsResponseDto(
    @SerialName("available_minutes") val availableMinutes: Int? = null,
    @SerialName("recovery_mode") val recoveryMode: Boolean? = null,
    @SerialName("recommendations") val recommendations: List<WorkoutRecommendationDto>? = null
)

@Serializable
data class WorkoutRecommendationDto(
    @SerialName("workout_type") val workoutType: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("duration_min") val durationMin: Int? = null,
    @SerialName("intensity") val intensity: String? = null,
    @SerialName("estimated_kcal") val estimatedKcal: Double? = null,
    @SerialName("reason") val reason: String? = null
)

@Serializable
data class WorkoutResponseDto(
    @SerialName("id") val id: String? = null,
    @SerialName("client_id") val clientId: String? = null
)