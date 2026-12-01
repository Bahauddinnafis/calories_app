package com.nafis.calories.domain.model

import com.nafis.calories.testing.offlineFood
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.test.assertNull

class OfflineFoodTest {

    @Test
    fun confidentPredictionWithClearMarginIsAccepted() {
        val accepted = OfflineRecognitionRules.accept(
            listOf(FoodPrediction("Soto", 0.1), FoodPrediction("Rawon", 0.85))
        )

        assertEquals("Rawon", accepted?.label)
    }

    @Test
    fun lowConfidencePredictionIsRejected() {
        assertNull(OfflineRecognitionRules.accept(listOf(FoodPrediction("Rawon", 0.69))))
    }

    @Test
    fun ambiguousPredictionIsRejected() {
        assertNull(OfflineRecognitionRules.accept(listOf(FoodPrediction("Rawon", 0.75), FoodPrediction("Soto", 0.6))))
    }

    @Test
    fun candidatesAreTheTopPredictionsAboveTheCandidateThreshold() {
        val candidates = OfflineRecognitionRules.candidates(
            listOf(
                FoodPrediction("Soto", 0.26),
                FoodPrediction("Rawon", 0.21),
                FoodPrediction("Nasi Goreng", 0.42),
                FoodPrediction("Sate", 0.22),
                FoodPrediction("Pizza", 0.05)
            )
        )

        assertEquals(listOf("Nasi Goreng", "Soto", "Sate"), candidates.map { it.label })
    }

    @Test
    fun noPredictionIsRejected() {
        assertNull(OfflineRecognitionRules.accept(emptyList()))
    }

    @Test
    fun offlineResultUsesStandardServing() {
        val result = offlineFood(servingWeightG = 250.0, energyKcalPer100g = 120.0)
            .toScanResult(scanId = OfflineScanId.create(), confidence = 0.9, timestamp = 1L)

        assertEquals(300.0, result.totalNutrition.energyKcal)
        assertEquals(12.5, result.totalNutrition.proteinG)
        assertEquals(250.0, result.defaultConsumedWeightG)
        assertEquals("piring", result.servingUnitName)
        assertEquals(ScanStatus.COMPLETED, result.status)
        assertEquals(AnalysisState.OFFLINE_PENDING, result.analysisState)
        assertEquals("TKPI", result.ingredients.single().source?.sourceName)
    }

    @Test
    fun offlineScanIdsAreUnique() {
        assertNotEquals(OfflineScanId.create(), OfflineScanId.create())
    }

    @Test
    fun unknownAnalysisStateFallsBackToServer() {
        assertEquals(AnalysisState.SERVER, AnalysisState.fromKey(null))
        assertEquals(AnalysisState.REANALYZED, AnalysisState.fromKey("reanalyzed"))
        assertTrue(AnalysisState.OFFLINE_FINAL.isOffline)
        assertFalse(AnalysisState.REANALYZED.isOffline)
    }
}