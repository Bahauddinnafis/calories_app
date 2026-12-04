package com.nafis.calories.data.local.dao

import androidx.room.*
import com.nafis.calories.data.local.entity.ScanHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanHistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: ScanHistoryEntity): Long

    @Query("SELECT * FROM scan_history_v2 ORDER BY timestamp DESC")
    fun getAllHistories(): Flow<List<ScanHistoryEntity>>

    @Query("SELECT * FROM scan_history_v2 WHERE id = :historyId")
    suspend fun getHistoryById(historyId: Long): ScanHistoryEntity?

    @Query("SELECT * FROM scan_history_v2 WHERE scanId = :scanId LIMIT 1")
    suspend fun getHistoryByScanId(scanId: String): ScanHistoryEntity?

    @Query("SELECT * FROM scan_history_v2 WHERE timestamp >= :since")
    suspend fun getHistoriesSince(since: Long): List<ScanHistoryEntity>

    @Query(
        "UPDATE scan_history_v2 SET consumedWeightG = :weightG, syncStatus = 'pending', updatedAt = :now " +
            "WHERE scanId = :scanId"
    )
    suspend fun updateConsumedWeight(scanId: String, weightG: Double, now: Long = 0L): Int

    @Query(
        "UPDATE scan_history_v2 SET mealType = :mealType, syncStatus = 'pending', updatedAt = :now " +
            "WHERE scanId = :scanId"
    )
    suspend fun updateMealType(scanId: String, mealType: String, now: Long = 0L): Int

    @Update
    suspend fun update(history: ScanHistoryEntity)

    @Delete
    suspend fun delete(history: ScanHistoryEntity)

    @Query("DELETE FROM scan_history_v2")
    suspend fun deleteAll(): Int

    @Query("SELECT COUNT(*) FROM scan_history_v2")
    fun getHistoryCount(): Flow<Int>

    @Query("SELECT * FROM scan_history_v2 WHERE mealName LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    fun searchHistories(query: String): Flow<List<ScanHistoryEntity>>

    @Query(
        "SELECT * FROM scan_history_v2 WHERE syncStatus = 'pending' AND analysisState != 'offline_pending' " +
            "ORDER BY timestamp ASC"
    )
    suspend fun getPendingSync(): List<ScanHistoryEntity>

    @Query("SELECT * FROM scan_history_v2 WHERE analysisState = :state ORDER BY timestamp ASC")
    suspend fun getByAnalysisState(state: String): List<ScanHistoryEntity>

    @Query(
        "UPDATE scan_history_v2 SET analysisState = :state, syncStatus = 'pending', updatedAt = :now " +
            "WHERE id = :id"
    )
    suspend fun updateAnalysisState(id: Long, state: String, now: Long): Int

    @Query("UPDATE scan_history_v2 SET analysisAttempts = analysisAttempts + 1 WHERE id = :id")
    suspend fun incrementAnalysisAttempts(id: Long): Int

    @Query("SELECT remoteId FROM scan_history_v2 WHERE remoteId IS NOT NULL")
    suspend fun getAllRemoteIds(): List<String>

    @Query(
        "UPDATE scan_history_v2 SET syncStatus = 'synced', remoteId = :remoteId " +
            "WHERE id = :id AND updatedAt = :updatedAt"
    )
    suspend fun markSynced(id: Long, remoteId: String, updatedAt: Long): Int

    @Query("UPDATE scan_history_v2 SET remoteId = :remoteId WHERE id = :id")
    suspend fun setRemoteId(id: Long, remoteId: String): Int

    @Query("UPDATE scan_history_v2 SET remoteId = NULL, syncStatus = 'pending'")
    suspend fun resetSyncState(): Int

    @Query(
        "UPDATE scan_history_v2 SET syncStatus = 'pending' WHERE syncStatus = 'synced' AND remoteId IS NOT NULL " +
            "AND (totalSugarG IS NOT NULL OR totalFreeSugarsG IS NOT NULL OR totalSodiumMg IS NOT NULL)"
    )
    suspend fun requeueSyncedWithOptionalNutrients(): Int
}