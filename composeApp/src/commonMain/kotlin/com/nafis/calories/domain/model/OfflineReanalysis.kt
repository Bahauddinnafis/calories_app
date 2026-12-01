package com.nafis.calories.domain.model

import kotlin.math.abs

object ReanalysisPolicy {
    const val MAX_ATTEMPTS = 5
    private const val PORTION_TOLERANCE_G = 0.5

    fun shouldGiveUp(error: Throwable, previousAttempts: Int): Boolean {
        if (error.isNetworkUnavailable) return false
        val retryable = (error as? ScanRequestException)?.retryable ?: true
        return !retryable || previousAttempts + 1 >= MAX_ATTEMPTS
    }

    fun merge(offline: ScanResult, server: ScanResult): ScanResult {
        val isPortionAdjusted = abs(offline.effectiveConsumedWeightG - offline.defaultConsumedWeightG) > PORTION_TOLERANCE_G
        return server.copy(
            timestamp = offline.timestamp,
            mealType = offline.mealType,
            consumedWeightG = if (isPortionAdjusted) offline.effectiveConsumedWeightG else server.defaultConsumedWeightG,
            analysisState = AnalysisState.REANALYZED
        )
    }
}

enum class PendingScanStatus(val key: String) {
    WAITING("waiting"),
    READY("ready"),
    FAILED("failed");

    companion object {
        fun fromKey(key: String): PendingScanStatus = entries.firstOrNull { it.key == key } ?: WAITING
    }
}

data class PendingScan(
    val id: Long,
    val capturedAt: Long,
    val status: PendingScanStatus
)

class PendingScanReview(
    val result: ScanResult,
    val image: ByteArray
)