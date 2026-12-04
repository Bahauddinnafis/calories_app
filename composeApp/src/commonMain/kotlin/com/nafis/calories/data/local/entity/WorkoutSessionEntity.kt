package com.nafis.calories.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "workout_sessions", indices = [Index(value = ["startedAt"])])
data class WorkoutSessionEntity(
    @PrimaryKey
    val clientId: String,
    val workoutType: String,
    val workoutName: String,
    val startedAt: Long,
    val endedAt: Long,
    val timezone: String,
    val activeDurationS: Long,
    val pausedDurationS: Long,
    val steps: Long?,
    val distanceM: Double?,
    val gpsCoveredS: Long?,
    val peakSpeedKmh: Double?,
    val stepsSource: String,
    val distanceSource: String,
    val weightKg: Double,
    val metUsed: Double,
    val activeKcal: Double,
    val calcVersion: String,
    val catalogVersion: String,
    val syncStatus: String = SYNC_PENDING,
    val remoteId: String? = null,
    val deletedAt: Long? = null,
    @ColumnInfo(defaultValue = "'[]'")
    val pauseEventsJson: String = "[]"
) {
    companion object {
        const val SYNC_PENDING = "pending"
    }
}