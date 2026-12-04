package com.nafis.calories.data.workout

import co.touchlab.kermit.Logger
import com.nafis.calories.domain.model.LocationFix
import com.nafis.calories.domain.model.MetricSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOn
import platform.CoreLocation.CLActivityTypeFitness
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLDistanceFilterNone
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.CoreMotion.CMPedometer
import platform.CoreMotion.CMPedometerData
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970
import platform.darwin.NSObject
import kotlin.time.Clock

class IosWorkoutSensors(private val clock: Clock) : WorkoutSensors {

    private val log = Logger.withTag("WorkoutSensors")

    override val stepsSource: MetricSource
        get() = if (CMPedometer.isStepCountingAvailable()) MetricSource.PEDOMETER else MetricSource.NONE

    @OptIn(DelicateCoroutinesApi::class)
    override fun stepCounts(sinceMs: Long): Flow<StepReading> {
        if (!CMPedometer.isStepCountingAvailable() || IosWorkoutAuthorization.isMotionBlocked()) return emptyFlow()
        return callbackFlow {
            val pedometer = CMPedometer()
            val since = NSDate.dateWithTimeIntervalSince1970(sinceMs / MS_PER_SECOND)
            pedometer.queryPedometerDataFromDate(since, toDate = NSDate()) { data, error ->
                if (error != null) log.w { "Pedometer query failed: ${error.localizedDescription}" }
                data?.let { trySend(it.toReading()) }
                if (isClosedForSend) return@queryPedometerDataFromDate
                pedometer.startPedometerUpdatesFromDate(since) { update, updateError ->
                    if (updateError != null) {
                        log.w { "Pedometer update failed: ${updateError.localizedDescription}" }
                        return@startPedometerUpdatesFromDate
                    }
                    update?.let { trySend(it.toReading()) }
                }
            }
            awaitClose { pedometer.stopPedometerUpdates() }
        }
    }

    override fun locationFixes(): Flow<LocationFix> = callbackFlow {
        val manager = CLLocationManager()
        if (!IosWorkoutAuthorization.hasPreciseLocation(manager)) {
            log.i { "Precise location is not authorized" }
            close()
            return@callbackFlow
        }
        val delegate = LocationDelegate { location ->
            location.toFix()?.let { trySend(it) }
        }
        manager.delegate = delegate
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = kCLDistanceFilterNone
        manager.activityType = CLActivityTypeFitness
        manager.pausesLocationUpdatesAutomatically = false
        if (IosWorkoutAuthorization.supportsBackgroundLocation()) {
            manager.allowsBackgroundLocationUpdates = true
            manager.showsBackgroundLocationIndicator = true
        }
        manager.startUpdatingLocation()
        awaitClose {
            manager.stopUpdatingLocation()
            manager.allowsBackgroundLocationUpdates = false
            manager.delegate = null
            delegate.release()
        }
    }.flowOn(Dispatchers.Main)

    private fun CMPedometerData.toReading(): StepReading {
        val endMs = (endDate.timeIntervalSince1970 * MS_PER_SECOND).toLong()
        return StepReading(count = numberOfSteps.longValue, timeMs = minOf(endMs, nowMs()))
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun CLLocation.toFix(): LocationFix? {
        if (horizontalAccuracy < 0) return null
        val now = nowMs()
        val fixMs = (timestamp.timeIntervalSince1970 * MS_PER_SECOND).toLong()
        if (now - fixMs > MAX_FIX_AGE_MS) return null
        return coordinate.useContents {
            LocationFix(
                timeMs = minOf(fixMs, now),
                latitude = latitude,
                longitude = longitude,
                accuracyM = horizontalAccuracy
            )
        }
    }

    private fun nowMs(): Long = clock.now().toEpochMilliseconds()

    private companion object {
        const val MS_PER_SECOND = 1_000.0
        const val MAX_FIX_AGE_MS = 10_000L
    }
}

private class LocationDelegate(
    private var onLocation: ((CLLocation) -> Unit)?
) : NSObject(), CLLocationManagerDelegateProtocol {

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val callback = onLocation ?: return
        didUpdateLocations.filterIsInstance<CLLocation>().forEach(callback)
    }

    fun release() {
        onLocation = null
    }
}