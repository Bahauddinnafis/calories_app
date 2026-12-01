package com.nafis.calories.testing

import com.nafis.calories.domain.model.FoodPrediction
import com.nafis.calories.domain.model.Nutrition
import com.nafis.calories.domain.model.NutritionSource
import com.nafis.calories.domain.model.OfflineFoodProfile
import com.nafis.calories.domain.model.ScanCorrection
import com.nafis.calories.domain.model.ScanDailyContext
import com.nafis.calories.domain.model.ScanResult
import com.nafis.calories.domain.repository.FoodAnalysisRepository
import com.nafis.calories.domain.repository.OfflineFoodRecognizer
import com.nafis.calories.domain.repository.OfflineNutritionCatalog

class FakeFoodAnalysisRepository(var scanResult: Result<ScanResult>) : FoodAnalysisRepository {
    override suspend fun scan(jpegImage: ByteArray, dailyContext: ScanDailyContext?) = scanResult
    override suspend fun recalculate(scanId: String, correction: ScanCorrection) = scanResult
    override suspend fun estimate(correction: ScanCorrection) = scanResult
}

class FakeOfflineFoodRecognizer(
    override val isAvailable: Boolean = true,
    private val predictions: () -> List<FoodPrediction> = { emptyList() }
) : OfflineFoodRecognizer {

    var calls = 0
        private set

    override suspend fun recognize(jpegImage: ByteArray): List<FoodPrediction> {
        calls++
        return predictions()
    }
}

class FakeOfflineNutritionCatalog(private val foods: List<OfflineFoodProfile>) : OfflineNutritionCatalog {
    override suspend fun find(label: String) = foods.firstOrNull { it.label.equals(label, ignoreCase = true) }
    override suspend fun supportedFoodNames() = foods.map { it.name }
}

fun offlineFood(
    label: String = "Nasi Goreng",
    servingWeightG: Double = 200.0,
    energyKcalPer100g: Double = 150.0
) = OfflineFoodProfile(
    label = label,
    name = label,
    foodCode = "TKPI-001",
    servingWeightG = servingWeightG,
    servingUnitName = "piring",
    nutritionPer100g = Nutrition.empty().copy(energyKcal = energyKcalPer100g, proteinG = 5.0, fatG = 4.0, carbohydrateG = 25.0),
    source = NutritionSource(sourceName = "TKPI", sourceVersion = "2020")
)

fun serverScanResult(scanId: String = "server-1") = ScanResult(
    scanId = scanId,
    mealName = "Pecel",
    servingWeightG = 250.0,
    servingConfidence = 0.8,
    ingredients = emptyList(),
    totalNutrition = Nutrition.empty().copy(energyKcal = 300.0),
    isComplete = true,
    missingNutrients = emptyList(),
    overallConfidence = 0.9,
    uncertaintyNotes = emptyList()
)