package com.nafis.calories.domain.model

import com.nafis.calories.utils.NutrientLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SugarGuidanceTest {

    @Test
    fun matchesTheBackendContractVectors() {
        val vectors = listOf(
            Triple(1500.0, 18.8, 37.5),
            Triple(1740.0, 21.8, 43.5),
            Triple(1800.0, 22.5, 45.0),
            Triple(2000.0, 25.0, 50.0),
            Triple(2600.0, 32.5, 50.0)
        )
        vectors.forEach { (energy, ideal, limit) ->
            assertEquals(ideal, SugarGuidance.idealG(energy), "ideal for $energy kcal")
            assertEquals(limit, SugarGuidance.limitG(energy), "limit for $energy kcal")
        }
    }

    @Test
    fun dailyTargetsDeriveSugarGuidanceFromEnergy() {
        val targets = DailyTargets(energyKcal = 1800.0, proteinG = 135.0, carbohydrateG = 203.0, fatG = 50.0)

        assertEquals(22.5, targets.sugarIdealG)
        assertEquals(45.0, targets.sugarLimitG)
    }

    @Test
    fun portionLevelUsesTenAndThirtyPercentOfTheLimit() {
        assertEquals(NutrientLevel.LOW, SugarGuidance.portionLevel(4.0, 45.0))
        assertEquals(NutrientLevel.MODERATE, SugarGuidance.portionLevel(4.5, 45.0))
        assertEquals(NutrientLevel.MODERATE, SugarGuidance.portionLevel(13.5, 45.0))
        assertEquals(NutrientLevel.HIGH, SugarGuidance.portionLevel(20.0, 45.0))
    }

    @Test
    fun dayStatusComparesAgainstIdealAndLimit() {
        assertEquals(SugarDayStatus.WITHIN_IDEAL, SugarGuidance.dayStatus(22.5, 22.5, 45.0))
        assertEquals(SugarDayStatus.NEAR_LIMIT, SugarGuidance.dayStatus(30.0, 22.5, 45.0))
        assertEquals(SugarDayStatus.OVER_LIMIT, SugarGuidance.dayStatus(45.1, 22.5, 45.0))
    }

    @Test
    fun onlyContractSourcesAreForwarded() {
        assertEquals("recipe", SugarGuidance.knownSource("recipe"))
        assertNull(SugarGuidance.knownSource("ai_estimation"))
        assertNull(SugarGuidance.knownSource(null))
    }
}
