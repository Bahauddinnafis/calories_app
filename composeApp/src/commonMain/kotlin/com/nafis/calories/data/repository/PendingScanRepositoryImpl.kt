package com.nafis.calories.data.repository

import com.nafis.calories.core.result.suspendRunCatching
import com.nafis.calories.core.serialization.AppJson
import com.nafis.calories.data.local.dao.PendingScanDao
import com.nafis.calories.data.local.entity.PendingScanEntity
import com.nafis.calories.data.local.image.ImageStore
import com.nafis.calories.data.sync.SyncTrigger
import com.nafis.calories.domain.model.PendingScan
import com.nafis.calories.domain.model.PendingScanReview
import com.nafis.calories.domain.model.PendingScanStatus
import com.nafis.calories.domain.model.ScanResult
import com.nafis.calories.domain.repository.PendingScanRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PendingScanRepositoryImpl(
    private val dao: PendingScanDao,
    private val imageStore: ImageStore,
    private val syncTrigger: SyncTrigger
) : PendingScanRepository {

    override fun observe(): Flow<List<PendingScan>> = dao.observeAll().map { rows ->
        rows.map { PendingScan(it.id, it.capturedAt, PendingScanStatus.fromKey(it.status)) }
    }

    override suspend fun enqueue(jpegImage: ByteArray, capturedAt: Long): Result<Unit> {
        val imagePath = imageStore.save(jpegImage)
            ?: return Result.failure(IllegalStateException("Failed to save pending scan image"))
        return suspendRunCatching {
            dao.insert(
                PendingScanEntity(
                    imagePath = imagePath,
                    capturedAt = capturedAt,
                    status = PendingScanStatus.WAITING.key
                )
            )
            syncTrigger.requestSync()
        }.onFailure { imageStore.delete(imagePath) }
    }

    override suspend fun takeForReview(id: Long): PendingScanReview? {
        val row = dao.getById(id)?.takeIf { it.status == PendingScanStatus.READY.key } ?: return null
        val result = row.resultJson?.let { json ->
            suspendRunCatching { AppJson.decodeFromString<ScanResult>(json) }.getOrNull()
        } ?: return null
        val image = imageStore.load(row.imagePath) ?: return null
        discard(id)
        return PendingScanReview(result, image)
    }

    override suspend fun discard(id: Long) {
        val row = dao.getById(id) ?: return
        dao.delete(id)
        imageStore.delete(row.imagePath)
    }
}