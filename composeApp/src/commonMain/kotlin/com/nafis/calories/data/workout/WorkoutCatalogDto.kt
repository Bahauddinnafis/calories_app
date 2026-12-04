package com.nafis.calories.data.workout

import com.nafis.calories.domain.model.SpeedFormula
import com.nafis.calories.domain.model.SpeedMet
import com.nafis.calories.domain.model.SpeedRange
import com.nafis.calories.domain.model.WorkoutTracking
import com.nafis.calories.domain.model.WorkoutType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WorkoutCatalogDto(
    @SerialName("version") val version: String = "",
    @SerialName("items") val items: List<WorkoutTypeDto> = emptyList()
)

@Serializable
data class WorkoutTypeDto(
    @SerialName("key") val key: String,
    @SerialName("name") val name: String,
    @SerialName("tracking") val tracking: String,
    @SerialName("speed_formula") val speedFormula: String? = null,
    @SerialName("met") val met: Double,
    @SerialName("valid_speed_kmh") val validSpeedKmh: SpeedRangeDto? = null,
    @SerialName("speed_limit_kmh") val speedLimitKmh: Double? = null,
    @SerialName("compendium_code") val compendiumCode: String? = null,
    @SerialName("speed_mets") val speedMets: List<List<Double>>? = null
) {

    fun toDomain(): WorkoutType? {
        val tracking = WorkoutTracking.fromKey(tracking) ?: return null
        if (key.isBlank() || name.isBlank() || met < MIN_MET) return null
        return WorkoutType(
            key = key,
            name = name,
            tracking = tracking,
            met = met,
            speedFormula = SpeedFormula.fromKey(speedFormula),
            validSpeed = validSpeedKmh?.toDomain(),
            speedLimitKmh = speedLimitKmh?.takeIf { it > 0.0 },
            compendiumCode = compendiumCode,
            speedMets = speedMetsOrEmpty()
        )
    }

    private fun speedMetsOrEmpty(): List<SpeedMet> {
        val points = speedMets.orEmpty().map { pair ->
            if (pair.size != 2) return emptyList()
            SpeedMet(kmh = pair[0], met = pair[1])
        }
        val ascending = points.zipWithNext().all { (a, b) -> b.kmh > a.kmh }
        val valid = points.all { it.kmh > 0.0 && it.met >= MIN_MET }
        return if (ascending && valid) points else emptyList()
    }

    private companion object {
        const val MIN_MET = 1.0
    }
}

@Serializable
data class SpeedRangeDto(
    @SerialName("min") val min: Double,
    @SerialName("max") val max: Double
) {
    fun toDomain(): SpeedRange? = if (min >= 0.0 && max > min) SpeedRange(min, max) else null
}