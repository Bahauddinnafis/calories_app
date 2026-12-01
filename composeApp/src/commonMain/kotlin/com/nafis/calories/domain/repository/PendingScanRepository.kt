package com.nafis.calories.domain.repository

import com.nafis.calories.domain.model.PendingScan
import com.nafis.calories.domain.model.PendingScanReview
import kotlinx.coroutines.flow.Flow

interface PendingScanRepository {
    fun observe(): Flow<List<PendingScan>>
    suspend fun enqueue(jpegImage: ByteArray, capturedAt: Long): Result<Unit>
    suspend fun takeForReview(id: Long): PendingScanReview?
    suspend fun discard(id: Long)
}