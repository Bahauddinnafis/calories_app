package com.nafis.calories.ui.platform

import androidx.compose.runtime.Composable

@Composable
actual fun rememberWorkoutPermissionState(needsGps: Boolean): WorkoutPermissionState =
    object : WorkoutPermissionState {
        override val canCountSteps = false
        override val canUseGps = false
        override val canNotify = false
        override val isPermanentlyDenied = false

        override fun request() = Unit
    }