package com.nafis.calories.domain.model

import com.nafis.calories.data.workout.BundledWorkoutCatalog
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class MetV2VectorsTest {

    private val catalog = BundledWorkoutCatalog { File(CATALOG_PATH).readBytes() }

    private data class Vector(
        val number: Int,
        val type: String,
        val distanceM: Double?,
        val source: MetricSource,
        val weightKg: Double,
        val met: Double,
        val kcal: Double,
        val coveredS: Long = ACTIVE_S
    )

    private val vectors = listOf(
        Vector(1, "walking", 2500.0, MetricSource.GPS, 70.0, 3.800, 98.0),
        Vector(2, "brisk_walking", 3100.0, MetricSource.GPS, 70.0, 4.975, 139.1),
        Vector(3, "walking", 1000.0, MetricSource.GPS, 70.0, 2.083, 37.9),
        Vector(4, "walking", 4500.0, MetricSource.GPS, 60.0, 7.750, 202.5),
        Vector(5, "jogging", 4000.0, MetricSource.GPS, 70.0, 8.344, 257.1),
        Vector(6, "running", 5000.0, MetricSource.GPS, 70.0, 9.433, 295.2),
        Vector(7, "cycling", 7200.0, MetricSource.GPS, 70.0, 5.540, 158.9),
        Vector(8, "cycling", 15000.0, MetricSource.GPS, 70.0, 13.543, 439.0),
        Vector(9, "treadmill", 2700.0, MetricSource.MANUAL, 70.0, 4.200, 112.0),
        Vector(10, "treadmill", 4350.0, MetricSource.MANUAL, 70.0, 8.714, 270.0),
        Vector(11, "walking", 2000.0, MetricSource.GPS, 70.0, 3.640, 92.4, coveredS = 1500),
        Vector(12, "treadmill", null, MetricSource.NONE, 70.0, 3.800, 98.0)
    )

    @Test
    fun bundledCatalogMatchesBackendVectors() = runTest {
        assertEquals("compendium-2024.2", catalog.catalog().version)
        vectors.forEach { vector ->
            val type = catalog.find(vector.type) ?: error("Missing type ${vector.type}")
            val metrics = WorkoutMetrics(
                activeDurationS = ACTIVE_S,
                distanceM = vector.distanceM,
                gpsCoveredS = vector.coveredS.takeIf { vector.source == MetricSource.GPS },
                distanceSource = vector.source
            )
            val estimate = CalorieBurnCalculator.estimate(type, metrics, vector.weightKg)

            assertEquals(vector.met, estimate.met, "vector ${vector.number} met")
            assertEquals(vector.kcal, estimate.activeKcal, "vector ${vector.number} kcal")
        }
    }

    private companion object {
        const val ACTIVE_S = 1800L
        const val CATALOG_PATH = "src/commonMain/composeResources/files/workout_catalog.json"
    }
}
