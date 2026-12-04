package com.nafis.calories.data.sync

import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.data.local.mapper.toEntity
import com.nafis.calories.data.remote.api.CaloriesApi
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.WorkoutMetrics
import com.nafis.calories.testing.FakeWorkoutSessionDao
import com.nafis.calories.testing.workoutSession
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutSyncerTest {

    private val dao = FakeWorkoutSessionDao()
    private val requests = mutableListOf<String>()
    private val bodies = mutableListOf<JsonObject>()
    private var postStatus = HttpStatusCode.Created
    private var deleteStatus = HttpStatusCode.NoContent

    private val events = WorkoutSyncEvents()
    private val syncer = WorkoutSyncer(api(), dao, events)

    @Test
    fun uploadsPendingSessionWithContractFieldsAndMarksItSynced() = runTest {
        val session = workoutSession("a", startedAt = 1_000L)
        dao.insert(session.copy(metrics = session.metrics.copy(peakSpeedKmh = 6.2)).toEntity())

        syncer.sync()

        assertEquals(listOf("POST api/v1/me/workouts"), requests)
        assertEquals(CONTRACT_FIELDS, bodies.single().keys)
        val sources = bodies.single().getValue("metric_sources").jsonObject
        assertEquals("step_counter", sources.getValue("steps").jsonPrimitive.content)
        assertEquals("gps", sources.getValue("distance").jsonPrimitive.content)
        assertEquals("synced", dao.rows.value.getValue("a").syncStatus)
        assertEquals("wk_1", dao.rows.value.getValue("a").remoteId)
    }

    @Test
    fun omitsUnmeasuredMetricsInsteadOfSendingZero() = runTest {
        val timed = workoutSession("a", startedAt = 1_000L).copy(
            workoutType = "yoga",
            metrics = WorkoutMetrics(activeDurationS = 1800, pausedDurationS = 60)
        )
        dao.insert(timed.toEntity())

        syncer.sync()

        val body = bodies.single()
        assertEquals(CONTRACT_FIELDS - setOf("steps", "distance_m", "gps_covered_s", "peak_speed_kmh"), body.keys)
        val sources = body.getValue("metric_sources").jsonObject
        assertEquals(MetricSource.NONE.key, sources.getValue("steps").jsonPrimitive.content)
        assertEquals(MetricSource.NONE.key, sources.getValue("distance").jsonPrimitive.content)
    }

    @Test
    fun finalRejectionIsKeptLocallyAndNotRetried() = runTest {
        dao.insert(workoutSession("a", startedAt = 1_000L).toEntity())
        postStatus = HttpStatusCode.UnprocessableEntity

        syncer.sync()
        syncer.sync()

        assertEquals(1, requests.size)
        assertEquals("rejected", dao.rows.value.getValue("a").syncStatus)
        assertNull(dao.rows.value.getValue("a").deletedAt)
    }

    @Test
    fun conflictAndGoneAreFinal() = runTest {
        dao.insert(workoutSession("a", startedAt = 1_000L).toEntity())
        postStatus = HttpStatusCode.Conflict
        syncer.sync()
        dao.insert(workoutSession("b", startedAt = 2_000L).toEntity())
        postStatus = HttpStatusCode.Gone
        syncer.sync()

        assertEquals("rejected", dao.rows.value.getValue("a").syncStatus)
        assertEquals("rejected", dao.rows.value.getValue("b").syncStatus)
    }

    @Test
    fun retryableErrorKeepsSessionsPendingAndStopsTheBatch() = runTest {
        dao.insert(workoutSession("a", startedAt = 1_000L).toEntity())
        dao.insert(workoutSession("b", startedAt = 2_000L).toEntity())
        postStatus = HttpStatusCode.ServiceUnavailable

        syncer.sync()

        assertEquals(1, requests.size)
        assertTrue(dao.rows.value.values.all { it.syncStatus == "pending" })
    }

    @Test
    fun missingEndpointIsRetriedLater() = runTest {
        dao.insert(workoutSession("a", startedAt = 1_000L).toEntity())
        postStatus = HttpStatusCode.NotFound

        syncer.sync()
        postStatus = HttpStatusCode.Created
        syncer.sync()

        assertEquals(2, requests.size)
        assertEquals("synced", dao.rows.value.getValue("a").syncStatus)
    }

    @Test
    fun deletionsAreSentBeforeUploadsAndRemovedLocally() = runTest {
        dao.insert(workoutSession("old", startedAt = 1_000L).toEntity())
        dao.insert(workoutSession("new", startedAt = 2_000L).toEntity())
        dao.softDelete("old", deletedAt = 5_000L)

        syncer.sync()

        assertEquals(listOf("DELETE api/v1/me/workouts/old", "POST api/v1/me/workouts"), requests)
        assertFalse("old" in dao.rows.value)
        assertEquals("synced", dao.rows.value.getValue("new").syncStatus)
    }

    @Test
    fun failedDeletionKeepsTombstoneForNextSync() = runTest {
        dao.insert(workoutSession("old", startedAt = 1_000L).toEntity())
        dao.softDelete("old", deletedAt = 5_000L)
        deleteStatus = HttpStatusCode.InternalServerError

        syncer.sync()

        assertTrue("old" in dao.rows.value)
    }

    @Test
    fun accountChangeRequeuesSessionsAndDropsTombstones() = runTest {
        dao.insert(workoutSession("synced", startedAt = 1_000L).toEntity())
        dao.insert(workoutSession("rejected", startedAt = 2_000L).toEntity())
        dao.insert(workoutSession("deleted", startedAt = 3_000L).toEntity())
        dao.markSynced("synced", "wk_9")
        dao.markRejected("rejected")
        dao.softDelete("deleted", deletedAt = 5_000L)

        syncer.onAccountChanged()

        assertEquals(setOf("synced", "rejected"), dao.rows.value.keys)
        assertTrue(dao.rows.value.values.all { it.syncStatus == "pending" && it.remoteId == null })
    }

    @Test
    fun notifiesOnlyWhenServerHistoryChanged() = runTest {
        val received = mutableListOf<Unit>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { events.serverHistoryChanged.toList(received) }

        syncer.sync()
        assertTrue(received.isEmpty())

        dao.insert(workoutSession("a", startedAt = 1_000L).toEntity())
        syncer.sync()
        assertEquals(1, received.size)

        dao.insert(workoutSession("b", startedAt = 2_000L).toEntity())
        postStatus = HttpStatusCode.UnprocessableEntity
        syncer.sync()
        assertEquals(1, received.size)

        job.cancel()
    }

    @Test
    fun onlyContractRejectionsAreFinal() {
        val final = listOf(400, 409, 410, 422).map(HttpStatusCode::fromValue)
        val retryable = listOf(401, 403, 404, 408, 429, 500, 503).map(HttpStatusCode::fromValue)

        assertTrue(final.all(SyncResponsePolicy::isFinalRejection))
        assertTrue(retryable.none(SyncResponsePolicy::isFinalRejection))
    }

    private fun api() = CaloriesApi(
        HttpClient(
            MockEngine { request ->
                val path = request.url.encodedPath.removePrefix("/")
                requests += "${request.method.value} $path"
                if (request.method == HttpMethod.Post) {
                    val text = request.body.toByteArray().decodeToString()
                    bodies += AppJson.parseToJsonElement(text).jsonObject
                    respond(
                        content = """{"id":"wk_${bodies.size}","client_id":"x"}""",
                        status = postStatus,
                        headers = headersOf(HttpHeaders.ContentType, "application/json")
                    )
                } else {
                    respond(content = "", status = deleteStatus)
                }
            }
        ) {
            install(ContentNegotiation) { json(AppJson) }
            defaultRequest { url("https://api.test/") }
        }
    )

    private companion object {
        val CONTRACT_FIELDS = setOf(
            "client_id", "workout_type", "started_at", "ended_at", "active_duration_s", "paused_duration_s",
            "timezone", "steps", "distance_m", "gps_covered_s", "peak_speed_kmh", "metric_sources",
            "weight_kg", "met_used", "active_kcal", "calc_version", "catalog_version", "platform"
        )
    }
}