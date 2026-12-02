package com.nafis.calories.data.workout

import com.nafis.calories.domain.model.CalorieBurnCalculator
import com.nafis.calories.domain.model.LocationFix
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.WorkoutMetrics
import com.nafis.calories.domain.model.WorkoutRecording
import com.nafis.calories.domain.model.WorkoutStatus
import com.nafis.calories.domain.model.WorkoutTracking
import com.nafis.calories.domain.model.WorkoutType
import kotlinx.serialization.Serializable
import kotlin.math.max

@Serializable
data class WorkoutSessionState(
    val clientId: String,
    val typeKey: String,
    val catalogVersion: String,
    val startedAtMs: Long,
    val timezone: String,
    val stepsSource: MetricSource,
    val movementGated: Boolean = false,
    val status: WorkoutStatus = WorkoutStatus.RUNNING,
    val segmentStartMs: Long = startedAtMs,
    val heartbeatMs: Long = startedAtMs,
    val lastMovementMs: Long? = null,
    val activeMs: Long = 0,
    val pausedMs: Long = 0,
    val stepBaseline: Long? = null,
    val lastStepCounter: Long? = null,
    val stepsBanked: Long = 0,
    val track: GpsTrackState = GpsTrackState(),
    val motionAnchor: LocationFix? = null
)

object WorkoutSessionEngine {

    const val MAX_PAUSE_MS = 2 * 60 * 60 * 1000L
    const val MAX_ELAPSED_MS = 12 * 60 * 60 * 1000L
    const val UNTRACKED_GAP_MS = 30_000L
    const val STILL_TIMEOUT_MS = 12_000L
    const val DISPLAY_GRACE_MS = 5_000L

    private const val MOTION_WINDOW_MS = 30_000L
    private const val MIN_MOTION_M = 10.0
    private const val MIN_MOTION_SPEED_KMH = 2.0
    private const val MS_TO_KMH = 3_600.0
    private const val MS_PER_SECOND = 1000L

    fun isMovementGated(type: WorkoutType): Boolean = type.tracking != WorkoutTracking.TIMED

    fun start(
        clientId: String,
        type: WorkoutType,
        catalogVersion: String,
        nowMs: Long,
        timezone: String,
        stepsSource: MetricSource
    ): WorkoutSessionState {
        val gated = isMovementGated(type)
        return WorkoutSessionState(
            clientId = clientId,
            typeKey = type.key,
            catalogVersion = catalogVersion,
            startedAtMs = nowMs,
            timezone = timezone,
            stepsSource = if (type.tracking.usesSteps) stepsSource else MetricSource.NONE,
            movementGated = gated,
            status = if (gated) WorkoutStatus.AUTO_PAUSED else WorkoutStatus.RUNNING
        )
    }

    fun pause(state: WorkoutSessionState, nowMs: Long): WorkoutSessionState {
        if (state.status == WorkoutStatus.PAUSED) return state
        return closeSegment(state, nowMs).copy(
            status = WorkoutStatus.PAUSED,
            stepsBanked = state.stepsBanked + countingSteps(state),
            stepBaseline = null,
            track = GpsTrackAccumulator.onPause(state.track),
            motionAnchor = null
        )
    }

    fun resume(state: WorkoutSessionState, nowMs: Long): WorkoutSessionState {
        if (state.status != WorkoutStatus.PAUSED) return state
        return closeSegment(state, nowMs).copy(
            status = if (state.movementGated) WorkoutStatus.AUTO_PAUSED else WorkoutStatus.RUNNING,
            stepBaseline = state.lastStepCounter
        )
    }

    fun onStepCounter(state: WorkoutSessionState, counter: Long, atMs: Long): WorkoutSessionState {
        val last = state.lastStepCounter
        val baseline = state.stepBaseline
        val counted = when {
            state.status == WorkoutStatus.PAUSED -> state.copy(lastStepCounter = counter)
            baseline == null -> state.copy(stepBaseline = counter, lastStepCounter = counter)
            last != null && counter < last -> state.copy(
                stepsBanked = state.stepsBanked + (last - baseline).coerceAtLeast(0),
                stepBaseline = 0,
                lastStepCounter = counter
            )
            else -> state.copy(lastStepCounter = counter)
        }
        val stepped = state.status != WorkoutStatus.PAUSED && last != null && counter != last
        return if (stepped) onMovement(counted, atMs) else counted
    }

