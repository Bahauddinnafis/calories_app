package com.nafis.calories.ui.workout

import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.SpeedFormula
import com.nafis.calories.domain.model.WorkoutStatus
import com.nafis.calories.domain.model.WorkoutType
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object WorkoutFormat {

    private const val SECONDS_PER_HOUR = 3600L
    private const val SECONDS_PER_MINUTE = 60L
    private const val METERS_PER_KM = 1000.0
    private const val MIN_PACE_SPEED_KMH = 1.0

    fun clock(totalSeconds: Long): String {
        val seconds = totalSeconds.coerceAtLeast(0)
        val hours = seconds / SECONDS_PER_HOUR
        val minutes = (seconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
        val mmss = "${minutes.twoDigits()}:${(seconds % SECONDS_PER_MINUTE).twoDigits()}"
        return if (hours > 0) "$hours:$mmss" else mmss
    }

    fun duration(totalSeconds: Long): String {
        val minutes = totalSeconds.coerceAtLeast(0) / SECONDS_PER_MINUTE
        val hours = minutes / 60
        return when {
            hours > 0 && minutes % 60 > 0 -> "$hours j ${minutes % 60} mnt"
            hours > 0 -> "$hours j"
            else -> "$minutes mnt"
        }
    }

    fun distance(meters: Double): String =
        if (meters < METERS_PER_KM) "${meters.roundToInt()} m" else "${decimal(meters / METERS_PER_KM, 2)} km"

    fun speed(kmh: Double): String = "${decimal(kmh, 1)} km/jam"

    fun pace(kmh: Double): String {
        if (kmh < MIN_PACE_SPEED_KMH) return "–"
        val secondsPerKm = (SECONDS_PER_HOUR / kmh).roundToLong()
        return "${secondsPerKm / SECONDS_PER_MINUTE}:${(secondsPerKm % SECONDS_PER_MINUTE).twoDigits()} /km"
    }

    fun movement(type: WorkoutType, kmh: Double): String =
        if (type.speedFormula == SpeedFormula.RUNNING) pace(kmh) else speed(kmh)

    fun movementLabel(type: WorkoutType): String =
        if (type.speedFormula == SpeedFormula.RUNNING) "Pace" else "Kecepatan"

    fun averageSpeedKmh(distanceM: Double, activeSeconds: Long): Double =
        if (activeSeconds <= 0) 0.0 else distanceM / activeSeconds * 3.6

    fun kcal(value: Double): String = value.roundToInt().toString()

    fun parseKmToMeters(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }?.let { it * METERS_PER_KM }

    fun status(workout: ActiveWorkout): String = when {
        workout.status == WorkoutStatus.PAUSED -> "Dijeda"
        workout.isWaitingForFirstMove -> "Mulailah bergerak"
        workout.isAutoPaused -> "Berhenti otomatis"
        else -> "Bergerak"
    }

    fun decimal(value: Double, digits: Int): String {
        var factor = 1L
        repeat(digits) { factor *= 10 }
        val scaled = (value * factor).roundToLong()
        val whole = scaled / factor
        val fraction = (scaled % factor).toString().padStart(digits, '0')
        return if (digits == 0) whole.toString() else "$whole,$fraction"
    }

    private fun Long.twoDigits(): String = toString().padStart(2, '0')
}