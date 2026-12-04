package com.nafis.calories.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

@Stable
interface BatteryOptimizationState {
    val shouldSuggest: Boolean

    fun openSettings()
    fun dismiss()
}

@Composable
expect fun rememberBatteryOptimizationState(): BatteryOptimizationState