package com.umbloom.app.data.repository

import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionCycle
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.model.UserMission
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class FakeMissionRepository : MissionRepository {

    private val sampleMissions = listOf(
        Mission(
            id = "m1",
            title = "Walking Warrior",
            description = "Walk 3,000 steps around UM campus to promote zero-carbon micro-mobility.",
            category = MissionCategory.WALKING,
            cycle = MissionCycle.DAILY,
            xpReward = 50,
            targetAmount = 3000.0,
            unit = "steps"
        ),
        Mission(
            id = "m2",
            title = "Green Commuter",
            description = "Take the UM Shuttle Bus to KK8 or Central library instead of driving a personal car.",
            category = MissionCategory.SHUTTLE_BUS,
            cycle = MissionCycle.DAILY,
            xpReward = 40,
            targetAmount = 1.0,
            unit = "trip"
        ),
        Mission(
            id = "m3",
            title = "Cycle Explorer",
            description = "Ride 5km on designated campus cycle tracks connecting residential colleges.",
            category = MissionCategory.CYCLING,
            cycle = MissionCycle.WEEKLY,
            xpReward = 150,
            targetAmount = 5.0,
            unit = "km"
        ),
        Mission(
            id = "m4",
            title = "Seven-Day Eco Streak",
            description = "Complete daily eco habits (walking/cycling/bus) for 7 consecutive days.",
            category = MissionCategory.WALKING,
            cycle = MissionCycle.WEEKLY,
            xpReward = 200,
            targetAmount = 7.0,
            unit = "days"
        ),
        Mission(
            id = "m5",
            title = "Car-Free Champion",
            description = "Avoid personal motorized vehicle usage on campus for 3 full consecutive days.",
            category = MissionCategory.SHUTTLE_BUS,
            cycle = MissionCycle.WEEKLY,
            xpReward = 120,
            targetAmount = 3.0,
            unit = "days"
        )
    )

    private val userMissionsMap = mutableMapOf<String, UserMission>(
        "m1" to UserMission(
            id = "um1",
            userId = "user_default",
            missionId = "m1",
            status = MissionStatus.ONGOING,
            progress = 1250.0,
            startedAt = "2026-03-01T08:00:00Z"
        ),
        "m2" to UserMission(
            id = "um2",
            userId = "user_default",
            missionId = "m2",
            status = MissionStatus.COMPLETED,
            progress = 1.0,
            startedAt = "2026-03-01T09:30:00Z",
            completedAt = "2026-03-01T10:15:00Z"
        ),
        "m4" to UserMission(
            id = "um4",
            userId = "user_default",
            missionId = "m4",
            status = MissionStatus.REJECTED,
            progress = 3.0,
            rejectionReason = "Missed day 4 eco check-in activity requirement.",
            startedAt = "2026-02-20T08:00:00Z"
        )
    )

    private val userStreakFlow = MutableStateFlow(5)

    override suspend fun getMissions(): Result<List<Mission>> {
        return Result.success(sampleMissions)
    }

    override suspend fun getUserMissions(userId: String): Result<List<UserMission>> {
        val list = sampleMissions.mapNotNull { mission ->
            userMissionsMap[mission.id]?.copy(mission = mission)
        }
        return Result.success(list)
    }

    override suspend fun startMission(userId: String, missionId: String): Result<UserMission> {
        val mission = sampleMissions.find { it.id == missionId }
            ?: return Result.failure(IllegalArgumentException("Mission not found"))

        val existing = userMissionsMap[missionId]
        if (existing != null && existing.status == MissionStatus.ONGOING) {
            return Result.failure(IllegalStateException("Mission is already ongoing"))
        }

        val newMission = UserMission(
            id = UUID.randomUUID().toString(),
            userId = userId,
            missionId = missionId,
            status = MissionStatus.ONGOING,
            progress = 0.0,
            startedAt = "2026-03-01T12:00:00Z",
            mission = mission
        )
        userMissionsMap[missionId] = newMission
        return Result.success(newMission)
    }

    override fun getUserStreak(userId: String): Flow<Int> {
        return userStreakFlow.asStateFlow()
    }
}
