package com.nafis.calories.data.remote.mapper

import com.nafis.calories.data.remote.dto.NutritionDto
import com.nafis.calories.domain.model.Nutrition

internal fun NutritionDto.toDomain(): Nutrition = Nutrition(
    energyKcal = energyKcal,
    proteinG = proteinG,
    fatG = fatG,
    carbohydrateG = carbohydrateG,
    sugarG = sugarG,
    saturatedFatG = saturatedFatG,
    cholesterolMg = cholesterolMg,
    fiberG = fiberG,
    sodiumMg = sodiumMg,
    calciumMg = calciumMg,
    ironMg = ironMg,
    freeSugarsG = freeSugarsG,
    freeSugarsSource = freeSugarsSource
)