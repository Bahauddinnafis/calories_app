package com.nafis.calories.domain.usecase

import com.nafis.calories.domain.model.AnalysisState
import com.nafis.calories.domain.model.FoodPrediction
import com.nafis.calories.domain.model.OfflineCandidate
import com.nafis.calories.domain.model.ScanOutcome
import com.nafis.calories.domain.model.ScanRequestException
import com.nafis.calories.domain.model.ScanResult
import com.nafis.calories.testing.FakeFoodAnalysisRepository
import com.nafis.calories.testing.FakeOfflineFoodRecognizer
import com.nafis.calories.testing.FakeOfflineNutritionCatalog
import com.nafis.calories.testing.TestClock
import com.nafis.calories.testing.offlineFood
import com.nafis.calories.testing.serverScanResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AnalyzeFoodUseCaseTest {

    private val clock = TestClock()
    private val image = byteArrayOf(1, 2, 3)
    private val offlineError = ScanRequestException("offline", code = ScanRequestException.CODE_NETWORK_UNAVAILABLE)

    private fun useCase(
        scanResult: Result<ScanResult>,
        recognizer: FakeOfflineFoodRecognizer = FakeOfflineFoodRecognizer(),
        catalog: FakeOfflineNutritionCatalog = FakeOfflineNutritionCatalog(listOf(offlineFood()))
    ) = AnalyzeFoodUseCase(FakeFoodAnalysisRepository(scanResult), recognizer, catalog, clock)

    @Test
    fun serverResultIsUsedWhenOnline() = runTest {
        val recognizer = FakeOfflineFoodRecognizer()
        val server = serverScanResult()

        val outcome = useCase(Result.success(server), recognizer)(image, null)

        assertSame(server, assertIs<ScanOutcome.Analyzed>(outcome).result)
        assertEquals(0, recognizer.calls)
    }

    @Test
    fun serverErrorsOtherThanConnectivityAreNotHandledOffline() = runTest {
        val recognizer = FakeOfflineFoodRecognizer()
        val error = ScanRequestException("busy", code = "ai_rate_limited")

        val outcome = useCase(Result.failure(error), recognizer)(image, null)

        assertSame(error, assertIs<ScanOutcome.Failed>(outcome).error)
        assertEquals(0, recognizer.calls)
    }

    @Test
    fun recognizedFoodFromCatalogIsAnalyzedOffline() = runTest {
        val recognizer = FakeOfflineFoodRecognizer { listOf(FoodPrediction("nasi goreng", 0.92), FoodPrediction("Mie Goreng", 0.05)) }

        val outcome = useCase(Result.failure(offlineError), recognizer)(image, null)

        val result = assertIs<ScanOutcome.Analyzed>(outcome).result
        assertEquals(AnalysisState.OFFLINE_PENDING, result.analysisState)
        assertEquals("Nasi Goreng", result.mealName)
        assertEquals(300.0, result.totalNutrition.energyKcal)
        assertEquals(0.92, result.overallConfidence)
        assertEquals(clock.now().toEpochMilliseconds(), result.timestamp)
        assertTrue(result.scanId.startsWith("offline-"))
        assertFalse(result.isUserCorrected)
    }

    @Test
    fun uncertainPredictionsAreOfferedForConfirmation() = runTest {
        val recognizer = FakeOfflineFoodRecognizer {
            listOf(
                FoodPrediction("Nasi Goreng", 0.42),
                FoodPrediction("Gado-Gado", 0.27),
                FoodPrediction("Soto", 0.26),
                FoodPrediction("Rawon", 0.05)
            )
        }
        val catalog = FakeOfflineNutritionCatalog(listOf(offlineFood(), offlineFood("Soto"), offlineFood("Rawon")))

        val outcome = useCase(Result.failure(offlineError), recognizer, catalog)(image, null)

        val confirmation = assertIs<ScanOutcome.OfflineNeedsConfirmation>(outcome)
        assertEquals(listOf("Nasi Goreng", "Soto"), confirmation.candidates.map { it.food.name })
        assertEquals(listOf("Nasi Goreng", "Soto", "Rawon"), confirmation.supportedFoods)
    }

    @Test
    fun confirmedCandidateBecomesAnOfflineResultChosenByTheUser() = runTest {
        val candidate = OfflineCandidate(offlineFood(), confidence = 0.42)

        val result = useCase(Result.failure(offlineError)).resultFor(candidate)

        assertEquals("Nasi Goreng", result.mealName)
        assertEquals(AnalysisState.OFFLINE_PENDING, result.analysisState)
        assertTrue(result.isUserCorrected)
    }

    @Test
    fun predictionsBelowCandidateThresholdAreUnrecognized() = runTest {
        val recognizer = FakeOfflineFoodRecognizer { listOf(FoodPrediction("Nasi Goreng", 0.19)) }

        val outcome = useCase(Result.failure(offlineError), recognizer)(image, null)

        assertEquals(listOf("Nasi Goreng"), assertIs<ScanOutcome.OfflineUnrecognized>(outcome).supportedFoods)
    }

    @Test
    fun labelMissingFromCatalogIsReportedAsUnrecognized() = runTest {
        val recognizer = FakeOfflineFoodRecognizer { listOf(FoodPrediction("Pizza", 0.95)) }

        val outcome = useCase(Result.failure(offlineError), recognizer)(image, null)

        assertIs<ScanOutcome.OfflineUnrecognized>(outcome)
    }

    @Test
    fun unavailableRecognizerIsReported() = runTest {
        val recognizer = FakeOfflineFoodRecognizer(isAvailable = false)

        val outcome = useCase(Result.failure(offlineError), recognizer)(image, null)

        assertSame(ScanOutcome.OfflineUnavailable, outcome)
        assertEquals(0, recognizer.calls)
    }

    @Test
    fun recognizerFailureIsReportedAsUnavailable() = runTest {
        val recognizer = FakeOfflineFoodRecognizer { error("model failed") }

        val outcome = useCase(Result.failure(offlineError), recognizer)(image, null)

        assertSame(ScanOutcome.OfflineUnavailable, outcome)
    }
}