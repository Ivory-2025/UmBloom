package com.umbloom.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class MissionCategory(val displayName: String) {
    @SerialName("walking")
    WALKING("Walking"),

    @SerialName("cycling")
    CYCLING("Cycling"),

    @SerialName("shuttle_bus")
    SHUTTLE_BUS("Shuttle Bus"),

    @SerialName("streak")
    STREAK("Streak"),

    @SerialName("special")
    SPECIAL("Special")
}

@Serializable
enum class MissionCycle(val displayName: String) {
    @SerialName("daily")
    DAILY("Daily"),

    @SerialName("weekly")
    WEEKLY("Weekly")
}

@Serializable
enum class MissionStatus(val displayName: String) {
    @SerialName("available")
    AVAILABLE("Available"),

    @SerialName("ongoing")
    ONGOING("Ongoing"),

    @SerialName("completed")
    COMPLETED("Completed"),

    @SerialName("rejected")
    REJECTED("Rejected")
}

@Serializable
data class Mission(
    val id: String,
    val title: String,
    val description: String,
    val category: MissionCategory,
    val cycle: MissionCycle = MissionCycle.DAILY,
    @SerialName("xp_reward") val xpReward: Int,
    @SerialName("target_amount") val targetAmount: Double = 1.0,
    val unit: String = "times",
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    @SerialName("is_active") val isActive: Boolean = true
)

@Serializable
data class UserMission(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("mission_id") val missionId: String,
    val status: MissionStatus = MissionStatus.ONGOING,
    val progress: Double = 0.0,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    val mission: Mission? = null
)
