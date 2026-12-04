package com.nafis.calories.data.workout

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import co.touchlab.kermit.Logger

class AndroidWorkoutServiceLauncher(private val context: Context) : WorkoutServiceLauncher {

    private val log = Logger.withTag("WorkoutService")

    override fun start(usesGps: Boolean) {
        if (WorkoutTrackingService.foregroundServiceTypes(context) == null) {
            log.i { "No permission for a health or location foreground service; tracking in-process only" }
            return
        }
        try {
            ContextCompat.startForegroundService(context, Intent(context, WorkoutTrackingService::class.java))
        } catch (e: IllegalStateException) {
            log.w(e) { "Foreground service not allowed right now" }
        }
    }

    override fun stop() {
        context.stopService(Intent(context, WorkoutTrackingService::class.java))
    }
}