package com.umbloom.app.data.steps

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject
import java.time.LocalDate

/** What record_phone_steps returns. */
@Serializable
data class PhoneStepsReceipt(
    @SerialName("steps_today") val stepsToday: Int,
    @SerialName("xp_awarded") val xpAwarded: Int = 0,
    @SerialName("missions_completed") val missionsCompleted: List<String> = emptyList(),
    @SerialName("badges_unlocked") val badgesUnlocked: List<String> = emptyList(),
    @SerialName("plants_unlocked") val plantsUnlocked: List<String> = emptyList(),
    @SerialName("leveled_up") val leveledUp: Boolean = false,
    @SerialName("new_level") val newLevel: Int? = null
) {
    val hasReward: Boolean
        get() = xpAwarded > 0 || missionsCompleted.isNotEmpty() ||
            badgesUnlocked.isNotEmpty() || plantsUnlocked.isNotEmpty()
}

fun phoneStepsArguments(days: Map<LocalDate, Int>): JsonObject = buildJsonObject {
    putJsonArray("p_days") {
        days.toSortedMap().forEach { (day, steps) ->
            addJsonObject {
                put("day", day.toString())
                put("steps", steps)
            }
        }
    }
}

class PhoneStepsRepository {
    /** Sends one total for each day. Sending the same totals again changes nothing. */
    suspend fun save(days: Map<LocalDate, Int>): PhoneStepsReceipt {
        val client = requireBackend()
        client.requireUserId() // the server reads the user from the session, not from here
        return client.postgrest.rpc("record_phone_steps", phoneStepsArguments(days))
            .decodeAs<PhoneStepsReceipt>()
    }
}
