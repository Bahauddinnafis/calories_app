package com.nafis.calories.domain.model

import kotlin.math.roundToInt

object HydrationRules {
    const val ML_PER_GLASS = 250
    private const val MAX_KCAL_PER_100_ML = 1.0

    private val WATER_NAMES = setOf(
        "air",
        "air mineral",
        "air putih",
        "air minum",
        "air matang",
        "air galon",
        "air dingin",
        "mineral water",
        "water",
        "aqua",
        "le minerale",
        "cleo",
        "ades",
        "pristine",
        "nestle pure life"
    )

    private val IGNORED_WORDS = setOf(
        "ml", "l", "liter", "botol", "sebotol", "gelas", "segelas", "cup", "kemasan", "es", "hangat"
    )

    fun resolveMl(reportedMl: Double?, mealName: String, servingWeightG: Double, energyKcal: Double?): Double? {
        if (reportedMl != null) return reportedMl.takeIf { it > 0.0 }
        return estimateMl(mealName, servingWeightG, energyKcal)
    }

    fun estimateMl(mealName: String, servingWeightG: Double, energyKcal: Double?): Double? {
        if (servingWeightG <= 0.0 || !isPlainWater(mealName)) return null
        val kcalPer100 = (energyKcal ?: 0.0) / servingWeightG * 100.0
        return servingWeightG.takeIf { kcalPer100 <= MAX_KCAL_PER_100_ML }
    }

    fun isPlainWater(mealName: String): Boolean {
        val words = mealName.lowercase()
            .split(Regex("[^\\p{L}]+"))
            .filter { it.isNotBlank() && it !in IGNORED_WORDS }
        return words.isNotEmpty() && words.joinToString(" ") in WATER_NAMES
    }

    fun totalGlasses(manualGlasses: Int, scannedMl: Double): Int =
        ((manualGlasses * ML_PER_GLASS + scannedMl) / ML_PER_GLASS).roundToInt()

    fun glassesOf(ml: Double): Int = (ml / ML_PER_GLASS).roundToInt()
}