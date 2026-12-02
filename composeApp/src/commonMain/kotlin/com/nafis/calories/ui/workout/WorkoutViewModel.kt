package com.nafis.calories.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.TrackerState
import com.nafis.calories.domain.model.WorkoutDaySummary
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.domain.repository.WorkoutCatalogRepository
import com.nafis.calories.domain.repository.WorkoutRepository
import com.nafis.calories.domain.repository.WorkoutTracker
import com.nafis.calories.domain.usecase.GetTodayWorkoutSummaryUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface WorkoutScreenState {
    data object Overview : WorkoutScreenState
    data class Preparing(val type: WorkoutType) : WorkoutScreenState
    data object Live : WorkoutScreenState
    data class Summary(val session: WorkoutSession, val fromHistory: Boolean) : WorkoutScreenState
}

data class WorkoutUiState(
    val screen: WorkoutScreenState = WorkoutScreenState.Overview,
    val types: List<WorkoutType> = emptyList(),
    val today: WorkoutDaySummary = WorkoutDaySummary(),
    val history: List<WorkoutSession> = emptyList(),
    val tracker: TrackerState = TrackerState.Idle,
    val isStopping: Boolean = false,
    val showTooShort: Boolean = false,
    val autoEnded: FinishResult? = null,
    val errorMessage: String? = null
) {
    val activeWorkout: ActiveWorkout? get() = (tracker as? TrackerState.Active)?.workout

    fun typeOf(key: String): WorkoutType? = types.firstOrNull { it.key == key }
}

private data class Overlay(
    val screen: WorkoutScreenState = WorkoutScreenState.Overview,
    val isStarting: Boolean = false,
    val isStopping: Boolean = false,
    val showTooShort: Boolean = false,
    val errorMessage: String? = null
)

class WorkoutViewModel(
    private val catalog: WorkoutCatalogRepository,
    private val repository: WorkoutRepository,
    private val tracker: WorkoutTracker,
    todaySummary: GetTodayWorkoutSummaryUseCase
) : ViewModel() {

    private val types = MutableStateFlow<List<WorkoutType>>(emptyList())
    private val overlay = MutableStateFlow(Overlay())

    val uiState: StateFlow<WorkoutUiState> = combine(
        combine(types, todaySummary(), repository.observeSessions().map { it.take(HISTORY_LIMIT) }, ::Triple),
        tracker.state,
        tracker.autoEnded,
        overlay
    ) { (types, today, history), trackerState, autoEnded, overlay ->
        WorkoutUiState(
            screen = overlay.resolveScreen(trackerState),
            types = types,
            today = today,
            history = history,
            tracker = trackerState,
            isStopping = overlay.isStopping,
            showTooShort = overlay.showTooShort,
            autoEnded = autoEnded,
            errorMessage = overlay.errorMessage
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WorkoutUiState())

    init {
        viewModelScope.launch { types.value = catalog.catalog().types }
        viewModelScope.launch {
            tracker.state.collect { state ->
                if (state is TrackerState.Active) overlay.update { it.copy(isStarting = false) }
            }
        }
    }

    fun select(type: WorkoutType) {
        if (uiState.value.activeWorkout != null) {
            openLive()
            return
        }
        overlay.update { it.copy(screen = WorkoutScreenState.Preparing(type), errorMessage = null) }
    }

    fun start() {
        val preparing = overlay.value.screen as? WorkoutScreenState.Preparing ?: return
        overlay.update { it.copy(screen = WorkoutScreenState.Live, isStarting = true, errorMessage = null) }
        tracker.start(preparing.type)
    }

    fun openLive() {
        overlay.update { it.copy(screen = WorkoutScreenState.Live) }
    }

    fun openSession(session: WorkoutSession) {
        overlay.update { it.copy(screen = WorkoutScreenState.Summary(session, fromHistory = true)) }
    }

    fun pause() = tracker.pause()

    fun resume() = tracker.resume()

    fun stop() {
        if (overlay.value.isStopping) return
        overlay.update { it.copy(isStopping = true, errorMessage = null) }
        viewModelScope.launch {
            val result = tracker.stop()
            overlay.update {
                when (result) {
                    is FinishResult.Saved -> it.copy(
                        screen = WorkoutScreenState.Summary(result.session, fromHistory = false),
                        isStopping = false
                    )
                    FinishResult.TooShort -> it.copy(isStopping = false, showTooShort = true)
                    is FinishResult.Failed -> it.copy(isStopping = false, errorMessage = result.message)
                }
            }
        }
    }

    fun continueAfterTooShort() {
        overlay.update { it.copy(showTooShort = false) }
    }

    fun discard() {
        tracker.discard()
        overlay.update { Overlay() }
    }

    fun delete(session: WorkoutSession) {
        viewModelScope.launch { repository.delete(session.clientId) }
        overlay.update { it.copy(screen = WorkoutScreenState.Overview) }
    }

    fun acknowledgeAutoEnded() {
        tracker.acknowledgeAutoEnded()
        overlay.update { it.copy(screen = WorkoutScreenState.Overview) }
    }

    fun dismissError() {
        overlay.update { it.copy(errorMessage = null) }
    }

    fun back(): Boolean {
        if (overlay.value.screen == WorkoutScreenState.Overview) return false
        overlay.update { it.copy(screen = WorkoutScreenState.Overview, showTooShort = false) }
        return true
    }

    fun onAppForeground() = tracker.onAppForeground()

    fun gpsPreview(): Flow<GpsSignal> = tracker.gpsPreview()

    val hasStepSensor: Boolean get() = tracker.hasStepSensor

    private fun Overlay.resolveScreen(trackerState: TrackerState): WorkoutScreenState =
        if (screen == WorkoutScreenState.Live && trackerState == TrackerState.Idle && !isStarting) {
            WorkoutScreenState.Overview
        } else {
            screen
        }

    private companion object {
        const val HISTORY_LIMIT = 30
    }
}