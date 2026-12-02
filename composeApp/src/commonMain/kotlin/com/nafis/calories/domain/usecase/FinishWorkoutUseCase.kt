package com.nafis.calories.domain.usecase

import com.nafis.calories.domain.model.CalorieBurnCalculator
import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.WorkoutRecording
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.repository.UserProfileRepository
import com.nafis.calories.domain.repository.WorkoutRepository

class FinishWorkoutUseCase(
    private val repository: WorkoutRepository,
    private val profileRepository: UserProfileRepository
) {

    suspend operator fun invoke(recording: WorkoutRecording): FinishResult {
        if (recording.metrics.activeDurationS < MIN_ACTIVE_DURATION_S) return FinishResult.TooShort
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
            catalogVersion = recording.catalogVersion
        )
        return repository.save(session).fold(
            onSuccess = { FinishResult.Saved(session) },
            onFailure = { FinishResult.Failed("Sesi olahraga gagal disimpan.") }
        )
    }

    companion object {
        const val MIN_ACTIVE_DURATION_S = 60L
    }
}