package com.nafis.calories.domain.repository

import com.nafis.calories.domain.model.FoodPrediction
import com.nafis.calories.domain.model.OfflineFoodProfile

interface OfflineFoodRecognizer {
    val isAvailable: Boolean
    suspend fun recognize(jpegImage: ByteArray): List<FoodPrediction>
}

interface OfflineNutritionCatalog {
    suspend fun find(label: String): OfflineFoodProfile?
    suspend fun supportedFoodNames(): List<String>
}