    fun onLocation(state: WorkoutSessionState, fix: LocationFix, speedLimitKmh: Double?): WorkoutSessionState = when (state.status) {
        WorkoutStatus.PAUSED -> state.copy(track = GpsTrackAccumulator.onFix(state.track, fix, isRunning = false, speedLimitKmh))
        WorkoutStatus.AUTO_PAUSED -> {
            val received = state.copy(track = state.track.copy(lastFixAtMs = fix.timeMs))
            val (anchored, moved) = if (gpsDrivesMovement(state)) gpsMotion(received, fix, speedLimitKmh) else received to false
            if (!moved) {
                anchored
            } else {
                val resumed = onMovement(anchored, fix.timeMs)
                resumed.copy(track = GpsTrackAccumulator.onFix(GpsTrackAccumulator.onPause(resumed.track), fix, isRunning = true, speedLimitKmh))
            }
        }
        WorkoutStatus.RUNNING -> {
            val updated = state.copy(track = GpsTrackAccumulator.onFix(state.track, fix, isRunning = true, speedLimitKmh))
            val (anchored, moved) = if (gpsDrivesMovement(state)) gpsMotion(updated, fix, speedLimitKmh) else updated to false
            if (moved) onMovement(anchored, fix.timeMs) else anchored
        }
    }

    fun displayTimeMs(state: WorkoutSessionState, nowMs: Long): Long {
        if (!state.movementGated || state.status != WorkoutStatus.RUNNING) return nowMs
        val lastMovement = state.lastMovementMs ?: state.segmentStartMs
        return minOf(nowMs, lastMovement + DISPLAY_GRACE_MS).coerceAtLeast(state.segmentStartMs)
    }

    fun tick(state: WorkoutSessionState, nowMs: Long): WorkoutSessionState {
        val beat = heartbeat(state, nowMs)
        if (!beat.movementGated || beat.status != WorkoutStatus.RUNNING) return beat
        val lastMovement = beat.lastMovementMs ?: beat.segmentStartMs
        if (nowMs - lastMovement <= STILL_TIMEOUT_MS) return beat
        return closeSegment(beat, max(lastMovement, beat.segmentStartMs)).copy(
            status = WorkoutStatus.AUTO_PAUSED,
            track = GpsTrackAccumulator.onPause(beat.track),
            motionAnchor = null
        )
    }

    fun heartbeat(state: WorkoutSessionState, nowMs: Long): WorkoutSessionState =
        if (nowMs > state.heartbeatMs) state.copy(heartbeatMs = nowMs) else state

    fun restore(state: WorkoutSessionState, nowMs: Long): WorkoutSessionState {
        if (nowMs - state.heartbeatMs <= UNTRACKED_GAP_MS) return heartbeat(state, nowMs)
        val closed = closeSegment(state, state.heartbeatMs)
        val status = if (closed.movementGated && closed.status == WorkoutStatus.RUNNING) WorkoutStatus.AUTO_PAUSED else closed.status
        return closed.copy(
            status = status,
            segmentStartMs = nowMs,
            heartbeatMs = nowMs,
            track = GpsTrackAccumulator.onPause(closed.track),
            motionAnchor = null
        )
    }

    fun autoEndAt(state: WorkoutSessionState, nowMs: Long): Long? = when {
        nowMs - state.startedAtMs >= MAX_ELAPSED_MS -> state.startedAtMs + MAX_ELAPSED_MS
        state.status != WorkoutStatus.RUNNING && nowMs - state.segmentStartMs >= MAX_PAUSE_MS -> state.segmentStartMs
        else -> null
    }

    fun steps(state: WorkoutSessionState): Long? =
        if (state.lastStepCounter == null) null else state.stepsBanked + countingSteps(state)

    fun activeMs(state: WorkoutSessionState, nowMs: Long): Long =
        state.activeMs + if (state.status == WorkoutStatus.RUNNING) elapsed(state, nowMs) else 0

