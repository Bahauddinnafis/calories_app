package com.nafis.calories.data.workout

import com.nafis.calories.domain.model.CalorieBurnCalculator
import com.nafis.calories.domain.model.LocationFix
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.PauseEvent
import com.nafis.calories.domain.model.PauseKind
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
    val firstMovementMs: Long? = null,
    val activeMs: Long = 0,
    val pausedMs: Long = 0,
    val pauses: List<PauseEvent> = emptyList(),
    val stepBaseline: Long? = null,
    val lastStepCounter: Long? = null,
    val lastStepAtMs: Long? = null,
    val stepsBanked: Long = 0,
    val track: GpsTrackState = GpsTrackState(),
    val motionAnchor: LocationFix? = null
)

object WorkoutSessionEngine {

    const val MAX_PAUSE_MS = 2 * 60 * 60 * 1000L
    const val MAX_TOTAL_PAUSE_MS = 6 * 60 * 60 * 1000L
    const val MAX_ELAPSED_MS = 12 * 60 * 60 * 1000L
    const val UNTRACKED_GAP_MS = 30_000L
    const val MOVING_GRACE_MS = 3_000L
    const val STILL_TIMEOUT_MS = 6_000L

    private const val BACKFILL_MS_PER_STEP = 500L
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
        val settled = if (isMovingSegment(state)) settleRunning(state, nowMs, PauseKind.AUTO) else closeSegment(state, nowMs)
        return settled.copy(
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
        }.copy(lastStepAtMs = max(atMs, state.lastStepAtMs ?: atMs))
        if (state.status == WorkoutStatus.PAUSED || last == null || counter == last) return counted
        val newSteps = if (counter > last) counter - last else counter
        val movingSince = max(state.lastStepAtMs ?: atMs, atMs - newSteps * BACKFILL_MS_PER_STEP)
        return onMovement(tick(counted, atMs), atMs, movingSince)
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

    fun tick(state: WorkoutSessionState, nowMs: Long): WorkoutSessionState {
        val beat = heartbeat(state, nowMs)
        if (!isMovingSegment(beat)) return beat
        val lastMovement = beat.lastMovementMs ?: beat.segmentStartMs
        if (nowMs - lastMovement <= STILL_TIMEOUT_MS) return beat
        return closeSegment(beat, graceCut(beat, nowMs)).copy(
            status = WorkoutStatus.AUTO_PAUSED,
            track = GpsTrackAccumulator.onPause(beat.track),
            motionAnchor = null
        )
    }

    fun heartbeat(state: WorkoutSessionState, nowMs: Long): WorkoutSessionState =
        if (nowMs > state.heartbeatMs) state.copy(heartbeatMs = nowMs) else state

    fun restore(state: WorkoutSessionState, nowMs: Long): WorkoutSessionState {
        if (nowMs - state.heartbeatMs <= UNTRACKED_GAP_MS) return heartbeat(state, nowMs)
        val closed = if (isMovingSegment(state)) settleRunning(state, state.heartbeatMs, PauseKind.AUTO) else closeSegment(state, state.heartbeatMs)
        return closed.copy(
            segmentStartMs = nowMs,
            heartbeatMs = nowMs,
            track = GpsTrackAccumulator.onPause(closed.track),
            motionAnchor = null
        )
    }

    fun autoEndAt(state: WorkoutSessionState, nowMs: Long): Long? {
        val pausedFor = nowMs - state.segmentStartMs
        val pauseLimitReached = state.status != WorkoutStatus.RUNNING &&
            (pausedFor >= MAX_PAUSE_MS || state.pausedMs + pausedFor >= MAX_TOTAL_PAUSE_MS)
        return listOfNotNull(
            (state.startedAtMs + MAX_ELAPSED_MS).takeIf { nowMs >= it },
            state.segmentStartMs.takeIf { pauseLimitReached }
        ).minOrNull()
    }

    fun displayTimeMs(state: WorkoutSessionState, nowMs: Long): Long =
        if (isMovingSegment(state)) graceCut(state, nowMs) else nowMs

    fun steps(state: WorkoutSessionState): Long? =
        if (state.lastStepCounter == null) null else state.stepsBanked + countingSteps(state)

    fun activeMs(state: WorkoutSessionState, nowMs: Long): Long = finalizeAt(state, nowMs).activeMs

    fun durationMs(state: WorkoutSessionState, nowMs: Long): Long {
        val finalized = finalizeAt(state, nowMs)
        val beforeMoving = finalized.pauses.filter { it.kind == PauseKind.BEFORE_MOVING }.sumOf { it.endMs - it.startMs }
        return finalized.activeMs + beforeMoving
    }

    fun metrics(state: WorkoutSessionState, type: WorkoutType, nowMs: Long): WorkoutMetrics =
        metricsOf(finalizeAt(state, nowMs), type)

