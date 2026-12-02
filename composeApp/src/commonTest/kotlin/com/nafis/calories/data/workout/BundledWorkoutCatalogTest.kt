package com.nafis.calories.data.workout

import com.nafis.calories.domain.model.SpeedFormula
import com.nafis.calories.domain.model.SpeedRange
import com.nafis.calories.domain.model.WorkoutTracking
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BundledWorkoutCatalogTest {

    private fun catalog(json: String) = BundledWorkoutCatalog { json.encodeToByteArray() }

    @Test
    fun validItemsAreParsed() = runTest {
        val catalog = catalog(VALID_CATALOG)
        val walking = catalog.find("walking")

        assertEquals("compendium-2024.1", catalog.catalog().version)
        assertEquals(WorkoutTracking.STEPS_GPS, walking?.tracking)
        assertEquals(SpeedFormula.WALKING, walking?.speedFormula)
        assertEquals(SpeedRange(3.0, 8.0), walking?.validSpeed)
        assertEquals(3.8, walking?.met)
        assertEquals("17190", walking?.compendiumCode)
        assertEquals(SpeedFormula.NONE, catalog.find("yoga")?.speedFormula)
    }

    @Test
    fun invalidItemsAreSkipped() = runTest {
        val keys = catalog(VALID_CATALOG).catalog().types.map { it.key }

        assertEquals(listOf("walking", "yoga"), keys)
    }

    @Test
    fun malformedCatalogIsTreatedAsEmpty() = runTest {
        val catalog = catalog("{ not json")

        assertTrue(catalog.catalog().types.isEmpty())
        assertNull(catalog.find("walking"))
    }

    private companion object {
        const val VALID_CATALOG = """
            {
              "version": "compendium-2024.1",
              "items": [
                {
                  "key": "walking",
                  "name": "Jalan Kaki",
                  "tracking": "steps_gps",
                  "speed_formula": "walking",
                  "met": 3.8,
                  "valid_speed_kmh": { "min": 3.0, "max": 8.0 },
                  "speed_limit_kmh": 12.0,
                  "compendium_code": "17190"
                },
                { "key": "yoga", "name": "Yoga", "tracking": "timed", "met": 2.3 },
                { "key": "unknown", "name": "Unknown", "tracking": "teleport", "met": 3.0 },
                { "key": "sleep", "name": "Tidur", "tracking": "timed", "met": 0.9 },
                { "key": "walking", "name": "Duplikat", "tracking": "timed", "met": 9.0 }
              ]
            }
        """
    }
}
