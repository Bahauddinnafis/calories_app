package com.nafis.calories.data.workout

import platform.CoreLocation.CLAccuracyAuthorization
import platform.CoreLocation.CLAuthorizationStatus
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.CoreMotion.CMAuthorizationStatus
import platform.CoreMotion.CMAuthorizationStatusAuthorized
import platform.CoreMotion.CMAuthorizationStatusDenied
import platform.CoreMotion.CMAuthorizationStatusRestricted
import platform.CoreMotion.CMPedometer
import platform.Foundation.NSBundle

internal object IosWorkoutAuthorization {

    fun motionStatus(): CMAuthorizationStatus = CMPedometer.authorizationStatus()

    fun isMotionAuthorized(status: CMAuthorizationStatus = motionStatus()): Boolean =
        status == CMAuthorizationStatusAuthorized

    fun isMotionBlocked(status: CMAuthorizationStatus = motionStatus()): Boolean =
        status == CMAuthorizationStatusDenied || status == CMAuthorizationStatusRestricted

    fun isLocationAuthorized(status: CLAuthorizationStatus): Boolean =
        status == kCLAuthorizationStatusAuthorizedWhenInUse || status == kCLAuthorizationStatusAuthorizedAlways

    fun isLocationBlocked(status: CLAuthorizationStatus): Boolean =
        status == kCLAuthorizationStatusDenied || status == kCLAuthorizationStatusRestricted

    fun hasPreciseLocation(manager: CLLocationManager): Boolean =
        isLocationAuthorized(manager.authorizationStatus) &&
            manager.accuracyAuthorization == CLAccuracyAuthorization.CLAccuracyAuthorizationFullAccuracy

    fun supportsBackgroundLocation(): Boolean {
        val modes = NSBundle.mainBundle.objectForInfoDictionaryKey("UIBackgroundModes") as? List<*>
        return modes?.contains("location") == true
    }
}