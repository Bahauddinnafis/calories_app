package com.nafis.calories.ui.platform

import androidx.compose.runtime.Composable

@Composable
actual fun rememberBatteryOptimizationState(): BatteryOptimizationState =
    object : BatteryOptimizationState {
        override val shouldSuggest = false

        override fun openSettings() = Unit
        override fun dismiss() = Unit
    }