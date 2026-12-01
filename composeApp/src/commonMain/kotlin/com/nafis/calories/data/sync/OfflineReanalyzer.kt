package com.nafis.calories.data.sync

import co.touchlab.kermit.Logger
import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.data.local.dao.PendingScanDao
import com.nafis.calories.data.local.dao.ScanHistoryDao
import com.nafis.calories.data.local.entity.PendingScanEntity
import com.nafis.calories.data.local.entity.ScanHistoryEntity
import com.nafis.calories.data.local.image.ImageStore
import com.nafis.calories.data.local.mapper.HistoryMapper
import com.nafis.calories.domain.model.AnalysisState
import com.nafis.calories.domain.model.PendingScanStatus
import com.nafis.calories.domain.model.ReanalysisPolicy
import com.nafis.calories.domain.model.ScanRequestException
import com.nafis.calories.domain.model.ScanStatus
import com.nafis.calories.domain.model.isNetworkUnavailable
import com.nafis.calories.domain.repository.FoodAnalysisRepository
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class OfflineReanalyzer(
    private val foodAnalysis: FoodAnalysisRepository,
    private val historyDao: ScanHistoryDao,
    private val pendingScanDao: PendingScanDao,
    private val imageStore: ImageStore,
    private val clock: Clock
) {

    private val log = Logger.withTag("OfflineReanalysis")
    private var pausedUntil: Instant? = null

    suspend fun run() {
        if (pausedUntil?.let { clock.now() < it } == true) return
        for (entry in historyDao.getByAnalysisState(AnalysisState.OFFLINE_PENDING.key)) {
            if (reanalyze(entry) == Progress.STOP) return
        }
        for (pending in pendingScanDao.getByStatus(PendingScanStatus.WAITING.key)) {
            if (analyze(pending) == Progress.STOP) return
        }
    }

    private suspend fun reanalyze(entry: ScanHistoryEntity): Progress {
        val image = imageStore.loadOrNull(entry.imagePath) ?: return keepOfflineResult(entry.id)
        val server = foodAnalysis.scan(image).getOrElse { error ->
            return onFailure(
                error = error,
                previousAttempts = entry.analysisAttempts,
                giveUp = { keepOfflineResult(entry.id) },
                countAttempt = { historyDao.incrementAnalysisAttempts(entry.id) }
            )
        }
        if (server.status == ScanStatus.NUTRITION_UNAVAILABLE) return keepOfflineResult(entry.id)

        val current = historyDao.getHistoryById(entry.id) ?: return Progress.CONTINUE
        val merged = ReanalysisPolicy.merge(HistoryMapper.toDomain(current), server)
        val replacement = HistoryMapper.toEntity(
            scanResult = merged,
            imagePath = current.imagePath,
            source = current.resolvedLogSource,
            referenceId = merged.scanId,
            updatedAt = now()
        ).copy(id = current.id, remoteId = current.remoteId)
        historyDao.update(replacement)
        log.i { "Offline entry ${current.id} replaced: '${current.mealName}' -> '${merged.mealName}'" }
        return Progress.CONTINUE
    }

    private suspend fun analyze(pending: PendingScanEntity): Progress {
        val image = imageStore.loadOrNull(pending.imagePath) ?: return markFailed(pending.id)
        val result = foodAnalysis.scan(image).getOrElse { error ->
            return onFailure(
                error = error,
                previousAttempts = pending.attempts,
                giveUp = { markFailed(pending.id) },
                countAttempt = { pendingScanDao.incrementAttempts(pending.id) }
            )
        }
        val resultJson = AppJson.encodeToString(result.copy(timestamp = pending.capturedAt))
        pendingScanDao.updateStatus(pending.id, PendingScanStatus.READY.key, resultJson)
        log.i { "Pending scan ${pending.id} analyzed: '${result.mealName}'" }
        return Progress.CONTINUE
    }

    private suspend fun onFailure(
        error: Throwable,
        previousAttempts: Int,
        giveUp: suspend () -> Unit,
        countAttempt: suspend () -> Unit
    ): Progress {
        if (error.isNetworkUnavailable) return Progress.STOP
        if (ReanalysisPolicy.shouldGiveUp(error, previousAttempts)) {
            log.w(error) { "Reanalysis given up after ${previousAttempts + 1} attempts" }
            giveUp()
            return Progress.CONTINUE
        }
        countAttempt()
        (error as? ScanRequestException)?.retryAfterSeconds?.let { pausedUntil = clock.now() + it.seconds }
        log.i { "Reanalysis postponed: ${error.message}" }
        return Progress.STOP
    }

    private suspend fun keepOfflineResult(id: Long): Progress {
        historyDao.updateAnalysisState(id, AnalysisState.OFFLINE_FINAL.key, now())
        return Progress.CONTINUE
    }

    private suspend fun markFailed(id: Long): Progress {
        pendingScanDao.updateStatus(id, PendingScanStatus.FAILED.key)
        return Progress.CONTINUE
    }

    private suspend fun ImageStore.loadOrNull(path: String): ByteArray? = path.takeIf { it.isNotBlank() }?.let { load(it) }

    private fun now(): Long = clock.now().toEpochMilliseconds()

    private enum class Progress { CONTINUE, STOP }
}