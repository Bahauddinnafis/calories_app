package com.nafis.calories.domain.usecase

import com.nafis.calories.core.result.suspendRunCatching
import com.nafis.calories.domain.model.FoodPrediction
import com.nafis.calories.domain.model.OfflineCandidate
import com.nafis.calories.domain.model.OfflineRecognitionRules
import com.nafis.calories.domain.model.OfflineScanId
import com.nafis.calories.domain.model.ScanDailyContext
import com.nafis.calories.domain.model.ScanOutcome
import com.nafis.calories.domain.model.ScanResult
import com.nafis.calories.domain.model.isNetworkUnavailable
import com.nafis.calories.domain.repository.FoodAnalysisRepository
import com.nafis.calories.domain.repository.OfflineFoodRecognizer
import com.nafis.calories.domain.repository.OfflineNutritionCatalog
import kotlin.time.Clock

class AnalyzeFoodUseCase(
    private val foodAnalysis: FoodAnalysisRepository,
    private val recognizer: OfflineFoodRecognizer,
    private val catalog: OfflineNutritionCatalog,
    private val clock: Clock
) {

    suspend operator fun invoke(jpegImage: ByteArray, dailyContext: ScanDailyContext?): ScanOutcome =
        foodAnalysis.scan(jpegImage, dailyContext).fold(
            onSuccess = { ScanOutcome.Analyzed(it) },
            onFailure = { error ->
                if (error.isNetworkUnavailable) analyzeOffline(jpegImage) else ScanOutcome.Failed(error)
            }
        )

    fun resultFor(candidate: OfflineCandidate, confirmedByUser: Boolean = true): ScanResult =
        candidate.food.toScanResult(
            scanId = OfflineScanId.create(),
            confidence = candidate.confidence,
            timestamp = clock.now().toEpochMilliseconds()
        ).copy(isUserCorrected = confirmedByUser)

    private suspend fun analyzeOffline(jpegImage: ByteArray): ScanOutcome {
        if (!recognizer.isAvailable) return ScanOutcome.OfflineUnavailable
        val predictions = suspendRunCatching { recognizer.recognize(jpegImage) }
            .getOrElse { return ScanOutcome.OfflineUnavailable }

        OfflineRecognitionRules.accept(predictions)?.toCandidate()?.let { confident ->
            return ScanOutcome.Analyzed(resultFor(confident, confirmedByUser = false))
        }

        val candidates = OfflineRecognitionRules.candidates(predictions).mapNotNull { it.toCandidate() }
        val supportedFoods = catalog.supportedFoodNames()
        return if (candidates.isEmpty()) {
            ScanOutcome.OfflineUnrecognized(supportedFoods)
        } else {
            ScanOutcome.OfflineNeedsConfirmation(candidates, supportedFoods)
        }
    }

    private suspend fun FoodPrediction.toCandidate(): OfflineCandidate? =
        catalog.find(label)?.let { OfflineCandidate(it, confidence) }
}