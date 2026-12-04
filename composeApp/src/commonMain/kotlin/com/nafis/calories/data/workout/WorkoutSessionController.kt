package com.nafis.calories.data.workout

import co.touchlab.kermit.Logger
import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.CalorieBurnCalculator
import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.TrackerState
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.domain.repository.UserProfileRepository
import com.nafis.calories.domain.repository.WorkoutCatalogRepository
import com.nafis.calories.domain.repository.WorkoutTracker
import com.nafis.calories.domain.usecase.FinishWorkoutUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

class WorkoutSessionController(
    private val sensors: WorkoutSensors,
    private val launcher: WorkoutServiceLauncher,
    private val store: ActiveWorkoutStore,
    private val catalog: WorkoutCatalogRepository,
    private val profileRepository: UserProfileRepository,
    private val finishWorkout: FinishWorkoutUseCase,
    private val clock: Clock,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) : WorkoutTracker {

    private val log = Logger.withTag("WorkoutSession")
    private val mutex = Mutex()
    private val session = MutableStateFlow<WorkoutSessionState?>(null)
    private var activeType: WorkoutType? = null
    private var trackingJob: Job? = null
    private var lastPersistedMs = 0L

    private val _state = MutableStateFlow<TrackerState>(TrackerState.Idle)
    override val state: StateFlow<TrackerState> = _state.asStateFlow()

    private val _autoEnded = MutableStateFlow<FinishResult?>(null)
    override val autoEnded: StateFlow<FinishResult?> = _autoEnded.asStateFlow()

    override val hasStepSensor: Boolean
        get() = sensors.stepsSource != MetricSource.NONE

    init {
        scope.launch { restore() }
    }

    override fun start(type: WorkoutType) {
        scope.launch {
            mutex.withLock {
                if (session.value != null) return@withLock
                val now = nowMs()
                val started = WorkoutSessionEngine.start(
                    clientId = Uuid.random().toString(),
                    type = type,
                    catalogVersion = catalog.catalog().version,
                    nowMs = now,
                    timezone = TimeZone.currentSystemDefault().id,
                    stepsSource = sensors.stepsSource
                )
                activeType = type
                session.value = started
                persist(started, now)
                publish(now)
                beginTracking(type, started.startedAtMs)
            }
        }
    }

    override fun pause() = mutate { state, now -> WorkoutSessionEngine.pause(state, now) }

    override fun resume() = mutate { state, now -> WorkoutSessionEngine.resume(state, now) }

    override suspend fun stop(manualDistanceM: Double?): FinishResult = mutex.withLock {
        val current = session.value ?: return@withLock FinishResult.Failed("Tidak ada sesi olahraga yang berjalan.")
        val type = activeType ?: return@withLock FinishResult.Failed("Jenis olahraga tidak dikenali.")
        val now = nowMs()
        val endAt = WorkoutSessionEngine.autoEndAt(current, now) ?: now
        val result = finishWorkout(WorkoutSessionEngine.recording(current, type, endAt).withManualDistance(manualDistanceM))
        if (result is FinishResult.Saved) endSession()
        result
    }

    override fun discard() {
        scope.launch { mutex.withLock { endSession() } }
    }

    override fun onAppForeground() {
        val type = activeType ?: return
        if (session.value == null) return
        if (trackingJob == null) {
            scope.launch { tick() }
            return
        }
        launcher.start(type.tracking.usesGps)
    }

    override fun acknowledgeAutoEnded() {
        _autoEnded.value = null
    }

    override fun gpsPreview(): Flow<GpsSignal> = channelFlow {
        val track = MutableStateFlow(GpsTrackState())
        launch {
            sensors.locationFixes().collect { fix ->
                track.update { GpsTrackAccumulator.onFix(it, fix, isRunning = false, speedLimitKmh = null) }
            }
        }
        while (true) {
            send(GpsTrackAccumulator.signal(track.value, nowMs()))
            delay(TICK_INTERVAL)
        }
    }

    private suspend fun restore() = mutex.withLock {
        val stored = store.load()?.copy(catalogVersion = catalog.catalog().version) ?: return@withLock
        val type = catalog.find(stored.typeKey)
        if (type == null) {
            log.w { "Stored workout type '${stored.typeKey}' is no longer in the catalog; discarding" }
            store.clear()
            return@withLock
        }
        val now = nowMs()
        activeType = type
        val endAt = WorkoutSessionEngine.autoEndAt(stored, now)
        if (endAt != null) {
            session.value = stored
            publish(now)
            finishAutomatically(stored, type, endAt)
            return@withLock
        }
        val restored = WorkoutSessionEngine.restore(stored, now)
        session.value = restored
        persist(restored, now)
        publish(now)
        beginTracking(type, restored.startedAtMs)
        log.i { "Workout session restored" }
    }

    private fun beginTracking(type: WorkoutType, startedAtMs: Long) {
        trackingJob?.cancel()
        trackingJob = scope.launch {
            if (type.tracking.usesSteps) {
                launch {
                    sensors.stepCounts(startedAtMs).collect { reading ->
                        val atMs = minOf(reading.timeMs, nowMs())
                        session.update { it?.let { state -> WorkoutSessionEngine.onStepCounter(state, reading.count, atMs) } }
                    }
                }
            }
            if (type.tracking.usesGps) {
                launch {
                    sensors.locationFixes().collect { fix ->
                        session.update { it?.let { state -> WorkoutSessionEngine.onLocation(state, fix, type.speedLimitKmh) } }
                    }
                }
            }
            while (true) {
                delay(TICK_INTERVAL)
                tick()
            }
        }
        launcher.start(type.tracking.usesGps)
    }

    private suspend fun tick() = mutex.withLock {
        val current = session.value ?: return@withLock
        val type = activeType ?: return@withLock
        val now = nowMs()
        val endAt = WorkoutSessionEngine.autoEndAt(current, now)
        if (endAt != null) {
            finishAutomatically(current, type, endAt)
            return@withLock
        }
        val updated = session.updateAndGet { it?.let { state -> WorkoutSessionEngine.tick(state, now) } } ?: return@withLock
        if (now - lastPersistedMs >= PERSIST_INTERVAL_MS) persist(updated, now)
        publish(now)
    }

    private suspend fun finishAutomatically(state: WorkoutSessionState, type: WorkoutType, endAtMs: Long) {
        val result = finishWorkout(WorkoutSessionEngine.recording(state, type, endAtMs))
        _autoEnded.value = result
        if (result is FinishResult.Failed) {
            suspendTracking()
            log.w { "Automatic finish failed; session kept for retry" }
            return
        }
        endSession()
        log.i { "Workout session ended automatically: ${result::class.simpleName}" }
    }

    private fun mutate(block: (WorkoutSessionState, Long) -> WorkoutSessionState) {
        scope.launch {
            mutex.withLock {
                val now = nowMs()
                val updated = session.updateAndGet { it?.let { state -> block(state, now) } } ?: return@withLock
                persist(updated, now)
                publish(now)
            }
        }
    }

    private fun publish(nowMs: Long) {
        val current = session.value
        val type = activeType
        if (current == null || type == null) {
            _state.value = TrackerState.Idle
            return
        }
        val metrics = WorkoutSessionEngine.metrics(current, type, nowMs)
        val weightKg = profileRepository.profile.value?.weightKg ?: 0.0
        _state.value = TrackerState.Active(
            ActiveWorkout(
                clientId = current.clientId,
                type = type,
                startedAt = current.startedAtMs,
                status = current.status,
                hasMoved = current.firstMovementMs != null,
                durationS = WorkoutSessionEngine.durationMs(current, nowMs) / MS_PER_SECOND,
                activeDurationS = metrics.activeDurationS,
                steps = if (type.tracking.usesSteps) WorkoutSessionEngine.steps(current) else null,
                distanceM = if (type.tracking.usesGps) current.track.distanceM else null,
                currentSpeedKmh = if (type.tracking.usesGps) GpsTrackAccumulator.currentSpeedKmh(current.track, nowMs) else null,
                gpsSignal = if (type.tracking.usesGps) GpsTrackAccumulator.signal(current.track, nowMs) else null,
                activeKcal = CalorieBurnCalculator.estimate(type, metrics, weightKg).activeKcal
            )
        )
    }

    private fun persist(state: WorkoutSessionState, nowMs: Long) {
        store.save(state)
        lastPersistedMs = nowMs
    }

    private fun suspendTracking() {
        trackingJob?.cancel()
        trackingJob = null
        launcher.stop()
    }

    private fun endSession() {
        suspendTracking()
        session.value = null
        activeType = null
        store.clear()
        _state.value = TrackerState.Idle
    }

    private fun nowMs(): Long = clock.now().toEpochMilliseconds()

    private companion object {
        val TICK_INTERVAL = 1.seconds
        const val PERSIST_INTERVAL_MS = 10_000L
        const val MS_PER_SECOND = 1000L
    }
}