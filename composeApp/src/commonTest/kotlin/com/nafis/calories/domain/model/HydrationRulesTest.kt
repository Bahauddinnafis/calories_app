package com.nafis.calories.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HydrationRulesTest {

    @Test
    fun recognizesPlainWaterNames() {
        listOf("Air Mineral", "air putih", "Aqua 600ml", "Le Minerale 1,5 L", "Segelas Air Putih", "Air Es")
            .forEach { assertTrue(HydrationRules.isPlainWater(it), it) }
    }

    @Test
    fun rejectsOtherDrinks() {
        listOf("Es Teh Manis", "Air Kelapa", "Kopi Susu", "Jus Jeruk", "Nasi Goreng", "Watermelon", "")
            .forEach { assertFalse(HydrationRules.isPlainWater(it), it) }
    }

    @Test
    fun estimatesVolumeFromServingWeightForCaloriefreeWater() {
        assertEquals(600.0, HydrationRules.estimateMl("Air Mineral", 600.0, 0.0))
        assertEquals(250.0, HydrationRules.estimateMl("Air Putih", 250.0, null))
    }

    @Test
    fun ignoresWaterNamedItemsWithCalories() {
        assertNull(HydrationRules.estimateMl("Air Mineral", 300.0, 60.0))
    }

    @Test
    fun reportedVolumeOverridesNameRules() {
        assertEquals(330.0, HydrationRules.resolveMl(330.0, "Minuman Botol", 330.0, 0.0))
        assertNull(HydrationRules.resolveMl(0.0, "Air Mineral", 600.0, 0.0))
        assertEquals(600.0, HydrationRules.resolveMl(null, "Air Mineral", 600.0, 0.0))
    }

    @Test
    fun combinesManualGlassesWithScannedWater() {
        assertEquals(2, HydrationRules.totalGlasses(0, 600.0))
        assertEquals(5, HydrationRules.totalGlasses(3, 600.0))
        assertEquals(1, HydrationRules.totalGlasses(0, 200.0))
        assertEquals(0, HydrationRules.totalGlasses(0, 0.0))
    }

    @Test
    fun scalesHydrationWithConsumedPortion() {
        val result = waterScan()
        assertEquals(300.0, result.hydrationMlFor(300.0))
        assertEquals(600.0, result.hydrationMlFor(600.0))
    }

    private fun waterScan() = ScanResult(
        scanId = "scan-water",
        mealName = "Air Mineral",
        servingWeightG = 600.0,
        servingConfidence = 0.9,
        ingredients = emptyList(),
        totalNutrition = Nutrition.empty().copy(energyKcal = 0.0),
        isComplete = true,
        missingNutrients = emptyList(),
        overallConfidence = 0.9,
        uncertaintyNotes = emptyList()
    )
}