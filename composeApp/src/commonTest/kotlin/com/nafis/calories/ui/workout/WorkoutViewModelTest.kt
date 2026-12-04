package com.nafis.calories.ui.workout

import com.nafis.calories.data.repository.WorkoutRepositoryImpl
import com.nafis.calories.data.sync.SyncTrigger
import com.nafis.calories.data.workout.BundledWorkoutCatalog
import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.TrackerState
import com.nafis.calories.domain.model.WorkoutStatus
import com.nafis.calories.domain.model.WorkoutType
import com.nafis.calories.domain.model.WorkoutIntensity
import com.nafis.calories.domain.model.WorkoutRecommendation
import com.nafis.calories.domain.model.WorkoutRecommendations
import com.nafis.calories.domain.repository.WorkoutRecommendationRepository
import com.nafis.calories.domain.repository.WorkoutTracker
import com.nafis.calories.domain.usecase.GetTodayWorkoutSummaryUseCase
import com.nafis.calories.testing.FakeWorkoutSessionDao
import com.nafis.calories.testing.FakeProfileRepository
import com.nafis.calories.testing.TestClock
import com.nafis.calories.testing.testProfile
import com.nafis.calories.testing.fixedDayStart
import com.nafis.calories.testing.workoutSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModelTest {

    private val tracker = FakeWorkoutTracker()
    private val recommendations = FakeRecommendationRepository()
    private val clock = TestClock()
    private val profiles = FakeProfileRepository(testProfile(weightKg = 70.0))
    private lateinit var viewModel: WorkoutViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val repository = WorkoutRepositoryImpl(FakeWorkoutSessionDao(), clock, SyncTrigger())
        viewModel = WorkoutViewModel(
            catalog = BundledWorkoutCatalog { CATALOG.encodeToByteArray() },
            repository = repository,
            tracker = tracker,
            todaySummary = GetTodayWorkoutSummaryUseCase(repository, fixedDayStart(clock)),
            recommendations = recommendations,
            profileRepository = profiles
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val walking get() = viewModel.uiState.value.types.first { it.key == "walking" }

    @Test
    fun catalogIsLoaded() {
        assertEquals(listOf("walking", "yoga"), viewModel.uiState.value.types.map { it.key })
    }

    @Test
    fun selectingThenStartingOpensLiveScreen() {
        viewModel.select(walking)
        assertEquals(WorkoutScreenState.Preparing(walking), viewModel.uiState.value.screen)

        viewModel.start()

        assertEquals(walking, tracker.started)
        assertEquals(WorkoutScreenState.Live, viewModel.uiState.value.screen)
    }

    @Test
    fun startIsBlockedWithoutWeight() {
        profiles.profile.value = null
        viewModel.select(walking)

        viewModel.start()

        assertFalse(viewModel.uiState.value.hasWeight)
        assertNull(tracker.started)
        assertEquals(WorkoutScreenState.Preparing(walking), viewModel.uiState.value.screen)
    }

    @Test
    fun liveScreenFallsBackToOverviewWhenSessionEndsElsewhere() {
        viewModel.select(walking)
        viewModel.start()
        tracker.state.value = TrackerState.Active(activeWorkout(walking))
        tracker.state.value = TrackerState.Idle

        assertEquals(WorkoutScreenState.Overview, viewModel.uiState.value.screen)
    }

    @Test
    fun selectingWhileSessionIsActiveReopensLiveScreen() {
        tracker.state.value = TrackerState.Active(activeWorkout(walking))

        viewModel.select(walking)

        assertEquals(WorkoutScreenState.Live, viewModel.uiState.value.screen)
    }

    @Test
    fun tooShortSessionAsksWhatToDo() = runTest {
        startActive()
        tracker.stopResult = FinishResult.TooShort

        viewModel.stop()

        assertTrue(viewModel.uiState.value.unsavedReason.orEmpty().contains("kurang dari 1 menit"))
        assertEquals(WorkoutScreenState.Live, viewModel.uiState.value.screen)

        viewModel.discard()

        assertTrue(tracker.discarded)
        assertNull(viewModel.uiState.value.unsavedReason)
        assertEquals(WorkoutScreenState.Overview, viewModel.uiState.value.screen)
    }

    @Test
    fun sessionWithoutMovementExplainsWhyItCannotBeSaved() = runTest {
        startActive()
        tracker.stopResult = FinishResult.NoMovement

        viewModel.stop()

        assertTrue(viewModel.uiState.value.unsavedReason.orEmpty().contains("Belum ada gerakan"))

        viewModel.continueAfterTooShort()

        assertNull(viewModel.uiState.value.unsavedReason)
        assertEquals(WorkoutScreenState.Live, viewModel.uiState.value.screen)
    }

    @Test
    fun savedSessionShowsSummary() = runTest {
        startActive()
        val session = workoutSession("c1", startedAt = 1_000)
        tracker.stopResult = FinishResult.Saved(session)

        viewModel.stop(manualDistanceM = 2700.0)

        assertEquals(WorkoutScreenState.Summary(session, fromHistory = false), viewModel.uiState.value.screen)
        assertEquals(2700.0, tracker.stoppedWithDistanceM)
    }

    @Test
    fun failedSaveKeepsSessionAndShowsMessage() = runTest {
        startActive()
        tracker.stopResult = FinishResult.Failed("Lengkapi berat badan")

        viewModel.stop()

        assertEquals("Lengkapi berat badan", viewModel.uiState.value.errorMessage)
        assertEquals(WorkoutScreenState.Live, viewModel.uiState.value.screen)
    }

    @Test
    fun backMinimizesLiveScreenAndIsIgnoredOnOverview() {
        startActive()

        assertTrue(viewModel.back())
        assertEquals(WorkoutScreenState.Overview, viewModel.uiState.value.screen)
        assertIs<TrackerState.Active>(viewModel.uiState.value.tracker)
        assertFalse(viewModel.back())
    }

    @Test
    fun autoEndedResultIsShownOnceUntilAcknowledged() {
        tracker.autoEnded.value = FinishResult.TooShort
        assertEquals(FinishResult.TooShort, viewModel.uiState.value.autoEnded)

        viewModel.acknowledgeAutoEnded()

        assertNull(viewModel.uiState.value.autoEnded)
    }

    @Test
    fun suggestionsLoadOnlyWhenRequested() {
        assertTrue(recommendations.requested.isEmpty())

        viewModel.refreshSuggestions()

        assertEquals(listOf(30), recommendations.requested)
        val state = assertIs<SuggestionState.Loaded>(viewModel.uiState.value.suggestions.state)
        assertEquals(listOf("walking"), state.data.items.map { it.workoutType })
    }

    @Test
    fun changingMinutesReloadsSuggestions() {
        viewModel.refreshSuggestions()

        viewModel.selectSuggestionMinutes(45)
        viewModel.selectSuggestionMinutes(45)

        assertEquals(listOf(30, 45), recommendations.requested)
        assertEquals(45, viewModel.uiState.value.suggestions.minutes)
    }

    @Test
    fun failedRefreshKeepsPreviousSuggestions() {
        viewModel.refreshSuggestions()
        recommendations.result = Result.failure(Exception("offline"))

        viewModel.refreshSuggestions()

        assertIs<SuggestionState.Loaded>(viewModel.uiState.value.suggestions.state)
    }

    @Test
    fun failureWithoutPreviousSuggestionsShowsMessage() {
        recommendations.result = Result.failure(Exception("offline"))

        viewModel.refreshSuggestions()

        assertEquals(SuggestionState.Failed("offline"), viewModel.uiState.value.suggestions.state)
    }

    @Test
    fun serverHistoryChangeReloadsSuggestions() {
        viewModel.refreshSuggestions()

        recommendations.serverHistoryChanged.tryEmit(Unit)

        assertEquals(listOf(30, 30), recommendations.requested)
    }

    @Test
    fun startingSuggestionOpensPreparationForThatType() {
        viewModel.selectSuggestion("walking")
        assertEquals(WorkoutScreenState.Preparing(walking), viewModel.uiState.value.screen)

        viewModel.back()
        viewModel.selectSuggestion("unknown")
        assertEquals(WorkoutScreenState.Overview, viewModel.uiState.value.screen)
    }

    private fun startActive() {
        viewModel.select(walking)
        viewModel.start()
        tracker.state.value = TrackerState.Active(activeWorkout(walking))
    }

    private fun activeWorkout(type: WorkoutType) = ActiveWorkout(
        clientId = "c1",
        type = type,
        startedAt = 1_000,
        status = WorkoutStatus.RUNNING,
        hasMoved = true,
        durationS = 35,
        activeDurationS = 30,
        steps = 40,
        distanceM = 25.0,
        currentSpeedKmh = 4.5,
        gpsSignal = GpsSignal.GOOD,
        activeKcal = 3.2
    )

    private class FakeRecommendationRepository : WorkoutRecommendationRepository {
        override val serverHistoryChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val requested = mutableListOf<Int>()
        var result: Result<WorkoutRecommendations>? = null

        override suspend fun fetch(availableMinutes: Int): Result<WorkoutRecommendations> {
            requested += availableMinutes
            return result ?: Result.success(
                WorkoutRecommendations(
                    availableMinutes = availableMinutes,
                    recoveryMode = false,
                    items = listOf(
                        WorkoutRecommendation(
                            workoutType = "walking",
                            name = "Jalan Kaki",
                            durationMin = availableMinutes,
                            intensity = WorkoutIntensity.LOW,
                            estimatedKcal = 50.0,
                            reason = null
                        )
                    )
                )
            )
        }
    }

    private class FakeWorkoutTracker : WorkoutTracker {
        override val state = MutableStateFlow<TrackerState>(TrackerState.Idle)
        override val autoEnded = MutableStateFlow<FinishResult?>(null)
        override val hasStepSensor = true
        var started: WorkoutType? = null
        var stopResult: FinishResult = FinishResult.TooShort
        var discarded = false

        override fun start(type: WorkoutType) {
            started = type
        }

        override fun pause() = Unit
        override fun resume() = Unit
        var stoppedWithDistanceM: Double? = null

        override suspend fun stop(manualDistanceM: Double?): FinishResult {
            stoppedWithDistanceM = manualDistanceM
            return stopResult
        }

        override fun discard() {
            discarded = true
            state.value = TrackerState.Idle
        }

        override fun onAppForeground() = Unit

        override fun acknowledgeAutoEnded() {
            autoEnded.value = null
        }

        override fun gpsPreview(): Flow<GpsSignal> = flowOf(GpsSignal.NONE)
    }

    private companion object {
        const val CATALOG = """
            {
              "version": "test",
              "items": [
                { "key": "walking", "name": "Jalan Kaki", "tracking": "steps_gps", "speed_formula": "walking", "met": 3.8,
                  "valid_speed_kmh": { "min": 3.0, "max": 8.0 }, "speed_limit_kmh": 12.0 },
                { "key": "yoga", "name": "Yoga", "tracking": "timed", "met": 2.3 }
              ]
            }
        """
    }
}