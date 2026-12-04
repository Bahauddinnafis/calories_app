package com.nafis.calories.domain.repository

import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.TrackerState
import com.nafis.calories.domain.model.WorkoutType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface WorkoutTracker {
    val state: StateFlow<TrackerState>
    val autoEnded: StateFlow<FinishResult?>
    val hasStepSensor: Boolean

    fun start(type: WorkoutType)
    fun pause()
    fun resume()
    suspend fun stop(manualDistanceM: Double?): FinishResult
    fun discard()
    fun onAppForeground()
    fun acknowledgeAutoEnded()
    fun gpsPreview(): Flow<GpsSignal>
}