package com.umbloom.app.data.activity

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import com.umbloom.app.domain.TrackingResult
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class ActivityReceipt(
    val accepted: Boolean,
    val reason: String? = null,
    @SerialName("activity_id") val activityId: String? = null,
    @SerialName("co2_saved_kg") val co2SavedKg: Double? = null,
    @SerialName("xp_awarded") val xpAwarded: Int? = null,
    @SerialName("streak_days") val streakDays: Int? = null
)

fun walkingSpeedKmh(distanceM: Double, durationSec: Long): Double =
    if (durationSec > 0) distanceM / durationSec * 3.6 else 0.0

class WalkingActivityRepository {
    suspend fun submit(missionId: String, result: TrackingResult, steps: Int): ActivityReceipt {
        val client = requireBackend()
        val userId = client.requireUserId()
        val arguments = buildJsonObject {
            put("p_user_id", userId)
            put("p_mission_id", missionId)
            put("p_type", "walking")
            put("p_distance_m", result.distanceM)
            put("p_duration_s", result.durationSec)
            put("p_speed_kmh", walkingSpeedKmh(result.distanceM, result.durationSec))
            put("p_steps", steps)
        }
        return client.postgrest.rpc("submit_activity", arguments).decodeAs<ActivityReceipt>()
    }
}
