package com.umbloom.app.data.repository

import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.UserMission
import kotlinx.coroutines.flow.Flow

interface MissionRepository {
    suspend fun getMissions(): Result<List<Mission>>
    suspend fun getUserMissions(userId: String): Result<List<UserMission>>
    suspend fun startMission(userId: String, missionId: String): Result<UserMission>
    fun getUserStreak(userId: String): Flow<Int>
}
