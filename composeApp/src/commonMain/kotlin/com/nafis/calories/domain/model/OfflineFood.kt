package com.nafis.calories.domain.model

import kotlin.uuid.Uuid

data class FoodPrediction(val label: String, val confidence: Double)

data class OfflineFoodProfile(
    val label: String,
    val name: String,
    val foodCode: String?,
    val servingWeightG: Double,
    val servingUnitName: String,
    val nutritionPer100g: Nutrition,
    val source: NutritionSource
) {

    fun toScanResult(scanId: String, confidence: Double, timestamp: Long): ScanResult {
        val nutrition = nutritionPer100g.scaled(servingWeightG / 100.0)
        val ingredient = Ingredient(
            foodCode = foodCode,
            foodName = name,
            estimatedWeightG = servingWeightG,
            matchStatus = MATCH_STATUS_OFFLINE,
            matchConfidence = confidence,
            nutritionSourceType = MATCH_STATUS_OFFLINE,
            nutritionStatus = NUTRITION_STATUS_AVAILABLE,
            nutrition = nutrition,
            source = source
        )
        return ScanResult(
            scanId = scanId,
            mealName = name,
            servingWeightG = servingWeightG,
            singleServingWeightG = servingWeightG,
            servingUnitName = servingUnitName,
            servingUnitCount = 1,
            servingConfidence = 0.0,
            ingredients = listOf(ingredient),
            totalNutrition = nutrition,
            isComplete = true,
            missingNutrients = emptyList(),
            overallConfidence = confidence,
            uncertaintyNotes = emptyList(),
            status = ScanStatus.resolve(null, listOf(ingredient), nutrition, totalsComplete = true),
            timestamp = timestamp,
            analysisState = AnalysisState.OFFLINE_PENDING
        )
    }

    private companion object {
        const val MATCH_STATUS_OFFLINE = "offline"
        const val NUTRITION_STATUS_AVAILABLE = "available"
    }
}

object OfflineScanId {
    private const val PREFIX = "offline-"

    fun create(): String = PREFIX + Uuid.random()
}

data class OfflineCandidate(val food: OfflineFoodProfile, val confidence: Double)

object OfflineRecognitionRules {
    const val MIN_CONFIDENCE = 0.7
    const val MIN_MARGIN = 0.2
    const val MIN_CANDIDATE_CONFIDENCE = 0.2
    const val MAX_CANDIDATES = 3

    fun accept(predictions: List<FoodPrediction>): FoodPrediction? {
        val ranked = predictions.sortedByDescending { it.confidence }
        val top = ranked.firstOrNull() ?: return null
        val runnerUpConfidence = ranked.getOrNull(1)?.confidence ?: 0.0
        return top.takeIf { it.confidence >= MIN_CONFIDENCE && it.confidence - runnerUpConfidence >= MIN_MARGIN }
    }

    fun candidates(predictions: List<FoodPrediction>): List<FoodPrediction> =
        predictions.filter { it.confidence >= MIN_CANDIDATE_CONFIDENCE }
            .sortedByDescending { it.confidence }
            .take(MAX_CANDIDATES)
}

sealed interface ScanOutcome {
    data class Analyzed(val result: ScanResult) : ScanOutcome
    data class OfflineNeedsConfirmation(
        val candidates: List<OfflineCandidate>,
        val supportedFoods: List<String>
    ) : ScanOutcome
    data class OfflineUnrecognized(val supportedFoods: List<String>) : ScanOutcome
    data object OfflineUnavailable : ScanOutcome
    data class Failed(val error: Throwable) : ScanOutcome
}