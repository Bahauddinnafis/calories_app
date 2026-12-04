package com.nafis.calories.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.TrackerState
import com.nafis.calories.domain.model.WorkoutDaySummary
import com.nafis.calories.domain.model.WorkoutRecommendations
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.domain.repository.WorkoutCatalogRepository
import com.nafis.calories.domain.repository.WorkoutRecommendationRepository
import com.nafis.calories.domain.repository.WorkoutRepository
import com.nafis.calories.domain.repository.WorkoutTracker
import com.nafis.calories.domain.repository.UserProfileRepository
import com.nafis.calories.domain.usecase.GetTodayWorkoutSummaryUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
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
    val hasWeight: Boolean = false,
    val isStopping: Boolean = false,
    val unsavedReason: String? = null,
    val autoEnded: FinishResult? = null,
    val errorMessage: String? = null,
    val suggestions: WorkoutSuggestions = WorkoutSuggestions()
) {
    val activeWorkout: ActiveWorkout? get() = (tracker as? TrackerState.Active)?.workout

    fun typeOf(key: String): WorkoutType? = types.firstOrNull { it.key == key }
}

sealed interface SuggestionState {
    data object Loading : SuggestionState
    data class Loaded(val data: WorkoutRecommendations) : SuggestionState
    data class Failed(val message: String) : SuggestionState
}

data class WorkoutSuggestions(
    val minutes: Int = DEFAULT_MINUTES,
    val state: SuggestionState = SuggestionState.Loading
) {
    companion object {
        const val DEFAULT_MINUTES = 30
        val MINUTE_OPTIONS = listOf(15, 30, 45, 60)
    }
}

private data class OverviewData(
    val types: List<WorkoutType>,
    val today: WorkoutDaySummary,
    val history: List<WorkoutSession>,
    val hasWeight: Boolean
)

private data class Overlay(
    val screen: WorkoutScreenState = WorkoutScreenState.Overview,
    val isStarting: Boolean = false,
    val isStopping: Boolean = false,
    val unsavedReason: String? = null,
    val errorMessage: String? = null
)

class WorkoutViewModel(
    private val catalog: WorkoutCatalogRepository,
    private val repository: WorkoutRepository,
    private val tracker: WorkoutTracker,
    todaySummary: GetTodayWorkoutSummaryUseCase,
    private val recommendations: WorkoutRecommendationRepository,
    profileRepository: UserProfileRepository
) : ViewModel() {

    private val types = MutableStateFlow<List<WorkoutType>>(emptyList())
    private val overlay = MutableStateFlow(Overlay())
    private val suggestions = MutableStateFlow(WorkoutSuggestions())
    private val suggestionRequests = MutableStateFlow(0)

    val uiState: StateFlow<WorkoutUiState> = combine(
        combine(
            types,
            todaySummary(),
            repository.observeSessions().map { it.take(HISTORY_LIMIT) },
            profileRepository.profile.map { (it?.weightKg ?: 0.0) > 0.0 },
            ::OverviewData
        ),
        tracker.state,
        tracker.autoEnded,
        overlay,
        suggestions
    ) { data, trackerState, autoEnded, overlay, suggestions ->
        WorkoutUiState(
            screen = overlay.resolveScreen(trackerState),
            types = data.types,
            today = data.today,
            history = data.history,
            tracker = trackerState,
            hasWeight = data.hasWeight,
            isStopping = overlay.isStopping,
            unsavedReason = overlay.unsavedReason,
            autoEnded = autoEnded,
            errorMessage = overlay.errorMessage,
            suggestions = suggestions
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WorkoutUiState())

    init {
        viewModelScope.launch { types.value = catalog.catalog().types }
        viewModelScope.launch {
            tracker.state.collect { state ->
                if (state is TrackerState.Active) overlay.update { it.copy(isStarting = false) }
            }
        }
        viewModelScope.launch {
            recommendations.serverHistoryChanged.collect { refreshSuggestions() }
        }
        viewModelScope.launch {
            suggestionRequests.filter { it > 0 }.collectLatest { loadSuggestions() }
        }
    }

    private suspend fun loadSuggestions() {
        val minutes = suggestions.value.minutes
        suggestions.update { if (it.hasLoaded(minutes)) it else it.copy(state = SuggestionState.Loading) }
        val result = recommendations.fetch(minutes)
        suggestions.update { current ->
            when {
                current.minutes != minutes -> current
                result.isSuccess -> current.copy(state = SuggestionState.Loaded(result.getOrThrow()))
                current.hasLoaded(minutes) -> current
                else -> current.copy(
                    state = SuggestionState.Failed(result.exceptionOrNull()?.message ?: SUGGESTION_FAILED_MESSAGE)
                )
            }
        }
    }

    private fun WorkoutSuggestions.hasLoaded(minutes: Int): Boolean =
        (state as? SuggestionState.Loaded)?.data?.availableMinutes == minutes

    fun refreshSuggestions() {
        suggestionRequests.update { it + 1 }
    }

    fun selectSuggestionMinutes(minutes: Int) {
        if (minutes == suggestions.value.minutes) return
        suggestions.update { it.copy(minutes = minutes) }
        refreshSuggestions()
    }

    fun selectSuggestion(typeKey: String) {
        uiState.value.typeOf(typeKey)?.let(::select)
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
        if (!uiState.value.hasWeight) return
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

    fun stop(manualDistanceM: Double? = null) {
        if (overlay.value.isStopping) return
        overlay.update { it.copy(isStopping = true, errorMessage = null) }
        viewModelScope.launch {
            val result = tracker.stop(manualDistanceM)
            overlay.update {
                when (result) {
                    is FinishResult.Saved -> it.copy(
                        screen = WorkoutScreenState.Summary(result.session, fromHistory = false),
                        isStopping = false
                    )
                    FinishResult.TooShort -> it.copy(isStopping = false, unsavedReason = TOO_SHORT_MESSAGE)
                    FinishResult.NoMovement -> it.copy(isStopping = false, unsavedReason = NO_MOVEMENT_MESSAGE)
                    is FinishResult.Failed -> it.copy(isStopping = false, errorMessage = result.message)
                }
            }
        }
    }

    fun continueAfterTooShort() {
        overlay.update { it.copy(unsavedReason = null) }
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
        overlay.update { it.copy(screen = WorkoutScreenState.Overview, unsavedReason = null) }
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
        const val SUGGESTION_FAILED_MESSAGE = "Saran olahraga belum bisa dimuat."
        const val TOO_SHORT_MESSAGE = "Waktu bergerak kurang dari 1 menit, jadi sesi belum bisa disimpan. Lanjutkan sesi atau buang?"
        const val NO_MOVEMENT_MESSAGE = "Belum ada gerakan yang terdeteksi, jadi sesi belum bisa disimpan. Lanjutkan sesi atau buang?"
    }
}