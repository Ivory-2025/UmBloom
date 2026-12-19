package com.umbloom.app.data.stats

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GardenPosition(
    @SerialName("plant_code") val code: String,
    @SerialName("grid_x") val col: Int? = null,
    @SerialName("grid_y") val row: Int? = null
)

@Serializable
data class UserStats(
    @SerialName("total_xp") val totalXp: Int,
    @SerialName("co2_avoided_kg") val co2AvoidedKg: Double,
    @SerialName("verified_activities") val verifiedActivities: Int,
    val garden: List<GardenPosition> = emptyList()
)

interface StatsRepository {
    suspend fun getStats(): UserStats
}

class SupabaseStatsRepository : StatsRepository {
    override suspend fun getStats(): UserStats {
        val client = requireBackend()
        client.requireUserId()
        return client.postgrest.rpc("get_my_dashboard_stats").decodeAs<UserStats>()
    }
}

object StatsRepositoryProvider {
    val instance: StatsRepository = SupabaseStatsRepository()
}
