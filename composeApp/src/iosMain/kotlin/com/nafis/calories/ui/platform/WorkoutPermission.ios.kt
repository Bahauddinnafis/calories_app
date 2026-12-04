package com.nafis.calories.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nafis.calories.data.workout.IosWorkoutAuthorization
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreMotion.CMAuthorizationStatusNotDetermined
import platform.CoreMotion.CMPedometer
import platform.Foundation.NSDate
import platform.Foundation.NSURL
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

@Composable
actual fun rememberWorkoutPermissionState(needsGps: Boolean): WorkoutPermissionState {
    var refreshes by remember { mutableIntStateOf(0) }
    val locationManager = remember { CLLocationManager() }
    val motionProbe = remember { CMPedometer() }

    DisposableEffect(locationManager) {
        val delegate = AuthorizationDelegate { refreshes++ }
        locationManager.delegate = delegate
        onDispose {
            locationManager.delegate = null
            delegate.release()
        }
    }

    LifecycleResumeEffect(Unit) {
        refreshes++
        onPauseOrDispose { }
    }

    val readKey = refreshes
    val motionStatus = remember(readKey) { IosWorkoutAuthorization.motionStatus() }
    val locationStatus = remember(readKey) { locationManager.authorizationStatus }
    val stepsAvailable = remember { CMPedometer.isStepCountingAvailable() }

    val canCountSteps = stepsAvailable && IosWorkoutAuthorization.isMotionAuthorized(motionStatus)
    val canUseGps = remember(readKey) { IosWorkoutAuthorization.hasPreciseLocation(locationManager) }
    val motionBlocked = stepsAvailable && IosWorkoutAuthorization.isMotionBlocked(motionStatus)
    val locationBlocked = needsGps && IosWorkoutAuthorization.isLocationBlocked(locationStatus)
    val reducedAccuracy = needsGps && IosWorkoutAuthorization.isLocationAuthorized(locationStatus) && !canUseGps

    return object : WorkoutPermissionState {
        override val canCountSteps = canCountSteps
        override val canUseGps = canUseGps
        override val canNotify = true
        override val isPermanentlyDenied = motionBlocked || locationBlocked

        override fun request() {
            val askMotion = stepsAvailable && motionStatus == CMAuthorizationStatusNotDetermined
            val askLocation = needsGps && locationStatus == kCLAuthorizationStatusNotDetermined
            when {
                askMotion -> motionProbe.queryPedometerDataFromDate(
                    NSDate.dateWithTimeIntervalSinceNow(-MOTION_PROBE_SECONDS),
                    toDate = NSDate()
                ) { _, _ ->
                    dispatch_async(dispatch_get_main_queue()) {
                        refreshes++
                        if (askLocation) locationManager.requestWhenInUseAuthorization()
                    }
                }
                askLocation -> locationManager.requestWhenInUseAuthorization()
                reducedAccuracy -> locationManager.requestTemporaryFullAccuracyAuthorizationWithPurposeKey(FULL_ACCURACY_PURPOSE_KEY)
                isPermanentlyDenied -> openAppSettings()
            }
        }
    }
}

private fun openAppSettings() {
    NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let { url ->
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
    }
}

private class AuthorizationDelegate(
    private var onChange: (() -> Unit)?
) : NSObject(), CLLocationManagerDelegateProtocol {

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        onChange?.invoke()
    }

    fun release() {
        onChange = null
    }
}

private const val MOTION_PROBE_SECONDS = 60.0
private const val FULL_ACCURACY_PURPOSE_KEY = "WorkoutTracking"