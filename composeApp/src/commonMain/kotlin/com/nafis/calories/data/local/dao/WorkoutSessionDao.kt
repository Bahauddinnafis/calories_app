package com.nafis.calories.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nafis.calories.data.local.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutSessionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(session: WorkoutSessionEntity): Long

    @Query("SELECT * FROM workout_sessions WHERE deletedAt IS NULL ORDER BY startedAt DESC")
    fun observeVisible(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE clientId = :clientId")
    suspend fun getByClientId(clientId: String): WorkoutSessionEntity?

    @Query(
        "SELECT * FROM workout_sessions WHERE syncStatus = 'pending' AND deletedAt IS NULL " +
            "ORDER BY startedAt ASC"
    )
    suspend fun getPendingSync(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions WHERE deletedAt IS NOT NULL ORDER BY deletedAt ASC")
    suspend fun getPendingDeletions(): List<WorkoutSessionEntity>

    @Query(
        "UPDATE workout_sessions SET syncStatus = 'synced', remoteId = :remoteId " +
            "WHERE clientId = :clientId AND deletedAt IS NULL"
    )
    suspend fun markSynced(clientId: String, remoteId: String?): Int

    @Query("UPDATE workout_sessions SET syncStatus = 'rejected' WHERE clientId = :clientId")
    suspend fun markRejected(clientId: String): Int

    @Query("UPDATE workout_sessions SET deletedAt = :deletedAt WHERE clientId = :clientId AND deletedAt IS NULL")
    suspend fun softDelete(clientId: String, deletedAt: Long): Int

    @Query("DELETE FROM workout_sessions WHERE clientId = :clientId")
    suspend fun hardDelete(clientId: String): Int

    @Query("DELETE FROM workout_sessions WHERE deletedAt IS NOT NULL")
    suspend fun purgeDeleted(): Int

    @Query("UPDATE workout_sessions SET syncStatus = 'pending', remoteId = NULL WHERE deletedAt IS NULL")
    suspend fun resetSyncState(): Int
}