package com.nafis.calories.data.local.mapper

import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.data.local.entity.WorkoutSessionEntity
import com.nafis.calories.domain.model.PauseEvent
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.WorkoutMetrics
import com.nafis.calories.domain.model.WorkoutSession

fun WorkoutSessionEntity.toDomain(): WorkoutSession = WorkoutSession(
    clientId = clientId,
    workoutType = workoutType,
    workoutName = workoutName,
    startedAt = startedAt,
    endedAt = endedAt,
    timezone = timezone,
    metrics = WorkoutMetrics(
        activeDurationS = activeDurationS,
        pausedDurationS = pausedDurationS,
        steps = steps,
        distanceM = distanceM,
        gpsCoveredS = gpsCoveredS,
        peakSpeedKmh = peakSpeedKmh,
        stepsSource = MetricSource.fromKey(stepsSource),
        distanceSource = MetricSource.fromKey(distanceSource)
    ),
    weightKg = weightKg,
    metUsed = metUsed,
    activeKcal = activeKcal,
    calcVersion = calcVersion,
    catalogVersion = catalogVersion,
    pauses = runCatching { AppJson.decodeFromString<List<PauseEvent>>(pauseEventsJson) }.getOrDefault(emptyList())
)

fun WorkoutSession.toEntity(): WorkoutSessionEntity = WorkoutSessionEntity(
    clientId = clientId,
    workoutType = workoutType,
    workoutName = workoutName,
    startedAt = startedAt,
    endedAt = endedAt,
    timezone = timezone,
    activeDurationS = metrics.activeDurationS,
    pausedDurationS = metrics.pausedDurationS,
    steps = metrics.steps,
    distanceM = metrics.distanceM,
    gpsCoveredS = metrics.gpsCoveredS,
    peakSpeedKmh = metrics.peakSpeedKmh,
    stepsSource = metrics.stepsSource.key,
    distanceSource = metrics.distanceSource.key,
    weightKg = weightKg,
    metUsed = metUsed,
    activeKcal = activeKcal,
    calcVersion = calcVersion,
    catalogVersion = catalogVersion,
    pauseEventsJson = AppJson.encodeToString(pauses)
)