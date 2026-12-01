package com.nafis.calories.data.offline

import com.nafis.calories.data.remote.dto.NutritionDto
import com.nafis.calories.data.remote.mapper.toDomain
import com.nafis.calories.domain.model.NutritionSource
import com.nafis.calories.domain.model.OfflineFoodProfile
import com.nafis.calories.domain.model.ServingNormalizer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OfflineFoodCatalogDto(
    @SerialName("foods") val foods: List<OfflineFoodDto> = emptyList()
)

@Serializable
data class OfflineFoodDto(
    @SerialName("label") val label: String,
    @SerialName("name") val name: String,
    @SerialName("food_code") val foodCode: String? = null,
    @SerialName("serving_weight_g") val servingWeightG: Double,
    @SerialName("serving_unit_name") val servingUnitName: String? = null,
    @SerialName("source_name") val sourceName: String,
    @SerialName("source_version") val sourceVersion: String = "",
    @SerialName("nutrition_per_100g") val nutritionPer100g: NutritionDto
) {

    fun toDomain(): OfflineFoodProfile? {
        val nutrition = nutritionPer100g.toDomain()
        if (label.isBlank() || name.isBlank() || servingWeightG <= 0.0 || nutrition.energyKcal == null) return null
        return OfflineFoodProfile(
            label = label,
            name = name,
            foodCode = foodCode,
            servingWeightG = servingWeightG,
            servingUnitName = servingUnitName?.takeIf { it.isNotBlank() } ?: ServingNormalizer.DEFAULT_UNIT_NAME,
            nutritionPer100g = nutrition,
            source = NutritionSource(sourceName = sourceName, sourceVersion = sourceVersion)
        )
    }
}