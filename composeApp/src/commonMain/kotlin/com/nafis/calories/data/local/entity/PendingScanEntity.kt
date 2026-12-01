package com.nafis.calories.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pending_scans")
data class PendingScanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val imagePath: String,
    val capturedAt: Long,
    val status: String,
    val attempts: Int = 0,
    val resultJson: String? = null
)