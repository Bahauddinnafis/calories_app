package com.nafis.calories.domain.model

import com.nafis.calories.utils.NutrientLevel
import kotlin.math.floor
import kotlin.math.min

enum class SugarDayStatus(val label: String, val message: String) {
    WITHIN_IDEAL("Baik", "Gula bebas masih di batas ideal."),
    NEAR_LIMIT("Perhatikan", "Melewati batas ideal, mendekati batas harian."),
    OVER_LIMIT("Melebihi anjuran", "Melebihi anjuran harian. Coba kurangi minuman dan camilan manis.")
}

object SugarGuidance {

    const val GRAMS_PER_TABLESPOON = 12.5
    const val NATIONAL_LIMIT_G = 50.0

    private const val KCAL_PER_GRAM = 4.0
    private const val IDEAL_ENERGY_SHARE = 0.05
    private const val LIMIT_ENERGY_SHARE = 0.10
    private const val LOW_SHARE_OF_LIMIT = 0.10
    private const val HIGH_SHARE_OF_LIMIT = 0.30
    private val KNOWN_SOURCES = setOf("label", "recipe", "ai_estimate")

    fun idealG(dailyEnergyKcal: Double): Double =
        roundHalfUp(IDEAL_ENERGY_SHARE * dailyEnergyKcal / KCAL_PER_GRAM)

    fun limitG(dailyEnergyKcal: Double): Double =
        roundHalfUp(min(LIMIT_ENERGY_SHARE * dailyEnergyKcal / KCAL_PER_GRAM, NATIONAL_LIMIT_G))

    fun shareOfLimit(freeSugarsG: Double, limitG: Double): Double =
        if (limitG > 0) freeSugarsG / limitG else 0.0

    fun portionLevel(freeSugarsG: Double, limitG: Double): NutrientLevel {
        val share = shareOfLimit(freeSugarsG, limitG)
        return when {
            share < LOW_SHARE_OF_LIMIT -> NutrientLevel.LOW
            share <= HIGH_SHARE_OF_LIMIT -> NutrientLevel.MODERATE
            else -> NutrientLevel.HIGH
        }
    }

    fun dayStatus(freeSugarsG: Double, idealG: Double, limitG: Double): SugarDayStatus = when {
        freeSugarsG > limitG -> SugarDayStatus.OVER_LIMIT
        freeSugarsG > idealG -> SugarDayStatus.NEAR_LIMIT
        else -> SugarDayStatus.WITHIN_IDEAL
    }

    fun knownSource(source: String?): String? = source?.takeIf { it in KNOWN_SOURCES }

    private fun roundHalfUp(value: Double): Double = floor(value * 10 + 0.5) / 10
}