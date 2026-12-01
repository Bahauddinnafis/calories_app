package com.nafis.calories.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.nafis.calories.data.local.entity.PendingScanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingScanDao {

    @Insert
    suspend fun insert(pendingScan: PendingScanEntity): Long

    @Query("SELECT * FROM pending_scans ORDER BY capturedAt ASC")
    fun observeAll(): Flow<List<PendingScanEntity>>

    @Query("SELECT * FROM pending_scans WHERE status = :status ORDER BY capturedAt ASC")
    suspend fun getByStatus(status: String): List<PendingScanEntity>

    @Query("SELECT * FROM pending_scans WHERE id = :id")
    suspend fun getById(id: Long): PendingScanEntity?

    @Query("UPDATE pending_scans SET status = :status, resultJson = :resultJson WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, resultJson: String? = null): Int

    @Query("UPDATE pending_scans SET attempts = attempts + 1 WHERE id = :id")
    suspend fun incrementAttempts(id: Long): Int

    @Query("DELETE FROM pending_scans WHERE id = :id")
    suspend fun delete(id: Long): Int
}