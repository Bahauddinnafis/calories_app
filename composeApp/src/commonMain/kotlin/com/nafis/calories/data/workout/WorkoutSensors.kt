package com.nafis.calories.data.workout

import com.nafis.calories.domain.model.LocationFix
import com.nafis.calories.domain.model.MetricSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

data class StepReading(val count: Long, val timeMs: Long)

interface WorkoutSensors {
    val stepsSource: MetricSource
    fun stepCounts(sinceMs: Long): Flow<StepReading>
    fun locationFixes(): Flow<LocationFix>
}

interface WorkoutServiceLauncher {
    fun start(usesGps: Boolean)
    fun stop()
}

object UnavailableWorkoutSensors : WorkoutSensors {
    override val stepsSource = MetricSource.NONE
    override fun stepCounts(sinceMs: Long): Flow<StepReading> = emptyFlow()
    override fun locationFixes(): Flow<LocationFix> = emptyFlow()
}

object NoOpWorkoutServiceLauncher : WorkoutServiceLauncher {
    override fun start(usesGps: Boolean) = Unit
    override fun stop() = Unit
}