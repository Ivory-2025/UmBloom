package com.umbloom.app.data.activity

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import com.umbloom.app.domain.TrackingResult
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The merged JSON that submit_activity and checkin_bus return
 * (verification result + award_xp result).
 */
@Serializable
data class ActivityReceipt(
    val accepted: Boolean,
    val reason: String? = null,
    @SerialName("activity_id") val activityId: String? = null,
    @SerialName("co2_saved_kg") val co2SavedKg: Double? = null,
    @SerialName("xp_awarded") val xpAwarded: Int? = null,
    @SerialName("streak_days") val streakDays: Int? = null,
    @SerialName("streak_bonus_xp") val streakBonusXp: Int = 0,
    @SerialName("mission_bonus_xp") val missionBonusXp: Int = 0,
    @SerialName("short_walk") val shortWalk: Boolean = false,
    @SerialName("total_xp") val totalXp: Int? = null,
    @SerialName("old_level") val oldLevel: Int? = null,
    @SerialName("new_level") val newLevel: Int? = null,
    @SerialName("leveled_up") val leveledUp: Boolean = false,
    @SerialName("badges_unlocked") val badgesUnlocked: List<String> = emptyList(),
    @SerialName("plants_unlocked") val plantsUnlocked: List<String> = emptyList(),
    @SerialName("missions_completed") val missionsCompleted: List<String> = emptyList(),
    @SerialName("stop_code") val stopCode: String? = null,
    @SerialName("distance_m") val distanceFromStopM: Int? = null
)

/** Text for every rejection reason the two functions can return. */
fun rejectionText(reason: String?): String = when (reason) {
    "zero_steps" -> "Too few steps were recorded. Make sure physical activity access is allowed."
    "car_speed" -> "The recorded speed was too high for this activity."
    "too_slow" -> "The recorded speed was too low for cycling."
    "too_short" -> "The ride was too short."
    "duplicate" -> "This trip was already recorded."
    "unknown_stop" -> "This bus stop is not in the UM shuttle list."
    "not_near_stop" -> "You need to be within 150 m of the bus stop to check in."
    "location_required" -> "Your location is needed to check in at the stop."
    "unsupported_type" -> "This activity type cannot be submitted yet."
    "invalid_input" -> "The recorded trip data was incomplete."
    else -> "Reason: ${reason ?: "unavailable"}"
}

fun walkingSpeedKmh(distanceM: Double, durationSec: Long): Double =
    if (durationSec > 0) distanceM / durationSec * 3.6 else 0.0

class WalkingActivityRepository {
    /** [type] is "walking" or "cycling". The server moves every mission that the trip counts towards. */
    suspend fun submit(missionId: String?, type: String, result: TrackingResult, steps: Int): ActivityReceipt {
        val client = requireBackend()
        client.requireUserId() // the server reads the user from the session, not from here
        val arguments = buildJsonObject {
            put("p_mission_id", missionId)
            put("p_type", type)
            put("p_distance_m", result.distanceM)
            put("p_duration_s", result.durationSec)
            put("p_speed_kmh", walkingSpeedKmh(result.distanceM, result.durationSec))
            put("p_steps", steps)
        }
        return client.postgrest.rpc("submit_activity", arguments).decodeAs<ActivityReceipt>()
    }

    /** Shuttle check-in: the nearest stop plus the phone's location, which the server checks again. */
    suspend fun checkInBus(stopCode: String, lat: Double, lng: Double): ActivityReceipt {
        val client = requireBackend()
        client.requireUserId()
        val arguments = buildJsonObject {
            put("p_stop_code", stopCode)
            put("p_lat", lat)
            put("p_lng", lng)
        }
        return client.postgrest.rpc("checkin_bus", arguments).decodeAs<ActivityReceipt>()
    }
}
