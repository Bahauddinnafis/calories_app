package com.nafis.calories.data.offline

import com.nafis.calories.domain.model.FoodPrediction
import com.nafis.calories.domain.repository.OfflineFoodRecognizer

object UnavailableOfflineFoodRecognizer : OfflineFoodRecognizer {
    override val isAvailable: Boolean = false
    override suspend fun recognize(jpegImage: ByteArray): List<FoodPrediction> = emptyList()
}