    fun recording(state: WorkoutSessionState, type: WorkoutType, endedAtMs: Long): WorkoutRecording {
        val finalized = finalizeAt(state, endedAtMs)
        return WorkoutRecording(
            clientId = state.clientId,
            type = type,
            catalogVersion = state.catalogVersion,
            startedAt = state.startedAtMs,
            endedAt = endedAtMs,
            timezone = state.timezone,
            metrics = metricsOf(finalized, type),
            pauses = finalized.pauses
        )
    }

    private fun finalizeAt(state: WorkoutSessionState, atMs: Long): WorkoutSessionState {
        if (isMovingSegment(state)) return settleRunning(state, atMs, PauseKind.AFTER_MOVING)
        val tailKind = if (state.status != WorkoutStatus.RUNNING && state.firstMovementMs != null) PauseKind.AFTER_MOVING else null
        return closeSegment(state, atMs, tailKind)
    }

    private fun metricsOf(finalized: WorkoutSessionState, type: WorkoutType): WorkoutMetrics {
        val steps = if (type.tracking.usesSteps) steps(finalized) else null
        val base = WorkoutMetrics(
            activeDurationS = finalized.activeMs / MS_PER_SECOND,
            pausedDurationS = finalized.pausedMs / MS_PER_SECOND,
            steps = steps,
            stepsSource = if (steps != null) finalized.stepsSource else MetricSource.NONE
        )
        if (!type.tracking.usesGps) return base
        val track = finalized.track
        val withGps = base.copy(
            distanceM = track.distanceM,
            gpsCoveredS = track.coveredMs / MS_PER_SECOND,
            peakSpeedKmh = track.peakSpeedKmh,
            distanceSource = MetricSource.GPS
        )
        return when {
            CalorieBurnCalculator.hasReliableGps(withGps) -> withGps
            track.distanceM > 0 -> base.copy(
                distanceM = track.distanceM,
                peakSpeedKmh = track.peakSpeedKmh,
                distanceSource = MetricSource.ESTIMATED
            )
            else -> base
        }
    }

    private fun isMovingSegment(state: WorkoutSessionState): Boolean =
        state.movementGated && state.status == WorkoutStatus.RUNNING

    private fun graceCut(state: WorkoutSessionState, atMs: Long): Long {
        val lastMovement = state.lastMovementMs ?: state.segmentStartMs
        return minOf(atMs, lastMovement + MOVING_GRACE_MS).coerceAtLeast(state.segmentStartMs)
    }

    private fun settleRunning(state: WorkoutSessionState, atMs: Long, remainderKind: PauseKind): WorkoutSessionState {
        val moving = closeSegment(state, graceCut(state, atMs)).copy(status = WorkoutStatus.AUTO_PAUSED)
        return closeSegment(moving, atMs, remainderKind)
    }

    private fun onMovement(state: WorkoutSessionState, atMs: Long, movingSinceMs: Long = atMs): WorkoutSessionState = when (state.status) {
        WorkoutStatus.PAUSED -> state
        WorkoutStatus.RUNNING -> state.copy(lastMovementMs = max(atMs, state.lastMovementMs ?: atMs))
        WorkoutStatus.AUTO_PAUSED ->
            if (atMs <= state.segmentStartMs) {
                state
            } else {
                val resumeAt = movingSinceMs.coerceIn(state.segmentStartMs, atMs)
                closeSegment(state, resumeAt).copy(
                    status = WorkoutStatus.RUNNING,
                    lastMovementMs = atMs,
                    firstMovementMs = state.firstMovementMs ?: resumeAt
                )
            }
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

    private fun closeSegment(state: WorkoutSessionState, atMs: Long, pauseKind: PauseKind? = null): WorkoutSessionState {
        val duration = elapsed(state, atMs)
        val heartbeat = maxOf(state.heartbeatMs, atMs)
        return when (state.status) {
            WorkoutStatus.RUNNING -> state.copy(activeMs = state.activeMs + duration, segmentStartMs = atMs, heartbeatMs = heartbeat)
            WorkoutStatus.PAUSED, WorkoutStatus.AUTO_PAUSED -> {
                val event = PauseEvent(state.segmentStartMs, atMs, pauseKind ?: currentPauseKind(state))
                state.copy(
                    pausedMs = state.pausedMs + duration,
                    pauses = if (duration > 0) state.pauses + event else state.pauses,
                    segmentStartMs = atMs,
                    heartbeatMs = heartbeat
                )
            }
        }
    }

    private fun currentPauseKind(state: WorkoutSessionState): PauseKind = when {
        state.status == WorkoutStatus.PAUSED -> PauseKind.MANUAL
        state.firstMovementMs == null -> PauseKind.BEFORE_MOVING
        else -> PauseKind.AUTO
    }

    private fun elapsed(state: WorkoutSessionState, atMs: Long): Long = (atMs - state.segmentStartMs).coerceAtLeast(0)
}