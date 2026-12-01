package com.nafis.calories.domain.model

import com.nafis.calories.testing.offlineFood
import com.nafis.calories.testing.serverScanResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReanalysisPolicyTest {

    private val offline = offlineFood(servingWeightG = 200.0)
        .toScanResult(scanId = OfflineScanId.create(), confidence = 0.9, timestamp = 1_000L)
        .copy(mealType = MealType.LUNCH)

    private val server = serverScanResult().copy(singleServingWeightG = 180.0, servingWeightG = 360.0)

    @Test
    fun serverResultKeepsOriginalTimeAndMealType() {
        val merged = ReanalysisPolicy.merge(offline, server)

        assertEquals("Pecel", merged.mealName)
        assertEquals(1_000L, merged.timestamp)
        assertEquals(MealType.LUNCH, merged.mealType)
        assertEquals(AnalysisState.REANALYZED, merged.analysisState)
    }

    @Test
    fun untouchedPortionUsesServerDefault() {
        val merged = ReanalysisPolicy.merge(offline.copy(consumedWeightG = 200.0), server)

        assertEquals(180.0, merged.consumedWeightG)
    }

    @Test
    fun portionAdjustedByUserIsKept() {
        val merged = ReanalysisPolicy.merge(offline.copy(consumedWeightG = 300.0), server)

        assertEquals(300.0, merged.consumedWeightG)
    }

    @Test
    fun connectivityFailuresNeverGiveUp() {
        val offlineError = ScanRequestException("offline", code = ScanRequestException.CODE_NETWORK_UNAVAILABLE)

        assertFalse(ReanalysisPolicy.shouldGiveUp(offlineError, previousAttempts = 100))
    }

    @Test
    fun nonRetryableErrorsGiveUpImmediately() {
        val error = ScanRequestException("no food", code = "no_food_detected", retryable = false)

        assertTrue(ReanalysisPolicy.shouldGiveUp(error, previousAttempts = 0))
    }

    @Test
    fun retryableErrorsGiveUpAfterMaxAttempts() {
        val error = ScanRequestException("server error")

        assertFalse(ReanalysisPolicy.shouldGiveUp(error, previousAttempts = ReanalysisPolicy.MAX_ATTEMPTS - 2))
        assertTrue(ReanalysisPolicy.shouldGiveUp(error, previousAttempts = ReanalysisPolicy.MAX_ATTEMPTS - 1))
    }
}