package com.nafis.calories.data.workout

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.os.SystemClock
import androidx.core.content.ContextCompat
import co.touchlab.kermit.Logger
import com.nafis.calories.domain.model.LocationFix
import com.nafis.calories.domain.model.MetricSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Clock

class AndroidWorkoutSensors(
    private val context: Context,
    private val clock: Clock
) : WorkoutSensors {

    private val log = Logger.withTag("WorkoutSensors")
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val locationManager = context.getSystemService(LocationManager::class.java)
    private val stepSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    override val stepsSource: MetricSource
        get() = if (stepSensor != null) MetricSource.STEP_COUNTER else MetricSource.NONE

    override fun stepCounts(sinceMs: Long): Flow<StepReading> {
        val sensor = stepSensor ?: return emptyFlow()
        val manager = sensorManager ?: return emptyFlow()
        if (!isGranted(Manifest.permission.ACTIVITY_RECOGNITION)) return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    trySend(StepReading(count = event.values[0].toLong(), timeMs = wallTimeOf(event.timestamp)))
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL, 0)
            awaitClose { manager.unregisterListener(listener) }
        }
    }

    @SuppressLint("MissingPermission")
    override fun locationFixes(): Flow<LocationFix> {
        val manager = locationManager ?: return emptyFlow()
        if (!isGranted(Manifest.permission.ACCESS_FINE_LOCATION)) return emptyFlow()
        return callbackFlow {
            val listener = LocationListener { location ->
                val ageMs = (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / NANOS_PER_MS
                if (ageMs > MAX_FIX_AGE_MS) return@LocationListener
                trySend(
                    LocationFix(
                        timeMs = wallTimeOf(location.elapsedRealtimeNanos),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracyM = if (location.hasAccuracy()) location.accuracy.toDouble() else UNKNOWN_ACCURACY_M
                    )
                )
            }
            val request = LocationRequest.Builder(UPDATE_INTERVAL_MS)
                .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                .setMinUpdateIntervalMillis(UPDATE_INTERVAL_MS)
                .build()
            try {
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    request,
                    ContextCompat.getMainExecutor(context),
                    listener
                )
            } catch (e: SecurityException) {
                log.w(e) { "Location permission revoked" }
                close()
            } catch (e: IllegalArgumentException) {
                log.w(e) { "GPS provider unavailable" }
                close()
            }
            awaitClose { manager.removeUpdates(listener) }
        }
    }

    private fun wallTimeOf(elapsedRealtimeNanos: Long): Long {
        val nowMs = clock.now().toEpochMilliseconds()
        val ageMs = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / NANOS_PER_MS
        return nowMs - ageMs.coerceIn(0, MAX_EVENT_AGE_MS)
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val UPDATE_INTERVAL_MS = 1_000L
        const val UNKNOWN_ACCURACY_M = 999.0
        const val NANOS_PER_MS = 1_000_000L
        const val MAX_EVENT_AGE_MS = 60_000L
        const val MAX_FIX_AGE_MS = 10_000L
    }
}