package com.nafis.calories.data.workout

import platform.CoreLocation.CLLocationManager
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

class IosWorkoutServiceLauncher : WorkoutServiceLauncher {

    override fun start(usesGps: Boolean) = onMain {
        val keepsRunningInBackground = usesGps && IosWorkoutAuthorization.hasPreciseLocation(CLLocationManager())
        UIApplication.sharedApplication.idleTimerDisabled = !keepsRunningInBackground
    }

    override fun stop() = onMain {
        UIApplication.sharedApplication.idleTimerDisabled = false
    }

    private fun onMain(block: () -> Unit) {
        dispatch_async(dispatch_get_main_queue(), block)
    }
}