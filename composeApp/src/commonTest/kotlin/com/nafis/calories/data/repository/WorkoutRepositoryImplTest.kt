package com.nafis.calories.data.repository

import com.nafis.calories.data.sync.SyncTrigger
import com.nafis.calories.domain.model.PauseEvent
import com.nafis.calories.domain.model.PauseKind
import com.nafis.calories.testing.FakeWorkoutSessionDao
import com.nafis.calories.testing.TestClock
import com.nafis.calories.testing.workoutSession
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkoutRepositoryImplTest {

    private val dao = FakeWorkoutSessionDao()
    private val clock = TestClock()
    private val syncTrigger = SyncTrigger()
    private val repository = WorkoutRepositoryImpl(dao, clock, syncTrigger)

    @Test
    fun savedSessionIsVisibleAndPendingSync() = runTest {
        val session = workoutSession("a", startedAt = 1_000)

        assertTrue(repository.save(session).isSuccess)

        assertEquals(listOf(session), repository.observeSessions().first())
        assertEquals(listOf("a"), dao.getPendingSync().map { it.clientId })
    }

    @Test
    fun pauseHistorySurvivesStorage() = runTest {
        val pauses = listOf(
            PauseEvent(startMs = 1_000, endMs = 6_000, kind = PauseKind.BEFORE_MOVING),
            PauseEvent(startMs = 60_000, endMs = 85_000, kind = PauseKind.AUTO),
            PauseEvent(startMs = 120_000, endMs = 130_000, kind = PauseKind.AFTER_MOVING)
        )
        val session = workoutSession("a", startedAt = 1_000).copy(pauses = pauses)

        repository.save(session)

        assertEquals(pauses, repository.observeSessions().first().single().pauses)
        assertTrue(dao.getByClientId("a")!!.pauseEventsJson.contains("\"before_moving\""))
    }

    @Test
    fun savingSameClientIdTwiceKeepsTheFirstSession() = runTest {
        repository.save(workoutSession("a", startedAt = 1_000, activeKcal = 100.0))
        repository.save(workoutSession("a", startedAt = 1_000, activeKcal = 999.0))

        assertEquals(listOf(100.0), repository.observeSessions().first().map { it.activeKcal })
    }

    @Test
    fun deletedSessionIsHiddenButQueuedForServerDeletion() = runTest {
        repository.save(workoutSession("a", startedAt = 1_000))

        repository.delete("a")

        assertTrue(repository.observeSessions().first().isEmpty())
        assertTrue(dao.getPendingSync().isEmpty())
        assertEquals(clock.now().toEpochMilliseconds(), dao.getPendingDeletions().single().deletedAt)
    }

    @Test
    fun saveAndDeleteRequestSync() = runTest {
        var requests = 0
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { syncTrigger.requests.collect { requests++ } }

        repository.save(workoutSession("a", startedAt = 1_000))
        yield()
        assertEquals(1, requests)

        repository.delete("a")
        yield()
        assertEquals(2, requests)

        repository.delete("missing")
        yield()
        assertEquals(2, requests)
        collector.cancel()
    }
}