package com.nafis.calories.domain.repository

import com.nafis.calories.domain.model.WorkoutCatalog
import com.nafis.calories.domain.model.WorkoutRecommendations
import com.nafis.calories.domain.model.WorkoutSession
import com.nafis.calories.domain.model.WorkoutType
import kotlinx.coroutines.flow.Flow

interface WorkoutCatalogRepository {
    suspend fun catalog(): WorkoutCatalog
    suspend fun find(key: String): WorkoutType?
}

interface WorkoutRepository {
    fun observeSessions(): Flow<List<WorkoutSession>>
    suspend fun save(session: WorkoutSession): Result<Unit>
    suspend fun delete(clientId: String)
}

interface WorkoutRecommendationRepository {
    val serverHistoryChanged: Flow<Unit>
    suspend fun fetch(availableMinutes: Int): Result<WorkoutRecommendations>
}