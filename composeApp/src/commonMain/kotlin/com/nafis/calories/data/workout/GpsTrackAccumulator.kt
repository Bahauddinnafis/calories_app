package com.nafis.calories.data.workout

import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.LocationFix
import kotlinx.serialization.Serializable
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
data class TrackPoint(val timeMs: Long, val distanceM: Double)

@Serializable
data class GpsTrackState(
    val anchor: LocationFix? = null,
    val lastAccepted: LocationFix? = null,
    val lastFixAtMs: Long? = null,
    val distanceM: Double = 0.0,
    val coveredMs: Long = 0,
    val peakSpeedKmh: Double? = null,
    val lastHopSpeedKmh: Double? = null,
    val lastHopAtMs: Long? = null,
    val recent: List<TrackPoint> = emptyList()
)

object GpsTrackAccumulator {

    const val MAX_ACCURACY_M = 20.0
    const val MAX_GAP_MS = 15_000L

    private const val MIN_DISPLACEMENT_M = 5.0
    private const val SPEED_WINDOW_MS = 5_000L
    private const val SIGNAL_TIMEOUT_MS = 10_000L
    private const val SPEED_TIMEOUT_MS = 10_000L
    private const val EARTH_RADIUS_M = 6_371_000.0
    private const val MS_TO_KMH = 3_600.0

    fun onFix(state: GpsTrackState, fix: LocationFix, isRunning: Boolean, speedLimitKmh: Double?): GpsTrackState {
        val received = state.copy(lastFixAtMs = fix.timeMs)
        if (fix.accuracyM > MAX_ACCURACY_M) return received
        val previous = state.lastAccepted
        if (previous != null && fix.timeMs <= previous.timeMs) return received
        if (!isRunning || previous == null || fix.timeMs - previous.timeMs > MAX_GAP_MS) {
            val start = if (isRunning) listOf(TrackPoint(fix.timeMs, state.distanceM)) else emptyList()
            return received.copy(lastAccepted = fix, anchor = fix, recent = start)
        }

        val anchor = state.anchor ?: fix
        val hop = distanceM(anchor, fix)
        val hopSpeed = if (fix.timeMs > anchor.timeMs) hop / (fix.timeMs - anchor.timeMs) * MS_TO_KMH else 0.0
        if (speedLimitKmh != null && hopSpeed > speedLimitKmh) return received

        val covered = received.copy(lastAccepted = fix, coveredMs = state.coveredMs + (fix.timeMs - previous.timeMs))
        if (hop < minDisplacement(anchor, fix)) return covered
        val distance = state.distanceM + hop
        val points = state.recent + TrackPoint(fix.timeMs, distance)
        val base = points.lastOrNull { it.timeMs <= fix.timeMs - SPEED_WINDOW_MS }
        val windowSpeed = base?.let { (distance - it.distanceM) / (fix.timeMs - it.timeMs) * MS_TO_KMH }
        return covered.copy(
            anchor = fix,
            distanceM = distance,
            peakSpeedKmh = windowSpeed?.let { max(state.peakSpeedKmh ?: 0.0, it) } ?: state.peakSpeedKmh,
            lastHopSpeedKmh = windowSpeed ?: hopSpeed,
            lastHopAtMs = fix.timeMs,
            recent = if (base == null) points else points.filter { it.timeMs >= base.timeMs }
        )
    }

    fun onPause(state: GpsTrackState): GpsTrackState = state.copy(anchor = null, lastAccepted = null, recent = emptyList())

    fun currentSpeedKmh(state: GpsTrackState, nowMs: Long): Double {
        val hopAt = state.lastHopAtMs ?: return 0.0
        return if (nowMs - hopAt <= SPEED_TIMEOUT_MS) state.lastHopSpeedKmh ?: 0.0 else 0.0
    }

    fun signal(state: GpsTrackState, nowMs: Long): GpsSignal {
        val lastFixAt = state.lastFixAtMs ?: return GpsSignal.NONE
        if (nowMs - lastFixAt > SIGNAL_TIMEOUT_MS) return GpsSignal.NONE
        val lastAccepted = state.lastAccepted ?: return GpsSignal.WEAK
        return if (nowMs - lastAccepted.timeMs <= SIGNAL_TIMEOUT_MS) GpsSignal.GOOD else GpsSignal.WEAK
    }

    fun distanceM(from: LocationFix, to: LocationFix): Double {
        val lat1 = from.latitude.toRadians()
        val lat2 = to.latitude.toRadians()
        val dLat = lat2 - lat1
        val dLon = (to.longitude - from.longitude).toRadians()
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    private fun minDisplacement(a: LocationFix, b: LocationFix): Double =
        max(MIN_DISPLACEMENT_M, (a.accuracyM + b.accuracyM) / 4)

    private fun Double.toRadians(): Double = this * kotlin.math.PI / 180.0
}