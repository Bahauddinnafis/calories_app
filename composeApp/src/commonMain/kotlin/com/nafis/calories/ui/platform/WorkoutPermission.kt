package com.nafis.calories.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

@Stable
interface WorkoutPermissionState {
    val canCountSteps: Boolean
    val canUseGps: Boolean
    val canNotify: Boolean
    val isPermanentlyDenied: Boolean

    fun request()
}

@Composable
expect fun rememberWorkoutPermissionState(needsGps: Boolean): WorkoutPermissionState