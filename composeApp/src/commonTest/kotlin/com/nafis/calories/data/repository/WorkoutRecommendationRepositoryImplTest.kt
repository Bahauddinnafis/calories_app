package com.nafis.calories.data.repository

import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.data.remote.api.CaloriesApi
import com.nafis.calories.data.sync.WorkoutSyncEvents
import com.nafis.calories.domain.model.WorkoutIntensity
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkoutRecommendationRepositoryImplTest {

    private var status = HttpStatusCode.OK
    private var body = RESPONSE
    private val requestedUrls = mutableListOf<String>()

    private val repository = WorkoutRecommendationRepositoryImpl(api(), WorkoutSyncEvents())

    @Test
    fun mapsRecommendationsAndSendsAvailableMinutes() = runTest {
        val result = repository.fetch(30).getOrThrow()

        assertTrue(requestedUrls.single().endsWith("api/v1/recommendations/workouts?available_minutes=30"))
        assertTrue(result.recoveryMode)
        assertEquals(30, result.availableMinutes)
        val first = result.items.first()
        assertEquals("walking", first.workoutType)
        assertEquals("Jalan Kaki", first.name)
        assertEquals(30, first.durationMin)
        assertEquals(WorkoutIntensity.LOW, first.intensity)
        assertEquals(53.5, first.estimatedKcal)
    }

    @Test
    fun dropsItemsWithoutTypeOrDuration() = runTest {
        val result = repository.fetch(30).getOrThrow()

        assertEquals(listOf("walking"), result.items.map { it.workoutType })
    }

    @Test
    fun serverErrorBecomesFailure() = runTest {
        status = HttpStatusCode.NotFound
        body = """{"error":{"code":"profile_not_found"}}"""

        val result = repository.fetch(30)

        assertTrue(result.isFailure)
        assertEquals("Saran olahraga belum bisa dimuat.", result.exceptionOrNull()?.message)
    }

    private fun api() = CaloriesApi(
        HttpClient(
            MockEngine { request ->
                requestedUrls += request.url.toString()
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        ) {
            install(ContentNegotiation) { json(AppJson) }
            defaultRequest { url("https://api.test/") }
        }
    )

    private companion object {
        const val RESPONSE = """
            {
              "goal": "lose",
              "available_minutes": 30,
              "recent_workouts_14d": 3,
              "recovery_mode": true,
              "recommendations": [
                { "workout_type": "walking", "name": "Jalan Kaki", "duration_min": 30, "intensity": "low",
                  "estimated_kcal": 53.5, "reason": "Aktivitas ringan untuk pemulihan.", "tracking": "steps_gps" },
                { "workout_type": "", "name": "Kosong", "duration_min": 30, "intensity": "low", "estimated_kcal": 10.0 },
                { "workout_type": "yoga", "name": "Yoga", "duration_min": 0, "intensity": "low", "estimated_kcal": 10.0 }
              ]
            }
        """
    }
}