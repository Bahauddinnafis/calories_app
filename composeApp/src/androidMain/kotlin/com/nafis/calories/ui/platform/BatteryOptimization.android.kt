package com.nafis.calories.ui.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect

private const val PREFS_NAME = "workout_preferences"
private const val KEY_BATTERY_HINT_DISMISSED = "battery_hint_dismissed"

@Composable
actual fun rememberBatteryOptimizationState(): BatteryOptimizationState {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var restricted by remember { mutableStateOf(isRestricted(context)) }
    var dismissed by remember { mutableStateOf(prefs.getBoolean(KEY_BATTERY_HINT_DISMISSED, false)) }

    LifecycleResumeEffect(Unit) {
        restricted = isRestricted(context)
        onPauseOrDispose { }
    }

    fun markDismissed() {
        dismissed = true
        prefs.edit { putBoolean(KEY_BATTERY_HINT_DISMISSED, true) }
    }

    return object : BatteryOptimizationState {
        override val shouldSuggest = restricted && !dismissed

        override fun openSettings() {
            markDismissed()
            val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val appIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(listIntent)
            } catch (_: ActivityNotFoundException) {
                context.startActivity(appIntent)
            }
        }

        override fun dismiss() = markDismissed()
    }
}

private fun isRestricted(context: Context): Boolean {
    val powerManager = context.getSystemService(PowerManager::class.java) ?: return false
    return !powerManager.isIgnoringBatteryOptimizations(context.packageName)
}