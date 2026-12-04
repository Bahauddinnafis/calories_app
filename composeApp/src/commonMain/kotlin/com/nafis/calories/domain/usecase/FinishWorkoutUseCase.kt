package com.nafis.calories.domain.usecase

import com.nafis.calories.domain.model.CalorieBurnCalculator
import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.MetricSource
import com.nafis.calories.domain.model.WorkoutRecording
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.repository.UserProfileRepository
import com.nafis.calories.domain.repository.WorkoutRepository

class FinishWorkoutUseCase(
    private val repository: WorkoutRepository,
    private val profileRepository: UserProfileRepository
) {

    suspend operator fun invoke(recording: WorkoutRecording): FinishResult {
        if (recording.metrics.activeDurationS <= 0) return FinishResult.NoMovement
        if (recording.metrics.activeDurationS < MIN_ACTIVE_DURATION_S) return FinishResult.TooShort
        if (!hasPlausibleManualDistance(recording)) {
            return FinishResult.Failed("Jarak treadmill tidak sesuai dengan waktu bergerak. Periksa lagi angka di layar treadmill.")
        }
        val weightKg = profileRepository.profile.value?.weightKg
            ?: return FinishResult.Failed("Lengkapi berat badan di profil terlebih dahulu.")
        val estimate = CalorieBurnCalculator.estimate(recording.type, recording.metrics, weightKg)
        val session = WorkoutSession(
            clientId = recording.clientId,
            workoutType = recording.type.key,
            workoutName = recording.type.name,
            startedAt = recording.startedAt,
            endedAt = recording.endedAt,
            timezone = recording.timezone,
            metrics = recording.metrics,
            weightKg = weightKg,
            metUsed = estimate.met,
            activeKcal = estimate.activeKcal,
            calcVersion = CalorieBurnCalculator.CALC_VERSION,
            catalogVersion = recording.catalogVersion,
            pauses = recording.pauses
        )
        return repository.save(session).fold(
            onSuccess = { FinishResult.Saved(session) },
            onFailure = { FinishResult.Failed("Sesi olahraga gagal disimpan.") }
        )
    }

    private fun hasPlausibleManualDistance(recording: WorkoutRecording): Boolean {
        if (recording.metrics.distanceSource != MetricSource.MANUAL) return true
        val distance = recording.metrics.distanceM ?: return false
        val speed = CalorieBurnCalculator.speedKmh(recording.metrics) ?: return false
        val maxSpeed = recording.type.validSpeed?.maxKmh ?: return false
        return distance <= MAX_DISTANCE_M && speed <= maxSpeed
    }

    companion object {
        const val MIN_ACTIVE_DURATION_S = 60L
        private const val MAX_DISTANCE_M = 300_000.0
    }
}