    fun metrics(state: WorkoutSessionState, type: WorkoutType, nowMs: Long): WorkoutMetrics {
        val closed = closeSegment(state, nowMs)
        val steps = if (type.tracking.usesSteps) steps(state) else null
        val base = WorkoutMetrics(
            activeDurationS = closed.activeMs / MS_PER_SECOND,
            pausedDurationS = closed.pausedMs / MS_PER_SECOND,
            steps = steps,
            stepsSource = if (steps != null) state.stepsSource else MetricSource.NONE
        )
        if (!type.tracking.usesGps) return base
        val withGps = base.copy(
            distanceM = closed.track.distanceM,
            gpsCoveredS = closed.track.coveredMs / MS_PER_SECOND,
            peakSpeedKmh = closed.track.peakSpeedKmh,
            distanceSource = MetricSource.GPS
        )
        return if (CalorieBurnCalculator.hasReliableGps(withGps)) withGps else base
    }

    fun recording(state: WorkoutSessionState, type: WorkoutType, endedAtMs: Long) = WorkoutRecording(
        clientId = state.clientId,
        type = type,
        catalogVersion = state.catalogVersion,
        startedAt = state.startedAtMs,
        endedAt = endedAtMs,
        timezone = state.timezone,
        metrics = metrics(state, type, endedAtMs)
    )

    private fun onMovement(state: WorkoutSessionState, atMs: Long): WorkoutSessionState = when (state.status) {
        WorkoutStatus.PAUSED -> state
        WorkoutStatus.RUNNING -> state.copy(lastMovementMs = max(atMs, state.lastMovementMs ?: atMs))
        WorkoutStatus.AUTO_PAUSED ->
            if (atMs <= state.segmentStartMs) state
            else closeSegment(state, atMs).copy(status = WorkoutStatus.RUNNING, lastMovementMs = atMs)
    }

    private fun gpsDrivesMovement(state: WorkoutSessionState): Boolean = state.lastStepCounter == null

    private fun gpsMotion(state: WorkoutSessionState, fix: LocationFix, speedLimitKmh: Double?): Pair<WorkoutSessionState, Boolean> {
        if (fix.accuracyM > GpsTrackAccumulator.MAX_ACCURACY_M) return state to false
        val anchor = state.motionAnchor
        if (anchor == null || fix.timeMs <= anchor.timeMs || fix.timeMs - anchor.timeMs > MOTION_WINDOW_MS) {
            return state.copy(motionAnchor = fix) to false
        }
        val moved = GpsTrackAccumulator.distanceM(anchor, fix)
        val speedKmh = moved / (fix.timeMs - anchor.timeMs) * MS_TO_KMH
        val beyondAccuracy = moved >= max(MIN_MOTION_M, (anchor.accuracyM + fix.accuracyM) / 2)
        val plausible = speedKmh >= MIN_MOTION_SPEED_KMH && (speedLimitKmh == null || speedKmh <= speedLimitKmh)
        return if (beyondAccuracy && plausible) state.copy(motionAnchor = fix) to true else state to false
    }

    private fun countingSteps(state: WorkoutSessionState): Long {
        if (state.status == WorkoutStatus.PAUSED) return 0
        val baseline = state.stepBaseline ?: return 0
        val last = state.lastStepCounter ?: return 0
        return (last - baseline).coerceAtLeast(0)
    }

    private fun closeSegment(state: WorkoutSessionState, atMs: Long): WorkoutSessionState {
        val duration = elapsed(state, atMs)
        val heartbeat = maxOf(state.heartbeatMs, atMs)
        return when (state.status) {
            WorkoutStatus.RUNNING -> state.copy(activeMs = state.activeMs + duration, segmentStartMs = atMs, heartbeatMs = heartbeat)
            WorkoutStatus.PAUSED, WorkoutStatus.AUTO_PAUSED ->
                state.copy(pausedMs = state.pausedMs + duration, segmentStartMs = atMs, heartbeatMs = heartbeat)
        }
    }

    private fun elapsed(state: WorkoutSessionState, atMs: Long): Long = (atMs - state.segmentStartMs).coerceAtLeast(0)
}