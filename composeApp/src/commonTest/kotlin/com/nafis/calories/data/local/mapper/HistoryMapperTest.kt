package com.nafis.calories.data.local.mapper

import com.nafis.calories.data.local.entity.ScanHistoryEntity
import com.nafis.calories.domain.model.AnalysisState
import com.nafis.calories.domain.model.MealSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HistoryMapperTest {

    @Test
    fun decodesIngredientsWrittenByGsonWithoutNullFields() {
        val gsonJson = """[{"foodName":"Nasi putih","estimatedWeightG":150.0,"matchStatus":"matched",""" +
            """"matchConfidence":0.92,"energyKcal":195.0,"proteinG":3.6}]"""

        val result = HistoryMapper.toDomain(entity(ingredientsJson = gsonJson))

        val ingredient = result.ingredients.single()
        assertEquals("Nasi putih", ingredient.foodName)
        assertNull(ingredient.foodCode)
        assertEquals(195.0, ingredient.nutrition?.energyKcal)
        assertNull(ingredient.source)
    }

    @Test
    fun entryScalesNutritionToTheEatenPortion() {
        val entry = HistoryMapper.toEntry(entity(consumedWeightG = 100.0))

        assertEquals(200.0, entry.energyKcal)
        assertEquals(100.0, entry.consumedWeightG)
        assertNull(entry.imagePath)
    }

    @Test
    fun olderRowsWithoutAPortionCountTheWholePhoto() {
        val entry = HistoryMapper.toEntry(entity(consumedWeightG = null))

        assertEquals(400.0, entry.energyKcal)
        assertEquals(200.0, entry.consumedWeightG)
    }

    @Test
    fun legacyRowsInferTheirSourceFromTheScanId() {
        val entry = HistoryMapper.toEntry(entity(scanId = "product_8991234567890", logSource = null))

        assertEquals(MealSource.PRODUCT, entry.source)
    }

    @Test
    fun analysisStateSurvivesARoundTrip() {
        val stored = HistoryMapper.toDomain(entity(analysisState = AnalysisState.OFFLINE_PENDING.key))
        val written = HistoryMapper.toEntity(stored, imagePath = "", source = ScanHistoryEntity.SOURCE_SCAN, referenceId = null, updatedAt = 0L)

        assertEquals(AnalysisState.OFFLINE_PENDING, stored.analysisState)
        assertEquals(AnalysisState.OFFLINE_PENDING.key, written.analysisState)
        assertEquals(AnalysisState.OFFLINE_PENDING, HistoryMapper.toEntry(written).analysisState)
    }

    @Test
    fun sugarIsScaledToTheEatenPortion() {
        val entry = HistoryMapper.toEntry(entity(consumedWeightG = 100.0, totalSugarG = 18.0))

        assertEquals(9.0, entry.sugarG)
    }

    @Test
    fun zeroSugarIsKeptAndUnknownSugarStaysUnknown() {
        assertEquals(0.0, HistoryMapper.toEntry(entity(totalSugarG = 0.0)).sugarG)
        assertNull(HistoryMapper.toEntry(entity(totalSugarG = null)).sugarG)
    }

    @Test
    fun freeSugarsSurviveARoundTripAndScaleToThePortion() {
        val stored = HistoryMapper.toDomain(entity(totalSugarG = 30.0, totalFreeSugarsG = 20.0, freeSugarsSource = "recipe"))
        val written = HistoryMapper.toEntity(stored, imagePath = "", source = ScanHistoryEntity.SOURCE_SCAN, referenceId = null, updatedAt = 0L)

        assertEquals(20.0, stored.totalNutrition.freeSugarsG)
        assertEquals("recipe", written.freeSugarsSource)
        assertEquals(10.0, HistoryMapper.toEntry(written.copy(consumedWeightG = 100.0)).freeSugarsG)
        assertNull(HistoryMapper.toEntry(entity()).freeSugarsG)
    }

    @Test
    fun rowsFromBeforeTheMigrationAreServerResults() {
        assertEquals(AnalysisState.SERVER, HistoryMapper.toEntry(entity()).analysisState)
    }

    private fun entity(
        scanId: String = "scan-1",
        analysisState: String = AnalysisState.SERVER.key,
        ingredientsJson: String = "[]",
        consumedWeightG: Double? = null,
        logSource: String? = ScanHistoryEntity.SOURCE_SCAN,
        totalSugarG: Double? = null,
        totalFreeSugarsG: Double? = null,
        freeSugarsSource: String? = null
    ) = ScanHistoryEntity(
        scanId = scanId,
        mealName = "Nasi goreng",
        servingWeightG = 200.0,
        servingConfidence = 0.8,
        ingredientsJson = ingredientsJson,
        totalEnergyKcal = 400.0,
        totalProteinG = 12.0,
        totalFatG = 15.0,
        totalCarbohydrateG = 55.0,
        totalSugarG = totalSugarG,
        totalFiberG = null,
        totalSodiumMg = null,
        totalCalciumMg = null,
        totalIronMg = null,
        isComplete = true,
        missingNutrientsJson = "[]",
        overallConfidence = 0.8,
        uncertaintyNotesJson = "[]",
        imagePath = "",
        timestamp = 1_764_000_000_000,
        consumedWeightG = consumedWeightG,
        logSource = logSource,
        analysisState = analysisState,
        totalFreeSugarsG = totalFreeSugarsG,
        freeSugarsSource = freeSugarsSource
    )
}